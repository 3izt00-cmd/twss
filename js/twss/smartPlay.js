// Picks the source by itself: the clearest one that this connection carries and this TV plays. The
// same rules as in our Android app (features/streams/SmartPlay.kt).
import { allowedByPerson, factsOf } from "./arrange.js";
import { SERVER } from "./server.js";

const KEEP_FOR_MS = 10 * 60 * 1000;
const LIMIT_MS = 5000;
const SMALL = 256 * 1024;
const LARGE = 4 * 1024 * 1024;
const ORDINARY_MBPS = 15;
const HEADROOM = 1.5;
const GIB = 1024 * 1024 * 1024;

export const SMART_WAIT_SECONDS = 5;

let measured = 0;
let trust = 1;
let measuredAt = 0;
let running = null;

const mbps = (bytes, ms) => (bytes * 8) / 1000 / Math.max(1, ms);

/** Milliseconds; 0 when it took too long, below zero when it failed. */
function time(bytes, limit) {
  return new Promise((resolve) => {
    const request = new XMLHttpRequest();
    const start = Date.now();
    request.open("GET", `${SERVER}/speed/${bytes}`);
    request.responseType = "arraybuffer";
    request.timeout = limit;
    request.onload = () => resolve(request.status === 200 && request.response && request.response.byteLength >= bytes ? Math.max(1, Date.now() - start) : -1);
    request.onerror = () => resolve(-1);
    request.ontimeout = () => resolve(0);
    request.send();
  });
}

async function measureNow() {
  // Opens the line, then sees how long an answer takes before anything comes with it.
  const opened = await time(1, LIMIT_MS);
  if (opened <= 0) return opened < 0 ? 0 : 1;
  const delay = Math.max(0, await time(1, LIMIT_MS));
  const whole = await time(SMALL, LIMIT_MS);
  if (whole <= 0) return whole < 0 ? 0 : 1;
  const first = Math.max(1, whole - delay);
  // As much as should take about a second, so a slow line is not kept busy by this.
  const size = Math.min(LARGE, Math.floor((SMALL * 1000) / first));
  if (size < 2 * SMALL) return mbps(SMALL, first);
  const took = await time(size, LIMIT_MS - 1000);
  if (took < 0) return 0;
  return took ? mbps(size, Math.max(1, took - delay)) : mbps(size, LIMIT_MS - 1000) * 0.6;
}

/** Takes a few seconds at most, and nothing when it was done a moment ago. */
export function measureSpeed() {
  if (measuredAt && Date.now() - measuredAt < KEEP_FOR_MS) return Promise.resolve();
  if (!running) {
    running = measureNow()
      .catch(() => 0)
      .then((found) => {
        running = null;
        if (!found) return;
        measured = found;
        measuredAt = Date.now();
        trust = 1;
      });
  }
  return running;
}

/** A film that stops to wait says more about the connection than any measurement. */
export function filmHadToWait() {
  trust = Math.max(0.25, trust * 0.7);
}

const typePlays = (type) => {
  try {
    return Boolean(globalThis.MediaSource && MediaSource.isTypeSupported(type));
  } catch (_) {
    return false;
  }
};

let known = null;
/** What this TV plays. Its browser answers for the size of the picture too, where it knows. */
export function tvStrength() {
  if (known) return known;
  let isUhd = null;
  try {
    isUhd = globalThis.webapis.productinfo.isUdPanelSupported();
  } catch (_) {
    // Not a Samsung.
  }
  const vp9 = 'video/webm; codecs="vp9"';
  if (isUhd === null && typePlays(vp9)) {
    const knowsSizes = !typePlays(`${vp9}; width=9999; height=9999`);
    if (knowsSizes) isUhd = typePlays(`${vp9}; width=3840; height=2160`);
  }
  known = { isUhd: isUhd !== false, playsAv1: typePlays('video/mp4; codecs="av01.0.08M.08"') };
  return known;
}

function neededMbps(facts, isEpisode) {
  const isSeason = isEpisode && facts.bytes / GIB > 25;
  if (facts.bytes && !isSeason) return (facts.bytes * 8) / 1e6 / ((isEpisode ? 45 : 115) * 60);
  return { uhd: 25, fhd: 8, hd: 4, sd: 2 }[facts.clarity] || 8;
}

/** The first is the one to play, the rest are what to try after it. */
export function smartOrder(streams, { isEpisode = false, speed = measured * trust, tv = tvStrength() } = {}) {
  const budget = (speed || ORDINARY_MBPS) / HEADROOM;
  // 4K once the line is known to carry it.
  const clarities = tv.isUhd && speed ? ["uhd", "fhd", "hd", "sd"] : ["fhd", tv.isUhd ? "uhd" : "hd", tv.isUhd ? "hd" : "sd", tv.isUhd ? "sd" : "uhd"];
  const place = (list, value) => (list.indexOf(value) < 0 ? list.length : list.indexOf(value));
  return streams
    .map((stream, index) => {
      const facts = factsOf(stream);
      const needs = neededMbps(facts, isEpisode);
      const fits = needs <= budget;
      const plays = (tv.isUhd || facts.height < 2160) && (tv.playsAv1 || !facts.isAv1);
      const rank = [
        !allowedByPerson(stream), facts.isPoor, !facts.isInstant, !plays, !fits, fits ? 0 : needs,
        place(clarities, facts.clarity), place(["arabic", "inside"], facts.subtitles), facts.quality,
        Math.abs(needs - Math.min(budget, facts.clarity === "uhd" ? 25 : 6)), index
      ].map(Number);
      return { stream, rank };
    })
    .sort((a, b) => {
      const at = a.rank.findIndex((value, i) => value !== b.rank[i]);
      return at < 0 ? 0 : a.rank[at] - b.rank[at];
    })
    .map((it) => it.stream);
}
