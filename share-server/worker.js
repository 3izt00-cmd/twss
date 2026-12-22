// Lets a friend watch through someone's addons without ever receiving the addons' addresses, which
// often carry that person's account keys. The friend's app only knows this server and a short code.

const CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // no 0/O, 1/I/L
const LINK_HOURS = 12;
const MAX_ADDONS = 30;
const MAX_SHARES = 20;

export default {
  async fetch(request, env) {
    try {
      return await route(request, env);
    } catch (error) {
      // Never echo the cause: it can hold an addon's address.
      return json({ error: "failed" }, error instanceof Refusal ? error.status : 502);
    }
  },
};

class Refusal extends Error {
  constructor(status) {
    super("refused");
    this.status = status;
  }
}

async function route(request, env) {
  const url = new URL(request.url);
  const parts = url.pathname.split("/").filter(Boolean);
  const [head, code, addonId, ...rest] = parts;
  if (head === "shares") return owner(request, env, parts[1]);
  if (request.method !== "GET" && request.method !== "HEAD") throw new Refusal(405);
  if (head === "g" && parts.length === 2) return guest(env, url.origin, code);
  if (head === "a" && addonId && rest.length) return addon(env, url, code, addonId, rest);
  if (head === "p" && parts.length === 2) return play(env, parts[1]);
  throw new Refusal(404);
}

// ---- the owner ----

async function owner(request, env, code) {
  const key = request.headers.get("X-Owner-Key") || "";
  if (!/^[A-Za-z0-9_-]{32,128}$/.test(key)) throw new Refusal(401);
  const digest = await sha256(key);
  const known = await env.SHARES.get("owner");
  if (known === null) {
    // Whoever makes the first code becomes the owner.
    if (request.method !== "POST") throw new Refusal(401);
    await env.SHARES.put("owner", digest);
  } else if (known !== digest) {
    throw new Refusal(403);
  }

  if (request.method === "GET" && !code) {
    const shares = [];
    for (const { name } of (await env.SHARES.list({ prefix: "share:" })).keys) {
      const share = await env.SHARES.get(name, "json");
      if (share) shares.push({ code: name.slice(6), name: share.name, created: share.created });
    }
    return json({ shares });
  }
  if (request.method === "POST" && !code) {
    const input = await readInput(request);
    if ((await env.SHARES.list({ prefix: "share:" })).keys.length >= MAX_SHARES) throw new Refusal(409);
    const fresh = newCode();
    const share = { name: input.name, created: Date.now(), addons: withIds(input.addons, []) };
    await env.SHARES.put("share:" + fresh, JSON.stringify(share));
    return json({ code: fresh, name: share.name, created: share.created });
  }
  const share = await readShare(env, code);
  if (request.method === "PUT") {
    const input = await readInput(request);
    const addons = withIds(input.addons, share.addons);
    await env.SHARES.put("share:" + tidy(code), JSON.stringify({ ...share, name: input.name || share.name, addons }));
    return json({ ok: true });
  }
  if (request.method === "DELETE") {
    await env.SHARES.delete("share:" + tidy(code));
    return json({ ok: true });
  }
  throw new Refusal(405);
}

async function readInput(request) {
  const input = await request.json().catch(() => null);
  if (!input || !Array.isArray(input.addons) || input.addons.length > MAX_ADDONS) throw new Refusal(400);
  const addons = input.addons.filter((it) => typeof it === "string" && isPublicAddress(it));
  if (!addons.length) throw new Refusal(400);
  return { name: String(input.name || "").slice(0, 40), addons };
}

// An addon keeps its id when the list changes, so the friend's app does not see it as a new one.
function withIds(urls, before) {
  return urls.map((url) => before.find((it) => it.url === url) || { id: randomText(10), url });
}

// ---- the friend ----

async function readShare(env, code) {
  const share = /^[A-Za-z0-9-]{8,9}$/.test(code || "") ? await env.SHARES.get("share:" + tidy(code), "json") : null;
  if (!share) throw new Refusal(404);
  return share;
}

async function guest(env, origin, code) {
  const share = await readShare(env, code);
  return json({ name: share.name, addons: share.addons.map((it) => `${origin}/a/${tidy(code)}/${it.id}/manifest.json`) });
}

async function addon(env, url, code, addonId, rest) {
  const share = await readShare(env, code);
  const found = share.addons.find((it) => it.id === addonId);
  if (!found) throw new Refusal(404);
  const source = new URL(found.url);
  const base = source.origin + source.pathname.replace(/\/manifest\.json$/, "");
  // Split on the raw path, so an encoded id reaches the addon exactly as it was written.
  const tail = url.pathname.split("/").slice(4).join("/");
  if (rest.some((it) => decodeURIComponent(it) === "..")) throw new Refusal(400);
  if (!/^(manifest\.json|(catalog|meta|stream|subtitles|addon_catalog)\/.+\.json)$/.test(tail)) throw new Refusal(404);

  const answer = await fetch(`${base}/${tail}${source.search || url.search}`, {
    headers: { Accept: "application/json", "User-Agent": "TWSS-share/1.0" },
  });
  if (!answer.ok) throw new Refusal(answer.status === 404 ? 404 : 502);
  const body = await answer.json();
  const secrets = secretsOf(source, base);
  const context = { env, origin: url.origin, base, host: source.origin, secrets };

  if (tail === "manifest.json") {
    delete body.stremioAddonsConfig;
    if (body.behaviorHints) body.behaviorHints = { ...body.behaviorHints, configurable: false, configurationRequired: false };
  }
  if (Array.isArray(body.streams)) {
    body.streams = (await Promise.all(body.streams.map((it) => safeStream(it, context)))).filter(Boolean);
  }
  if (Array.isArray(body.subtitles)) {
    body.subtitles = (await Promise.all(body.subtitles.map((it) => safeLink(it, context)))).filter(Boolean);
  }
  return json(scrub(body, secrets), 200, answer.headers.get("Cache-Control"));
}

/** Everything in the address that could be a key: its path pieces and its query values. */
function secretsOf(source, base) {
  const pieces = [
    ...new URL(base).pathname.split("/"),
    ...[...source.searchParams.values()],
    source.username,
    source.password,
  ];
  const found = new Set();
  for (const piece of pieces) {
    if (!piece || piece.length < 8) continue;
    found.add(piece);
    try {
      found.add(decodeURIComponent(piece));
    } catch {}
  }
  return [...found].sort((a, b) => b.length - a.length);
}

function holdsSecret(text, secrets) {
  return secrets.some((it) => text.includes(it));
}

/** Drops any text that still holds a piece of the address, wherever the addon put it. */
function scrub(value, secrets) {
  if (typeof value === "string") return holdsSecret(value, secrets) ? "" : value;
  if (Array.isArray(value)) return value.map((it) => scrub(it, secrets));
  if (value && typeof value === "object") {
    return Object.fromEntries(Object.entries(value).map(([key, it]) => [key, scrub(it, secrets)]));
  }
  return value;
}

async function safeStream(stream, context) {
  // A usenet source names its owner's news servers, sign-in included.
  if (stream.nzbUrl || stream.servers || stream.nzbServers) return null;
  const headers = stream.behaviorHints?.proxyHeaders?.request || {};
  if (Object.keys(headers).some((it) => /^(authorization|cookie|x-.*(key|token))$/i.test(it))) return null;
  const kept = { ...stream };
  delete kept.externalUrl;
  if (kept.subtitles) kept.subtitles = (await Promise.all(kept.subtitles.map((it) => safeLink(it, context)))).filter(Boolean);
  if (!kept.url) return kept.infoHash || kept.ytId ? kept : null;
  return safeLink(kept, context);
}

async function safeLink(item, context) {
  if (typeof item.url !== "string" || !isPublicAddress(item.url)) return null;
  context.key ??= keyOf(context.env);
  const token = await seal(await context.key, { u: item.url, h: context.host, e: Date.now() + LINK_HOURS * 3600e3 });
  return { ...item, url: `${context.origin}/p/${token}` };
}

/** Follows the link here, where the keys are, and hands the player only where the film really is. */
async function play(env, token) {
  const link = await open(env, token);
  if (!link || link.e < Date.now()) throw new Refusal(410);
  let place = link.u;
  for (let hop = 0; hop < 6; hop++) {
    const answer = await fetch(place, { redirect: "manual", headers: { Range: "bytes=0-0", "User-Agent": "TWSS-share/1.0" } });
    const next = answer.headers.get("Location");
    await answer.body?.cancel();
    if (answer.status >= 300 && answer.status < 400 && next) {
      place = new URL(next, place).href;
      if (!isPublicAddress(place)) throw new Refusal(502);
      continue;
    }
    if (!answer.ok) throw new Refusal(answer.status === 404 ? 404 : 502);
    // Still on the addon's own server: its address is the one that holds the keys.
    if (new URL(place).origin === link.h) throw new Refusal(409);
    return new Response(null, { status: 302, headers: { Location: place, "Cache-Control": "no-store" } });
  }
  throw new Refusal(508);
}

// ---- small tools ----

function isPublicAddress(text) {
  let url;
  try {
    url = new URL(text);
  } catch {
    return false;
  }
  const host = url.hostname.toLowerCase();
  return (url.protocol === "https:" || url.protocol === "http:") && host.includes(".") &&
    !/^(127\.|10\.|0\.|169\.254\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host) && !host.endsWith(".local");
}

const tidy = (code) => code.toUpperCase().replace("-", "");
const newCode = () => randomText(8, CODE_LETTERS);

function randomText(length, letters = "abcdefghijklmnopqrstuvwxyz0123456789") {
  let text = "";
  while (text.length < length) {
    for (const byte of crypto.getRandomValues(new Uint8Array(length * 2))) {
      // Bytes past the last whole set of letters would favour the first ones.
      if (byte < 256 - (256 % letters.length) && text.length < length) text += letters[byte % letters.length];
    }
  }
  return text;
}

async function sha256(text) {
  return toBase64(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text))));
}

/** Made from the owner's record, so every copy of this server arrives at the same key. */
async function keyOf(env) {
  const owner = await env.SHARES.get("owner");
  if (!owner) throw new Refusal(410);
  const raw = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("links:" + owner));
  return crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]);
}

async function seal(key, value) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const data = new TextEncoder().encode(JSON.stringify(value));
  const sealed = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, data));
  const all = new Uint8Array(12 + sealed.length);
  all.set(iv);
  all.set(sealed, 12);
  return toBase64(all);
}

async function open(env, token) {
  try {
    const all = fromBase64(token);
    const plain = await crypto.subtle.decrypt({ name: "AES-GCM", iv: all.slice(0, 12) }, await keyOf(env), all.slice(12));
    return JSON.parse(new TextDecoder().decode(plain));
  } catch {
    return null;
  }
}

function toBase64(bytes) {
  let text = "";
  for (const byte of bytes) text += String.fromCharCode(byte);
  return btoa(text).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
}

function fromBase64(text) {
  return Uint8Array.from(atob(text.replaceAll("-", "+").replaceAll("_", "/")), (it) => it.charCodeAt(0));
}

function json(value, status = 200, cache = null) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": (status === 200 && cache) || "no-store" },
  });
}
