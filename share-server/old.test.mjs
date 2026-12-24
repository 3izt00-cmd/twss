import assert from "node:assert/strict";
import { isTooOld } from "./worker.js";

const from = (agent, path = "/vault", app) =>
  new Request("https://server.test" + path, { headers: { "User-Agent": agent, ...(app ? { "X-App": app } : {}) } });
const cut = { beta: 46, pc: 199 };

for (const agent of ["Nuvio/1.1.0-beta.39", "Nuvio/1.1.0-beta.44", "okhttp/5.0.0"]) {
  assert.equal(isTooOld(from(agent)), false, "nothing is refused until the numbers are raised");
  assert.equal(isTooOld(from(agent), cut), true, agent);
}
assert.equal(isTooOld(from("Nuvio/1.1.0-beta.46"), cut), false);
assert.equal(isTooOld(from("Nuvio/1.1.0-beta.100"), cut), false);
assert.equal(isTooOld(from("okhttp/5.0.0", "/vault", "pc-199"), cut), false);
assert.equal(isTooOld(from("okhttp/5.0.0", "/vault", "pc-198"), cut), true);
assert.equal(isTooOld(from("okhttp/5.0.0", "/addon/ar/catalog/movie/top.json"), cut), true);
assert.equal(isTooOld(from("okhttp/5.0.0", "/addon/art/poster.jpg"), cut), false, "a picture");
assert.equal(isTooOld(from("Mozilla/5.0 (SMART-TV; Linux; Tizen 6.5)"), cut), false, "Samsung");
assert.equal(isTooOld(from("Mozilla/5.0 (Web0S; Linux/SmartTV)"), cut), false, "LG");
console.log("old versions: all good");
