// Runs the private messages against Cloudflare's own engine: npx --yes -p miniflare@4 node chat.test.mjs
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { Miniflare } from "miniflare";

const mf = new Miniflare({
  modules: true, scriptPath: fileURLToPath(new URL("./worker.js", import.meta.url)), modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
  compatibilityDate: "2025-09-01", kvNamespaces: ["SHARES"],
  durableObjects: { VAULT: { className: "Vault", useSQLite: true } },
});
const people = { "علي": "a", sara: "b", omar: "c" };
const call = (who, method, path, body, key = people[who]) => mf.dispatchFetch("https://s.example/social" + path, {
  method, body: body && JSON.stringify(body), headers: { "X-Name": encodeURIComponent(who), "X-Key": key.repeat(64) } });
const data = async (...args) => (await call(...args)).json();
const status = async (...args) => (await call(...args)).status;
const ALI = "/chat/" + encodeURIComponent("علي");

try {
  for (const who of Object.keys(people)) assert.equal(await status(who, "POST", "/enter"), 200);
  assert.equal(await status("علي", "POST", "/chat/sara", { text: "هلا" }), 404); // not friends yet
  await call("علي", "POST", "/friends/sara");
  assert.equal(await status("علي", "POST", "/chat/sara", { text: "هلا" }), 404); // only asked
  await call("sara", "POST", "/friends/" + encodeURIComponent("علي"));

  const first = await data("علي", "POST", "/chat/sara", { text: "  هلا والله " });
  assert.equal(first.text, "هلا والله"); assert.equal(first.by, "علي");
  await call("علي", "POST", "/chat/sara", { text: "وش تتابعين؟" });
  let chats = (await data("sara", "GET", "/chat")).chats;
  assert.equal(chats.length, 1); assert.equal(chats[0].friend, "علي"); assert.equal(chats[0].unread, 2); assert.equal(chats[0].last.text, "وش تتابعين؟");
  assert.equal((await data("علي", "GET", "/chat")).chats[0].unread, 0);
  assert.deepEqual((await data("sara", "GET", ALI)).notes.map((it) => it.text), ["هلا والله", "وش تتابعين؟"]);
  assert.equal((await data("sara", "GET", "/chat")).chats[0].unread, 0);
  await call("sara", "POST", ALI, { text: "ذا أوفيس" });
  assert.equal((await data("علي", "GET", "/chat")).chats[0].unread, 1);

  // Nobody else gets in, and nobody deletes what the other wrote.
  assert.equal(await status("omar", "GET", "/chat/sara"), 404);
  assert.equal(await status("omar", "POST", "/chat/sara", { text: "x" }), 404);
  assert.deepEqual((await data("omar", "GET", "/chat")).chats, []);
  assert.equal(await status("sara", "GET", ALI, undefined, "d"), 403);
  assert.equal(await status("علي", "POST", "/chat/sara", { text: "  " }), 400);
  await call("sara", "DELETE", ALI + "/" + first.id);
  assert.equal((await data("علي", "GET", "/chat/sara")).notes.length, 3);
  await call("علي", "DELETE", "/chat/sara/" + first.id);
  for (const [who, path] of [["علي", "/chat/sara"], ["sara", ALI]]) assert.equal((await data(who, "GET", path)).notes.length, 2);

  // The oldest make room, and all of it goes with the friendship.
  await Promise.all(Array.from({ length: 205 }, (_, i) => call("علي", "POST", "/chat/sara", { text: "n" + i })));
  const kept = (await data("sara", "GET", ALI)).notes;
  assert.equal(kept.length, 200); assert.ok(kept.every((it, i) => !i || it.at > kept[i - 1].at));
  await call("sara", "DELETE", "/friends/" + encodeURIComponent("علي"));
  assert.deepEqual((await data("علي", "GET", "/chat")).chats, []);
  await call("sara", "POST", "/friends/" + encodeURIComponent("علي"));
  await call("علي", "POST", "/friends/sara");
  assert.deepEqual((await data("علي", "GET", "/chat/sara")).notes, []);
  console.log("chat good");
} finally {
  await mf.dispose();
}
