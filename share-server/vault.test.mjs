// Runs the accounts against Cloudflare's own engine: npx --yes -p miniflare@4 node vault.test.mjs
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { Miniflare } from "miniflare";

const mf = new Miniflare({
  modules: true, scriptPath: fileURLToPath(new URL("./worker.js", import.meta.url)), modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
  compatibilityDate: "2025-09-01", kvNamespaces: ["SHARES"],
  durableObjects: { VAULT: { className: "Vault", useSQLite: true } },
});
const call = (method, path, { name = "احمد", key = "a".repeat(64), body, version, device, enter, ip = "1.1.1.1" } = {}) =>
  mf.dispatchFetch("https://s.example" + path, { method, body, headers: { "X-Name": encodeURIComponent(name), "X-Key": key, "CF-Connecting-IP": ip, ...(version ? { "X-Version": String(version) } : {}), ...(device ? { "X-Device": device } : {}), ...(enter ? { "X-Enter": "1" } : {}) } });
const status = async (...args) => (await call(...args)).status;
const parcel = (size, letter = "A") => letter.repeat(size);

try {
  const taken = async (name) => (await (await call("GET", "/vault/names/" + encodeURIComponent(name))).json()).taken;
  assert.equal(await taken("احمد"), false);
  assert.equal(await status("GET", "/vault"), 403);
  assert.deepEqual((await (await call("POST", "/vault", { body: parcel(100) })).json()).version, 1);
  assert.equal(await taken("احمد"), true); // at once, not a minute later
  assert.equal(await status("POST", "/vault", { body: parcel(100), key: "b".repeat(64) }), 409);
  assert.equal(await status("GET", "/vault", { key: "b".repeat(64) }), 403);

  const big = parcel(2_500_000, "B");
  assert.equal((await (await call("PUT", "/vault", { body: big, version: 1 })).json()).version, 2);
  assert.equal((await (await call("GET", "/vault")).json()).parcel, big);
  assert.equal(await status("PUT", "/vault", { body: parcel(100), version: 1 }), 409);
  assert.equal((await (await call("PUT", "/vault", { body: parcel(120, "C"), version: 2 })).json()).version, 3);
  assert.equal((await (await call("GET", "/vault")).json()).parcel, parcel(120, "C"));
  assert.equal((await (await call("GET", "/vault/version")).json()).version, 3);
  assert.equal(await status("PUT", "/vault", { body: "<not sealed>", version: 3 }), 400);
  assert.equal(await status("PUT", "/vault", { body: parcel(8_000_001), version: 3 }), 413);

  // Two people asking for one name at once.
  const race = await Promise.all(["c", "d"].map((it) => status("POST", "/vault", { name: "race", key: it.repeat(64), body: parcel(60) })));
  assert.deepEqual(race.sort(), [200, 409]);

  // Guessing stops, and only for whoever is guessing.
  for (let i = 0; i < 12; i++) await call("GET", "/vault", { key: "e".repeat(64), ip: "9.9.9.9" });
  assert.equal(await status("GET", "/vault", { key: "e".repeat(64), ip: "9.9.9.9" }), 429);
  assert.equal(await status("GET", "/vault"), 200);

  for (const name of ["أحمد", "Ahmed", "ab", "a b c", "x".repeat(21)]) assert.equal(await status("GET", "/vault", { name }), 401);
  let last = 0;
  for (let i = 0; i < 12; i++) last = await status("POST", "/vault", { name: "many_" + i, body: parcel(60), ip: "7.7.7.7" });
  assert.equal(last, 429);

  // Six devices to an account, and not a seventh.
  const at = (n, more = {}) => ({ name: "six", device: "device-000" + n, ...more });
  assert.equal(await status("POST", "/vault", at(1, { body: parcel(60) })), 200);
  for (let n = 2; n <= 6; n++) assert.equal(await status("GET", "/vault", at(n, { enter: true })), 200);
  assert.equal((await (await call("GET", "/vault/version", at(1))).json()).devices, 6);
  assert.equal(await status("GET", "/vault", at(7, { enter: true })), 423);
  assert.equal(await status("GET", "/vault/version", at(7)), 423);
  assert.equal(await status("GET", "/vault", at(3, { enter: true })), 200); // one of the six again
  assert.equal(await status("GET", "/vault", { name: "six" }), 200); // an older app
  assert.equal(await status("DELETE", "/vault/device", at(2)), 200);
  assert.equal(await status("GET", "/vault", at(7, { enter: true })), 200);
  assert.equal(await status("DELETE", "/vault/others", at(1, { key: "b".repeat(64) })), 403);
  assert.equal((await (await call("DELETE", "/vault/others", at(1))).json()).devices, 1);
  assert.equal(await status("GET", "/vault/version", at(3)), 423); // sent away
  assert.equal(await status("PUT", "/vault", at(3, { body: parcel(60), version: 1 })), 423);
  assert.equal(await status("GET", "/vault", at(3, { enter: true })), 200);
  assert.equal((await (await call("GET", "/vault/version", at(1))).json()).devices, 2);

  assert.equal(await status("DELETE", "/vault", { key: "b".repeat(64) }), 403);
  assert.equal(await status("DELETE", "/vault"), 200);
  assert.equal(await taken("احمد"), false);
  console.log("accounts: all good");
} finally {
  await mf.dispose();
}
