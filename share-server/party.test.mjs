// Runs the rooms against Cloudflare's own engine: npx --yes -p miniflare@4 node party.test.mjs
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { Miniflare } from "miniflare";

const mf = new Miniflare({
  modules: true, scriptPath: fileURLToPath(new URL("./worker.js", import.meta.url)), modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
  compatibilityDate: "2025-09-01", kvNamespaces: ["SHARES"], durableObjects: { VAULT: { className: "Vault", useSQLite: true } },
});
const rpc = async (call, body, ip = "1.1.1.1") => (await mf.dispatchFetch("https://s.example/party/rpc/watch_party_" + call, { method: "POST", body: JSON.stringify(body || {}), headers: { "CF-Connecting-IP": ip } })).json();
const who = (it) => ({ p_device_id: "device-of-" + it, p_display_name: it, p_avatar_url: "http://no", p_avatar_color: "#ff0000" });
const media = (id) => ({ type: "movie", meta_id: id, meta_type: "movie", title: id });
const inside = (room, it) => ({ p_party_id: room.party.id, p_device_id: "device-of-" + it });
const wait = (ms = 60) => new Promise((done) => setTimeout(done, ms));
async function line(room, it) {
  const answer = await mf.dispatchFetch(`https://s.example/party/live/${room.party.id}/websocket?apikey=device-of-${it}&vsn=1.0.0`, { headers: { Upgrade: "websocket" } });
  if (!answer.webSocket) return answer.status;
  const got = []; let isOver = false;
  answer.webSocket.accept();
  answer.webSocket.addEventListener("message", (event) => got.push(JSON.parse(event.data)));
  answer.webSocket.addEventListener("close", () => (isOver = true));
  const topic = "realtime:watch-party:" + room.party.id;
  const send = (event, payload, on = topic) => answer.webSocket.send(JSON.stringify({ topic: on, event, payload, ref: "1", join_ref: "1" }));
  send("phx_join", { config: {} });
  await wait();
  return { got, send, shout: (event, payload) => send("broadcast", { type: "broadcast", event, payload }), heard: (event) => got.filter((m) => m.event === "broadcast" && m.payload.event === event).map((m) => m.payload.payload), close: () => answer.webSocket.close(), isOver: () => isOver };
}

try {
  assert.equal(await rpc("enabled"), true);
  assert.ok(Math.abs((await rpc("clock")) - Date.now()) < 5000);
  assert.equal((await rpc("preview", { p_code: "ABC234" })).error, "party_not_found");
  assert.equal((await rpc("join", { p_code: "../x", ...who("sara") })).error, "party_not_found");

  const ali = await rpc("create", { ...who("ali"), p_media: media("tt1"), p_playback: null });
  assert.match(ali.party.code, /^[A-Z2-9]{6}$/);
  assert.equal(ali.party.host_member_id, ali.member_id);
  assert.equal(ali.members[0].avatar_url, null);
  assert.ok(!JSON.stringify(ali).includes("device-of"));
  assert.equal((await rpc("preview", { p_code: ali.party.code })).host.display_name, "ali");

  const one = await line(ali, "ali");
  assert.ok(one.got.some((m) => m.event === "phx_reply" && m.payload.status === "ok"));
  assert.equal(await line(ali, "stranger"), 403);
  const sara = await rpc("join", { p_code: ali.party.code.toLowerCase(), ...who("sara") });
  assert.equal(sara.members.length, 2);
  await wait();
  assert.equal(one.heard("member_joined")[0].member_id, sara.member_id);
  assert.equal((await rpc("join", { p_code: ali.party.code, ...who("sara") })).member_id, sara.member_id); // the same seat

  one.send("presence", { type: "presence", event: "track", payload: { member_id: "lie", status: "ready" } });
  await wait();
  const two = await line(sara, "sara");
  assert.equal(two.got.find((m) => m.event === "presence_state").payload[ali.member_id].metas[0].member_id, ali.member_id);

  // What one does, the other hears; what only the server says, nobody can fake.
  one.shout("state", { seq: 1, paused: true, position_ms: 5000, at: 1 });
  two.shout("state", { seq: 2, paused: false, position_ms: 6000, at: 2 });
  two.shout("stream", { stream: { url: "https://evil.example" } });
  two.shout("ended", { reason: "lie" });
  two.shout("status", { member_id: ali.member_id, status: "ready" });
  await wait();
  assert.equal(two.heard("state")[0].position_ms, 5000);
  assert.equal(one.heard("state").length, 1);
  assert.equal(one.heard("stream").length, 0);
  assert.equal(one.heard("ended").length, 0);
  assert.equal(one.heard("status")[0].member_id, sara.member_id);

  assert.equal((await rpc("set_host_only", { ...inside(sara, "sara"), p_host_only: true })).error, "not_host");
  assert.equal((await rpc("set_host_only", { ...inside(ali, "ali"), p_host_only: true })).party.host_only, true);
  two.shout("state", { seq: 3, paused: true, position_ms: 1, at: 3 });
  await wait();
  assert.equal(two.heard("control")[0].host_only, true);
  assert.equal(one.heard("state").length, 1);

  const play = { seq: 4, paused: false, position_ms: 9, rate: 1, at: 4 };
  assert.equal((await rpc("update", { ...inside(sara, "sara"), p_media: media("tt9"), p_playback: play })).party.media.meta_id, "tt1");
  assert.equal((await rpc("update", { ...inside(ali, "ali"), p_media: media("tt2"), p_playback: play })).party.playback.seq, 4);
  await wait();
  assert.equal(two.heard("media")[0].media.meta_id, "tt2");

  const said = await rpc("send_message", { ...inside(sara, "sara"), p_body: " هلا ", p_client_id: "c1" });
  assert.equal(said.message.body, "هلا");
  await rpc("send_message", { ...inside(sara, "sara"), p_body: "هلا", p_client_id: "c1" }); // sent again after a bad connection
  await wait();
  assert.equal(one.heard("chat").length, 1);
  assert.equal(one.heard("chat")[0].client_id, null);
  assert.equal((await rpc("list_messages", inside(ali, "ali"))).messages.length, 1);
  assert.equal((await rpc("list_messages", { ...inside(ali, "ali"), p_after: 1 })).messages.length, 0);

  for (const it of ["a", "b", "c", "d"]) assert.equal((await rpc("join", { p_code: ali.party.code, ...who("friend-" + it) })).error, undefined);
  assert.equal((await rpc("join", { p_code: ali.party.code, ...who("friend-e") })).error, "party_full");
  await rpc("remove_member", { ...inside(ali, "ali"), p_member_id: sara.member_id });
  await wait();
  assert.equal(two.heard("member_left").at(-1).reason, "removed");
  assert.ok(two.isOver());
  assert.equal((await rpc("join", { p_code: ali.party.code, ...who("sara") })).error, "removed");
  assert.equal((await rpc("heartbeat", inside(ali, "sara"))).error, "removed");

  // The host leaves: the next one hosts. The last one leaves: nothing stays.
  await rpc("leave", inside(ali, "ali"));
  assert.equal((await rpc("preview", { p_code: ali.party.code })).host.display_name, "friend-a");
  await rpc("end", inside(ali, "friend-a"));
  assert.equal((await rpc("heartbeat", inside(ali, "friend-b"))).error, "party_ended");
  assert.equal((await rpc("join", { p_code: ali.party.code, ...who("sara") })).error, "party_not_found");

  const page = await mf.dispatchFetch("https://s.example/party/ABC234");
  assert.match(await page.text(), /ABC 234/);
  let last; for (let i = 0; i < 45; i++) last = await rpc("preview", { p_code: "ABC234" }, "7.7.7.7");
  assert.equal(last.error, "rate_limited");
  console.log("rooms: all good");
} finally { await mf.dispose(); }
