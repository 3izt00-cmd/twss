import assert from "node:assert/strict";
import worker from "./worker.js";

const SECRET = "eyJrZXkiOiJteS1kZWJyaWQta2V5LTEyMyJ9";
const store = new Map();
const env = { SHARES: {
  get: async (k, t) => (store.has(k) ? (t === "json" ? JSON.parse(store.get(k)) : store.get(k)) : null),
  put: async (k, v) => void store.set(k, v), delete: async (k) => void store.delete(k),
  list: async ({ prefix }) => ({ keys: [...store.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }) } };
const answers = {
  [`https://addon.example/${SECRET}/manifest.json`]: { id: "x", name: "Mine", logo: `https://addon.example/${SECRET}/logo.png`, behaviorHints: { configurable: true }, resources: ["stream"] },
  [`https://addon.example/${SECRET}/stream/movie/tt1%3A1.json`]: { streams: [
    { name: "1080p", url: `https://addon.example/${SECRET}/play/1`, description: "ok" },
    { name: "same host", url: `https://addon.example/${SECRET}/direct.mkv` },
    { name: "usenet", nzbUrl: "https://n.example/1", servers: ["nntps://me:pass@news"] },
    { name: "auth", url: "https://cdn.example/a", behaviorHints: { proxyHeaders: { request: { Authorization: "Bearer z" } } } },
    { name: "leak " + SECRET, infoHash: "a".repeat(40) } ] } };
globalThis.fetch = async (u) => {
  const url = String(u);
  if (url.endsWith("/play/1")) return new Response(null, { status: 302, headers: { Location: "https://cdn.example/film.mkv" } });
  if (url.endsWith("direct.mkv") || url.startsWith("https://cdn.example")) return new Response("x", { status: 206 });
  return answers[url] ? Response.json(answers[url]) : new Response("no", { status: 404 });
};
const call = (path, init) => worker.fetch(new Request("https://share.example" + path, init), env);
const me = { "X-Owner-Key": "k".repeat(43) };
const body = JSON.stringify({ name: "خويي", addons: [`https://addon.example/${SECRET}/manifest.json`, "http://127.0.0.1:11470/manifest.json"] });

const made = await (await call("/shares", { method: "POST", headers: me, body })).json();
assert.match(made.code, /^[A-HJ-KMNP-Z2-9]{8}$/);
assert.equal((await call("/shares", { headers: { "X-Owner-Key": "z".repeat(43) } })).status, 403);
assert.equal((await (await call("/shares", { headers: me })).json()).shares.length, 1);

const typed = made.code.slice(0, 4).toLowerCase() + "-" + made.code.slice(4);
const g = await (await call("/g/" + typed)).json();
assert.equal(g.addons.length, 1);
const base = new URL(g.addons[0]).pathname.replace("/manifest.json", "");
const seen = [JSON.stringify(g)];
const manifest = await (await call(base + "/manifest.json")).text(); seen.push(manifest);
assert.equal(JSON.parse(manifest).behaviorHints.configurable, false);
const text = await (await call(base + "/stream/movie/tt1%3A1.json")).text(); seen.push(text);
const streams = JSON.parse(text).streams;
assert.deepEqual(streams.map((s) => s.name), ["1080p", "same host", ""]);
const go = await call(new URL(streams[0].url).pathname);
assert.equal(go.status, 302); assert.equal(go.headers.get("Location"), "https://cdn.example/film.mkv");
const stuck = await call(new URL(streams[1].url).pathname); assert.equal(stuck.status, 409); seen.push(await stuck.text());
for (const it of seen) assert.ok(!it.includes(SECRET) && !it.includes("addon.example"), it);

assert.equal((await call(base + "/configure")).status, 404);
assert.equal((await call("/p/abc")).status, 410);
assert.equal((await call("/g/WRNGCODE")).status, 404);
const before = g.addons[0];
await call("/shares/" + made.code, { method: "PUT", headers: me, body: JSON.stringify({ addons: ["https://other.example/manifest.json", `https://addon.example/${SECRET}/manifest.json`] }) });
assert.equal((await (await call("/g/" + made.code)).json()).addons[1], before);
// Only an address with nothing private in it goes to the friend as it is.
const plain = ["https://addon.example/manifest.json", "https://addon.example/providers=one,two|sort=qualitysize|qualityfilter=480p,cam|limit=5/manifest.json"];
const hidden = ["https://addon.example/sort=size|debridkey=ABCDEF123456/manifest.json", "https://addon.example/language=en|token=x/manifest.json", "https://addon.example/manifest.json?key=1", "https://addon.example/ABCDEF1234567890/manifest.json", "https://addon.example/providers=ABCDEFGHJKMNPQRSTUVWXYZ23456/manifest.json", "https://aaaaaaaaaabbbbbbbbbbccccccccccdd.example/manifest.json"];
await call("/shares/" + made.code, { method: "PUT", headers: me, body: JSON.stringify({ addons: [...plain, ...hidden] }) });
const mixed = (await (await call("/g/" + made.code)).json()).addons;
assert.deepEqual(mixed.map((it) => it.startsWith("https://share.example/a/")), [false, false, true, true, true, true, true, true]);
await call("/shares/" + made.code, { method: "DELETE", headers: me });
assert.equal((await call("/g/" + made.code)).status, 404);
assert.equal((await call(base + "/manifest.json")).status, 404);
const as = (n, k) => ({ "X-Name": encodeURIComponent(n), "X-Key": k.repeat(64) });
const [ali, sara, bad] = [as("علي", "a"), as("Sara", "b"), as("sara", "c")];
assert.equal((await call("/social", { headers: ali })).status, 401);
for (const who of [ali, sara]) assert.equal((await call("/social/enter", { method: "POST", headers: who })).status, 200);
assert.equal((await call("/social/enter", { method: "POST", headers: bad })).status, 403);
assert.equal((await call("/social", { headers: bad })).status, 403);
const mine = { top: Array(6).fill({ id: "tt1", type: "movie", name: "One", poster: "javascript:x" }), reviews: ["حلو", "مرة ثانية"].map((text) => ({ id: "tt2", type: "series", name: "Two", rating: 99, text, date: "٢٠٢٦-١٢-٢٤" })) };
assert.equal((await call("/social/page", { method: "PUT", headers: sara, body: JSON.stringify(mine) })).status, 200);
const all = async (who) => (await call("/social", { headers: who })).json();
const to = (who, name, method = "POST") => call("/social/friends/" + encodeURIComponent(name), { method, headers: who });

const scenes = async (who, title, sent) => (await call("/social/scenes/" + encodeURIComponent(title), { headers: who, ...(sent ? { method: "POST", body: JSON.stringify({ scenes: sent }) } : {}) }));
assert.deepEqual(await (await scenes(ali, "tt0000001", [100, 130])).json(), { scenes: [100, 130] });
assert.deepEqual(await (await scenes(ali, "tt0000001", [120, 150, 10, 20])).json(), { scenes: [10, 20, 100, 150] });
assert.deepEqual(await (await scenes(sara, "tt0000001")).json(), { scenes: [] }); // not friends yet
for (const wrong of [[5], [30, 20], [0, 4000], ["1", 2]]) assert.equal((await scenes(ali, "tt0000001", wrong)).status, 400);
assert.equal((await scenes(ali, "nope", [1, 9])).status, 404);
assert.equal((await scenes(bad, "tt0000001")).status, 403);
await scenes(ali, "tt0000002:1:3", [5, 25]);
assert.equal((await to(ali, "nobody")).status, 404);
assert.deepEqual(await (await to(ali, "sara")).json(), { state: "asked" });
assert.deepEqual(await all(ali), { friends: [], asked: [], talk: [] }); // nothing shows before the yes
assert.deepEqual((await all(sara)).asked, ["علي"]);
assert.deepEqual(await (await to(sara, "علي")).json(), { state: "friends" });
assert.deepEqual(await (await scenes(sara, "tt0000002:1:3")).json(), { scenes: [5, 25] });
const page = (await all(ali)).friends[0].page;
assert.equal(page.top.length, 4); assert.equal(page.top[0].poster, null); assert.equal(page.reviews[0].rating, 10);
assert.deepEqual(page.reviews.map((it) => it.text), ["حلو"]); // the same title twice would close the friend's app
assert.equal(page.reviews[0].date, "2026-12-24"); // and so would these digits
assert.ok(!JSON.stringify(await all(ali)).includes("key"));
assert.deepEqual(page.watched, []);
await call("/social/page", { method: "PUT", headers: sara, body: JSON.stringify({ ...mine, watched: Array(20).fill({ id: "tt3", type: "series", name: "Three", season: 1, episode: "x", date: "۲۰۲۶-۱۲-۲۴" }) }) });
const watched = (await all(ali)).friends[0].page.watched;
assert.equal(watched.length, 12); assert.equal(watched[0].season, 1); assert.equal(watched[0].episode, null); assert.equal(watched[0].date, "2026-12-24");

// Friends talk about a title and answer each other; a stranger sees none of it.
const say = (who, it) => call("/social/talk", { method: "POST", headers: who, body: JSON.stringify(it) });
const film = { id: "tt2", type: "movie", name: "Two" };
const first = await (await say(ali, { about: film, text: "  وش رايك؟ " })).json();
assert.equal(first.text, "وش رايك؟"); assert.equal(first.by, "علي");
const reply = await (await say(sara, { about: { id: "other", name: "Other" }, text: "عجبني", to: first.id })).json();
assert.equal(reply.to, first.id); assert.equal(reply.about.id, "tt2");
for (const who of [ali, sara]) assert.deepEqual((await all(who)).talk.map((it) => it.by).sort(), ["sara", "علي"]);
assert.equal((await say(ali, { about: film, text: " " })).status, 400);
assert.equal((await say(ali, { about: film, text: "x", to: "nope" })).status, 404);
assert.equal((await say(bad, { about: film, text: "x" })).status, 403);
const omar = as("omar", "d");
await call("/social/enter", { method: "POST", headers: omar });
assert.deepEqual((await all(omar)).talk, []);
assert.equal((await say(omar, { about: film, text: "x", to: first.id })).status, 404);
await call("/social/talk/" + first.id, { method: "DELETE", headers: sara }); // not hers
assert.equal((await all(ali)).talk.length, 2);
await call("/social/talk/" + first.id, { method: "DELETE", headers: ali });
assert.deepEqual((await all(ali)).talk.map((it) => it.id), [reply.id]);
await to(sara, "علي", "DELETE");
assert.deepEqual((await all(ali)).talk, []);
assert.deepEqual((await all(ali)).friends, []);
// The speed the apps go by.
const timed = await call("/speed/262144");
assert.equal((await timed.arrayBuffer()).byteLength, 262144);
assert.equal(timed.headers.get("Access-Control-Allow-Origin"), "*");
for (const wrong of ["0", "9999999", "x"]) assert.equal((await call("/speed/" + wrong)).status, 400);
console.log("all good");
