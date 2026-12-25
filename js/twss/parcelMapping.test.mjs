import assert from "node:assert/strict";
import test from "node:test";
import * as parcel from "./parcelMapping.js";

const film = (id, at, more = {}) => ({ contentType: "movie", parentMetaId: id, parentMetaType: "movie", videoId: id, title: id, lastPositionMs: 1000, durationMs: 9000, lastUpdatedEpochMs: at, isCompleted: false, ...more });
const entriesOf = (list) => ({
  watch_progress_payload_1: JSON.stringify({ entries: list, deltaCursorEventId: 7 }),
  something_new: "kept"
});

test("names fold as on the phone", () => {
  assert.equal(parcel.foldAccountName(" أحمـَد١٢ "), "احمد12");
  assert.equal(parcel.foldAccountName("Sara_9"), "sara_9");
  assert.equal(parcel.foldAccountName("ab"), null);
  assert.equal(parcel.foldAccountName("a b c"), null);
  assert.equal(parcel.tidyPassword(" ١٢٣abc۴ "), "123abc4");
});

test("nothing changed here means nothing is written", () => {
  const entries = entriesOf([film("a", 5), film("b", 4)]);
  const before = JSON.stringify(entries);
  const here = { progress: parcel.progressOf(entries, 1), watched: [], library: [] };
  assert.equal(parcel.writeBack(entries, 1, here, parcel.markOf(here)), false);
  assert.equal(JSON.stringify(entries), before);
});

test("what was watched on the TV goes in, what a phone did later stays", () => {
  const entries = entriesOf([film("a", 5, { providerName: "x" }), film("b", 40)]);
  const known = { progress: { "a||": 5, "b||": 4 }, watched: {}, library: {} };
  const here = {
    progress: [
      { contentId: "a", positionMs: 5000, durationMs: 9000, updatedAt: 50 },
      { contentId: "b", positionMs: 1, durationMs: 9000, updatedAt: 9 },
      { contentId: "c", contentType: "series", season: 1, episode: 2, videoId: "c:1:2", title: "C", positionMs: 8900, durationMs: 9000, updatedAt: 60 }
    ],
    watched: [{ contentId: "c", contentType: "series", season: 1, episode: 2, title: "C", watchedAt: 60 }],
    library: [{ contentId: "d", title: "D", updatedAt: 70 }]
  };
  assert.equal(parcel.writeBack(entries, 1, here, known), true);
  const kept = JSON.parse(entries.watch_progress_payload_1);
  const by = Object.fromEntries(kept.entries.map((it) => [it.parentMetaId, it]));
  assert.equal(by.a.lastPositionMs, 5000);
  assert.equal(by.a.providerName, "x");
  assert.equal(by.b.lastUpdatedEpochMs, 40);
  assert.equal(by.c.isCompleted, true);
  assert.equal(by.c.seasonNumber, 1);
  assert.equal(kept.deltaCursorEventId, 7);
  assert.equal(entries.something_new, "kept");
  assert.equal(JSON.parse(entries.watched_payload_1).items[0].markedAtEpochMs, 60);
  assert.equal(JSON.parse(entries.library_payload_1).items[0].name, "D");
});

test("one taken off here goes, a lost copy does not empty the account", () => {
  const list = Array.from({ length: 40 }, (_, i) => film("f" + i, i + 1));
  let entries = entriesOf(list);
  const here = parcel.progressOf(entries, 1);
  const known = parcel.markOf({ progress: here, watched: [], library: [] });
  parcel.writeBack(entries, 1, { progress: here.slice(1), watched: [], library: [] }, known);
  assert.equal(JSON.parse(entries.watch_progress_payload_1).entries.length, 39);
  entries = entriesOf(list);
  assert.equal(parcel.writeBack(entries, 1, { progress: [], watched: [], library: [] }, known), false);
  assert.equal(JSON.parse(entries.watch_progress_payload_1).entries.length, 40);
});
