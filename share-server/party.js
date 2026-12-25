// Watching together: a room with a code of six letters. It answers what the apps already ask for (the
// watch_party_* calls), and its live line speaks as much of Phoenix as their client needs.
// A room is known by the device ids of those inside; those ids are never told to the others.

const LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const MAX_SEATS = 6;
const MAX_CHAT = 200;
const CHAT_PAGE = 100;
const MAX_LINE = 24_000; // one message, in characters
const MAX_MEDIA = 12_000;
const IDLE_MS = 6 * 3600_000; // nobody did anything: the room goes away
const AWAY_MS = 6 * 60_000; // three heartbeats missed and no live line
const TRIES_A_MINUTE = 40; // of one address, on one Cloudflare machine

const json = (value, status = 200) => new Response(JSON.stringify(value), { status, headers: { "Content-Type": "application/json", "Cache-Control": "no-store" } });
const random = (length, letters = "abcdefghijklmnopqrstuvwxyz0123456789") =>
  [...crypto.getRandomValues(new Uint8Array(length))].map((it) => letters[it % letters.length]).join("");
const codeOf = (text) => String(text || "").toUpperCase().slice(0, 6);
const isCode = (text) => text.length === 6 && [...text].every((it) => LETTERS.includes(it));
const text = (value, most) => (typeof value === "string" ? value.trim().slice(0, most) : "");
const roomOf = (env, code) => env.VAULT.get(env.VAULT.idFromName("party:" + code));

const tries = new Map();
function isTooMany(from) {
  const minute = Math.floor(Date.now() / 60_000);
  if (tries.size > 5000) tries.clear();
  const now = tries.get(from);
  const count = now?.minute === minute ? now.count + 1 : 1;
  tries.set(from, { minute, count });
  return count > TRIES_A_MINUTE;
}

/** /party/rpc/CALL, /party/live/ROOM/websocket, and /party/CODE for whoever opens an invitation. */
export async function party(request, env, [head, what]) {
  if (!env.VAULT) return json({ error: "unavailable" });
  if (head === "live") {
    const code = codeOf(what);
    if (request.headers.get("Upgrade") !== "websocket" || !isCode(code)) return json({ error: "failed" }, 400);
    const device = new URL(request.url).searchParams.get("apikey") || "";
    return roomOf(env, code).fetch(`https://room/party/live?id=${encodeURIComponent(what)}&device=${encodeURIComponent(device)}`, request);
  }
  if (head !== "rpc") {
    const code = codeOf(head);
    return request.method === "GET" && isCode(code) ? partyPage(code) : json({ error: "failed" }, 404);
  }
  if (request.method !== "POST") return json({ error: "failed" }, 405);
  if (what === "watch_party_clock") return json(Date.now());
  if (what === "watch_party_enabled") return json(true);
  const sent = await request.text();
  if (sent.length > MAX_LINE) return json({ error: "failed" }, 413);
  let input;
  try { input = JSON.parse(sent || "{}"); } catch { return json({ error: "failed" }, 400); }
  const ask = async (code, call) => (await roomOf(env, code).fetch("https://room/party/" + call, { method: "POST", body: JSON.stringify(input) })).json();

  const call = String(what || "").replace(/^watch_party_/, "");
  if (["create", "join", "preview"].includes(call) && isTooMany(request.headers.get("CF-Connecting-IP") || "")) return json({ error: "rate_limited" });
  if (call === "create") {
    for (let i = 0; i < 5; i++) {
      input.code = random(6, LETTERS);
      const made = await ask(input.code, "create");
      if (made.error !== "taken") return json(made);
    }
    return json({ error: "unavailable" });
  }
  if (call === "join" || call === "preview") {
    const code = codeOf(input.p_code);
    return json(isCode(code) ? await ask(code, call) : { error: "party_not_found" });
  }
  if (!CALLS.has(call)) return json({ error: "failed" }, 404);
  const code = codeOf(input.p_party_id);
  return json(isCode(code) ? await ask(code, call) : { error: "not_member" });
}
const CALLS = new Set(["heartbeat", "update", "leave", "end", "set_host_only", "remove_member", "send_message", "list_messages", "link_profile"]);

function partyPage(code) {
  const shown = code.slice(0, 3) + " " + code.slice(3);
  return new Response(`<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>نشوف سوا | TWSS</title><style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#232a35;color:#eef0f3;font:19px/1.7 system-ui,sans-serif;text-align:center;padding:24px;box-sizing:border-box}b{display:block;direction:ltr;font-size:52px;letter-spacing:6px;color:#e8dcc4;margin:14px 0}h1{margin:0;font-size:32px}p{margin:0;color:#a3acb9}a{display:inline-block;margin-top:26px;background:#e8dcc4;color:#232a35;text-decoration:none;font-weight:700;padding:14px 34px;border-radius:18px}</style><main><h1>خويك يبيك تشوف معه</h1><b>${shown}</b><p>افتح TWSS، وادخل «نشوف سوا»، واكتب هالرمز.</p><a href="nuvio://party/${code}">افتح TWSS</a></main>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
}

/** One room. It lives in a Durable Object, so everyone in it meets on the same machine. */
export class Room {
  constructor(state) {
    this.state = state;
    this.store = state.storage;
    this.now = undefined;
  }

  async load() {
    if (this.now === undefined) this.now = (await this.store.get("party")) || null;
    return this.now;
  }

  async save(party) {
    party.at = Date.now();
    this.now = party;
    await this.store.put("party", party);
    await this.store.setAlarm(Date.now() + IDLE_MS);
  }

  async close() {
    for (const line of this.state.getWebSockets()) try { line.close(1000, "over"); } catch {}
    this.now = null;
    await this.store.deleteAll();
    await this.store.deleteAlarm();
  }

  async fetch(request, what) {
    const party = await this.load();
    if (what === "live") return this.open(party, new URL(request.url).searchParams);
    const input = await request.json();
    if (what === "create") return json(party ? { error: "taken" } : await this.create(input));
    if (!party) return json({ error: what === "join" || what === "preview" ? "party_not_found" : "party_ended" });
    if (what === "preview") return json({ media: party.media, host: told(party.members.find((it) => it.id === party.host)), members: party.members.length, max_members: MAX_SEATS });
    if (what === "join") return json(await this.join(party, input));
    if (what === "link_profile") return json({ error: "not_member" });

    const me = party.members.find((it) => it.device === input.p_device_id);
    if (!me) return json({ error: party.out.includes(input.p_device_id) ? "removed" : "not_member" });
    const isHost = me.id === party.host;
    if (what === "heartbeat") {
      me.seen = Date.now();
      await this.tidy(party);
      await this.save(party);
      return json(snapshot(party, me));
    }
    if (what === "update") return json(await this.update(party, me, input));
    if (what === "leave") {
      await this.drop(party, me, "left");
      return json({ ok: true });
    }
    if (what === "end") {
      if (!isHost) return json({ error: "not_host" });
      this.tell("ended", { reason: "host" }, me.id);
      await this.close();
      return json({ ok: true });
    }
    if (what === "set_host_only") {
      if (!isHost) return json({ error: "not_host" });
      party.host_only = input.p_host_only === true;
      await this.save(party);
      this.tell("control", { host_only: party.host_only }, me.id);
      return json(snapshot(party, me));
    }
    if (what === "remove_member") {
      if (!isHost) return json({ error: "not_host" });
      const other = party.members.find((it) => it.id === input.p_member_id && it.id !== me.id);
      if (other) {
        party.out = [...party.out, other.device].slice(-50);
        await this.drop(party, other, "removed");
      }
      return json(snapshot(party, me));
    }
    if (what === "list_messages") {
      const after = Number(input.p_after) || 0;
      return json({ messages: party.chat.filter((it) => it.id > after).slice(-CHAT_PAGE).map((it) => said(it, me)) });
    }
    if (what === "send_message") {
      const body = text(input.p_body, 500);
      if (!body) return json({ error: "failed" });
      const clientId = text(input.p_client_id, 40);
      let line = party.chat.find((it) => it.client_id === clientId && it.member_id === me.id);
      if (!line) {
        line = { id: ++party.last, member_id: me.id, name: me.display_name, avatar_url: me.avatar_url, avatar_color: me.avatar_color, body, client_id: clientId, sent_at: Date.now() };
        party.chat = [...party.chat, line].slice(-MAX_CHAT);
        await this.save(party);
        this.tell("chat", said(line), me.id);
      }
      return json({ message: said(line, me) });
    }
    return json({ error: "failed" });
  }

  async create(input) {
    const media = mediaOf(input.p_media);
    const me = person(input);
    if (!media || !me) return { error: "failed" };
    const party = { id: input.code + "-" + random(18), code: input.code, host: me.id, host_only: false, media, playback: playbackOf(input.p_playback), members: [me], out: [], chat: [], last: 0 };
    await this.save(party);
    return snapshot(party, me);
  }

  async join(party, input) {
    const me = person(input);
    if (!me) return { error: "failed" };
    if (party.out.includes(me.device)) return { error: "removed" };
    await this.tidy(party);
    const before = party.members.find((it) => it.device === me.device);
    if (before) {
      Object.assign(before, me, { id: before.id });
    } else {
      if (party.members.length >= MAX_SEATS) return { error: "party_full" };
      party.members.push(me);
      if (!party.members.some((it) => it.id === party.host)) party.host = me.id;
    }
    await this.save(party);
    const seat = before || me;
    if (!before) this.tell("member_joined", { member_id: seat.id }, seat.id);
    return snapshot(party, seat);
  }

  async update(party, me, input) {
    const media = input.p_media ? mediaOf(input.p_media) : null;
    const playback = playbackOf(input.p_playback);
    const isHost = me.id === party.host;
    const isOther = media && JSON.stringify(media) !== JSON.stringify(party.media);
    if (media && isHost) party.media = media;
    if (playback && (isHost || !party.host_only) && (!party.playback || playback.seq > party.playback.seq || (playback.seq === party.playback.seq && playback.at > party.playback.at))) party.playback = playback;
    me.seen = Date.now();
    await this.save(party);
    if (isOther && isHost) this.tell("media", { media: party.media, playback: party.playback }, me.id);
    return snapshot(party, me);
  }

  /** Those who went without a word give their seat back. */
  async tidy(party) {
    const here = new Set(this.lines().map((it) => it.about.member));
    for (const it of party.members.filter((it) => !here.has(it.id) && Date.now() - it.seen > AWAY_MS)) await this.drop(party, it, "left", true);
  }

  async drop(party, who, reason, isTidying = false) {
    party.members = party.members.filter((it) => it.id !== who.id);
    if (!party.members.length && !isTidying) return this.close();
    if (party.host === who.id && party.members.length) party.host = party.members[0].id;
    await this.save(party);
    // Whoever is sent away hears it too, before the line closes.
    this.tell("member_left", { member_id: who.id, reason, host_member_id: party.host }, reason === "removed" ? null : who.id);
    for (const { line, about } of this.lines()) if (about.member === who.id) try { line.close(1000, reason); } catch {}
  }

  // ---- the live line ----

  lines() {
    return this.state.getWebSockets().map((line) => ({ line, about: line.deserializeAttachment() || {} })).filter((it) => it.about.member);
  }

  open(party, asked) {
    const me = party?.id === asked.get("id") && party.members.find((it) => it.device === asked.get("device"));
    if (!me) return json({ error: "not_member" }, 403);
    const [theirs, mine] = Object.values(new WebSocketPair());
    this.state.acceptWebSocket(mine);
    mine.serializeAttachment({ member: me.id });
    return new Response(null, { status: 101, webSocket: theirs });
  }

  say(line, message) {
    try { line.send(JSON.stringify(message)); } catch {}
  }

  /** To everyone whose line is joined, but [except]. */
  tell(event, payload, except) {
    for (const { line, about } of this.lines()) {
      if (about.topic && about.member !== except) this.say(line, { topic: about.topic, event: "broadcast", payload: { type: "broadcast", event, payload }, ref: null });
    }
  }

  async heard(line, sent) {
    if (typeof sent !== "string" || sent.length > MAX_LINE) return;
    let message;
    try { message = JSON.parse(sent); } catch { return; }
    const about = line.deserializeAttachment() || {};
    const answer = (response = {}) => this.say(line, { topic: message.topic, event: "phx_reply", payload: { status: "ok", response }, ref: message.ref ?? null });
    if (message.topic === "phoenix") return answer();
    const party = await this.load();
    if (!party?.members.some((it) => it.id === about.member)) return line.close(1000, "over");

    if (message.event === "phx_join") {
      const topic = String(message.topic).slice(0, 200);
      line.serializeAttachment({ ...about, topic });
      answer({ postgres_changes: [] });
      this.say(line, { topic, event: "system", payload: { status: "ok", message: "Subscribed", extension: "system", channel: topic.replace(/^realtime:/, "") }, ref: null });
      const here = {};
      for (const it of this.lines()) if (it.about.seat && it.about.member !== about.member) here[it.about.member] = metas(it.about.seat);
      return this.say(line, { topic, event: "presence_state", payload: here, ref: null });
    }
    if (!about.topic) return;
    if (message.event === "phx_leave") {
      answer();
      return this.gone(line);
    }
    if (message.event === "presence") {
      if (message.payload?.event !== "track") return;
      const seat = { ref: random(8), state: { ...message.payload.payload, member_id: about.member } };
      line.serializeAttachment({ ...about, seat });
      return this.presence({ [about.member]: metas(seat) }, {}, about.member);
    }
    if (message.event !== "broadcast") return;
    const { event, payload } = message.payload || {};
    if (!payload || typeof payload !== "object") return;
    const isHost = about.member === party.host;
    // What the server itself says (who came, chat, the end) cannot be said by an app.
    if (event === "status" || event === "state_request") return this.tell(event, { ...payload, member_id: about.member }, about.member);
    if (event === "stream" && isHost) return this.tell(event, { ...payload, member_id: about.member }, about.member);
    if (event === "state" && (isHost || !party.host_only)) return this.tell(event, payload, about.member);
  }

  presence(joins, leaves, except) {
    for (const { line, about } of this.lines()) if (about.topic && about.member !== except) this.say(line, { topic: about.topic, event: "presence_diff", payload: { joins, leaves }, ref: null });
  }

  gone(line) {
    const about = line.deserializeAttachment() || {};
    if (!about.topic) return;
    line.serializeAttachment({});
    // Another line of theirs may be up already, after the phone changed networks.
    if (about.seat && !this.lines().some((it) => it.about.member === about.member && it.about.topic)) this.presence({}, { [about.member]: metas(about.seat) }, about.member);
  }
}

const metas = (seat) => ({ metas: [{ phx_ref: seat.ref, ...seat.state }] });
const told = (it) => (it ? { id: it.id, display_name: it.display_name, avatar_url: it.avatar_url, avatar_color: it.avatar_color } : null);
const said = (it, me) => ({ ...it, client_id: me?.id === it.member_id ? it.client_id : null, mine: me?.id === it.member_id });

function snapshot(party, me) {
  return {
    party: { id: party.id, code: party.code, host_member_id: party.host, host_only: party.host_only, media: party.media, playback: party.playback, max_members: MAX_SEATS },
    members: party.members.map(told), member_id: me.id, server_time_ms: Date.now(),
  };
}

function person(input) {
  const device = text(input.p_device_id, 100);
  if (device.length < 8) return null;
  const url = text(input.p_avatar_url, 512);
  return {
    id: random(14), device, seen: Date.now(), display_name: text(input.p_display_name, 40) || "TWSS",
    avatar_url: url.startsWith("https://") ? url : null, avatar_color: /^#[0-9a-f]{6}$/i.test(input.p_avatar_color || "") ? input.p_avatar_color : null,
  };
}

function mediaOf(value) {
  if (!value || typeof value !== "object" || !value.type || !value.meta_id || !value.meta_type) return null;
  return JSON.stringify(value).length <= MAX_MEDIA ? value : null;
}

function playbackOf(value) {
  if (!value || !Number.isFinite(value.seq) || !Number.isFinite(value.at) || !Number.isFinite(value.position_ms)) return null;
  return { seq: value.seq, member_id: value.member_id ?? null, paused: value.paused === true, position_ms: value.position_ms, rate: Number(value.rate) || 1, at: value.at, media_key: value.media_key ?? null, waiting: value.waiting === true };
}
