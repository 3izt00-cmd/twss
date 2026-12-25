// What stands on the picture while watching: the way back, the title and the lock on top, back ten,
// play and on ten in the middle, the line of time, and worded pills at the foot. As on Android.
import { I18n } from "../i18n/index.js";
import { SERVER } from "./account.js";

const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));
const say = (english, arabic) => (isArabic() ? arabic : english);

const PLAY = '<svg viewBox="0 0 56 58" aria-hidden="true"><path d="M8 8v42l41-21z" fill="#fff" stroke="#fff" stroke-width="13" stroke-linejoin="round"/></svg>';
const PAUSE = '<svg viewBox="0 0 56 58" aria-hidden="true"><path d="M15 7v44M41 7v44" stroke="#fff" stroke-width="13" stroke-linecap="round"/></svg>';
const FITS = {
  ORIGINAL: ["Fit", "ملاءمة"],
  FIT: ["Fit", "ملاءمة"],
  FILL: ["Fill", "ملء"],
  ZOOM: ["Zoom", "تكبير"]
};
const GROUPS = [["back", "lock"], ["seekBack", "playPause", "seekForward"]];

const glyph = (name) => `<span class="material-icons" aria-hidden="true">${name}</span>`;
const pill = (action, label, isAccent = false) => ({ action, label, place: "pill", isAccent });

/** Play comes first: it is where the remote starts. */
export function playerControls(screen, { isPaused, next, chapters, episodes, hasParty, speeds, speed, aspects, canSwitch }) {
  const above = [
    { action: "playPause", html: isPaused ? PLAY : PAUSE, title: isPaused ? say("Play", "تشغيل") : say("Pause", "إيقاف"), place: "play" },
    { action: "seekBack", html: glyph("replay_10"), title: say("Back 10 seconds", "رجوع 10 ثواني"), place: "before" },
    { action: "seekForward", html: glyph("forward_10"), title: say("Forward 10 seconds", "تقديم 10 ثواني"), place: "after" },
    { action: "back", html: `<span class="material-icons icon-directional" aria-hidden="true">arrow_back</span>`, title: say("Back", "رجوع"), place: "back" },
    { action: "lock", html: glyph("lock"), title: say("Lock", "قفل"), place: "lock" }
  ];
  if (!screen.moreActionsVisible) {
    return [
      ...above,
      pill("subtitleDialog", say("Subtitles", "الترجمات")),
      pill("audioTrack", say("Audio", "الصوت")),
      episodes ? pill("episodes", say("Episodes", "الحلقات")) : pill("source", say("Sources", "المصادر")),
      ...(screen.isLivePlayback?.() ? [] : [pill("skipScene", say("Skip a scene", "تخطي لقطة"))]),
      { action: "space", place: "space" },
      ...(next ? [pill("playNextEpisode", say("Next episode", "الحلقة التالية"), true)] : []),
      pill("more", say("More", "المزيد"))
    ];
  }
  const fit = FITS[String(aspects?.[screen.aspectModeIndex]?.id || "ORIGINAL").toUpperCase()];
  return [
    ...above,
    ...(chapters ? [pill("chapters", say("Chapters", "الفصول"))] : []),
    ...(episodes ? [pill("source", say("Sources", "المصادر"))] : []),
    ...(speeds > 1 ? [pill("speed", `${say("Playback speed", "سرعة التشغيل")} ${Number(speed)}x`)] : []),
    ...((aspects?.length ?? 2) < 2 ? [] : [pill("aspect", fit ? say(fit[0], fit[1]) : String(aspects[screen.aspectModeIndex]?.label || say("Fit", "ملاءمة")))]),
    pill("streamInfo", say("Stream info", "معلومات المصدر")),
    ...(hasParty ? [pill("party", say("Watch party", "نشوف سوا"))] : []),
    ...(canSwitch ? [pill("switchEngine", say("Switch player engine", "تبديل محرك المشغل"))] : []),
    { action: "space", place: "space" },
    pill("backFromMore", say("Back", "رجوع"))
  ].filter(Boolean);
}

const escapeHtml = (value) => String(value == null ? "" : value).replace(/[&<>"]/g, (it) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[it]);

/** The three in the middle keep their order whatever way the language is written. */
const SPOTS = { play: "left:909px;top:474px", before: "left:690px;top:486px", after: "left:1152px;top:486px" };

export function renderPlayerControl(control) {
  if (control.place === "space") return `<i class="player-control-btn twss-player-space" data-action="space"></i>`;
  const spot = SPOTS[control.place];
  return `<button class="player-control-btn twss-key focusable is-${control.place}${control.isAccent ? " is-accent" : ""}" data-action="${control.action}"${control.title ? ` title="${escapeHtml(control.title)}"` : ""}${spot ? ` dir="ltr" style="${spot}"` : ""}>${control.html || escapeHtml(control.label)}</button>`;
}

const clock = (text) => (/^\d:/.test(text) ? `0${text}` : text);

export function renderTimes(label, now, whole) {
  label.innerHTML = `<span style="left:39px">${clock(now)}</span><span style="right:39px">${clock(whole)}</span>`;
}

/** Answers an arrow while the buttons are in sight; false leaves it to the player. */
export function moveOnPlayer(screen, code) {
  const controls = screen.getControlDefinitions();
  const pills = controls.filter((it) => it.place === "pill").map((it) => it.action);
  const go = (action) => {
    const index = controls.findIndex((it) => it.action === action);
    if (index < 0) return;
    screen.stickyProgressFocus = false;
    screen.autoHideControlsAfterSeek = false;
    screen.controlFocusZone = "buttons";
    screen.controlFocusIndex = index;
    screen.syncControlFocusDom();
  };
  screen.resetControlsAutoHide();
  if (screen.controlFocusZone === "progress") {
    if (code === 38) go("playPause");
    else if (code === 40) go(pills[0]);
    else return false;
    return true;
  }
  const action = controls[screen.controlFocusIndex]?.action;
  const rows = [...GROUPS, pills];
  const row = Math.max(0, rows.findIndex((it) => it.indexOf(action) >= 0));
  const at = rows[row].indexOf(action);
  if (code === 37) go(rows[row][Math.max(0, at - 1)]);
  if (code === 39) go(rows[row][Math.min(rows[row].length - 1, at + 1)]);
  if (code === 38) {
    if (row === 2) {
      if (screen.isSeekBarAvailable()) screen.focusProgressBar();
      else go("playPause");
    } else if (row === 1) {
      go("back");
    }
  }
  if (code === 40) {
    if (row === 0) go("playPause");
    else if (row === 2) screen.setControlsVisible(false);
    else if (screen.isSeekBarAvailable()) screen.focusProgressBar();
    else go(pills[0]);
  }
  return true;
}

function jump(screen, seconds) {
  if (screen.isPartyControlLocked?.()) return;
  const whole = Number(screen.getPlaybackDisplayDurationSeconds() || 0);
  const to = Math.max(0, whole > 0 ? Math.min(whole - 1, seconds) : seconds);
  screen.seekPlaybackSeconds(to);
  screen.publishPartyPlayback?.({ positionMs: Math.round(to * 1000) });
}

const scenes = {};

function sceneList(titleId) {
  if (!titleId) return;
  if (scenes[titleId]) return;
  scenes[titleId] = [];
  const request = new XMLHttpRequest();
  request.open("GET", `${SERVER}/addon/en/scenes/${titleId}.json`, true);
  request.timeout = 15000;
  request.onload = () => {
    try {
      const times = JSON.parse(request.responseText).scenes || [];
      for (let i = 0; i + 1 < times.length; i += 2) scenes[titleId].push([times[i], times[i + 1]]);
    } catch (_) {
      // No list: every press then goes fifteen seconds on.
    }
  };
  request.send();
}

function titleOf(screen) {
  const params = screen.params || {};
  const id = [params.imdbId, params.imdb_id, params.itemId, params.videoId].map((it) => (String(it || "").match(/^tt\d+/) || [])[0]).find(Boolean);
  if (!id) return "";
  return params.season != null && params.episode != null ? `${id}:${params.season}:${params.episode}` : id;
}

/** Known scenes are asked for once the player opens, so the button knows where they end. */
export const askForScenes = (screen) => sceneList(titleOf(screen));

/** To the end of a scene somebody timed, else fifteen seconds with every press. */
function skipScene(screen) {
  const now = Number(screen.getPlaybackDisplayCurrentSeconds() || 0);
  const known = (scenes[titleOf(screen)] || []).find((it) => now >= it[0] - 8 && now < it[1]);
  jump(screen, known ? known[1] + 1 : now + 15);
}

function lock(screen) {
  screen.twssLocked = true;
  screen.setControlsVisible(false);
  showLock(screen);
}

function showLock(screen) {
  const root = screen.uiRefs?.root;
  if (!root) return;
  let button = root.querySelector(".twss-unlock");
  if (!button) {
    button = document.createElement("button");
    button.className = "twss-unlock";
    button.type = "button";
    button.innerHTML = glyph("lock_open") + `<span>${say("Unlock", "فك القفل")}</span>`;
    button.addEventListener("click", () => unlock(screen));
    root.appendChild(button);
  }
  clearTimeout(screen.twssLockTimer);
  screen.twssLockTimer = setTimeout(() => button.remove(), 3500);
}

function unlock(screen) {
  screen.twssLocked = false;
  clearTimeout(screen.twssLockTimer);
  screen.uiRefs?.root?.querySelector(".twss-unlock")?.remove();
  screen.setControlsVisible(true, { focus: true });
}

/** While locked, a first press shows the lock and OK on it opens it: nothing else is answered. */
export function answeredByLock(screen, event) {
  if (!screen.twssLocked) return false;
  event?.preventDefault?.();
  event?.stopPropagation?.();
  const isShown = Boolean(screen.uiRefs?.root?.querySelector(".twss-unlock"));
  if (isShown && Number(event?.keyCode) === 13 && !event.repeat) unlock(screen);
  else showLock(screen);
  return true;
}

export function pressPlayer(screen, action) {
  const now = Number(screen.getPlaybackDisplayCurrentSeconds?.() || 0);
  if (action === "seekBack") jump(screen, now - 10);
  else if (action === "seekForward") jump(screen, now + 10);
  else if (action === "skipScene") skipScene(screen);
  else if (action === "lock") lock(screen);
  else if (action === "back") screen.leaveByButton();
  else return false;
  screen.renderControlButtons();
  return true;
}
