// The best source on its own button, and the ways to sort and narrow down the others: the same
// rules as in our Android app (features/streams/StreamArrangement.kt).
import { I18n } from "../i18n/index.js";
import { Router } from "../ui/navigation/routerState.js";
import { TwssDialog } from "../ui/components/twssDialog.js";

const KEY = "twss.arrange";
const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));
const say = (pair) => pair[isArabic() ? 1 : 0];
const escapeHtml = (value) => String(value == null ? "" : value).replace(/[&<>"]/g, (it) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[it]);

const EMPTY = { sort: "best", clarity: [], picture: [], sound: [], subtitles: null, maxSizeGb: null, instantOnly: false, hidePoor: false };
const SORTS = [
  { id: "best", name: ["Best", "الأنسب"], hint: ["Starts at once, brings subtitles, clear and not too heavy.", "يشتغل على طول، ومعه ترجمته، وواضح وحجمه معقول."] },
  { id: "quality", name: ["Clearest", "الأوضح"], hint: ["4K first, then what is below it.", "4K أول، وبعده اللي أقل منه."] },
  { id: "smallest", name: ["Smallest", "الأخف"], hint: ["Uses the least data.", "ياكل بيانات أقل."] },
  { id: "largest", name: ["Largest", "الأثقل"], hint: ["The biggest file, usually the best picture.", "أكبر ملف، وغالبًا أحسن صورة."] },
  { id: "addons", name: ["By addon", "حسب الإضافة"], hint: ["Each addon’s sources together, as before.", "مصادر كل إضافة لحالها، مثل قبل."] }
];
const SECTIONS = [
  { key: "clarity", title: ["Clarity", "الوضوح"], items: [["uhd", ["4K", "4K"]], ["fhd", ["1080p", "1080p"]], ["hd", ["720p", "720p"]], ["sd", ["Lower", "أقل"]]] },
  { key: "picture", title: ["Picture", "الصورة"], items: [["dolby", ["Dolby Vision", "دولبي فيجن"]], ["hdr", ["HDR", "HDR"]], ["sdr", ["Normal", "عادية"]]] },
  { key: "sound", title: ["Sound", "الصوت"], items: [["atmos", ["Atmos", "أتموس"]], ["surround", ["Surround 5.1+", "محيطي 5.1"]], ["stereo", ["Stereo", "ستيريو"]]] }
];
const QUALITIES = [
  /remux/i, /blu-?ray|bdrip|brrip/i, /web-?dl/i, /web-?rip|\bweb\b/i, /\bhdrip/i, /\bhc\b|hd-rip/i, /dvd-?rip/i, /hdtv/i,
  /\b(?:hd)?cam(?:rip)?\b/i, /\b(?:hd-?)?ts\b|telesync/i, /\b(?:hd-?)?tc\b|telecine/i, /\bscr\b|screener/i
];
const CLARITY_ORDER = ["fhd", "uhd", "hd", "sd"];
const GIB = 1024 * 1024 * 1024;

let kept = null;
export function arrangement() {
  if (!kept) {
    try {
      kept = Object.assign({}, EMPTY, JSON.parse(localStorage.getItem(KEY) || "{}"));
    } catch (_) {
      kept = Object.assign({}, EMPTY);
    }
  }
  return kept;
}

function change(part) {
  kept = Object.assign({}, arrangement(), part);
  try {
    localStorage.setItem(KEY, JSON.stringify(kept));
  } catch (_) {
    // It then lasts until the app is closed.
  }
}

const countFilters = (it) => it.clarity.length + it.picture.length + it.sound.length + [it.subtitles, it.maxSizeGb, it.instantOnly, it.hidePoor].filter(Boolean).length;

const known = new WeakMap();
const NOT_WORD = "(?:^|[^a-zA-Z])";
const WORD_END = "(?![a-zA-Z])";
const burntIn = new RegExp(`${NOT_WORD}(?:kor|hc|hard|chi|chinese)[ ._-]?subs?${WORD_END}`, "gi");
const subtitleWord = new RegExp(`${NOT_WORD}(?:multi[ ._-]?|m|e|ar(?:abic)?[ ._-]?|dual[ ._-]?)?sub(?:s|bed|titles?)?${WORD_END}`, "i");
const arabicWithSubtitles = new RegExp(
  `${NOT_WORD}(?:arabic|ara?)[ ._-]?sub(?:s|bed|titles?)?${WORD_END}|(?:${NOT_WORD}sub(?:s|bed|titles?)?|\uD83D\uDCAC|\uD83D\uDCDD)[^\\n]{0,80}?(?:${NOT_WORD}(?:arabic|ara?)${WORD_END}|عربي|\uD83C\uDDF8\uD83C\uDDE6)`,
  "i"
);
const arabicWords = /مترجم|ترجم[^\n]{0,40}عربي|عربي[^\n]{0,20}ترجم/;

function subtitlesIn(text, attached) {
  if (attached.some((lang) => /^(?:ar$|ar-|ara)/i.test(String(lang).trim()))) return "arabic";
  const readable = text.replace(burntIn, " ");
  if (arabicWords.test(readable) || arabicWithSubtitles.test(readable)) return "arabic";
  return attached.length || subtitleWord.test(readable) || /\uD83D\uDCAC|\uD83D\uDCDD|ترجم/.test(readable) ? "inside" : null;
}

/** What a source says about itself; null where it does not say. */
export function factsOf(stream) {
  const before = known.get(stream);
  if (before) return before;
  const raw = stream.raw || stream;
  const hints = stream.behaviorHints || raw.behaviorHints || {};
  const text = [stream.name, stream.title, stream.description, hints.filename].filter(Boolean).join("\n");
  const height = /\b(?:2160p?|4k|uhd)\b/i.test(text) ? 2160 : Number((text.match(/\b(1440|1080|720|576|480|360)[pi]?\b/i) || [])[1] || 0);
  const size = text.match(/(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|GiB|MiB)\b/i);
  const scale = size ? { t: GIB * 1024, g: GIB, m: GIB / 1024 }[size[2][0].toLowerCase()] : 0;
  const quality = QUALITIES.findIndex((one) => one.test(text));
  const resolve = stream.clientResolve || raw.clientResolve || {};
  const facts = {
    height,
    clarity: !height ? null : height >= 2160 ? "uhd" : height >= 1080 ? "fhd" : height >= 720 ? "hd" : "sd",
    picture: /dolby.?vision|\bdv\b|\bdovi\b/i.test(text) ? "dolby" : /\bhdr(?:10)?\+?/i.test(text) ? "hdr" : "sdr",
    sound: /atmos/i.test(text) ? "atmos" : /\b[567][. ]1\b/.test(text) ? "surround" : /\b2[. ]0\b|stereo/i.test(text) ? "stereo" : null,
    isAv1: /\bav1\b/i.test(text),
    quality: quality < 0 ? QUALITIES.length : quality,
    isPoor: quality >= 8,
    bytes: Number(hints.videoSize) || (size ? Number(size[1].replace(",", ".")) * scale : 0),
    isInstant: Boolean(
      /^https?:/i.test(String(stream.url || raw.url || "")) || resolve.isCached || stream.isCached || stream.debridCacheStatus?.state === "CACHED" || stream.debridCacheStatus?.state === "cached"
    ),
    subtitles: subtitlesIn(text, (stream.subtitles || raw.subtitles || []).map((it) => it.lang || it.language || ""))
  };
  known.set(stream, facts);
  return facts;
}

const by = (...keys) => (a, b) => {
  const one = factsOf(a);
  const two = factsOf(b);
  for (let i = 0; i < keys.length; i += 1) {
    const difference = keys[i](one) - keys[i](two);
    if (difference) return difference;
  }
  return 0;
};
const place = (list, value) => (list.indexOf(value) < 0 ? list.length : list.indexOf(value));
const easiest = by(
  (it) => Number(it.isPoor), (it) => Number(!it.isInstant), (it) => place(["arabic", "inside"], it.subtitles), (it) => place(CLARITY_ORDER, it.clarity),
  (it) => Number(it.isAv1), (it) => it.quality, (it) => (it.bytes ? Math.abs(it.bytes / GIB - 4) : 1e9)
);
const finest = by((it) => Number(it.isPoor), (it) => -it.height, (it) => place(["dolby", "hdr", "sdr"], it.picture), (it) => it.quality, (it) => -it.bytes);
const smallest = by((it) => it.bytes || 1e18);
const largest = by((it) => -it.bytes);

/** Sorts keep the order things came in where nothing tells them apart, on the oldest TVs too. */
function sorted(streams, rule) {
  return streams
    .map((stream, index) => ({ stream, index }))
    .sort((a, b) => rule(a.stream, b.stream) || a.index - b.index)
    .map((it) => it.stream);
}

function allows(it, stream) {
  const facts = factsOf(stream);
  const passes = (list, value) => !list.length || list.indexOf(value) >= 0;
  return (
    passes(it.clarity, facts.clarity) && passes(it.picture, facts.picture) && passes(it.sound, facts.sound) &&
    (!it.subtitles || facts.subtitles === it.subtitles || (it.subtitles === "inside" && Boolean(facts.subtitles))) &&
    (!it.maxSizeGb || (facts.bytes > 0 && facts.bytes / GIB <= it.maxSizeGb)) &&
    (!it.instantOnly || facts.isInstant) && (!it.hidePoor || !facts.isPoor)
  );
}

export const allowedByPerson = (stream) => allows(arrangement(), stream);

export function arranged(streams) {
  const it = arrangement();
  const through = countFilters(it) ? streams.filter((stream) => allows(it, stream)) : streams;
  const rule = { best: easiest, quality: finest, smallest, largest }[it.sort];
  return rule ? sorted(through, rule) : through;
}

export const showsAddons = () => arrangement().sort === "addons";

function summary(facts) {
  const clarity = SECTIONS[0].items.find((item) => item[0] === facts.clarity);
  return [
    clarity && say(clarity[1]),
    facts.subtitles === "arabic" ? say(["Arabic subtitles", "ترجمة عربية"]) : facts.subtitles ? say(["Subtitles inside", "ترجمة مدمجة"]) : "",
    facts.isInstant && say(["Instant", "فوري"]),
    facts.bytes ? `${Math.round((facts.bytes / GIB) * 10) / 10} ${say(["GB", "قيقا"])}` : ""
  ].filter(Boolean).join(" · ");
}

/** What stands over the list: the best one, then how it is sorted and narrowed down. */
export function renderArrange(screen) {
  const shown = screen.getFilteredStreams();
  const it = arrangement();
  const count = countFilters(it);
  const all = screen.streams || [];
  if (!all.length) return "";
  const own = screen.addonFilter === "all" ? all : all.filter((stream) => stream.addonName === screen.addonFilter);
  const hidden = count ? own.filter((stream) => !allows(it, stream)).length : 0;
  const best = sorted(shown.filter((stream) => !stream.partyShared), easiest)[0];
  const sort = SORTS.find((one) => one.id === it.sort) || SORTS[0];
  return `
    ${best ? `<button type="button" class="twss-best focusable" data-bar="best" data-action="playStream" data-stream-id="${escapeHtml(best.id)}"><svg viewBox="0 0 21 23" aria-hidden="true"><path d="M0 0v23l21-11.5z" fill="#323b49"/></svg><b>${say(["Play the best one", "شغّل الأنسب"])}</b><span dir="auto">${escapeHtml(summary(factsOf(best)))}</span></button>` : ""}
    <div class="twss-arrange-chips">
      <button type="button" class="twss-arrange-chip focusable" data-bar="chip" data-action="twssArrange">${say(["Sorted: ", "الترتيب: "])}${say(sort.name)}</button>
      <button type="button" class="twss-arrange-chip focusable${count ? " is-picked" : ""}" data-bar="chip" data-action="twssArrange">${say(["Filter", "تصفية"])}${count ? ` (${count})` : ""}</button>
    </div>
    ${hidden ? `<p class="twss-arrange-hidden">${say(["Sources hidden by the filter: ", "مصادر مخفية بالتصفية: "])}${hidden}</p>` : ""}`;
}

export const nothingMatches = () => (countFilters(arrangement()) ? say(["No source matches your filter.", "ما فيه مصدر يطابق التصفية."]) : "");

function redraw(screen) {
  screen._filteredStreamsCache = null;
  screen.renderedMarkup = null;
  screen.listScrollTop = 0;
  screen.streamFocusDomCache = null;
  screen.requestRender({ delayMs: 0 });
}

/** The sheet itself: rows of choices that take effect as they are pressed. */
function openSheet(screen) {
  const page = document.createElement("div");
  page.className = "twss-sheet";
  let at = null;
  const rows = () => Array.from(page.querySelectorAll(".twss-sheet-row, .twss-sheet-end")).map((row) => Array.from(row.querySelectorAll("button")));
  const chip = (key, value, name, isPicked) => `<button type="button" class="twss-sheet-chip${isPicked ? " is-picked" : ""}" data-key="${key}" data-value="${value}">${escapeHtml(say(name))}</button>`;
  const section = (title, chips, hint) => `<h3>${say(title)}</h3><div class="twss-sheet-row">${chips}</div>${hint ? `<p>${escapeHtml(say(hint))}</p>` : ""}`;
  const draw = () => {
    const it = arrangement();
    const sort = SORTS.find((one) => one.id === it.sort) || SORTS[0];
    page.innerHTML =
      section(["Sort", "الترتيب"], SORTS.map((one) => chip("sort", one.id, one.name, one.id === it.sort)).join(""), sort.hint) +
      section(["Subtitles", "الترجمة"], chip("subtitles", "arabic", ["Arabic inside", "فيها عربي"], it.subtitles === "arabic") + chip("subtitles", "inside", ["Any inside", "فيها ترجمة مدمجة"], it.subtitles === "inside")) +
      SECTIONS.map((one) => section(one.title, one.items.map((item) => chip(one.key, item[0], item[1], it[one.key].indexOf(item[0]) >= 0)).join(""))).join("") +
      section(["File size", "حجم الملف"], [0, 2, 5, 10, 20].map((limit) => chip("maxSizeGb", limit, limit ? [`Under ${limit} GB`, `تحت ${limit} قيقا`] : ["Any", "أي حجم"], (it.maxSizeGb || 0) === limit)).join("")) +
      section(["Also", "وبعد"], chip("instantOnly", 1, ["Instant only", "الفوري بس"], it.instantOnly) + chip("hidePoor", 1, ["Hide cinema recordings", "اخفِ تصوير السينما"], it.hidePoor)) +
      `<div class="twss-sheet-end">${countFilters(it) || it.sort !== "best" ? `<button type="button" class="twss-sheet-chip" data-key="reset">${say(["Start over", "رجّعها"])}</button>` : ""}<button type="button" class="twss-sheet-done" data-key="done">${say(["Show the sources", "وريني المصادر"])}</button></div>`;
    move(at || [0, 0]);
  };
  const move = (to) => {
    const all = rows();
    const row = Math.max(0, Math.min(all.length - 1, to[0]));
    const column = Math.max(0, Math.min(all[row].length - 1, to[1]));
    at = [row, column];
    all.forEach((line) => line.forEach((node) => node.classList.toggle("focused", node === all[row][column])));
    const node = all[row][column];
    const top = node.offsetTop - page.offsetTop;
    if (row === 0) page.scrollTop = 0;
    else if (top + node.offsetHeight + 60 > page.scrollTop + page.clientHeight) page.scrollTop = top + node.offsetHeight + 60 - page.clientHeight;
    else if (top - 70 < page.scrollTop) page.scrollTop = top - 70;
  };
  const close = () => {
    screen.arrangeDialog?.destroy?.();
    screen.arrangeDialog = null;
    redraw(screen);
  };
  const press = (node) => {
    const key = node.dataset.key;
    const value = node.dataset.value;
    const it = arrangement();
    if (key === "done") return close();
    if (key === "reset") change(EMPTY);
    else if (key === "sort") change({ sort: value });
    else if (key === "subtitles") change({ subtitles: it.subtitles === value ? null : value });
    else if (key === "maxSizeGb") change({ maxSizeGb: Number(value) || null });
    else if (key === "instantOnly" || key === "hidePoor") change({ [key]: !it[key] });
    else change({ [key]: it[key].indexOf(value) >= 0 ? it[key].filter((one) => one !== value) : it[key].concat(value) });
    draw();
  };
  page.addEventListener("click", (event) => {
    const node = event.target.closest && event.target.closest("button");
    if (!node) return;
    rows().forEach((row, index) => {
      if (row.indexOf(node) >= 0) at = [index, row.indexOf(node)];
    });
    press(node);
  });
  let isFirst = true;
  screen.arrangeDialog = new TwssDialog({
    title: say(["Sort and filter", "رتّب وصفّي"]),
    content: page,
    widthVw: 62,
    usePlatformDefaultWidth: false,
    panelClassName: "twss-sheet-panel",
    buttons: [],
    onKey: (key, event) => {
      if (key.isBack) return false;
      const code = Number(event?.keyCode || 0);
      const isOk = key.isEnter || key.isSelect || code === 13;
      if (isOk) {
        // The press that opened the sheet is still down.
        if (!isFirst && !event?.repeat) press(rows()[at[0]][at[1]]);
        return true;
      }
      isFirst = false;
      if (key.isUp) move([at[0] - 1, at[1]]);
      if (key.isDown) move([at[0] + 1, at[1]]);
      if (key.isLeft) move([at[0], at[1] - 1]);
      if (key.isRight) move([at[0], at[1] + 1]);
      return true;
    },
    onKeyUp: () => {
      isFirst = false;
      return true;
    },
    onDismiss: () => {
      screen.arrangeDialog = null;
      redraw(screen);
    }
  }).mount(document.body);
  draw();
}

const barRows = (screen) => {
  const root = screen.container?.querySelector(".twss-arrange");
  if (!root) return [];
  return [Array.from(root.querySelectorAll('[data-bar="best"]')), Array.from(root.querySelectorAll('[data-bar="chip"]'))].filter((row) => row.length);
};

/** Puts the frame on the bar when it belongs there; true when it did. */
export function focusBar(screen) {
  const rows = barRows(screen);
  const it = screen.focusState || {};
  const isBack = it.zone === "back";
  const shell = screen.container?.querySelector(".stream-route-shell");
  if (shell) shell.classList.toggle("is-deep", it.zone === "card" && Number(it.row || 0) > 0);
  if (isBack) {
    const back = screen.container.querySelector(".twss-sources-back");
    return Boolean(back && screen.focusElement(back));
  }
  if (rows.length && it.zone === "card" && Number(it.row || 0) === 0 && !screen.streamUserMovedFocus) screen.focusState = { zone: "bar", row: 0, index: 0 };
  if (screen.focusState?.zone !== "bar") return false;
  if (!rows.length) {
    screen.focusState = { zone: "filter", index: 1 };
    return false;
  }
  const row = rows[Math.min(rows.length - 1, screen.focusState.row || 0)];
  return screen.focusElement(row[Math.min(row.length - 1, screen.focusState.index || 0)]);
}

/** Up and Down go through the bar on their way between the addons and the list. */
export function moveOnBar(screen, direction, hasCards) {
  const rows = barRows(screen);
  const it = screen.focusState || {};
  const go = (state) => {
    screen.focusState = state;
    screen.applyFocus();
    return true;
  };
  const filter = { zone: "filter", index: 1 + Math.max(0, ["all", ...screen.getOrderedFilterNames()].indexOf(screen.addonFilter)) };
  if (it.zone === "back") {
    if (direction === "down") return go(filter);
    return true;
  }
  if (it.zone === "filter" && direction === "up") return go({ zone: "back" });
  if (!rows.length) return false;
  if (it.zone === "filter" && direction === "down") return go({ zone: "bar", row: 0, index: 0 });
  if (it.zone === "card" && direction === "up" && Number(it.row || 0) === 0) return go({ zone: "bar", row: rows.length - 1, index: 0 });
  if (it.zone !== "bar") return false;
  const row = Math.min(rows.length - 1, it.row || 0);
  if (direction === "up") return go(row > 0 ? { zone: "bar", row: row - 1, index: 0 } : filter);
  if (direction === "down") {
    if (row < rows.length - 1) return go({ zone: "bar", row: row + 1, index: 0 });
    return hasCards ? go({ zone: "card", row: 0, action: "play" }) : true;
  }
  const step = direction === "right" ? 1 : -1;
  return go({ zone: "bar", row, index: Math.max(0, Math.min(rows[row].length - 1, (it.index || 0) + step)) });
}

export function pressBar(screen, action) {
  if (action === "twssArrange") openSheet(screen);
  else if (action === "twssBack") {
    if (!screen.navigateBackFromStream()) void Router.back();
  } else return false;
  return true;
}
