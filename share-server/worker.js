// Lets a friend watch through someone's addons without ever receiving the addons' addresses, which
// often carry that person's account keys. The friend's app only knows this server and a short code.

import { COVERS } from "./covers.js";
import { EVENTS, byEvents } from "./events.js";
import { FLAGS } from "./flags.js";
import { party, Room } from "./party.js";
import { SCENES } from "./scenes.js";
import { SHELVES, WINNERS, askedOf, shelfRow } from "./shelves.js";

const CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // no 0/O, 1/I/L
const LINK_HOURS = 12;
const MAX_ADDONS = 30;
const MAX_SHARES = 200;
const MAX_PEOPLE = 300;
const MAX_FRIENDS = 50;
const MAX_REVIEWS = 300;
const MAX_WATCHED = 12;
const MAX_NOTES = 300; // from one person
const MAX_TALK = 400; // sent at once
const MAX_CHAT = 200; // kept between two friends
const MAX_SCENES = 60;
const MAX_MARKED = 1000;

/**
 * The oldest versions this server still answers; 0 answers all. Raise these only once the people who
 * should keep the app have the newer one. The TVs that run web pages have no old version.
 */
const OLDEST = { beta: 0, pc: 0 };

/** Phones and Android TVs say "Nuvio/1.1.0-beta.44"; the PC says X-App, and said nothing before 199. */
export function isTooOld(request, oldest = OLDEST) {
  const agent = request.headers.get("User-Agent") || "";
  const beta = /^Nuvio\/1\.1\.0-beta\.(\d+)$/.exec(agent);
  if (beta) return Number(beta[1]) < oldest.beta;
  if (!oldest.pc) return false;
  const pc = /^pc-(\d+)$/.exec(request.headers.get("X-App") || "");
  if (pc) return Number(pc[1]) < oldest.pc;
  // Pictures and films are fetched by other parts of every app, which say no version either.
  const { pathname } = new URL(request.url);
  return /^okhttp\//.test(agent) && (/^\/(vault|social|shares|g)(\/|$)/.test(pathname) || pathname.endsWith(".json"));
}

export default {
  async fetch(request, env) {
    const isOpen = OPEN_TO_PAGES.has(new URL(request.url).pathname.split("/").filter(Boolean)[0]);
    if (isOpen && request.method === "OPTIONS") return new Response(null, { status: 204, headers: OPEN });
    let answer;
    try {
      answer = await route(request, env);
    } catch (error) {
      // Never echo the cause: it can hold an addon's address.
      answer = json({ error: "failed" }, error instanceof Refusal ? error.status : 502);
    }
    // A live line cannot be wrapped in another answer.
    return isOpen && !answer.webSocket ? opened(answer) : answer;
  },
};

class Refusal extends Error {
  constructor(status) {
    super("refused");
    this.status = status;
  }
}

// The TVs' apps are web pages, which may only read what says that anyone may. Nothing here goes by
// cookies: a page can do no more than whoever knows the code or the password. Old TVs do not take "*"
// for the headers, so each one is named.
const OPEN = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, HEAD, POST, PUT, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Accept, Content-Type, Range, X-Device, X-Enter, X-Key, X-Name, X-Version",
  "Access-Control-Expose-Headers": "Accept-Ranges, Content-Length, Content-Range",
  "Access-Control-Max-Age": "86400",
};
const OPEN_TO_PAGES = new Set(["addon", "vault", "g", "a", "p", "party", "speed"]);

function opened(answer) {
  const open = new Response(answer.body, answer);
  for (const [name, value] of Object.entries(OPEN)) open.headers.set(name, value);
  return open;
}

async function route(request, env) {
  if (isTooOld(request)) throw new Refusal(426);
  const url = new URL(request.url);
  const parts = url.pathname.split("/").filter(Boolean);
  const [head, code, addonId, ...rest] = parts;
  if (head === "shares") return owner(request, env, parts[1]);
  if (head === "social") return social(request, env, parts.slice(1));
  if (head === "vault") return vault(request, env, parts.slice(1));
  if (head === "party") return party(request, env, parts.slice(1));
  if (head === "addon" && request.method === "GET") return ownAddon(env, url, parts.slice(1));
  if (request.method !== "GET" && request.method !== "HEAD") throw new Refusal(405);
  if (head === "speed" && parts.length === 2) return speed(code);
  if (head === "g" && parts.length === 2) return guest(env, url.origin, code);
  if (head === "a" && addonId && rest.length) return addon(env, url, code, addonId, rest);
  if (head === "p" && parts.length === 2) return play(env, parts[1]);
  throw new Refusal(404);
}

// ---- how fast the line is ----

const SPEED_MOST = 4 * 1024 * 1024;
let filler = null;

/** So many bytes of nothing, for the apps to time. They do not compress, or the time would say little. */
function speed(wanted) {
  const size = /^\d{1,7}$/.test(wanted) ? Number(wanted) : 0;
  if (size < 1 || size > SPEED_MOST) throw new Refusal(400);
  if (!filler) {
    const letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    filler = crypto.getRandomValues(new Uint8Array(65536)).map((it) => letters.charCodeAt(it & 63));
  }
  const body = new Uint8Array(size);
  for (let at = 0; at < size; at += filler.length) body.set(filler.subarray(0, Math.min(filler.length, size - at)), at);
  return new Response(body, { headers: { "Content-Type": "application/octet-stream", "Cache-Control": "no-store, no-transform", "Content-Length": String(size) } });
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

// ---- reviews among friends ----
// "person:NAME" holds the sign-in and who is a friend of whom; "page:NAME" what friends may see.
// Only the two of them see each other, and only after the other one said yes.

// Scenes that nobody timed yet, marked while watching: "scenes:NAME" holds { title: [start, end, ...] }.
async function markedScenes(request, env, name, me, title) {
  if (!/^tt\d{5,10}(:\d{1,3}:\d{1,4})?$/.test(title)) throw new Refusal(404);
  const of = async (who) => (await env.SHARES.get("scenes:" + who, "json")) || {};
  if (request.method === "GET") {
    const all = await Promise.all([name, ...me.friends].map(of));
    return json({ scenes: joinScenes(all.flatMap((it) => it[title] || [])) });
  }
  if (request.method !== "POST") throw new Refusal(405);
  const sent = (await request.json().catch(() => null))?.scenes;
  const isRight = Array.isArray(sent) && sent.length >= 2 && sent.length <= MAX_SCENES * 2 && sent.length % 2 === 0 &&
    sent.every((it, i) => Number.isInteger(it) && it >= 0 && it <= 86400 && (i % 2 === 0 || (it > sent[i - 1] && it - sent[i - 1] <= 1800)));
  if (!isRight) throw new Refusal(400);
  const mine = await of(name);
  if (!mine[title] && Object.keys(mine).length >= MAX_MARKED) throw new Refusal(409);
  mine[title] = joinScenes([...(mine[title] || []), ...sent]).slice(0, MAX_SCENES * 2);
  await env.SHARES.put("scenes:" + name, JSON.stringify(mine));
  return json({ scenes: mine[title] });
}

/** In order, with the ones that overlap made one. */
function joinScenes(times) {
  const pairs = [];
  for (let i = 0; i + 1 < times.length; i += 2) pairs.push([times[i], times[i + 1]]);
  const joined = [];
  for (const [start, end] of pairs.sort((a, b) => a[0] - b[0])) {
    const last = joined.at(-1);
    if (last && start <= last[1]) last[1] = Math.max(last[1], end);
    else joined.push([start, end]);
  }
  return joined.flat();
}

// What friends say to each other about a title. "talk:NAME" holds only what that person wrote, so two
// people writing at once never overwrite each other; whoever reads gets their own and their friends'.
async function notesOf(env, who) {
  return ((await env.SHARES.get("talk:" + who, "json")) || []).map((it) => ({ ...it, by: who }));
}

async function talk(request, env, name, me, target) {
  const mine = (await env.SHARES.get("talk:" + name, "json")) || [];
  if (request.method === "DELETE" && target) {
    const left = mine.filter((it) => it.id !== target);
    if (left.length !== mine.length) await env.SHARES.put("talk:" + name, JSON.stringify(left));
    return json({ ok: true });
  }
  if (request.method !== "POST" || target) throw new Refusal(405);
  const input = await request.json().catch(() => null);
  const about = cleanTitle(input?.about);
  const text = cut(input?.text, 1000).trim();
  if (!about.id || !about.name || !text) throw new Refusal(400);
  const note = { id: randomText(12), about, text, at: Date.now(), to: null };
  if (input.to) {
    const seen = (await Promise.all([name, ...me.friends].map((who) => notesOf(env, who)))).flat();
    const answered = seen.find((it) => it.id === input.to);
    if (!answered) throw new Refusal(404);
    note.to = answered.id;
    note.about = answered.about;
  }
  await env.SHARES.put("talk:" + name, JSON.stringify([...mine, note].slice(-MAX_NOTES)));
  return json({ ...note, by: name });
}

async function social(request, env, [action, target, detail]) {
  const name = cleanName(decodeURIComponent(request.headers.get("X-Name") || ""));
  const key = request.headers.get("X-Key") || "";
  if (!name || !/^[a-f0-9]{64}$/.test(key)) throw new Refusal(401);
  const digest = await sha256("person:" + key);
  let me = await env.SHARES.get("person:" + name, "json");

  if (request.method === "POST" && action === "enter") {
    if (!me) {
      const people = Number(await env.SHARES.get("people")) || 0;
      if (people >= MAX_PEOPLE) throw new Refusal(409);
      me = { key: digest, friends: [], asked: [] };
      await env.SHARES.put("person:" + name, JSON.stringify(me));
      await env.SHARES.put("people", String(people + 1));
    } else if (me.key !== digest) {
      throw new Refusal(403);
    }
    return json({ name, page: drawable(await env.SHARES.get("page:" + name, "json")) });
  }
  if (!me || me.key !== digest) throw new Refusal(me ? 403 : 401);

  if (request.method === "GET" && !action) {
    const friends = await Promise.all(me.friends.map(async (it) => ({ name: it, page: drawable(await env.SHARES.get("page:" + it, "json")) })));
    const notes = (await Promise.all([name, ...me.friends].map((who) => notesOf(env, who)))).flat();
    return json({ friends, asked: me.asked, talk: notes.sort((a, b) => a.at - b.at).slice(-MAX_TALK) });
  }
  if (request.method === "PUT" && action === "page") {
    await env.SHARES.put("page:" + name, JSON.stringify(drawable(cleanPage(await request.json().catch(() => null)))));
    return json({ ok: true });
  }

  if (action === "chat") return chat(request, env, name, me, target, detail);
  if (action === "talk") return talk(request, env, name, me, target);
  if (action === "scenes") return markedScenes(request, env, name, me, decodeURIComponent(target || ""));

  const other = cleanName(decodeURIComponent(target || ""));
  if (action !== "friends" || !other || other === name) throw new Refusal(404);
  const them = await env.SHARES.get("person:" + other, "json");
  const save = (who, value) => env.SHARES.put("person:" + who, JSON.stringify(value));
  const without = (list, who) => list.filter((it) => it !== who);
  if (request.method === "POST") {
    if (!them) throw new Refusal(404);
    if (me.friends.includes(other)) return json({ state: "friends" });
    if (me.asked.includes(other)) {
      // They asked first, so asking back is the yes.
      if (me.friends.length >= MAX_FRIENDS || them.friends.length >= MAX_FRIENDS) throw new Refusal(409);
      await save(name, { ...me, asked: without(me.asked, other), friends: [...me.friends, other] });
      await save(other, { ...them, asked: without(them.asked, name), friends: [...without(them.friends, name), name] });
      return json({ state: "friends" });
    }
    if (!them.asked.includes(name)) {
      if (them.asked.length >= MAX_FRIENDS) throw new Refusal(409);
      await save(other, { ...them, asked: [...them.asked, name] });
    }
    return json({ state: "asked" });
  }
  if (request.method === "DELETE") {
    await save(name, { ...me, asked: without(me.asked, other), friends: without(me.friends, other) });
    if (them) await save(other, { ...them, asked: without(them.asked, name), friends: without(them.friends, name) });
    if (env.VAULT) await Promise.all([box(env, name, { act: "forget", friend: other }), box(env, other, { act: "forget", friend: name })]);
    return json({ ok: true });
  }
  throw new Refusal(405);
}

// Private messages. Each person has a box with a copy of every chat, so that opening one is a single
// read and a message is there at once instead of a minute later.
async function box(env, who, what) {
  const answer = await env.VAULT.get(env.VAULT.idFromName("chats:" + who)).fetch("https://vault/chat", { method: "POST", body: JSON.stringify(what) });
  return answer.json();
}

async function chat(request, env, name, me, target, id) {
  if (!env.VAULT) throw new Refusal(503);
  if (!target) {
    if (request.method !== "GET") throw new Refusal(405);
    const { chats } = await box(env, name, { act: "list", owner: name });
    return json({ chats: chats.filter((it) => me.friends.includes(it.friend)) });
  }
  const friend = cleanName(decodeURIComponent(target));
  if (!friend || !me.friends.includes(friend)) throw new Refusal(404);
  if (request.method === "GET" && !id) return json(await box(env, name, { act: "read", friend }));
  if (request.method === "DELETE" && id) {
    // Only what this person wrote goes, and from both.
    await Promise.all([box(env, name, { act: "drop", friend, id, by: name }), box(env, friend, { act: "drop", friend: name, id, by: name })]);
    return json({ ok: true });
  }
  if (request.method !== "POST" || id) throw new Refusal(405);
  const text = cut((await request.json().catch(() => null))?.text, 1000).trim();
  if (!text) throw new Refusal(400);
  const them = await env.SHARES.get("person:" + friend, "json");
  if (!them?.friends.includes(name)) throw new Refusal(404);
  const note = { id: randomText(12), by: name, text, at: Date.now() };
  await box(env, friend, { act: "keep", friend: name, note });
  await box(env, name, { act: "keep", friend, note });
  return json(note);
}

function cleanName(value) {
  const name = value.normalize("NFKC").trim().toLowerCase();
  return /^[\p{L}\p{N}_]{2,20}$/u.test(name) ? name : null;
}

const cut = (value, length) => (typeof value === "string" ? value.slice(0, length) : "");

function cleanTitle(it) {
  const poster = cut(it?.poster, 500);
  return { id: cut(it?.id, 120), type: cut(it?.type, 20), name: cut(it?.name, 200), poster: poster.startsWith("https://") ? poster : null, releaseInfo: cut(it?.releaseInfo, 20) || null };
}

const count = (value) => (Number.isInteger(value) && value >= 0 && value < 100_000 ? value : null);

/** Apps up to 1.1.0-beta.45 sent a film twice when it was watched twice, and no app can draw a list with the same title in it twice. */
function drawable(page) {
  if (!page) return page;
  const seen = new Set();
  // iPhones up to 1.1.0-beta.49 write the date in the digits of their language, which closes the app on Android.
  const plain = (it) => ({ ...it, date: (it.date || "").replace(/[٠-٩۰-۹]/g, (digit) => digit.charCodeAt(0) & 15) });
  const reviews = (page.reviews || []).filter((it) => !seen.has(it.type + ":" + it.id) && seen.add(it.type + ":" + it.id));
  return { ...page, reviews: reviews.map(plain), watched: (page.watched || []).map(plain) };
}

function cleanPage(input) {
  if (!input || !Array.isArray(input.top) || !Array.isArray(input.reviews)) throw new Refusal(400);
  const named = (it) => it && it.id && it.name;
  return {
    top: input.top.filter(named).slice(0, 4).map(cleanTitle),
    reviews: input.reviews.filter(named).slice(0, MAX_REVIEWS).map((it) => ({
      ...cleanTitle(it),
      rating: Math.min(10, Math.max(0, Math.trunc(Number(it.rating)) || 0)),
      liked: it.liked === true,
      text: cut(it.text, 2000),
      date: cut(it.date, 10),
    })),
    // Absent until that person says friends may see it.
    watched: (Array.isArray(input.watched) ? input.watched : []).filter(named).slice(0, MAX_WATCHED).map((it) => ({
      ...cleanTitle(it),
      season: count(it.season),
      episode: count(it.episode),
      date: cut(it.date, 10),
    })),
  };
}

// ---- accounts ----
// An account is a name and one sealed parcel. The app locks the parcel with a key made from the
// password and never sends either, so nothing kept here can be read by whoever runs this server.
// Each name is an object of its own: only one of two people asking for it at once can get it.

const MAX_PARCEL = 8_000_000;
const PIECE = 1_000_000; // one stored value holds at most 2 MB
const MAX_ACCOUNTS = 3000;
const MAX_NEW_A_DAY = 10; // from one address
const MAX_WRONG = 10; // from one address, for one name
const MAX_WRONG_ALL = 300;
const HOUR = 3600e3;
const MAX_DEVICES = 6; // signed in to one account at once
const DEVICE_IDLE = 14 * 24 * HOUR; // after this, one that never came back gives its place up
const MAX_SENT_AWAY = 60;

async function vault(request, env, [action, target]) {
  if (!env.VAULT) throw new Refusal(503);
  const at = (name) => env.VAULT.get(env.VAULT.idFromName(name));
  const from = (await sha256("from:" + (request.headers.get("CF-Connecting-IP") || ""))).slice(0, 16);
  const ask = (name, what, values = {}, body = null) =>
    at(name).fetch("https://vault/" + what, { method: "POST", headers: { "X-From": from, ...values }, body });

  if (request.method === "GET" && action === "names") {
    const name = accountName(target);
    if (!name) throw new Refusal(400);
    return ask("name:" + name, "taken");
  }
  const name = accountName(request.headers.get("X-Name"));
  const key = request.headers.get("X-Key") || "";
  if (!name || !/^[a-f0-9]{64}$/.test(key)) throw new Refusal(401);
  const values = { "X-Digest": await sha256("vault:" + key), "X-Version": request.headers.get("X-Version") || "",
    "X-Device": /^[A-Za-z0-9-]{8,64}$/.test(request.headers.get("X-Device") || "") ? request.headers.get("X-Device") : "",
    "X-Enter": request.headers.get("X-Enter") === "1" ? "1" : "" };
  const mine = "name:" + name;

  if (request.method === "GET" && !action) return ask(mine, "open", values);
  if (request.method === "GET" && action === "version") return ask(mine, "version", values);
  if (request.method === "DELETE" && action === "device") return ask(mine, "depart", values);
  if (request.method === "DELETE" && action === "others") return ask(mine, "alone", values);
  if (request.method === "DELETE" && !action) {
    const answer = await ask(mine, "remove", values);
    if (answer.ok) await ask("all", "leave");
    return answer;
  }
  if (action || (request.method !== "POST" && request.method !== "PUT")) throw new Refusal(405);

  if (Number(request.headers.get("Content-Length")) > MAX_PARCEL) throw new Refusal(413);
  const parcel = await request.text();
  if (parcel.length > MAX_PARCEL) throw new Refusal(413);
  if (!/^[A-Za-z0-9+/=]{40,}$/.test(parcel)) throw new Refusal(400);
  if (request.method === "PUT") return ask(mine, "save", values, parcel);

  if ((await (await ask(mine, "taken")).json()).taken) throw new Refusal(409);
  const room = await ask("all", "join");
  if (!room.ok) return room;
  const made = await ask(mine, "make", values, parcel);
  if (!made.ok) await ask("all", "leave");
  return made;
}

/** The app folds a name the same way before it makes the key: see AccountName.kt. */
function accountName(value) {
  let name;
  try {
    name = decodeURIComponent(value || "");
  } catch {
    return null;
  }
  return /^[a-z0-9_\u0621\u0624\u0626-\u0628\u062a-\u063a\u0641-\u0648\u064a]{3,20}$/.test(name) ? name : null;
}

export class Vault {
  constructor(state) {
    this.store = state.storage;
    this.room = new Room(state);
  }

  // Watching together lives in boxes of its own, named "party:CODE"; the rest of this class never sees them.
  webSocketMessage(line, text) {
    return this.room.heard(line, text);
  }

  webSocketClose(line) {
    return this.room.gone(line);
  }

  webSocketError(line) {
    return this.room.gone(line);
  }

  alarm() {
    return this.room.close();
  }

  async fetch(request) {
    const what = new URL(request.url).pathname.slice(1);
    if (what.startsWith("party/")) return this.room.fetch(request, what.slice(6));
    const from = request.headers.get("X-From");
    if (what === "join" || what === "leave") return this.count(what, from);
    if (what === "chat") return this.chat(await request.json());

    const head = await this.store.get("head");
    if (what === "taken") return json({ taken: !!head });

    const digest = request.headers.get("X-Digest");
    if (what === "make") {
      const parcel = await request.text();
      if (await this.store.get("head")) return json({ error: "taken" }, 409);
      if (request.headers.get("X-Device")) await this.store.put("devices", { in: { [request.headers.get("X-Device")]: Date.now() }, out: [] });
      return this.write({ digest, version: 0 }, parcel);
    }

    const wrong = await this.store.get("wrong") || { since: 0, all: 0, by: {} };
    const isFresh = Date.now() - wrong.since < HOUR;
    if (isFresh && ((wrong.by[from] || 0) >= MAX_WRONG || wrong.all >= MAX_WRONG_ALL)) return json({ error: "wait" }, 429);
    if (!head || head.digest !== digest) {
      const now = isFresh ? wrong : { since: Date.now(), all: 0, by: {} };
      now.all += 1;
      now.by[from] = (now.by[from] || 0) + 1;
      if (head) await this.store.put("wrong", now);
      return json({ error: "wrong" }, 403);
    }

    const device = request.headers.get("X-Device");
    if (what === "depart" || what === "alone") {
      const devices = await this.store.get("devices") || { in: {}, out: [] };
      const isStaying = (id) => (what === "alone") === (id === device);
      const gone = Object.keys(devices.in).filter((id) => !isStaying(id));
      const left = Object.fromEntries(Object.entries(devices.in).filter(([id]) => isStaying(id)));
      await this.store.put("devices", { in: left, out: [...devices.out, ...(what === "alone" ? gone : [])].slice(-MAX_SENT_AWAY) });
      return json({ ok: true, devices: Object.keys(left).length });
    }
    // An app from before there was a limit says nothing of itself, and is let through.
    const count = device && what !== "remove" ? await this.seat(device, request.headers.get("X-Enter") === "1") : null;
    if (count === 0) return json({ error: "devices", most: MAX_DEVICES }, 423);

    if (what === "version") return json({ version: head.version, savedAt: head.savedAt, devices: count ?? undefined, most: MAX_DEVICES });
    if (what === "open") {
      const pieces = await this.store.get(pieceNames(head.pieces));
      return json({ version: head.version, savedAt: head.savedAt, parcel: pieceNames(head.pieces).map((it) => pieces.get(it)).join("") });
    }
    if (what === "remove") {
      await this.store.deleteAll();
      return json({ ok: true });
    }
    if (what === "save") {
      const parcel = await request.text();
      // Another device saved in the meantime: this one has to look at that first.
      const now = await this.store.get("head");
      if (!now || String(now.version) !== request.headers.get("X-Version")) return json({ error: "newer", version: now?.version }, 409);
      return this.write(now, parcel);
    }
    return json({ error: "failed" }, 404);
  }

  /** One person's box of messages: a value for each friend. */
  async chat({ act, owner, friend, note, id, by }) {
    if (act === "list") {
      const all = await this.store.list({ prefix: "with:" });
      const chats = [...all].filter(([, it]) => it.notes.length).map(([key, it]) => ({
        friend: key.slice(5),
        last: it.notes.at(-1),
        unread: it.notes.filter((one) => one.by !== owner && one.at > it.seen).length,
      }));
      return json({ chats: chats.sort((a, b) => b.last.at - a.last.at) });
    }
    const key = "with:" + friend;
    if (act === "forget") {
      await this.store.delete(key);
      return json({ ok: true });
    }
    const now = await this.store.get(key) || { notes: [], seen: 0 };
    if (act === "read") {
      const last = now.notes.at(-1)?.at || 0;
      if (last > now.seen) await this.store.put(key, { ...now, seen: last });
      return json({ notes: now.notes });
    }
    if (act === "keep") {
      // Two in one moment still come one after the other, so none of them is taken for seen.
      const at = Math.max(note.at, (now.notes.at(-1)?.at || 0) + 1);
      await this.store.put(key, { ...now, notes: [...now.notes, { ...note, at }].slice(-MAX_CHAT) });
    }
    if (act === "drop") {
      const left = now.notes.filter((it) => it.id !== id || it.by !== by);
      if (left.length !== now.notes.length) await this.store.put(key, { ...now, notes: left });
    }
    return json({ ok: true });
  }

  /** How many devices are in with this one, or 0 when there is no place for it. */
  async seat(device, isEntering) {
    const devices = await this.store.get("devices") || { in: {}, out: [] };
    const now = Date.now();
    const seen = devices.in[device];
    if (!seen) {
      // Sent away from another device: only the password brings it back.
      if (!isEntering && devices.out.includes(device)) return 0;
      const ids = Object.keys(devices.in).sort((a, b) => devices.in[a] - devices.in[b]);
      if (ids.length >= MAX_DEVICES) {
        if (now - devices.in[ids[0]] < DEVICE_IDLE) return 0;
        delete devices.in[ids[0]];
      }
    }
    if (!seen || now - seen > 6 * HOUR) {
      devices.in[device] = now;
      devices.out = devices.out.filter((id) => id !== device);
      await this.store.put("devices", devices);
    }
    return Object.keys(devices.in).length;
  }

  async write(head, parcel) {
    const pieces = Math.ceil(parcel.length / PIECE);
    const next = { digest: head.digest, version: head.version + 1, savedAt: Date.now(), pieces };
    const values = { head: next };
    pieceNames(pieces).forEach((name, at) => (values[name] = parcel.slice(at * PIECE, (at + 1) * PIECE)));
    const spare = pieceNames(head.pieces || 0).slice(pieces);
    // Nothing is awaited in between, so the two are kept together or not at all.
    const kept = this.store.put(values);
    if (spare.length) this.store.delete(spare);
    await kept;
    return json({ version: next.version, savedAt: next.savedAt });
  }

  async count(what, from) {
    const total = await this.store.get("total") || 0;
    if (what === "leave") {
      await this.store.put("total", Math.max(0, total - 1));
      return json({ ok: true });
    }
    const day = Math.floor(Date.now() / (24 * HOUR));
    const today = await this.store.get("today");
    const fresh = today?.day === day ? today : { day, by: {} };
    if (total >= MAX_ACCOUNTS) return json({ error: "full" }, 507);
    if ((fresh.by[from] || 0) >= MAX_NEW_A_DAY) return json({ error: "wait" }, 429);
    fresh.by[from] = (fresh.by[from] || 0) + 1;
    await this.store.put({ total: total + 1, today: fresh });
    return json({ ok: true });
  }
}

const pieceNames = (count) => Array.from({ length: count }, (_, at) => "piece:" + at);

// ---- the app's own addon ----
// Lists and pages of films and series from TMDB, in Arabic first. It names titles and plays nothing.

const TMDB = "https://api.themoviedb.org/3";
const PICTURE = "https://image.tmdb.org/t/p/";
const PAGE = 20;
// The house lists. Change them here and everyone has the new ones after the next build of the server.
const LISTS = {
  movie: [
    ["imdb", "توب 250 IMDb", "IMDb top 250", { list: "snoak/imdb-top-250-movies" }],
    ["letterboxd", "توب 250 ليتربوكسد", "Letterboxd top 250", { list: "abdulwahabaa/letterboxd-top-250" }],
    ["trending", "رائج هالأسبوع", "Trending this week", { path: "/trending/movie/week" }],
    ["platforms", "الأفلام", "Films", { of: "platforms" }],
    ["directors", "أفلامه", "Films", { of: "directors" }],
    ["actors", "الأفلام", "Films", { of: "actors" }],
    ["oscars", "أوسكار أفضل فيلم", "Best Picture winners", { titles: WINNERS, isFolderOnly: true }],
    ...Object.keys(SHELVES).filter((it) => it !== "tops").map((it) => [it, "الأفلام", "Films", { of: it }]),
    ["events", "ترتيب الأحداث", "By the story", { of: "events" }],
  ],
  series: [
    ["imdb", "توب 250 مسلسل IMDb", "IMDb top 250 series", { list: "snoak/imdb-top-250-shows" }],
    ["trending", "رائج هالأسبوع", "Trending this week", { path: "/trending/tv/week" }],
    ["platforms", "المسلسلات", "Series", { of: "platforms" }],
    ...["eras", "years", "kinds", "world"].map((it) => [it, "المسلسلات", "Series", { of: it }]),
  ],
};
const PEOPLE = {
  directors: [
    "Christopher Nolan", "Martin Scorsese", "Steven Spielberg", "Quentin Tarantino",
    "Stanley Kubrick", "Alfred Hitchcock", "David Fincher", "Denis Villeneuve",
    "Ridley Scott", "James Cameron", "Francis Ford Coppola", "Peter Jackson",
    "Akira Kurosawa", "Hayao Miyazaki", "Bong Joon Ho", "Paul Thomas Anderson",
    "Wes Anderson", "Clint Eastwood", "Guillermo del Toro", "Joel Coen",
  ],
  actors: [
    "Leonardo DiCaprio", "Tom Hanks", "Al Pacino", "Robert De Niro",
    "Brad Pitt", "Denzel Washington", "Johnny Depp", "Tom Cruise",
    "Morgan Freeman", "Matt Damon", "Christian Bale", "Joaquin Phoenix",
    "Jack Nicholson", "Anthony Hopkins", "Cillian Murphy", "Keanu Reeves",
    "Robert Downey Jr.", "Meryl Streep", "Scarlett Johansson", "Margot Robbie",
  ],
};
// name: where it is asked about, what TMDB calls it there, the network its own series are under.
const PLATFORMS = {
  "Netflix": { region: "SA", called: /^netflix$/i, network: "213", colour: "#7A1F24", word: "/Ai3sZtq7afD07waB615luFR4GRZ.png", ground: "#000000" },
  "Prime Video": { region: "SA", called: /prime video$/i, network: "1024", colour: "#1F4E73", word: "/w7HfLNm9CWwRmAMU58udl2L7We7.png", ground: "#FFFFFF" },
  "Disney+": { region: "US", called: /^disney/i, network: "2739", colour: "#24336B", word: "/PQxvkeK8cTtD7vjataBsNpjbJ5.png", ground: "#0C2348" },
  "HBO Max": { region: "US", called: /^(hbo )?max$/i, network: "49|3186", colour: "#46306E", word: "/uSBq5DwYhoQImv7amsTcq0DRmKf.png", ground: "#000000", isWhitened: true },
  "Apple TV+": { region: "SA", called: /^apple tv( ?plus| ?\+)?$/i, network: "2552", colour: "#3A3F47", word: "/4KAy34EHvRM25Ih8wb82AuGU7zJ.png", ground: "#151517", isWhitened: true },
  "Shahid": { region: "SA", called: /^shahid/i, network: "", colour: "#1E6B57" },
  "OSN+": { region: "SA", called: /^osn/i, network: "", colour: "#8A4A1F" },
  "STARZPLAY": { region: "SA", called: /^starz ?play/i, network: "", colour: "#5B2A4E" },
  "Hulu": { region: "US", called: /^hulu$/i, network: "453", colour: "#1E6B3C", word: "/pqUTCleNUiTLAVlelGxUgWn1ELh.png", ground: "#07140D" },
  "Paramount+": { region: "US", called: /^paramount/i, network: "4330", colour: "#1D4F8F", word: "/fi83B1oztoS47xxcemFdPMhIzK.png", ground: "#0B4FD8", isWhitened: true },
};
// Drawn names on a colour, for the apps up to 1.1.0-beta.48.
const STYLES = ["colour", "dark", "light", "line"];
const GENRES = {
  movie: { 28: ["أكشن", "Action"], 12: ["مغامرة", "Adventure"], 16: ["أنيميشن", "Animation"], 35: ["كوميدي", "Comedy"], 80: ["جريمة", "Crime"], 99: ["وثائقي", "Documentary"], 18: ["دراما", "Drama"], 10751: ["عائلي", "Family"], 14: ["فانتازيا", "Fantasy"], 36: ["تاريخي", "History"], 27: ["رعب", "Horror"], 9648: ["غموض", "Mystery"], 10749: ["رومانسي", "Romance"], 878: ["خيال علمي", "Science fiction"], 53: ["إثارة", "Thriller"], 10752: ["حربي", "War"] },
  series: { 10759: ["أكشن ومغامرة", "Action & adventure"], 16: ["أنيميشن", "Animation"], 35: ["كوميدي", "Comedy"], 80: ["جريمة", "Crime"], 99: ["وثائقي", "Documentary"], 18: ["دراما", "Drama"], 10751: ["عائلي", "Family"], 10762: ["أطفال", "Kids"], 9648: ["غموض", "Mystery"], 10765: ["خيال علمي وفانتازيا", "Sci-fi & fantasy"], 10768: ["حرب وسياسة", "War & politics"] },
};

async function ownAddon(env, url, [language, resource, type, ...rest]) {
  if (language !== "ar" && language !== "en") throw new Refusal(404);
  if (resource === "cover") return type === "logo" ? logo(env, rest[0]) : type === "wide" ? wideLogo(env, rest[0]) : COVERS[type] ? drawn(type, rest[0]) : cover(type, rest[0]);
  if (resource === "scenes") return json({ scenes: SCENES[decodeURIComponent(type || "").replace(/\.json$/, "")] || [] }, 200, "public, max-age=86400");
  if (resource === "awards") {
    const id = (type || "").replace(/\.json$/, "");
    if (!/^[1-9]\d{0,9}$/.test(id)) throw new Refusal(404);
    return shelved(env, ["awards", language, id], 24 * 7);
  }
  if (!env.TMDB_KEY) throw new Refusal(503);
  if (resource === "ratings") {
    const id = (type || "").replace(/\.json$/, "");
    if (!/^(tt\d{5,10}|[1-9]\d{0,8})$/.test(id)) throw new Refusal(404);
    return shelved(env, ["ratings", id, env.OMDB_KEY ? "omdb+ids" : "ids"], 24);
  }
  if (resource === "scores") {
    const id = (rest[0] || "").replace(/\.json$/, "");
    if (!["movie", "series"].includes(type) || !/^tt\d{5,10}$/.test(id)) throw new Refusal(404);
    return shelved(env, ["scores", type, id], 24 * 4); // MDBList allows a thousand questions a day.
  }
  if (resource === "manifest.json") return json(ownManifest(language), 200, "public, max-age=3600");
  // Up to 1 a folder cannot hold folders; 2 has the collections in one row, inside one another; from 3 each is a row of its own.
  const version = Number(url.searchParams.get("v")) || 1;
  if (resource === "collections.json") return json(ownFolders(`${url.origin}/addon/${language}`, language, version), 200, "public, max-age=3600");
  if (resource === "look.html") return url.searchParams.has("all") || url.searchParams.has("count") ? choices(env, language, type, url.searchParams.has("count")) : folderLook(`${url.origin}/addon/${language}`, language, type);
  if (resource === "poster") return shelfPoster(env, type, decodeURIComponent(rest[0] || ""));
  if (resource === "pictures") {
    const key = decodeURIComponent((rest[0] || "").replace(/\.json$/, ""));
    if (type === "platforms") {
      if (!Object.keys(PLATFORMS)[Number(key)]) throw new Refusal(404);
      return json({ pictures: ["wide", ...Object.keys(COVERS).filter((it) => COVERS[it][Number(key)])].map((style) => `${url.origin}/addon/${language}/cover/${style}/${Number(key)}.svg`) }, 200, "public, max-age=86400");
    }
    if (!(PEOPLE[type] ? PEOPLE[type][Number(key)] : key && SHELVES[type] && shelfRow(type, key))) throw new Refusal(404);
    return shelved(env, ["pictures", type, key], 24 * 14);
  }
  if (resource === "face") return face(env, type, rest[0]);
  if (!LISTS[type] || !rest.length || !rest.at(-1).endsWith(".json")) throw new Refusal(404);
  const id = decodeURIComponent(rest[0].replace(/\.json$/, ""));
  const extra = Object.fromEntries(new URLSearchParams(rest.length > 1 ? rest[1].replace(/\.json$/, "") : ""));

  if (resource === "meta" && rest.length === 1 && /^tt\d{5,10}$/.test(id)) return shelved(env, ["meta", language, type, id], 24);
  if (resource === "catalog" && rest.length <= 2) {
    if (id === "search") {
      const words = (extra.search || "").trim().slice(0, 80);
      return json({ metas: words ? await search(env, language, type, words) : [] }, 200, "public, max-age=3600");
    }
    const source = LISTS[type].find(([it]) => it === id)?.[3];
    if (!source) throw new Refusal(404);
    const page = Math.floor((Number(extra.skip) || 0) / PAGE) + 1;
    if (page < 1 || page > 50) return json({ metas: [] });
    // A plus sign can arrive as a space, depending on who wrote the address.
    const plain = (it) => (it || "").replaceAll("+", " ").trim();
    const who = source.of ? namesOf(source.of).find((it) => plain(it) === plain(extra.genre)) : "";
    if (who === undefined) throw new Refusal(404);
    return shelved(env, ["catalog", language, type, id, String(page), who], source.path ? 6 : 24);
  }
  throw new Refusal(404);
}

const namesOf = (group) => (group === "platforms" ? Object.keys(PLATFORMS) : group === "events" ? Object.keys(EVENTS) : PEOPLE[group] || SHELVES[group].rows.map((it) => it.key));

function ownManifest(language) {
  const at = language === "ar" ? 0 : 1;
  const catalogs = Object.entries(LISTS).flatMap(([type, lists]) => [
    ...lists.map(([id, ar, en, source]) => ({
      type, id, name: [ar, en][at],
      extra: [...(source.of ? [{ name: "genre", isRequired: true, options: namesOf(source.of) }] : []), { name: "skip" }],
      ...(source.of || source.isFolderOnly ? { showInHome: false } : {}),
    })),
    { type, id: "search", name: ["بحث", "Search"][at], extra: [{ name: "search", isRequired: true }] },
  ]);
  return {
    id: "app.twss.titles", version: "1.0.0", name: "TWSS",
    description: ["أفلام ومسلسلات وقوائم جاهزة. ", "Films, series and ready lists. "][at] + "This product uses the TMDB API but is not endorsed or certified by TMDB. Lists by MDBList.",
    resources: ["catalog", { name: "meta", types: ["movie", "series"], idPrefixes: ["tt"] }],
    types: ["movie", "series"], catalogs, behaviorHints: { configurable: false },
  };
}

/** The app's folders: a tile for each platform, director and actor, opening on their titles. */
function ownFolders(base, language, version) {
  const isWhole = version >= 2;
  const at = language === "ar" ? 0 : 1;
  const source = (type, catalogId, genre) => ({ provider: "addon", addonId: "app.twss.titles", type, catalogId, genre });
  const inTwoOrders = (group, key) => [
    { ...source("movie", group, key), title: ["ترتيب الإصدار", "By release"][at] },
    { ...source("movie", "events", key), title: ["ترتيب الأحداث", "By the story"][at] },
  ];
  const folder = (group, name, index, picture, shape, types) => ({
    id: `twss-${group}-${index}`, title: name, coverImageUrl: picture, tileShape: shape, hideTitle: group === "platforms",
    sources: types.map((type) => source(type, group, name)),
  });
  const dress = (it) => ({ tint: it.tint, note: it.note?.[at] || "" });
  const row = (group, title, folders) => ({ id: "twss-" + group, title, viewMode: "TABBED_GRID", showAllTab: false, pinToTop: group === "platforms" || group === "shelves" || group in SHELVES, folders });
  const people = (group) => PEOPLE[group].map((name, index) => folder(group, name, index, `${base}/face/${group}/${index}`, "poster", ["movie"]));
  const tiles = (group) => SHELVES[group].rows.map((it) => ({
    ...folder(group, it[language], it.key, `${base}/poster/${group}/${encodeURIComponent(it.key)}`, "poster", []), ...dress(it),
    ...(version >= 3 && it.logo ? { titleLogoUrl: picture(it.logo, "w500_filter(duotone,ffffff,ffffff)") } : {}),
    sources: it.lists ? it.lists.map(([type, list]) => source(type, list))
      : version >= 3 && EVENTS[it.key] && (group === "sagas" || it.isInOrder) ? inTwoOrders(group, it.key)
        : (it.films ? ["movie"] : ["movie", "series"]).map((type) => source(type, group, it.key)),
  }));
  return [
    row("platforms", ["المنصات", "Platforms"][at], Object.keys(PLATFORMS).map((name, index) => (isWhole
      ? { ...folder("platforms", name, index, `${base}/cover/wide/${index}.svg`, "landscape", ["movie", "series"]), tint: PLATFORMS[name].ground }
      : folder("platforms", name, index, `${base}/cover/logo/${index}.svg`, "square", ["movie", "series"])))),
    ...(version >= 3 ? ROWS.map((group) => row(group, SHELVES[group][language], tiles(group))) : []),
    row("directors", ["المخرجين", "Directors"][at], people("directors")),
    row("actors", ["الممثلين", "Actors"][at], people("actors")),
    ...(version === 2 ? [row("shelves", ["الكولكشنات", "Collections"][at], Object.entries(SHELVES).map(([group, shelf]) => ({
      ...folder("shelves", shelf[language], group, `${base}/poster/${group}`, "poster", []), ...dress(shelf), folders: tiles(group),
    })))] : []),
  ];
}
/** The collections as they follow one another on the home page. */
const ROWS = ["tops", "kinds", "moods", "sagas", "world", "studios", "themes", "eras", "years"];

/** The folders as they stand in the app, to look at before they are given to anyone. */
function folderLook(base, language, group) {
  const all = ownFolders(base, language, 3);
  const inside = all.find((it) => it.id === "twss-" + group);
  const rows = inside ? [inside] : all;
  const tile = (it) => it.note !== undefined
    ? `<div class="t s" style="--c:${it.tint}"><img src="${it.coverImageUrl}">${it.titleLogoUrl ? `<img class="l" src="${it.titleLogoUrl}">` : `<p><b>${it.title}</b><i>${it.note}</i></p>`}</div>`
    : `<div class="t ${it.tint ? "w" : ""}" style="background:${it.tint || "none"}"><img src="${it.coverImageUrl}" class="${it.tileShape}"></div>`;
  return new Response(`<!DOCTYPE html><html lang="${language}" dir="${language === "ar" ? "rtl" : "ltr"}"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><meta name="robots" content="noindex"><title>TWSS</title>
<style>body{margin:0;padding:26px;background:#000;color:#f2f2f2;font:600 17px "Noto Sans Arabic","Noto Sans",system-ui,sans-serif}h2{font-size:24px;margin:6px 4px 14px}section{margin-bottom:26px}.r{display:grid;grid-template-columns:repeat(auto-fill,minmax(168px,1fr));gap:14px}img{width:100%;border-radius:18px;background:#171717;object-fit:cover;display:block;aspect-ratio:.675}img.square{aspect-ratio:1}img.landscape{aspect-ratio:1.77}.t{border-radius:18px;overflow:hidden}.w img{background:none;object-fit:contain;padding:13% 17%;box-sizing:border-box}.s{position:relative;border:2px solid var(--c)}.s img{border-radius:0}.s::after{content:"";position:absolute;inset:0;background:linear-gradient(transparent 45%,#000000e6 88%,#000)}p{position:absolute;z-index:1;bottom:14px;margin:0;inset-inline:12px;padding-inline-start:9px;border-inline-start:3px solid var(--c)}p b{display:block;font-size:20px;line-height:1.25}p i{font-style:normal;font-size:12px;color:var(--c)}</style>
${rows.map((it) => `<section><h2>${it.title}</h2><div class="r">${it.folders.map(tile).join("")}</div></section>`).join("")}</html>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
}

async function shelfPoster(env, group, key) {
  if (!shelfRow(group, key)) throw new Refusal(404);
  const flag = group === "world" && FLAGS[key || group];
  if (flag) return new Response(Uint8Array.from(atob(flag), (it) => it.charCodeAt(0)), { headers: { "Content-Type": "image/jpeg", "Cache-Control": "public, max-age=604800" } });
  const { scene, poster } = shelfRow(group, key);
  if (scene) return new Response(null, { status: 302, headers: { Location: picture(scene, "w500"), "Cache-Control": "public, max-age=86400" } });
  const answer = await shelved(env, ["scene", group, key, ...(poster || [])], 24 * (group === "years" ? 2 : 14));
  const { picture: path } = answer.ok ? await answer.json() : {};
  if (!path) throw new Refusal(404);
  return new Response(null, { status: 302, headers: { Location: picture(path, "w500"), "Cache-Control": "public, max-age=86400" } });
}

/** The poster on a folder: the film it names, the saga's own, or the best known film of that year. */
async function readFront(env, group, key) {
  const { pictures } = await readArts(env, group, key);
  return { picture: pictures[0] };
}

/** Pictures that can stand on a folder: scenes with nothing written on them first, since the app writes the name itself. */
async function readArts(env, group, key) {
  const it = shelfRow(group, key);
  let found, of = "movie";
  if (it.show) found = await findTitle(env, "tv", ...it.show);
  else if (it.poster) found = await findTitle(env, "movie", ...it.poster);
  else if (group === "sagas" && key) found = await tmdb(env, "/collection/" + (await findSaga(env, key)));
  else found = (await tmdb(env, "/discover/movie", askedOf(group, it, "movie"))).results?.[0];
  if (!found?.poster_path) throw new Refusal(404);
  if (it.show) of = "tv";
  if (group === "sagas" && !it.poster) of = "collection";
  const { posters = [] } = await tmdb(env, `/${of}/${found.id}/images`, { include_image_language: "null" }).catch(() => ({}));
  const plain = posters.filter((one) => !one.iso_639_1).sort((a, b) => (b.vote_count || 0) - (a.vote_count || 0)).map((one) => one.file_path);
  return { pictures: [...plain.slice(0, 8), found.poster_path] };
}

/** What a person can put on a folder instead of its picture: a scene from each of its best known films, or faces. */
async function readPictures(env, group, key) {
  const all = (paths) => ({ pictures: [...new Set(paths.filter(Boolean))].slice(0, 24).map((it) => picture(it, "w500")) });
  if (PEOPLE[group]) {
    const person = await findPerson(env, group, PEOPLE[group][Number(key)]);
    const { profiles = [] } = await tmdb(env, `/person/${person.id}/images`);
    return all([person.picture, ...profiles.map((it) => it.file_path)]);
  }
  const it = shelfRow(group, key);
  const [type, list] = it.lists?.[0] || ["movie"];
  const kind = kindOf(type);
  const named = it.titles || (list === "oscars" ? WINNERS : null);
  let films;
  if (named) films = await Promise.all(named.slice(0, 14).map((one) => findTitle(env, "movie", ...one).catch(() => null)));
  else if (group === "sagas") films = (await tmdb(env, "/collection/" + (await findSaga(env, key)))).parts;
  else {
    const asked = group === "tops" ? { sort_by: "vote_average.desc", "vote_count.gte": kind === "tv" ? "3000" : "12000" } : askedOf(group, it, type);
    const words = it.words ? { with_keywords: await findWord(env, it.words) } : {};
    films = (await tmdb(env, "/discover/" + kind, { ...asked, ...words, ...(it.isInOrder ? { sort_by: "vote_count.desc" } : {}) })).results;
  }
  const scenes = await Promise.all((films || []).filter((one) => one?.poster_path).slice(0, 16).map(async (one) => {
    const { posters = [] } = await tmdb(env, `/${kind}/${one.id}/images`, { include_image_language: "null" }).catch(() => ({}));
    return posters.filter((two) => !two.iso_639_1).sort((a, b) => (b.vote_count || 0) - (a.vote_count || 0)).slice(0, 2).map((two) => two.file_path);
  }));
  // The app shows the picture it has first by itself.
  const own = it.scene ? [] : (await readArts(env, group, key).catch(() => ({ pictures: [] }))).pictures.slice(1, 4);
  // The best scene of each film before the second of any.
  return all([...own, ...scenes.map((one) => one[0]), ...scenes.map((one) => one[1])].filter((one) => one !== it.scene));
}

/** A year can be one off, because films come out in one country before another. */
async function findTitle(env, kind, name, year, language) {
  const { results } = await tmdb(env, "/search/" + kind, { query: name, include_adult: "false", ...(language ? { language: tongue(language) } : {}) });
  const yearOf = (it) => Number((it.release_date || it.first_air_date || "").slice(0, 4));
  const near = (results || []).filter((it) => Math.abs(yearOf(it) - year) <= 1).sort((a, b) => (b.vote_count || 0) - (a.vote_count || 0));
  return near[0] || results?.[0];
}

async function findSaga(env, name) {
  const { results } = await tmdb(env, "/search/collection", { query: name + " Collection" });
  const found = results?.find((it) => it.name === name + " Collection") || results?.find((it) => it.poster_path);
  if (!found) throw new Refusal(404);
  return found.id;
}

/** Films given by name and year, in the order they are given. */
async function byName(env, language, titles) {
  const found = await Promise.all(titles.map(async ([name, year]) => {
    const it = await findTitle(env, "movie", name, year, language).catch(() => null);
    const ids = it && (await tmdb(env, `/movie/${it.id}/external_ids`).catch(() => null));
    return it?.poster_path && /^tt\d+$/.test(ids?.imdb_id || "") ? { ...preview(language, "movie", ids.imdb_id, it), name } : null;
  }));
  return found.filter(Boolean);
}

/** Every picture a folder could wear, with its address, to choose from; or what each folder opens on. */
async function choices(env, language, group, isCounted) {
  if (!SHELVES[group] && group !== "wide") throw new Refusal(404);
  if (isCounted) {
    const all = await Promise.all(SHELVES[group].rows.slice(0, 24).map(async (it) => {
      const type = it.lists?.[0][0] || "movie";
      const answer = await shelved(env, ["catalog", language, type, it.lists?.[0][1] || group, "1", it.lists ? "" : it.key], 24);
      return `${it.key}: ${answer.ok ? await answer.json().then(({ metas }) => `${metas.length} | ${metas.slice(0, 6).map((one) => one.name).join(", ")}`) : answer.status}`;
    }));
    return new Response(all.join("\n"), { headers: { "Content-Type": "text/plain; charset=utf-8" } });
  }
  const keys = group === "wide" ? Object.keys(PLATFORMS) : ["", ...SHELVES[group].rows.map((it) => it.key)].slice(0, 45);
  const found = await Promise.all(keys.map(async (key) => {
    const answer = await shelved(env, group === "wide" ? ["words", key] : ["arts", group, key], 1);
    return [key || group, answer.ok ? (await answer.json()).pictures : []];
  }));
  const one = (it) => `<div><img src="${picture(it, "w300")}"><small>${it}</small></div>`;
  return new Response(`<!DOCTYPE html><meta charset="utf-8"><meta name="robots" content="noindex"><title>TWSS</title><style>body{margin:10px;background:#555;color:#fff;font:13px sans-serif}section{display:flex;gap:6px;align-items:center;margin-bottom:8px}b{width:80px;flex:none}img{width:130px;display:block}small{font-size:8px;display:block;width:130px;overflow-wrap:anywhere}</style>${found.map(([key, all]) => `<section><b>${key}</b>${all.map(one).join("")}</section>`).join("")}`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
}

/** A platform's name as it writes it itself, without a ground behind it. */
async function readWordmark(env, name) {
  const networks = (PLATFORMS[name].network || "").split("|").filter(Boolean);
  const found = await Promise.all(networks.map((id) => tmdb(env, `/network/${id}/images`).catch(() => ({}))));
  return { pictures: found.flatMap((it) => (it.logos || []).map((one) => one.file_path)).slice(0, 8) };
}

/** A platform's tile made beforehand; where one has none of a kind, its app's icon. */
function drawn(kind, file) {
  const index = Number((file || "").replace(/\.svg$/, ""));
  const made = COVERS[kind][index] || COVERS.icon[index];
  if (!made) throw new Refusal(404);
  return new Response(Uint8Array.from(atob(made), (it) => it.charCodeAt(0)), { headers: { "Content-Type": "image/jpeg", "Cache-Control": "public, max-age=604800" } });
}

/** A platform's tile with its name drawn as shapes, so it looks the same on every device. */
function cover(style, file) {
  const index = Number((file || "").replace(/\.svg$/, ""));
  const name = Object.keys(PLATFORMS)[index];
  if (!name || !STYLES.includes(style)) throw new Refusal(404);
  const { colour } = PLATFORMS[name];
  const [page, ink] = { colour: [colour, "#F4EBD8"], dark: ["#1B1B1D", "#F2F2F2"], light: ["#E8DDC4", "#232A35"], line: ["#0B0B0C", "#F4EBD8"]}[style];
  const frame = style === "line" ? `<rect x="8" y="8" width="624" height="344" rx="34" fill="none" stroke="${colour}" stroke-width="12"/>` : "";
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="360" viewBox="0 0 640 360"><rect width="640" height="360" fill="${page}"/>${frame}<path fill="${ink}" d="${NAMES[index]}"/></svg>`;
  return new Response(svg, { headers: { "Content-Type": "image/svg+xml", "Cache-Control": "public, max-age=604800" } });
}

/** The platform's own sign, from TMDB; its name on a colour when TMDB has none. */
async function logo(env, file) {
  const name = Object.keys(PLATFORMS)[Number((file || "").replace(/\.svg$/, ""))];
  if (!name) throw new Refusal(404);
  const found = env.TMDB_KEY ? await shelved(env, ["sign", name], 24 * 14).then((it) => (it.ok ? it.json() : null)).catch(() => null) : null;
  if (!found?.picture) return cover("colour", file);
  return new Response(null, { status: 302, headers: { Location: picture(found.picture, "original"), "Cache-Control": "public, max-age=86400" } });
}

/** The wide tile: the name as the platform writes it, for the app to stand on its colour; the rest wear their sign. */
function wideLogo(env, file) {
  const { word, isWhitened } = Object.values(PLATFORMS)[Number((file || "").replace(/\.svg$/, ""))] || {};
  if (!word) return logo(env, file);
  return new Response(null, { status: 302, headers: { Location: picture(word, isWhitened ? "w500_filter(duotone,ffffff,ffffff)" : "w500"), "Cache-Control": "public, max-age=86400" } });
}

async function readLogo(env, name) {
  const [found] = await providersOf(env, "movie", PLATFORMS[name]);
  if (!found?.logo_path) throw new Refusal(404); // Not kept, so the next one asks again.
  return { picture: found.logo_path };
}

/** The same platform can be listed twice, with and without ads. */
async function providersOf(env, kind, platform) {
  const { results } = await tmdb(env, "/watch/providers/" + kind, { watch_region: platform.region });
  return results.filter((it) => platform.called.test(it.provider_name)).sort((a, b) => (a.display_priority || 0) - (b.display_priority || 0));
}

async function face(env, group, index) {
  const name = PEOPLE[group]?.[Number(index)];
  if (!name) throw new Refusal(404);
  const person = await (await shelved(env, ["person", group, name], 24 * 14)).json();
  if (!person.picture) throw new Refusal(404);
  return new Response(null, { status: 302, headers: { Location: picture(person.picture, "w500"), "Cache-Control": "public, max-age=86400" } });
}

/** Each answer is kept for a few hours, so TMDB is asked once for everybody. */
function shelved(env, what, hours) {
  if (!env.SHELF) return shelve(env, what).then(({ isPartial, ...it }) => json(it, 200, "public, max-age=3600"));
  const name = JSON.stringify(what);
  return env.SHELF.get(env.SHELF.idFromName(name)).fetch("https://shelf/", { headers: { "X-What": encodeURIComponent(name), "X-Hours": String(hours) } });
}

const shelve = (env, [kind, ...rest]) => ({ meta: titlePage, catalog: titleList, person: findPerson, list: readList, sign: readLogo, scene: readFront, arts: readArts, words: readWordmark, pictures: readPictures, awards: readAwards, ratings: readRatings, scores: readScores })[kind](env, ...rest);

export class Shelf {
  constructor(state, env) {
    this.store = state.storage;
    this.env = env;
  }

  async fetch(request) {
    const what = request.headers.get("X-What");
    const life = Number(request.headers.get("X-Hours")) * HOUR;
    const kept = await this.store.get("kept");
    if (kept && Date.now() - kept.at < life) return this.answer(kept.text);
    try {
      this.working ??= this.fill(what, kept).finally(() => (this.working = null));
      return this.answer(await this.working);
    } catch (error) {
      if (kept) return this.answer(kept.text); // Yesterday's list is better than none.
      return json({ error: "failed" }, error instanceof Refusal ? error.status : 502);
    }
  }

  async fill(what, kept) {
    const { isPartial, ...found } = await shelve(this.env, JSON.parse(decodeURIComponent(what)));
    if (isPartial && kept?.at) return kept.text; // An older whole answer says more than a new half one.
    const text = JSON.stringify(found);
    if (text.length < 900_000) {
      // What came only in part is asked for again by the next one.
      await this.store.put("kept", { at: isPartial ? 0 : Date.now(), text });
      await this.store.setAlarm(Date.now() + 30 * 24 * HOUR);
    }
    return text;
  }

  async alarm() {
    await this.store.deleteAll();
  }

  answer(text) {
    return new Response(text, { headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "public, max-age=3600" } });
  }
}

// ---- what a person won ----

const PRIZES = [
  ["الأوسكار", "Oscars", /^Academy (Honorary |Juvenile )?Award|^Honorary Academy/],
  ["قولدن قلوب", "Golden Globes", /Golden Globe|Cecil B\. DeMille/],
  ["بافتا", "BAFTA", /BAFTA|British Academy/],
  ["إيمي", "Emmys", /Emmy/],
  ["مهرجان كان", "Cannes", /Cannes|Palme d|Grand Prix \(|Camera d.Or/i],
  ["مهرجان فينيسيا", "Venice", /Venice|Golden Lion|Silver Lion|Volpi/],
  ["مهرجان برلين", "Berlin", /Berlin|Golden Bear|Silver Bear/],
  ["نقابات هوليوود", "Hollywood guilds", /Screen Actors Guild|Directors Guild|Writers Guild|Producers Guild|Actor Award/],
  ["اختيار النقاد", "Critics' Choice", /Critics.? Choice/],
  ["توني وقرامي", "Tony and Grammy", /Tony Award|Grammy/],
];

async function readAwards(env, language, id) {
  const query = `SELECT ?award ?en ?awardLabel ?date ?workLabel ?film WHERE {
  ?person wdt:P4985 "${id}"; p:P166 ?won. ?won ps:P166 ?award. MINUS { ?won wikibase:rank wikibase:DeprecatedRank }
  ?award rdfs:label ?en. FILTER(LANG(?en) = "en")
  OPTIONAL { ?won pq:P585 ?date } OPTIONAL { ?won pq:P1686 ?work. OPTIONAL { ?work wdt:P4947 ?film } }
  SERVICE wikibase:label { bd:serviceParam wikibase:language "${language === "ar" ? "ar,en" : "en"},mul,fr,es" } } LIMIT 400`;
  const answer = await fetch("https://query.wikidata.org/sparql?format=json&query=" + encodeURIComponent(query), {
    headers: { Accept: "application/sparql-results+json", "User-Agent": "TWSS/1.1 (https://github.com/3izt00-cmd/twss)" },
  });
  if (!answer.ok) throw new Refusal(502);
  const text = (it) => (it && !/^Q\d+$/.test(it.value) ? it.value : "");
  const seen = new Set(), won = [];
  for (const row of (await answer.json()).results.bindings) {
    const name = text(row.awardLabel) || text(row.en);
    const year = Number(row.date?.value.slice(0, 4)) || 0, work = text(row.workLabel);
    const key = [row.award.value, year, work].join("|");
    if (!name || seen.has(key)) continue;
    seen.add(key);
    const place = PRIZES.findIndex(([, , sign]) => sign.test(row.en.value));
    won.push({ place: place < 0 ? PRIZES.length : place, name, year, work, film: Number(row.film?.value) || 0 });
  }
  won.sort((a, b) => a.place - b.place || b.year - a.year || a.name.localeCompare(b.name));
  // "Golden Globe, 2005" beside the very prize won that year says nothing more.
  const isTwice = (it) => it.place < PRIZES.length && !it.work && won.some((one) => one !== it && one.place === it.place && one.year === it.year && one.work);
  const groups = [];
  for (const { place, ...it } of won.filter((one) => !isTwice(one))) {
    const title = PRIZES[place]?.[language === "ar" ? 0 : 1] || (language === "ar" ? "جوائز ثانية" : "Other awards");
    if (groups.at(-1)?.title !== title) groups.push({ title, won: [] });
    groups.at(-1).won.push(it);
  }
  return { groups };
}

async function tmdb(env, path, values = {}) {
  const url = new URL(TMDB + path);
  for (const [name, value] of Object.entries(values)) if (value !== "") url.searchParams.set(name, value);
  const isToken = env.TMDB_KEY.length > 60;
  if (!isToken) url.searchParams.set("api_key", env.TMDB_KEY);
  const ask = () => fetch(url, { headers: { Accept: "application/json", ...(isToken ? { Authorization: `Bearer ${env.TMDB_KEY}` } : {}) } });
  let answer = await ask().catch(() => null);
  if (!answer || answer.status === 429 || answer.status >= 500) {
    // Asked for too much at once: a title left out here would be missing for a day.
    await new Promise((done) => setTimeout(done, 700));
    answer = await ask();
  }
  if (!answer.ok) throw new Refusal(answer.status === 404 ? 404 : 502);
  return answer.json();
}

const tongue = (language) => (language === "ar" ? "ar-SA" : "en-US");
const kindOf = (type) => (type === "movie" ? "movie" : "tv");
const picture = (path, size) => (path ? PICTURE + size + path : undefined);

async function titleList(env, language, type, id, page, who) {
  const source = LISTS[type].find(([it]) => it === id)[3];
  if (source.path) return { metas: await inBoth(env, language, type, source.path, { page }) };
  if (source.list) {
    const all = (await (await shelved(env, ["list", type, source.list], 24)).json()).ids;
    return { metas: await fromIds(env, language, type, all.slice((page - 1) * PAGE, page * PAGE)) };
  }
  if (source.titles) return { metas: await byName(env, language, source.titles.slice((page - 1) * PAGE, page * PAGE)) };
  const ofEvents = source.of === "events";
  const inOrder = SHELVES.studios.rows.find((it) => it.isInOrder && it.key === who);
  if (inOrder && (ofEvents || source.of === "studios")) {
    const { mine, english } = await wholeOf(env, language, inOrder);
    const films = mine.filter((it) => it.poster_path && !isAside(it));
    const sorted = ofEvents ? byEvents(who, films, titlesIn(english)) : films;
    return { metas: await described(env, language, type, sorted.slice((page - 1) * PAGE, page * PAGE), english) };
  }
  if (source.of === "sagas" || ofEvents) {
    if (page > 1) return { metas: [] };
    const path = "/collection/" + (await findSaga(env, who));
    const [mine, english] = await Promise.all([language, "en"].map((it) => tmdb(env, path, { language: tongue(it) })));
    const parts = mine.parts.filter((it) => it.release_date && it.vote_count).sort((a, b) => a.release_date.localeCompare(b.release_date));
    const sorted = ofEvents ? byEvents(who, parts, titlesIn(english.parts)) : parts;
    return { metas: await described(env, language, type, sorted.slice(0, 40), english.parts) };
  }
  if (SHELVES[source.of]) {
    const it = shelfRow(source.of, who);
    if (it.titles) return { metas: await byName(env, language, it.titles.slice((page - 1) * PAGE, page * PAGE)) };
    const words = it.words ? { with_keywords: await findWord(env, it.words) } : {};
    return { metas: await inBoth(env, language, type, "/discover/" + kindOf(type), { ...askedOf(source.of, it, type), ...words, page }) };
  }
  if (source.of === "platforms") return { metas: await onPlatform(env, language, type, PLATFORMS[who], page) };
  const person = await (await shelved(env, ["person", source.of, who], 24 * 14)).json();
  const [mine, english] = await Promise.all([tongue(language), "en-US"].map((it) => tmdb(env, `/person/${person.id}/movie_credits`, { language: it })));
  const seen = new Set();
  const works = (source.of === "directors" ? mine.crew.filter((it) => it.job === "Director") : mine.cast.filter((it) => !/\b(self|himself|herself|archive|uncredited)\b/i.test(it.character || "") && !it.genre_ids?.includes(99)))
    .filter((it) => it.release_date && it.vote_count >= 30 && !seen.has(it.id) && seen.add(it.id))
    .sort((a, b) => b.vote_count - a.vote_count);
  return { metas: await described(env, language, type, works.slice((page - 1) * PAGE, page * PAGE), [...english.crew, ...english.cast]) };
}

/** Every film of a studio that tells one story, the first one first, in both languages. */
async function wholeOf(env, language, it) {
  const ask = (tongueOf, page) => tmdb(env, "/discover/movie", { ...askedOf("studios", it, "movie"), language: tongue(tongueOf), page });
  const first = await ask(language, 1);
  const pages = Array.from({ length: Math.min(first.total_pages || 1, 4) }, (_, at) => at + 1);
  const all = async (tongueOf, known) => (await Promise.all(pages.map((page) => (known && page === 1 ? known : ask(tongueOf, page))))).flatMap((one) => one.results || []);
  const [mine, english] = await Promise.all([all(language, first), language === "en" ? [] : all("en")]);
  return { mine, english: english.length ? english : mine };
}
/** Made with the studio's name on it, but no part of its story. */
const isAside = (it) => ["Punisher: War Zone", "Werewolf by Night", "Stan Lee"].includes(it.original_title);
const titlesIn = (english) => {
  const byId = new Map(english.map((it) => [it.id, it.title]));
  return (it) => byId.get(it.id) || it.original_title || it.title;
};

async function findWord(env, words) {
  const { results } = await tmdb(env, "/search/keyword", { query: words });
  const found = results?.find((it) => it.name === words) || results?.[0];
  if (!found) throw new Refusal(404);
  return found.id;
}

async function findPerson(env, group, name) {
  const { results } = await tmdb(env, "/search/person", { query: name, include_adult: "false" });
  const field = group === "directors" ? "Directing" : "Acting";
  const person = results.find((it) => it.name === name && it.known_for_department === field) || results.find((it) => it.known_for_department === field) || results[0];
  if (!person) throw new Refusal(404);
  return { id: person.id, picture: person.profile_path };
}

/** Somebody else keeps these lists up to date on MDBList; only the order of the titles is read. */
async function readList(env, type, list) {
  if (!env.MDBLIST_KEY) throw new Refusal(503);
  const answer = await fetch(`https://api.mdblist.com/lists/${list}/items?limit=300&apikey=${encodeURIComponent(env.MDBLIST_KEY)}`);
  if (!answer.ok) throw new Refusal(502);
  const found = await answer.json();
  const items = Array.isArray(found) ? found : found[type === "movie" ? "movies" : "shows"] || [];
  const ids = [...items].sort((a, b) => (a.rank || 0) - (b.rank || 0)).map((it) => it.imdb_id || it.ids?.imdb).filter((it) => /^tt\d+$/.test(it || ""));
  if (!ids.length) throw new Refusal(502);
  return { ids };
}

async function fromIds(env, language, type, ids) {
  const found = await Promise.all(ids.map(async (id) => {
    const answer = await tmdb(env, "/find/" + id, { external_source: "imdb_id", language: tongue(language) }).catch(() => null);
    const it = answer?.[kindOf(type) + "_results"]?.[0];
    if (!it?.poster_path) return null;
    // The Arabic answer names the film in Arabic or in its own script; the English name is what people look for.
    const english = language === "ar" && it.original_language !== "ar" && it.original_language !== "en"
      ? await tmdb(env, `/${kindOf(type)}/${it.id}`, { language: "en-US" }).catch(() => null) : null;
    return preview(language, type, id, it, english);
  }));
  return found.filter(Boolean);
}

async function onPlatform(env, language, type, platform, page) {
  const values = { sort_by: "popularity.desc", page, include_adult: "false" };
  if (type === "series" && platform.network) return inBoth(env, language, type, "/discover/tv", { ...values, with_networks: platform.network });
  const ids = (await providersOf(env, kindOf(type), platform)).map((it) => it.provider_id);
  if (!ids.length) throw new Refusal(404);
  return inBoth(env, language, type, "/discover/" + kindOf(type), { ...values, watch_region: platform.region, with_watch_providers: ids.join("|"), with_watch_monetization_types: "flatrate|free|ads" });
}

const search = (env, language, type, words) =>
  inBoth(env, language, type, "/search/" + kindOf(type), { query: words, page: 1, include_adult: "false" });

async function inBoth(env, language, type, path, values) {
  const [mine, english] = await Promise.all([
    tmdb(env, path, { ...values, language: tongue(language) }),
    language === "en" ? null : tmdb(env, path, { ...values, language: "en-US" }),
  ]);
  return described(env, language, type, (mine.results || []).slice(0, PAGE), english?.results || []);
}

async function described(env, language, type, titles, english) {
  const byId = new Map(english.map((it) => [it.id, it]));
  const found = await Promise.all(titles.filter((it) => it.poster_path && !it.adult).map(async (it) => {
    const ids = await tmdb(env, `/${kindOf(type)}/${it.id}/external_ids`).catch(() => null);
    return /^tt\d+$/.test(ids?.imdb_id || "") ? preview(language, type, ids.imdb_id, it, byId.get(it.id)) : null;
  }));
  const seen = new Set();
  return found.filter((it) => it && !seen.has(it.id) && seen.add(it.id));
}

const preview = (language, type, id, it, english) => ({
  id, type, name: nameOf(it, english),
  poster: picture(it.poster_path, "w500"), background: picture(it.backdrop_path, "w1280"),
  description: it.overview || english?.overview || undefined,
  releaseInfo: (it.release_date || it.first_air_date || "").slice(0, 4) || undefined,
  genres: (it.genre_ids || []).map((genre) => GENRES[type][genre]?.[language === "ar" ? 0 : 1]).filter(Boolean),
});

/** Names stay in English, the story is in Arabic; an Arabic title keeps its own name. */
function nameOf(it, english) {
  const own = it.original_title || it.original_name;
  if (it.original_language === "ar" || it.original_language === "en") return own || it.title || it.name;
  return english?.title || english?.name || it.title || it.name;
}

async function titlePage(env, language, type, imdb) {
  const kind = kindOf(type);
  const found = (await tmdb(env, "/find/" + imdb, { external_source: "imdb_id" }))[kind + "_results"]?.[0];
  if (!found) throw new Refusal(404);
  const values = { language: tongue(language), append_to_response: "credits,videos,images,translations", include_image_language: "ar,en,null", include_video_language: "ar,en" };
  const it = await tmdb(env, `/${kind}/${found.id}`, values);
  const english = it.translations?.translations?.find((one) => one.iso_639_1 === "en")?.data;
  const crew = it.credits?.crew || [];
  const logos = it.images?.logos || [];
  const logo = logos.find((one) => one.iso_639_1 === language) || logos.find((one) => one.iso_639_1 === "en");
  const minutes = it.runtime || it.episode_run_time?.[0];
  const from = (it.release_date || it.first_air_date || "").slice(0, 4);
  const to = it.last_air_date?.slice(0, 4);
  const meta = {
    id: imdb, type, name: nameOf(it, { title: english?.title || english?.name }),
    poster: picture(it.poster_path, "w500"), background: picture(it.backdrop_path, "original"), logo: picture(logo?.file_path, "w500"),
    description: it.overview || english?.overview || undefined,
    releaseInfo: type === "movie" ? from : from + "-" + (/^(Ended|Canceled)$/.test(it.status) && to ? to : ""),
    released: day(it.release_date || it.first_air_date),
    runtime: minutes ? minutes + " min" : undefined,
    genres: (it.genres || []).map((one) => GENRES[type][one.id]?.[language === "ar" ? 0 : 1] || one.name),
    country: (it.production_countries || []).map((one) => one.name).join(", ") || undefined,
    cast: (it.credits?.cast || []).slice(0, 12).map((one) => one.name),
    director: type === "movie" ? crew.filter((one) => one.job === "Director").map((one) => one.name) : (it.created_by || []).map((one) => one.name),
    writer: crew.filter((one) => one.job === "Screenplay" || one.job === "Writer").slice(0, 4).map((one) => one.name),
    trailers: (it.videos?.results || []).filter((one) => one.site === "YouTube" && one.type === "Trailer").slice(0, 3).map((one) => ({ source: one.key, type: "Trailer" })),
    behaviorHints: type === "movie" ? { defaultVideoId: imdb } : {},
  };
  if (type === "series") meta.videos = await episodes(env, language, found.id, imdb, it.seasons || []);
  return { meta };
}

async function episodes(env, language, id, imdb, seasons) {
  const numbers = seasons.map((it) => it.season_number);
  const read = (tongues) => seasonsOf(env, id, numbers, tongues);
  const [mine, english] = await Promise.all([read(tongue(language)), language === "en" ? [] : read("en-US")]);
  const other = new Map(english.map((it) => [it.season_number + ":" + it.episode_number, it]));
  return mine.map((it) => {
    const en = other.get(it.season_number + ":" + it.episode_number);
    return {
      id: `${imdb}:${it.season_number}:${it.episode_number}`, season: it.season_number, episode: it.episode_number,
      // Without an Arabic name TMDB only counts the episode.
      title: (/^(الحلقة|حلقة|Episode)\s*\d+$/.test(it.name || "") && en?.name) || it.name || en?.name || String(it.episode_number),
      overview: it.overview || en?.overview || undefined,
      thumbnail: picture(it.still_path, "w500"), released: day(it.air_date),
    };
  });
}

/** What every episode was given: [season, episode, the day it aired, IMDb, TMDB], with null for none. */
async function readRatings(env, id) {
  const isImdb = id.startsWith("tt");
  const found = isImdb ? (await tmdb(env, "/find/" + id, { external_source: "imdb_id" })).tv_results?.[0]?.id : id;
  if (!found) throw new Refusal(404);
  const it = await tmdb(env, "/tv/" + found, { append_to_response: "external_ids" });
  const imdb = isImdb ? id : it.external_ids?.imdb_id;
  const numbers = (it.seasons || []).map((one) => one.season_number);
  const [here, there] = await Promise.all([
    seasonsOf(env, found, numbers, "en-US"),
    env.OMDB_KEY && imdb ? imdbRatings(env, imdb, numbers.filter((one) => one > 0)) : new Map(),
  ]);
  let isPartial = false;
  const today = new Date().toISOString().slice(0, 10);
  const without = here.filter((one) => one.season_number > 0 && one.air_date && one.air_date <= today && !(Number(there.get(one.season_number + ":" + one.episode_number)) > 0));
  await byEpisodeIds(env, found, without, there).catch(() => (isPartial = true));
  const score = (value) => (Number(value) > 0 ? Math.round(Number(value) * 10) / 10 : null);
  const rows = here.map((one) => {
    const key = one.season_number + ":" + one.episode_number;
    const mark = score(there.get(key));
    there.delete(key);
    return [one.season_number, one.episode_number, one.air_date || null, mark, one.vote_count > 0 ? score(one.vote_average) : null];
  });
  // IMDb may count more episodes than TMDB does.
  for (const [key, value] of there) if (score(value)) rows.push([...key.split(":").map(Number), null, score(value), null]);
  return { episodes: rows, isPartial };
}

/** IMDb's numbers for the episodes OMDb did not have: TMDB knows each one's IMDb id. */
async function byEpisodeIds(env, show, episodes, marks) {
  const groups = [];
  for (let at = 0; at < Math.min(episodes.length, 640); at += 20) groups.push(episodes.slice(at, at + 20));
  const keys = new Map();
  for (let at = 0; at < groups.length; at += 5) {
    await Promise.all(groups.slice(at, at + 5).map(async (group) => {
      const place = (it) => `season/${it.season_number}/episode/${it.episode_number}/external_ids`;
      const answer = await tmdb(env, "/tv/" + show, { append_to_response: group.map(place).join(",") });
      for (const it of group) if (/^tt\d+$/.test(answer[place(it)]?.imdb_id || "")) keys.set(answer[place(it)].imdb_id, it.season_number + ":" + it.episode_number);
    }));
  }
  for (const [id, value] of await openImdb([...keys.keys()])) marks.set(keys.get(id), value);
}

/** IMDb's daily public numbers, through Agregarr's open service, a hundred at a time. */
async function openImdb(ids) {
  const marks = new Map();
  for (let at = 0; at < ids.length; at += 100) {
    const answer = await fetch("https://api.agregarr.org/api/ratings?" + ids.slice(at, at + 100).map((id) => "id=" + id).join("&"), { headers: { Accept: "application/json", "User-Agent": "TWSS/1.1 (https://github.com/3izt00-cmd/twss)" } });
    if (!answer.ok) throw new Refusal(502);
    for (const it of await answer.json()) if (Number(it.rating) > 0) marks.set(it.imdbId, Number(it.rating));
  }
  return marks;
}

/** What a film or a series was given everywhere, in MDBList's own shape; the holes are filled from the others. */
async function readScores(env, type, id) {
  const quiet = (work) => work.catch(() => null);
  const list = env.MDBLIST_KEY ? await quiet(fetch(`https://api.mdblist.com/imdb/${type === "movie" ? "movie" : "show"}/${id}/?apikey=${encodeURIComponent(env.MDBLIST_KEY)}&append_to_response=keyword`).then((it) => (it.ok ? it.json() : null))) : null;
  const ratings = (list?.ratings || []).filter((it) => Number(it.value) > 0).map(({ source, value, score }) => ({ source, value, score }));
  const lacks = (source) => !ratings.some((it) => it.source === source);
  const [imdb, found, omdb] = await Promise.all([
    lacks("imdb") ? quiet(openImdb([id])) : null,
    lacks("tmdb") ? quiet(tmdb(env, "/find/" + id, { external_source: "imdb_id" })) : null,
    env.OMDB_KEY && (lacks("tomatoes") || lacks("metacritic")) ? quiet(fetch(`https://www.omdbapi.com/?i=${id}&apikey=${encodeURIComponent(env.OMDB_KEY)}`).then((it) => (it.ok ? it.json() : null))) : null,
  ]);
  const add = (source, value) => { if (value > 0 && lacks(source)) ratings.push({ source, value }); };
  add("imdb", imdb?.get(id));
  const one = found?.[kindOf(type) + "_results"]?.[0];
  if (one?.vote_count > 0) add("tmdb", Math.round(one.vote_average * 10));
  const critics = (name) => parseInt(omdb?.Ratings?.find((it) => it.Source === name)?.Value, 10);
  add("tomatoes", critics("Rotten Tomatoes"));
  add("metacritic", critics("Metacritic"));
  if (!ratings.length) throw new Refusal(404);
  const names = (list?.keywords || []).map((it) => ({ name: it?.name || it })).filter((it) => /certified-(fresh|hot)$/.test(it.name));
  return { ratings, keywords: names, isPartial: !list };
}

/** IMDb's own numbers, a season at a time, through OMDb. A season that fails is left out. */
async function imdbRatings(env, imdb, numbers) {
  const marks = new Map();
  for (let at = 0; at < Math.min(numbers.length, 40); at += 6) {
    await Promise.all(numbers.slice(at, at + 6).map(async (season) => {
      const url = `https://www.omdbapi.com/?i=${imdb}&Season=${season}&apikey=${encodeURIComponent(env.OMDB_KEY)}`;
      const answer = await fetch(url).then((it) => (it.ok ? it.json() : null)).catch(() => null);
      for (const one of answer?.Episodes || []) marks.set(season + ":" + Number(one.Episode), one.imdbRating);
    }));
  }
  return marks;
}

async function seasonsOf(env, id, numbers, tongues) {
  const groups = [];
  for (let at = 0; at < Math.min(numbers.length, 200); at += 20) groups.push(numbers.slice(at, at + 20));
  const answers = await Promise.all(groups.map((group) => tmdb(env, "/tv/" + id, { language: tongues, append_to_response: group.map((it) => "season/" + it).join(",") })));
  return answers.flatMap((it) => numbers.flatMap((number) => it["season/" + number]?.episodes || []));
}

// The platforms' names in the app's own letters, made by tools outside the server.
const NAMES = [
  "M223 155H215V218L206 218L165 170H165V205H175V218H142V205H150V155H140V142H161L200 187H200V155H189V142H223ZM281 202Q281 209 274 214Q268 220 256 220Q244 220 237 213Q229 206 229 193Q229 180 236 172Q243 164 256 164Q267 164 274 170Q281 177 281 187Q281 191 280 195H245Q246 207 257 207Q264 207 266 205Q268 202 268 199ZM265 186Q265 182 263 178Q261 175 256 175Q251 175 248 178Q246 181 245 186ZM331 202Q330 211 325 215Q320 220 312 220Q303 220 297 215Q292 211 292 202V176H284V165H292V149H307V165H326V176H307V200Q307 207 313 207Q315 207 317 206Q320 204 320 198ZM362 136Q366 136 370 137Q375 138 378 141L381 155L369 157L366 148Q364 147 362 147Q356 147 356 155V165H369V176H356V207H365V218H334V207H341V176H334V165H341V157Q341 149 346 142Q352 136 362 136ZM402 218H373V207H380V149H372V137H395V207H402ZM415 156V140H430V156ZM438 218H408V207H415V177H408V165H431V207H438ZM502 218H475V207H479L471 199L463 207H467V218H442V207H449L464 192L448 177H442V165H469V177H466L473 184L480 177H477V165H500V177H495L480 191L496 207H502Z",
  "M124 170Q124 180 117 185Q110 190 102 190H92V199H102V210H74V199H80V161H74V150H101Q112 150 118 155Q124 161 124 170ZM110 170Q110 165 108 163Q106 161 99 161H92V179H99Q106 179 108 177Q110 174 110 170ZM154 168Q156 168 158 168Q160 169 162 170L164 185L155 186L153 179Q151 178 150 178Q148 178 146 179Q145 181 145 184V201H152V210H128V201H133V177H127V168H144V176Q145 173 147 170Q150 168 154 168ZM173 161V149H185V161ZM191 210H168V201H174V177H168V168H186V201H191ZM272 210H255V187Q255 181 253 179Q251 177 248 177Q244 177 242 179Q240 182 240 186V201H245V210H228V187Q228 181 226 179Q224 177 221 177Q217 177 215 179Q213 182 213 186V201H221V210H196V201H201V177H196V168H213V175Q217 168 225 168Q230 168 234 170Q238 172 239 177Q243 168 252 168Q258 168 262 171Q267 175 267 182V201H272ZM316 197Q315 202 310 207Q305 211 297 211Q287 211 281 206Q275 200 275 190Q275 180 281 174Q286 168 296 168Q305 168 310 173Q315 178 315 186Q315 189 315 192H288Q289 201 297 201Q302 201 304 199Q306 197 306 195ZM303 185Q304 182 302 179Q300 176 296 176Q292 176 290 178Q288 181 288 185ZM397 161H392L371 210H362L341 161H335V150H360V161H355L367 191H367L379 161H374V150H397ZM406 161V149H418V161ZM424 210H401V201H406V177H400V168H418V201H424ZM476 210H459V202Q457 206 454 208Q450 211 445 211Q437 211 432 205Q427 200 427 190Q427 181 432 174Q436 168 446 168Q451 168 454 170Q457 172 459 175V156H451V147H471V201H476ZM459 189V188Q459 183 456 180Q454 177 450 177Q446 177 443 180Q440 183 440 189Q440 195 442 198Q445 201 449 201Q454 201 456 197Q459 194 459 189ZM520 197Q520 202 515 207Q510 211 501 211Q492 211 486 206Q480 200 480 190Q480 180 485 174Q490 168 500 168Q509 168 514 173Q520 178 520 186Q520 189 519 192H492Q493 201 502 201Q506 201 508 199Q510 197 510 195ZM508 185Q508 182 506 179Q505 176 500 176Q497 176 495 178Q493 181 492 185ZM568 189Q568 199 562 205Q555 211 545 211Q536 211 530 205Q524 200 524 190Q524 181 529 174Q535 168 546 168Q557 168 563 174Q568 180 568 189ZM556 189Q556 182 553 180Q550 177 546 177Q541 177 539 180Q536 183 536 189Q536 194 538 198Q541 202 546 202Q550 202 553 198Q556 195 556 189Z",
  "M195 180Q195 197 185 208Q175 218 156 218H120V205H129V155H120V142H155Q175 142 185 152Q195 163 195 180ZM178 180Q178 155 155 155H144V205H155Q166 205 172 199Q178 193 178 180ZM208 156V140H224V156ZM231 218H202V207H209V177H201V165H224V207H231ZM285 202Q285 211 278 215Q271 220 259 220Q254 220 248 218Q242 217 237 214L239 199L251 201V207Q253 208 255 208Q257 208 259 208Q263 208 266 207Q269 206 269 203Q269 199 264 198Q260 197 253 196Q247 195 242 192Q237 188 237 181Q237 171 245 167Q252 164 261 164Q271 164 281 169L282 182L270 184L269 176Q265 175 261 175Q258 175 256 176Q254 178 254 180Q254 184 258 185Q263 186 269 187Q275 188 280 191Q285 194 285 202ZM356 218H327V207H334V188Q334 182 331 179Q329 176 325 176Q319 176 316 179Q313 182 313 188V207H320V218H291V207H298V177H290V165H313V173Q319 164 330 164Q338 164 343 169Q349 173 349 182V207H356ZM412 202Q412 209 405 214Q399 220 387 220Q375 220 368 213Q360 206 360 193Q360 180 367 172Q374 164 387 164Q398 164 405 170Q412 177 412 187Q412 191 411 195H376Q377 207 388 207Q395 207 397 205Q399 202 399 199ZM396 186Q396 182 394 178Q392 175 387 175Q382 175 379 178Q377 181 376 186ZM476 177H471L454 218L449 232H456V243H426V232H435L439 219L420 177H415V165H442V177H437L448 201H448L456 177H452V165H476ZM480 190V180H496V165H506V180H521V190H506V206H496V190Z",
  "M156 218H124V205H132V186H99V205H108V218H75V205H84V155H75V142H108V155H99V173H132V155H124V142H156V155H148V205H156ZM231 196Q231 205 225 212Q219 218 205 218H165V205H173V155H165V142H205Q216 142 222 147Q228 151 228 160Q228 166 225 170Q221 175 214 176V176Q223 177 227 183Q231 188 231 196ZM211 164Q211 159 208 157Q205 155 201 155H189V173H200Q206 173 209 170Q211 168 211 164ZM214 195Q214 185 202 185H189V205H201Q214 205 214 195ZM315 180Q315 196 305 208Q294 220 276 220Q257 220 247 208Q237 196 237 180Q237 163 247 152Q258 140 276 140Q294 140 305 152Q315 164 315 180ZM298 180Q298 168 292 161Q287 154 276 154Q264 154 259 162Q254 169 254 180Q254 190 259 198Q264 206 276 206Q288 206 293 199Q298 192 298 180ZM443 155H433V205H441V218H411V205H417V176H417L397 212H390L368 174H368V205H375V218H345V205H353V155H344V142H366L394 189H394L420 142H443ZM454 169Q461 166 466 165Q471 164 477 164Q486 164 492 169Q498 173 498 182V205Q498 209 502 209Q503 209 504 209L504 217Q500 220 495 220Q484 220 483 209V209Q481 213 476 216Q472 220 466 220Q460 220 455 216Q449 213 449 204Q449 195 457 191Q465 188 474 188Q479 188 483 189V187Q483 183 482 179Q481 175 474 175Q472 175 470 175Q468 176 466 176L464 184L452 183ZM483 197V196Q481 196 479 195Q477 195 475 195Q471 195 468 197Q465 198 465 203Q465 205 466 207Q468 209 471 209Q475 209 479 206Q482 203 483 197ZM568 218H541V207H545L537 199L529 207H533V218H508V207H515L530 192L514 177H508V165H535V177H532L539 184L547 177H543V165H566V177H561L546 191L562 207H568Z",
  "M146 216H117V203H123L120 196H96L93 203H100V216H71V203H78L99 157H89V144H113L139 203H146ZM116 185 109 165H108L100 185ZM207 190Q207 201 201 209Q195 217 184 217Q173 217 169 210V228H177V240H148V228H154V177H147V166H169V176Q171 171 175 168Q178 165 185 165Q195 165 201 172Q207 178 207 190ZM192 191Q192 184 189 180Q185 176 180 176Q175 176 172 180Q169 185 169 191L169 193Q169 199 172 202Q175 206 180 206Q185 206 189 202Q192 199 192 191ZM270 190Q270 201 264 209Q258 217 247 217Q236 217 232 210V228H241V240H211V228H217V177H210V166H232V176Q234 171 238 168Q242 165 249 165Q258 165 264 172Q270 178 270 190ZM255 191Q255 184 252 180Q249 176 243 176Q238 176 235 180Q232 185 232 191L232 193Q232 199 235 202Q238 206 243 206Q249 206 252 202Q255 199 255 191ZM302 216H274V205H281V151H274V140H295V205H302ZM355 200Q354 207 348 212Q343 217 332 217Q321 217 313 211Q306 204 306 192Q306 180 313 173Q319 165 331 165Q342 165 348 171Q354 177 355 187Q355 190 354 194H321Q322 206 333 206Q339 206 341 203Q343 200 343 198ZM340 186Q340 182 338 179Q336 175 331 175Q327 175 324 178Q322 181 321 186ZM447 168 435 169 433 157H421V203H433V216H395V203H406V157H395L393 169L380 168L382 144H445ZM525 157H518L493 216H483L457 157H450V144H480V157H474L488 193H489L503 157H497V144H525ZM529 190V180H543V166H553V180H567V190H553V204H543V190Z",
  "M200 195Q200 207 191 213Q183 220 169 220Q162 220 154 218Q146 216 142 212L144 193L157 194L157 203Q161 205 163 206Q166 206 168 206Q175 206 179 204Q183 203 183 197Q183 191 178 188Q173 186 167 185Q161 184 156 182Q150 180 146 176Q142 172 142 164Q142 151 151 146Q160 140 170 140Q178 140 185 143Q191 145 195 149L196 166L183 167L182 158Q179 156 176 155Q173 154 170 154Q166 154 163 156Q159 158 159 162Q159 167 163 169Q167 170 173 172Q177 173 184 174Q190 176 195 181Q200 185 200 195ZM270 218H241V207H248V188Q248 182 245 179Q243 176 239 176Q233 176 230 179Q228 182 227 187V207H234V218H205V207H212V149H205V137H227V173Q233 164 244 164Q252 164 258 169Q263 173 263 182V207H270ZM280 169Q287 166 291 165Q296 164 303 164Q311 164 317 169Q324 173 324 182V205Q324 209 327 209Q328 209 330 209L330 217Q325 220 320 220Q310 220 308 209V209Q306 213 302 216Q298 220 291 220Q286 220 280 216Q275 213 275 204Q275 195 283 191Q291 188 300 188Q305 188 308 189V187Q308 183 307 179Q306 175 300 175Q297 175 295 175Q293 176 292 176L290 184L277 183ZM308 197V196Q307 196 305 195Q303 195 301 195Q297 195 294 197Q291 198 291 203Q291 205 292 207Q293 209 297 209Q301 209 304 206Q308 203 308 197ZM398 218H369V207H376V188Q376 182 374 179Q371 176 367 176Q362 176 359 179Q356 182 356 187V207H363V218H333V207H340V149H333V137H356V173Q361 164 373 164Q380 164 386 169Q391 173 391 182V207H398ZM410 156V140H425V156ZM433 218H404V207H411V177H403V165H426V207H433ZM501 218H479V208Q476 213 472 216Q468 220 460 220Q450 220 444 212Q438 205 438 193Q438 181 444 172Q450 164 462 164Q468 164 472 167Q476 169 479 173V149H468V137H494V207H501ZM479 191V190Q479 184 475 180Q472 176 466 176Q461 176 458 180Q454 184 454 192Q454 199 457 203Q461 207 466 207Q472 207 475 202Q479 197 479 191Z",
  "M258 180Q258 196 247 208Q237 220 218 220Q200 220 189 208Q179 196 179 180Q179 163 190 152Q201 140 219 140Q237 140 247 152Q258 164 258 180ZM241 180Q241 168 235 161Q229 154 219 154Q207 154 202 162Q197 169 197 180Q197 190 202 198Q207 206 219 206Q230 206 236 199Q241 192 241 180ZM323 195Q323 207 315 213Q307 220 293 220Q285 220 277 218Q269 216 265 212L267 193L280 194L280 203Q284 205 287 206Q289 206 291 206Q298 206 302 204Q306 203 306 197Q306 191 301 188Q296 186 290 185Q284 184 279 182Q273 180 269 176Q266 172 266 164Q266 151 274 146Q283 140 293 140Q301 140 308 143Q315 145 318 149L319 166L306 167L305 158Q302 156 299 155Q296 154 294 154Q289 154 286 156Q283 158 283 162Q283 167 287 169Q291 170 296 172Q301 173 307 174Q313 176 318 181Q323 185 323 195ZM413 155H405V218L396 218L355 170H354V205H365V218H331V205H339V155H330V142H351L389 187H390V155H379V142H413ZM419 190V180H435V165H445V180H460V190H445V206H435V190Z",
  "M117 191Q117 200 111 205Q105 210 94 210Q88 210 82 208Q77 207 73 204L75 189L85 190L84 197Q87 199 90 199Q92 200 93 200Q98 200 101 198Q104 197 104 193Q104 188 100 186Q97 185 92 184Q88 183 84 182Q79 180 77 177Q74 174 74 168Q74 158 80 154Q87 150 95 150Q100 150 106 152Q111 154 114 157L114 169L105 170L104 163Q102 162 99 161Q97 161 95 161Q91 161 89 162Q87 163 87 166Q87 170 90 171Q93 173 97 174Q100 174 105 176Q110 177 113 180Q117 184 117 191ZM176 171 166 172 164 161H155V199H164V209H134V199H143V161H133L132 172L122 171L123 151H174ZM239 209H216V199H220L218 193H199L196 199H202V209H179V199H184L201 161H193V151H212L233 199H239ZM215 184 209 168H208L202 184ZM295 209H280L268 187H261V199H267V209H242V199H249V161H242V151H269Q279 151 285 155Q291 160 291 169Q291 174 288 178Q285 182 280 184L288 199H295ZM278 169Q278 164 275 163Q273 161 266 161H261V177H266Q273 177 276 175Q278 173 278 169ZM345 209H298L298 203L327 161V161H311L310 170L299 169L301 151H344L345 156L315 199V199H335L336 188L347 189ZM400 170Q400 180 394 185Q387 190 379 190H370V199H379V209H352V199H358V161H352V151H378Q389 151 395 156Q400 161 400 170ZM387 170Q387 166 385 164Q383 161 377 161H370V179H377Q383 179 385 177Q387 174 387 170ZM448 209H405V199H411V161H405V151H431V161H423V199H438L440 188L450 188ZM512 209H489V199H494L492 193H472L470 199H475V209H452V199H458L474 161H466V151H486L507 199H512ZM489 184 483 168H482L476 184ZM569 161H564L547 186V199H557V209H526V199H535V186L518 161H513V151H537V161H532L542 176H542L552 161H546V151H569Z",
  "M274 218H242V205H250V186H218V205H226V218H194V205H202V155H194V142H226V155H218V173H250V155H242V142H274V155H266V205H274ZM346 218H324V210Q318 219 306 219Q299 219 293 215Q288 210 288 201V177H281V165H303V195Q303 202 305 205Q308 208 312 208Q318 208 321 204Q324 201 324 195V177H315V165H339V207H346ZM380 218H350V207H357V149H350V137H373V207H380ZM449 218H426V210Q421 219 409 219Q402 219 396 215Q390 210 390 201V177H383V165H406V195Q406 202 408 205Q410 208 415 208Q420 208 423 204Q426 201 426 195V177H418V165H441V207H449Z",
  "M124 170Q124 180 117 185Q110 190 102 190H92V199H102V210H74V199H80V161H74V150H101Q112 150 118 155Q124 161 124 170ZM111 170Q111 165 108 163Q106 161 99 161H92V179H99Q106 179 108 177Q111 174 111 170ZM131 171Q137 169 140 168Q144 168 149 168Q156 168 161 171Q166 175 166 182V200Q166 203 168 203Q169 203 170 203L170 209Q167 211 163 211Q155 211 154 203V203Q152 206 149 208Q145 211 140 211Q136 211 132 208Q128 206 128 199Q128 191 134 189Q140 186 147 186Q151 186 154 187V185Q154 182 153 179Q152 176 147 176Q145 176 144 176Q142 176 141 177L139 183L130 182ZM154 193V192Q152 192 151 192Q149 192 148 192Q145 192 142 193Q140 194 140 198Q140 200 141 201Q142 202 145 202Q148 202 151 200Q153 198 154 193ZM201 168Q202 168 205 168Q207 169 209 170L211 185L202 186L200 179Q198 178 197 178Q195 178 193 179Q192 181 192 184V201H199V210H174V201H180V177H174V168H191V176Q192 173 194 170Q196 168 201 168ZM219 171Q224 169 228 168Q231 168 236 168Q243 168 248 171Q253 175 253 182V200Q253 203 256 203Q257 203 257 203L258 209Q254 211 250 211Q242 211 241 203V203Q239 206 236 208Q233 211 228 211Q223 211 219 208Q215 206 215 199Q215 191 221 189Q227 186 234 186Q238 186 241 187V185Q241 182 240 179Q239 176 234 176Q232 176 231 176Q229 176 228 177L226 183L217 182ZM241 193V192Q240 192 238 192Q236 192 235 192Q232 192 229 193Q227 194 227 198Q227 200 228 201Q229 202 232 202Q235 202 238 200Q241 198 241 193ZM339 210H321V187Q321 181 319 179Q318 177 314 177Q310 177 308 179Q306 182 306 186V201H312V210H294V187Q294 181 292 179Q291 177 287 177Q283 177 281 179Q279 182 279 186V201H287V210H262V201H267V177H262V168H279V175Q283 168 292 168Q296 168 300 170Q304 172 305 176Q309 168 319 168Q324 168 329 171Q333 175 333 182V201H339ZM386 189Q386 199 380 205Q373 211 363 211Q354 211 348 205Q342 200 342 190Q342 181 347 174Q353 167 364 167Q375 167 381 174Q386 180 386 189ZM374 189Q374 182 371 180Q368 177 364 177Q359 177 356 180Q354 183 354 189Q354 194 356 198Q359 202 364 202Q368 202 371 198Q374 195 374 189ZM440 210H423V204Q418 211 409 211Q403 211 399 207Q395 204 395 196V177H389V168H407V192Q407 197 408 199Q410 202 414 202Q418 202 420 199Q423 196 423 192V177H416V168H434V201H440ZM495 210H472V201H478V187Q478 181 476 179Q474 177 471 177Q467 177 464 179Q462 182 462 186V201H467V210H444V201H450V177H444V168H462V175Q466 168 475 168Q481 168 485 171Q490 175 490 182V201H495ZM534 197Q533 204 529 208Q525 211 518 211Q511 211 507 207Q503 204 503 198V177H497V168H503V156H515V168H530V177H515V195Q515 201 520 201Q521 201 523 200Q525 199 525 194ZM536 188V180H548V168H556V180H568V188H556V200H548V188Z",
];

const day = (date) => (/^\d{4}-\d\d-\d\d$/.test(date || "") ? date + "T00:00:00.000Z" : undefined);

// ---- the friend ----

async function readShare(env, code) {
  const share = /^[A-Za-z0-9-]{8,9}$/.test(code || "") ? await env.SHARES.get("share:" + tidy(code), "json") : null;
  if (!share) throw new Refusal(404);
  return share;
}

async function guest(env, origin, code) {
  const share = await readShare(env, code);
  return json({ name: share.name, addons: share.addons.map((it) => (isKeyless(it.url) ? it.url : `${origin}/a/${tidy(code)}/${it.id}/manifest.json`)) });
}

/**
 * An address that carries nobody's key. The friend's app asks such an addon by itself, because some
 * turn servers away. Anything not plainly a setting counts as a key and stays here.
 */
function isKeyless(address) {
  const url = new URL(address);
  if (url.protocol !== "https:" || url.username || url.password || url.search || url.hash) return false;
  if (url.hostname.split(".").some((it) => it.length > 24)) return false;
  let pieces;
  try {
    pieces = decodeURIComponent(url.pathname).split("/").filter(Boolean);
  } catch {
    return false;
  }
  if (pieces.pop() !== "manifest.json") return false;
  const isWord = (it) => /^[a-z]{1,20}$/i.test(it) || /^v?\d{1,2}(\.\d{1,3}){0,2}$/.test(it);
  const isSetting = (it) => {
    const [name, value, more] = it.split("=");
    return more === undefined && /^(providers|sort|sizefilter|qualityfilter|language|languages|limit|catalogs)$/.test(name)
      && value.split(",").every((one) => /^[a-z0-9.]{1,20}$/i.test(one));
  };
  return pieces.every((it) => isWord(it) || it.split("|").every(isSetting));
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

  const place = `${base}/${tail}${source.search || url.search}`;
  // A server cannot call itself over the network, so its own addon is asked directly.
  const answer = source.origin === url.origin
    ? await route(new Request(place), env)
    : await fetch(place, { headers: { Accept: "application/json", "User-Agent": "TWSS-share/1.0" } });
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
