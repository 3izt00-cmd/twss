// The TWSS account on a TV: the same name and password as on the phone. The server only holds a
// locked parcel; the key is made here and the password goes nowhere.
import { LocalStore } from "../core/storage/localStore.js";
import { ProfileManager } from "../core/profile/profileManager.js";
import { CollectionsStore } from "../data/local/collectionsStore.js";
import { HomeCatalogStore } from "../data/local/homeCatalogStore.js";
import { WatchProgressStore } from "../data/local/watchProgressStore.js";
import { WatchedItemsStore } from "../data/local/watchedItemsStore.js";
import { SavedLibraryStore } from "../data/local/savedLibraryStore.js";
import { TmdbSettingsStore } from "../data/local/tmdbSettingsStore.js";
import { MdbListSettingsStore } from "../data/local/mdbListSettingsStore.js";
import { PlayerSettingsStore } from "../data/local/playerSettingsStore.js";
import { DebridSettingsStore } from "../data/local/debridSettingsStore.js";
import { clearAccountLocalData } from "../core/auth/accountLocalDataReset.js";
import { addonRepository } from "../data/repository/addonRepository.js";
import {
  base64ToBytes,
  bytesToBase64,
  fromUtf8,
  hexToBytes,
  open,
  randomBytes,
  seal,
  sha256Hex,
  utf8
} from "./vaultCrypto.js";
import * as parcel from "./parcelMapping.js";

const RECORD_KEY = "twssAccount";
const MARKS_KEY = "twssMarks";
const CODE_KEY = "twssCode";
const ROUNDS = 20000;
const LOOK_EVERY_MS = 60000;
const CATCH_UP_MS = 5000;
const PASSWORD_MIN = 8;

const env = globalThis.__NUVIO_ENV__ || {};
export const SERVER = String(
  env.TWSS_SERVER_URL || "https://twss-share.f6j2b4msvy.workers.dev"
).replace(/\/+$/, "");

let keeping = null;
let turn = Promise.resolve();

/** Saving, opening and leaving never overlap. */
function inTurn(work) {
  const next = turn.then(work, work);
  turn = next.catch(() => {});
  return next;
}

class Problem extends Error {
  constructor(kind) {
    super(kind);
    this.kind = kind;
  }
}

function problemOf(status) {
  if (status === 403) return new Problem("wrong");
  if (status === 409) return new Problem("taken");
  if (status === 423) return new Problem("devices");
  if (status === 429) return new Problem("tries");
  if (status === 507) return new Problem("full");
  return new Problem("connection");
}

/** By XMLHttpRequest: the oldest TVs' fetch cannot be stopped. */
function ask(method, path, me, more) {
  const { body = null, version = null, entering = false, timeout = 20000 } = more || {};
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open(method, SERVER + path, true);
    request.timeout = timeout;
    request.setRequestHeader("Accept", "application/json");
    if (body) request.setRequestHeader("Content-Type", "text/plain");
    if (me) {
      request.setRequestHeader("X-Name", encodeURIComponent(me.folded));
      request.setRequestHeader("X-Key", me.key);
      if (me.device) request.setRequestHeader("X-Device", me.device);
    }
    if (version !== null) request.setRequestHeader("X-Version", String(version));
    if (entering) request.setRequestHeader("X-Enter", "1");
    request.onload = () => {
      let answer = null;
      try {
        answer = JSON.parse(request.responseText);
      } catch (_) {
        // Answers without a body are fine for some questions.
      }
      resolve({ status: request.status, answer });
    };
    request.onerror = () => reject(new Problem("connection"));
    request.ontimeout = () => reject(new Problem("connection"));
    request.send(body);
  });
}

function newDevice() {
  let hex = "";
  const bytes = randomBytes(16);
  for (let i = 0; i < 16; i += 1) hex += ("0" + bytes[i].toString(16)).slice(-2);
  return hex.slice(0, 8) + "-" + hex.slice(8, 20) + "-" + hex.slice(20);
}

/** The digest is made many times over; the page gets to breathe in between. */
function keysOf(folded, password) {
  return new Promise((resolve) => {
    let key = `account:${folded}:${parcel.tidyPassword(password)}`;
    let done = 0;
    const step = () => {
      const until = Math.min(ROUNDS, done + 1000);
      for (; done < until; done += 1) key = sha256Hex(key);
      if (done < ROUNDS) setTimeout(step, 0);
      else resolve({ key: sha256Hex(`enter:${key}`), seal: sha256Hex(`lock:${key}`) });
    };
    step();
  });
}

function lock(me, contents) {
  return bytesToBase64(seal(hexToBytes(me.seal), randomBytes(12), utf8(JSON.stringify(contents))));
}

async function fetchParcel(me, entering = false) {
  const { status, answer } = await ask("GET", "/vault", me, { entering, timeout: 40000 });
  if (status !== 200) throw problemOf(status);
  const plain = open(hexToBytes(me.seal), base64ToBytes(answer.parcel));
  if (!plain) throw new Problem("wrong");
  const contents = JSON.parse(fromUtf8(plain));
  contents.entries = contents.entries || {};
  return { version: answer.version, contents };
}

function hereOf(id) {
  return {
    progress: WatchProgressStore.listForProfile(id),
    watched: WatchedItemsStore.listForProfile(id),
    library: SavedLibraryStore.listForProfile(id)
  };
}

function envelope(profiles) {
  return { __profileScoped: true, version: 1, profiles };
}

async function putInPlace(entries) {
  const profiles = parcel.profilesOf(entries);
  await ProfileManager.replaceProfiles(profiles);
  await CollectionsStore.hydrate();
  const urls = {};
  const states = {};
  const marks = {};
  profiles.forEach(({ id }) => {
    const addons = parcel.addonsOf(entries, id);
    if (addons.urls) urls[id] = addons.urls;
    states[id] = addons.states;
    const quiet = { silentSync: true };
    const rows = parcel.collectionsOf(entries, id);
    if (rows) CollectionsStore.replaceForProfile(id, rows, quiet);
    const order = parcel.homeOrderOf(entries, id);
    if (order) HomeCatalogStore.setForProfile(id, order, quiet);
    WatchProgressStore.replaceForProfile(id, parcel.progressOf(entries, id));
    WatchedItemsStore.replaceForProfile(id, parcel.watchedOf(entries, id));
    LocalStore.set(
      "savedLibraryItems",
      SavedLibraryStore.listAll()
        .filter((it) => String(it.profileId || "1") !== id)
        .concat(parcel.libraryOf(entries, id).map((it) => Object.assign({ profileId: id }, it)))
    );
    const settings = parcel.settingsOf(entries, id);
    [
      [TmdbSettingsStore, settings.tmdb],
      [MdbListSettingsStore, settings.mdblist],
      [PlayerSettingsStore, settings.player],
      [DebridSettingsStore, settings.debrid]
    ].forEach(([store, partial]) => {
      if (Object.keys(partial).length)
        store.replaceForProfile(id, Object.assign({}, store.getForProfile(id), partial), quiet);
    });
    marks[id] = parcel.markOf(hereOf(id));
  });
  LocalStore.set("installedAddonUrls", envelope(urls));
  LocalStore.set("installedAddonEnabledStates", envelope(states));
  LocalStore.set(MARKS_KEY, marks);
  addonRepository.invalidateInstalledAddonsCache();
}

function remember(me, version) {
  LocalStore.set(RECORD_KEY, Object.assign({}, me, { version }));
}

async function save() {
  const me = TwssAccount.record();
  if (!me) return;
  const marks = LocalStore.get(MARKS_KEY, {}) || {};
  const ids = (await ProfileManager.getProfiles()).map((it) => String(it.id));
  const now = {};
  ids.forEach((id) => (now[id] = parcel.markOf(hereOf(id))));
  if (JSON.stringify(ids.map((id) => now[id])) === JSON.stringify(ids.map((id) => marks[id]))) return;
  for (let tries = 0; tries < 3; tries += 1) {
    const { version, contents } = await fetchParcel(me);
    let changed = false;
    ids.forEach((id) => {
      if (parcel.writeBack(contents.entries, id, hereOf(id), marks[id] || {})) changed = true;
    });
    if (changed) {
      const { status, answer } = await ask("PUT", "/vault", me, {
        body: lock(me, contents),
        version,
        timeout: 40000
      });
      if (status === 409) continue;
      if (status !== 200) throw problemOf(status);
      // Another device may have changed something else too: then the next start still brings it in.
      if (version === me.version) remember(me, answer.version);
    }
    LocalStore.set(MARKS_KEY, now);
    return;
  }
}

function keepSaved() {
  if (keeping) return;
  keeping = setInterval(() => void TwssAccount.saveSoon(), LOOK_EVERY_MS);
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) void TwssAccount.saveSoon();
  });
}

/** What everybody has: the lists of the app's own addon and their rows, once for each profile. */
async function settleIn(more) {
  const language = /^ar/i.test(String(navigator.language || "")) ? "ar" : "en";
  const base = `${SERVER}/addon/${language}`;
  const urls = [base, "https://opensubtitles-v3.strem.io"].concat(more || []);
  LocalStore.set("installedAddonUrls", envelope({ 1: urls }));
  LocalStore.set("installedAddonEnabledStates", envelope({}));
  addonRepository.invalidateInstalledAddonsCache();
  await CollectionsStore.hydrate();
  try {
    const answer = await (await fetch(`${base}/collections.json?v=3`)).json();
    const rows = Array.isArray(answer) ? answer : answer.collections || [];
    CollectionsStore.replaceForProfile("1", rows, { silentSync: true });
  } catch (error) {
    console.warn("The ready rows did not come", error);
  }
}

export const TwssAccount = {
  /** Whether somebody already goes by this name; null when it cannot be asked or cannot be a name. */
  async isTaken(name) {
    const folded = parcel.foldAccountName(name);
    if (!folded) return null;
    try {
      const { status, answer } = await ask("GET", "/vault/names/" + encodeURIComponent(folded), null);
      return status === 200 && answer ? Boolean(answer.taken) : null;
    } catch (_) {
      return null;
    }
  },

  record() {
    return LocalStore.get(RECORD_KEY, null);
  },

  passwordMin: PASSWORD_MIN,

  async enter(name, password) {
    const folded = parcel.foldAccountName(name);
    if (!folded) throw new Problem("wrong");
    const me = Object.assign({ name, folded, device: newDevice() }, await keysOf(folded, password));
    const { version, contents } = await fetchParcel(me, true);
    me.name = contents.name || name;
    me.user = contents.user;
    // Nothing of whoever used this TV before stays in between.
    clearAccountLocalData();
    await CollectionsStore.clearAll();
    await putInPlace(contents.entries);
    LocalStore.remove(CODE_KEY);
    remember(me, version);
    keepSaved();
  },

  /** Makes an account out of what is here, which is what everybody starts with. */
  async create(name, password) {
    const folded = parcel.foldAccountName(name);
    if (!folded) throw new Problem("name");
    if (parcel.tidyPassword(password).length < PASSWORD_MIN) throw new Problem("short");
    const me = Object.assign({ name: name.trim(), folded, device: newDevice() }, await keysOf(folded, password));
    const taken = await ask("GET", `/vault/names/${encodeURIComponent(folded)}`);
    if (taken.answer && taken.answer.taken) throw new Problem("taken");
    const id = newDevice().replace(/-/g, "");
    me.user = [id.slice(0, 8), id.slice(8, 12), "4" + id.slice(13, 16), "8" + id.slice(17, 20), id.slice(20)].join("-");
    // Left empty: a phone that opens it gives itself the ready rows, as with any new account.
    const { status, answer } = await ask("POST", "/vault", me, {
      body: lock(me, { name: me.name, user: me.user, entries: {} })
    });
    if (status !== 200) throw problemOf(status);
    await settleIn();
    remember(me, answer.version);
    LocalStore.set(MARKS_KEY, { 1: parcel.markOf(hereOf("1")) });
    keepSaved();
  },

  async withCode(code) {
    const tidy = String(code || "").trim();
    if (!tidy) throw new Problem("code");
    const { status, answer } = await ask("GET", `/g/${encodeURIComponent(tidy)}`);
    if (status !== 200) throw new Problem(status === 404 || status === 400 ? "code" : "connection");
    await settleIn((answer.addons || []).map((url) => url.replace(/\/manifest\.json$/i, "")));
    LocalStore.set(CODE_KEY, tidy);
  },

  async asGuest() {
    await settleIn();
  },

  /** Before anything is shown: what a phone saved since comes first. Never holds the app back for long. */
  async catchUp() {
    const me = this.record();
    if (!me) return;
    const work = inTurn(async () => {
      const { status, answer } = await ask("GET", "/vault/version", me, { timeout: CATCH_UP_MS });
      if (status === 403 || status === 423) {
        // Opened on another device in its place: what is here stays, and the door says why.
        LocalStore.remove(RECORD_KEY);
        LocalStore.set("skipAuthQrGate", false);
        return;
      }
      if (status !== 200) return;
      await save();
      const mine = this.record();
      if (!mine || answer.version === mine.version) return;
      const { version, contents } = await fetchParcel(mine);
      await putInPlace(contents.entries);
      remember(mine, version);
    }).catch((error) => console.warn("The account could not be reached", error));
    await Promise.race([work, new Promise((resolve) => setTimeout(resolve, CATCH_UP_MS * 2))]);
    if (this.record()) keepSaved();
  },

  saveSoon() {
    return inTurn(save).catch((error) => console.warn("The account was not saved", error));
  },

  /** Saves, and only then leaves. */
  async signOut() {
    const me = this.record();
    if (me) {
      await inTurn(save);
      await ask("DELETE", "/vault/device", me).catch(() => {});
    }
    clearInterval(keeping);
    keeping = null;
    [RECORD_KEY, MARKS_KEY, CODE_KEY].forEach((key) => LocalStore.remove(key));
  }
};
