// Between what the phone app keeps in its account and what this app keeps on the TV. Entries this
// app does not know are never touched, so nothing a phone saved is lost by signing in on a TV.

export function foldAccountName(typed) {
  let name = "";
  String(typed || "")
    .trim()
    .toLowerCase()
    .split("")
    .forEach((letter) => {
      if ("\u0622\u0623\u0625\u0671".indexOf(letter) >= 0) name += "\u0627";
      else if ("\u0649\u06CC".indexOf(letter) >= 0) name += "\u064A";
      else if (letter === "\u0629") name += "\u0647";
      else if (letter === "\u06A9") name += "\u0643";
      else if (isSilent(letter.charCodeAt(0))) return;
      else name += latinDigit(letter);
    });
  return /^[a-z0-9_\u0621\u0624\u0626-\u0628\u062A-\u063A\u0641-\u0648\u064A]{3,20}$/.test(name)
    ? name
    : null;
}

export function tidyPassword(typed) {
  return String(typed || "")
    .trim()
    .split("")
    .map(latinDigit)
    .join("");
}

/** Stretches, vowel marks and marks nobody sees. */
function isSilent(code) {
  return code === 0x640 || (code >= 0x64b && code <= 0x652) || (code >= 0x200b && code <= 0x200f);
}

function latinDigit(letter) {
  const code = letter.charCodeAt(0);
  if (code >= 0x660 && code <= 0x669) return String(code - 0x660);
  if (code >= 0x6f0 && code <= 0x6f9) return String(code - 0x6f0);
  return letter;
}

function parsed(text) {
  try {
    return text ? JSON.parse(text) : null;
  } catch (_) {
    return null;
  }
}

const lines = (text) =>
  String(text || "")
    .split("\n")
    .map((it) => it.trim())
    .filter(Boolean);
const bare = (url) => String(url).replace(/\/manifest\.json$/i, "");

export function profilesOf(entries) {
  const kept = parsed(entries.profile_payload);
  const list = ((kept && kept.profiles) || [])
    .map((it) => ({
      id: String(it.profile_index || 1),
      profileIndex: Number(it.profile_index || 1),
      name: it.name || "TWSS",
      avatarColorHex: it.avatar_color_hex || "#E8DCC4",
      avatarId: it.avatar_id || null,
      avatarUrl: it.avatar_url || null,
      isPrimary: Number(it.profile_index || 1) === 1,
      usesPrimaryAddons: Boolean(it.uses_primary_addons),
      usesPrimaryPlugins: Boolean(it.uses_primary_plugins)
    }))
    .filter((it) => it.profileIndex >= 1 && it.profileIndex <= 6);
  if (!list.some((it) => it.id === "1"))
    list.unshift({ id: "1", profileIndex: 1, name: "TWSS", avatarColorHex: "#E8DCC4", isPrimary: true });
  return list.sort((a, b) => a.profileIndex - b.profileIndex);
}

export function addonsOf(entries, id) {
  const states = {};
  lines(entries["installed_manifest_enabled_states_" + id]).forEach((line) => {
    const [url, on] = line.split("\t");
    states[bare(url)] = String(on || "true").trim().toLowerCase() !== "false";
  });
  const saved = entries["installed_manifest_urls_" + id];
  return { urls: saved === undefined ? null : lines(saved).map(bare), states };
}

export function collectionsOf(entries, id) {
  const kept = parsed(entries["collections_payload_" + id]);
  return Array.isArray(kept) ? kept : null;
}

export function homeOrderOf(entries, id) {
  const kept = parsed(entries["catalog_settings_payload_" + id]);
  if (!kept || !Array.isArray(kept.items)) return null;
  const items = kept.items.slice().sort((a, b) => (a.order || 0) - (b.order || 0));
  const customTitles = {};
  items.forEach((it) => {
    if (it.customTitle) customTitles[it.key] = it.customTitle;
  });
  return {
    order: items.map((it) => it.key),
    disabled: items.filter((it) => it.enabled === false).map((it) => it.key),
    customTitles
  };
}

export function progressOf(entries, id) {
  const kept = parsed(entries["watch_progress_payload_" + id]);
  return ((kept && kept.entries) || []).map((it) => ({
    contentId: it.parentMetaId,
    contentType: it.parentMetaType || it.contentType,
    videoId: it.videoId,
    season: it.seasonNumber,
    episode: it.episodeNumber,
    title: it.title,
    name: it.title,
    poster: it.poster || null,
    background: it.background || null,
    logo: it.logo || null,
    episodeTitle: it.episodeTitle || null,
    episodeThumbnail: it.episodeThumbnail || null,
    positionMs: it.isCompleted && it.durationMs ? it.durationMs : it.lastPositionMs,
    durationMs: it.durationMs,
    progressPercent: it.progressPercent == null ? undefined : it.progressPercent,
    updatedAt: it.lastUpdatedEpochMs
  }));
}

export function watchedOf(entries, id) {
  const kept = parsed(entries["watched_payload_" + id]);
  return ((kept && kept.items) || []).map((it) => ({
    contentId: it.id,
    contentType: it.type,
    videoId: it.videoId || null,
    title: it.name,
    season: it.season,
    episode: it.episode,
    watchedAt: it.markedAtEpochMs
  }));
}

const STATUS = {
  WATCHING: "watching",
  PLAN_TO_WATCH: "plantowatch",
  ON_HOLD: "hold",
  COMPLETED: "completed",
  DROPPED: "dropped"
};

export function libraryOf(entries, id) {
  const kept = parsed(entries["library_payload_" + id]);
  return ((kept && kept.items) || []).map((it) => ({
    contentId: it.id,
    contentType: it.type,
    title: it.name,
    name: it.name,
    poster: it.poster || null,
    background: it.banner || null,
    logo: it.logo || null,
    description: it.description || "",
    releaseInfo: it.releaseInfo || "",
    imdbRating: it.imdbRating || null,
    genres: it.genres || [],
    status: STATUS[it.status] || null,
    updatedAt: it.savedAtEpochMs
  }));
}

export function settingsOf(entries, id) {
  const read = (base) => {
    const own = entries[base + "_" + id];
    return own === undefined ? entries[base] : own;
  };
  const text = (base) => String(read(base) || "").trim();
  const put = (target, name, base) => {
    const value = read(base);
    if (value !== undefined) target[name] = value === "true";
  };
  const tmdb = {};
  put(tmdb, "enabled", "tmdb_enabled");
  if (text("tmdb_language")) tmdb.language = text("tmdb_language");
  const mdblist = {};
  put(mdblist, "enabled", "mdblist_enabled");
  put(mdblist, "showOnHero", "mdblist_show_on_hero");
  if (text("mdblist_api_key")) mdblist.apiKey = text("mdblist_api_key");
  if (text("mdblist_rating_order")) mdblist.ratingOrder = text("mdblist_rating_order");
  const player = {};
  const language = (name, base) => {
    if (text(base)) player[name] = text(base);
  };
  language("preferredAudioLanguage", "preferred_audio_language");
  language("secondaryPreferredAudioLanguage", "secondary_preferred_audio_language");
  language("subtitleLanguage", "preferred_subtitle_language");
  language("secondarySubtitleLanguage", "secondary_preferred_subtitle_language");
  const debrid = {};
  put(debrid, "enabled", "debrid_enabled");
  if (text("debrid_real_debrid_api_key")) debrid.realDebridApiKey = text("debrid_real_debrid_api_key");
  if (text("debrid_torbox_api_key")) debrid.torboxApiKey = text("debrid_torbox_api_key");
  if (text("debrid_premiumize_api_key")) debrid.premiumizeApiKey = text("debrid_premiumize_api_key");
  return { tmdb, mdblist, player, debrid };
}

// ---- back to the account ----

const progressKey = (it) => [it.parentMetaId, it.seasonNumber, it.episodeNumber].map((x) => (x == null ? "" : x)).join("|");
const progressKeyHere = (it) => [it.contentId, it.season, it.episode].map((x) => (x == null ? "" : x)).join("|");
const watchedKey = (it) => [it.id, it.season, it.episode].map((x) => (x == null ? "" : x)).join("|");

/**
 * Puts what changed on this TV into the list the account has. [known] holds what stood here at the
 * last meeting (key to time): only what is newer goes in, and only what was here and is gone goes out.
 */
export function mergedList(there, here, known, keyThere, keyHere, timeThere, timeHere, made) {
  const byKey = {};
  const order = [];
  there.forEach((it) => {
    const key = keyThere(it);
    if (!(key in byKey)) order.push(key);
    byKey[key] = it;
  });
  let changed = false;
  const present = {};
  here.forEach((it) => {
    const key = keyHere(it);
    present[key] = true;
    if (key in known && timeHere(it) <= known[key]) return;
    const old = byKey[key];
    if (old && timeThere(old) >= timeHere(it)) return;
    if (!old) order.unshift(key);
    byKey[key] = made(it, old || null);
    changed = true;
  });
  const gone = Object.keys(known).filter(
    (key) => !present[key] && byKey[key] && timeThere(byKey[key]) <= known[key]
  );
  // A TV short of room may lose its own copy. That is not somebody clearing a whole history.
  if (gone.length <= Math.max(5, Object.keys(known).length / 5)) {
    gone.forEach((key) => {
      delete byKey[key];
      changed = true;
    });
  }
  return { changed, list: order.filter((key) => byKey[key]).map((key) => byKey[key]) };
}

function put(entries, name, field, result) {
  if (!result.changed) return false;
  const kept = parsed(entries[name]) || {};
  kept[field] = result.list;
  entries[name] = JSON.stringify(kept);
  return true;
}

const listIn = (entries, name, field) => {
  const kept = parsed(entries[name]);
  return (kept && Array.isArray(kept[field]) && kept[field]) || [];
};

/** Changes [entries] in place; true when anything did change. */
export function writeBack(entries, id, here, known) {
  const progress = mergedList(
    listIn(entries, "watch_progress_payload_" + id, "entries"),
    here.progress,
    known.progress || {},
    progressKey,
    progressKeyHere,
    (it) => it.lastUpdatedEpochMs || 0,
    (it) => it.updatedAt || 0,
    (it, old) => {
      const isDone = it.durationMs > 0 && it.positionMs / it.durationMs >= 0.9;
      const type = it.contentType === "tv" ? "series" : it.contentType || "movie";
      const next = Object.assign({}, old, {
        contentType: (old && old.contentType) || type,
        parentMetaId: it.contentId,
        parentMetaType: (old && old.parentMetaType) || type,
        videoId: it.videoId || (old && old.videoId) || it.contentId,
        title: (old && old.title) || it.title || it.name || it.contentId,
        seasonNumber: it.season == null ? null : it.season,
        episodeNumber: it.episode == null ? null : it.episode,
        lastPositionMs: Math.round(it.positionMs || 0),
        durationMs: Math.round(it.durationMs || 0),
        lastUpdatedEpochMs: it.updatedAt,
        isCompleted: isDone,
        progressPercent: null
      });
      ["logo", "poster", "background", "episodeTitle", "episodeThumbnail"].forEach((name) => {
        if (!next[name] && it[name]) next[name] = it[name];
      });
      return next;
    }
  );
  const watched = mergedList(
    listIn(entries, "watched_payload_" + id, "items"),
    here.watched,
    known.watched || {},
    watchedKey,
    progressKeyHere,
    (it) => it.markedAtEpochMs || 0,
    (it) => it.watchedAt || 0,
    (it, old) =>
      Object.assign({}, old, {
        id: it.contentId,
        type: it.contentType === "tv" ? "series" : it.contentType || "movie",
        name: (old && old.name) || it.title || it.contentId,
        season: it.season == null ? null : it.season,
        episode: it.episode == null ? null : it.episode,
        videoId: it.videoId || (old && old.videoId) || null,
        markedAtEpochMs: it.watchedAt
      })
  );
  const library = mergedList(
    listIn(entries, "library_payload_" + id, "items"),
    here.library,
    known.library || {},
    (it) => it.id,
    (it) => it.contentId,
    (it) => it.savedAtEpochMs || 0,
    (it) => it.updatedAt || 0,
    (it, old) =>
      old || {
        id: it.contentId,
        type: it.contentType === "tv" ? "series" : it.contentType || "movie",
        name: it.title || it.name || it.contentId,
        poster: it.poster || null,
        banner: it.background || null,
        logo: it.logo || null,
        description: it.description || null,
        releaseInfo: it.releaseInfo ? String(it.releaseInfo) : null,
        genres: Array.isArray(it.genres) ? it.genres : [],
        savedAtEpochMs: it.updatedAt
      }
  );
  const a = put(entries, "watch_progress_payload_" + id, "entries", progress);
  const b = put(entries, "watched_payload_" + id, "items", watched);
  const c = put(entries, "library_payload_" + id, "items", library);
  return a || b || c;
}

/** What stands here now, to tell next time what changed since. */
export function markOf(here) {
  const mark = { progress: {}, watched: {}, library: {} };
  here.progress.forEach((it) => (mark.progress[progressKeyHere(it)] = it.updatedAt || 0));
  here.watched.forEach((it) => (mark.watched[progressKeyHere(it)] = it.watchedAt || 0));
  here.library.forEach((it) => (mark.library[it.contentId] = it.updatedAt || 0));
  return mark;
}
