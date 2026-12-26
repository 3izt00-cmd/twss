import assert from "node:assert/strict";
import test from "node:test";

globalThis.localStorage = { getItem: () => null, setItem() {}, removeItem() {} };
globalThis.document = globalThis.document || { createElement: () => ({ style: {} }), addEventListener() {} };
const { smartOrder } = await import("./smartPlay.js");
const { selectAutoPlayStream } = await import("../core/streams/streamAutoPlaySelector.js");

const all = ["2160p HEVC WEB-DL 18 GB", "1080p WEB-DL x264 4 GB", "720p WEB-DL x264 1.2 GB", "480p WEB-DL x264 0.6 GB", "2160p AV1 WEB-DL 9 GB", "1080p HDCAM 2 GB"].map((name, id) => ({
  id, name: `Film ${name}`, addonName: "Test", url: `https://example.com/${id}.mkv`
}));
const uhd = { isUhd: true, playsAv1: false };
const pick = (speed, tv = uhd) => smartOrder(all.slice().reverse(), { speed, tv })[0].id;

test("the clearest that the line carries and the TV plays", () => {
  assert.equal(pick(100), 0);
  assert.equal(pick(15), 1);
  assert.equal(pick(0), 1); // not known
  assert.equal(pick(4), 2);
  assert.equal(pick(1.2), 3);
  assert.equal(pick(0.3), 3);
  assert.equal(pick(500, { isUhd: false, playsAv1: true }), 1);
});

test("the choice goes through the same gate as the others", () => {
  assert.equal(selectAutoPlayStream(all.slice().reverse(), { mode: "SMART" }).id, 1);
  assert.equal(selectAutoPlayStream(all, { mode: "MANUAL" }), null);
});
