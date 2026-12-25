// The search page before anything is written: somebody who does not know what to watch gets a pick,
// and the lists stand under it. The same page as on the Android TVs.
import "./sharedParts.js";
import { I18n } from "../i18n/index.js";
import { Router } from "../ui/navigation/routerState.js";
import { NuvioDialog } from "../ui/components/nuvioDialog.js";
import { addonRepository } from "../data/repository/addonRepository.js";
import { catalogRepository } from "../data/repository/catalogRepository.js";
import { LibraryStore } from "./librarySeen.js";
import { SERVER } from "./account.js";

const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));
const say = (english, arabic) => (isArabic() ? arabic : english);
const escapeHtml = (value) => String(value == null ? "" : value).replace(/[&<>"]/g, (it) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[it]);

const KINDS = [
  { id: "any", name: ["Anything", "أي شيء"] },
  { id: "movie", name: ["Movie", "فيلم"] },
  { id: "series", name: ["Series", "مسلسل"] }
];
/** The kinds our own lists are kept by, and what TMDB calls what belongs to each. */
const TASTES = [
  ["Action", ["action", "adventure", "action & adventure"], true, "أكشن"],
  ["Comedy", ["comedy"], true, "كوميدي"],
  ["Crime", ["crime"], true, "جريمة"],
  ["Drama", ["drama"], true, "دراما"],
  ["Science fiction", ["science fiction", "fantasy", "sci-fi & fantasy"], true, "خيال علمي"],
  ["Horror", ["horror"], false, "رعب"],
  ["Mystery", ["mystery"], true, "غموض"],
  ["Thriller", ["thriller"], false, "إثارة"],
  ["Romance", ["romance"], false, "رومانسي"],
  ["War", ["war", "war & politics"], true, "حرب"],
  ["Western", ["western"], true, "غرب أمريكي"],
  ["Animation", ["animation", "family", "kids"], true, "رسوم متحركة"],
  ["History", ["history"], false, "تاريخي"],
  ["Documentary", ["documentary"], true, "وثائقي"]
];
const COLUMNS = 8;

const state = { kind: "any", isPicking: false, type: "movie", list: "", genre: "", items: [], next: 0, hasMore: false, isLoading: false, problem: "" };
const offered = {};
let turn = 0;

export const searchTitle = () => say("Search", "بحث");
export const searchHint = () => say("Search movies, shows...", "ابحث عن أفلام ومسلسلات...");

/** The box stays in sight while the page under it moves. */
export function watchSearchScroll(container) {
  const page = container.querySelector(".search-content");
  const head = container.querySelector(".search-header");
  const title = container.querySelector(".twss-search-title");
  if (!page || !head) return;
  const follow = () => {
    const up = Math.min(100, page.scrollTop);
    head.style.webkitTransform = head.style.transform = up ? `translateY(${-up}px)` : "";
    title.textContent = page.scrollTop > 160 && page.querySelector(".twss-start") ? say("Discover", "استكشاف") : searchTitle();
  };
  page.addEventListener("scroll", follow);
  follow();
}

const typeName = (type) => (type === "series" ? say("Series", "مسلسلات") : say("Movies", "أفلام"));

function hasRequired(catalog) {
  return Array.isArray(catalog.extra) && catalog.extra.some((extra) => extra && extra.isRequired);
}

/** Every list that can be opened without asking for anything first, ours before the others'. */
async function lists() {
  const addons = await addonRepository.getInstalledAddons().catch(() => []);
  const all = [];
  addons.forEach((addon) => {
    (addon.catalogs || []).forEach((catalog) => {
      const type = String(catalog.apiType || catalog.type || "");
      if (hasRequired(catalog) || (type !== "movie" && type !== "series")) return;
      all.push({
        key: `${addon.baseUrl}|${catalog.id}|${type}`,
        isOurs: String(addon.baseUrl || "").indexOf(SERVER) === 0,
        addonBaseUrl: addon.baseUrl, addonId: addon.id, addonName: addon.displayName || addon.name || "TWSS",
        catalogId: catalog.id, catalogName: catalog.name, type,
        genres: ((catalog.extra || []).find((extra) => extra && extra.name === "genre") || {}).options || []
      });
    });
  });
  return all.sort((a, b) => Number(b.isOurs) - Number(a.isOurs));
}

async function current() {
  const fitting = (await lists()).filter((list) => list.type === state.type);
  return fitting.find((list) => list.key === state.list) || fitting[0] || null;
}

async function load(screen, isMore = false) {
  if (state.isLoading && isMore) return;
  const mine = (turn += 1);
  state.isLoading = true;
  const list = await current();
  if (mine !== turn) return;
  if (!list) {
    state.isLoading = false;
    return;
  }
  state.list = list.key;
  state.shown = list;
  const answer = await catalogRepository
    .getCatalog({ ...list, extraArgs: state.genre ? { genre: state.genre } : {}, skip: isMore ? state.next : 0, skipStep: 20, supportsSkip: true })
    .catch(() => null);
  if (mine !== turn) return;
  state.isLoading = false;
  const found = answer && answer.status === "success" ? answer.data.items || [] : [];
  const known = {};
  const before = isMore ? state.items : [];
  before.forEach((item) => (known[item.id] = true));
  const fresh = found.filter((item) => item && item.id && !known[item.id]);
  state.items = before.concat(fresh);
  state.next = state.items.length;
  state.hasMore = fresh.length >= 20 && state.items.length < 200;
  redraw(screen, isMore);
}

function card(item) {
  const type = item.type || state.type;
  return `
    <article class="search-result-card twss-start-card focusable" data-action="openDetail" data-item-id="${escapeHtml(item.id)}" data-item-type="${escapeHtml(type)}"
             data-item-title="${escapeHtml(item.name)}" data-poster-src="${escapeHtml(item.poster || "")}" data-backdrop-src="${escapeHtml(item.background || "")}"
             data-addon-base-url="${escapeHtml(item.addonBaseUrl || "")}" data-addon-id="${escapeHtml(item.addonId || "")}" data-addon-name="${escapeHtml(item.addonName || "")}" data-catalog-type="${escapeHtml(state.type)}">
      <div class="search-result-poster-wrap">${item.poster ? `<img class="search-result-poster" src="${escapeHtml(item.poster)}" alt="" loading="lazy" decoding="async">` : `<div class="search-result-poster placeholder"></div>`}</div>
      <div class="search-result-name" dir="auto">${escapeHtml(item.name)}</div>
      <div class="search-result-date">${escapeHtml((String(item.releaseInfo || item.released || item.year || "").match(/(?:19|20)\d\d/) || [""])[0])}</div>
    </article>`;
}

function grid(from = 0) {
  const rows = [];
  for (let i = from; i < state.items.length; i += COLUMNS) {
    rows.push(`<div class="twss-start-row twss-start-films" data-from="${i}">${state.items.slice(i, i + COLUMNS).map((item) => card(item).trim()).join("")}</div>`);
  }
  return rows.join("");
}

const chip = (action, label, isOff = false) =>
  `<button type="button" class="twss-start-chip${isOff ? " is-off" : " focusable"}" data-action="${action}">${escapeHtml(label)}<span class="material-icons">expand_more</span></button>`;

const genres = () => state.shown?.genres || [];
const genreName = () => state.genre || say("All genres", "جميع التصنيفات");

const chips = () => chip("startType", typeName(state.type)) + chip("startList", state.shown?.catalogName || "…") + chip("startGenre", genreName(), !genres().length);

const source = () => (state.shown ? `${state.shown.isOurs ? "TWSS" : state.shown.addonName} • ${typeName(state.type)}` : "");

const pickLabel = () =>
  state.isPicking ? say("One moment…", "لحظة…") : `<span class="material-icons">casino</span>${escapeHtml(say("Pick for me", "اختار لي"))}`;

export function renderSearchStart(screen) {
  if (!state.items.length && !state.isLoading) setTimeout(() => void load(screen), 0);
  return `
    <section class="twss-start">
      <div class="twss-pick">
        <h2>${escapeHtml(say("Not sure what to watch?", "ما تدري وش تشوف؟"))}</h2>
        <p>${escapeHtml(say("We pick something you would like", "نختار لك شيء على ذوقك"))}</p>
        <div class="twss-start-row twss-pick-kinds">${KINDS.map(
          (kind) => `<button type="button" class="twss-pick-kind focusable${kind.id === state.kind ? " is-picked" : ""}" data-action="startKind" data-kind="${kind.id}">${escapeHtml(say(kind.name[0], kind.name[1]))}</button>`
        ).join("")}</div>
        <div class="twss-start-row"><button type="button" class="twss-pick-go focusable" data-action="startPick">${pickLabel()}</button></div>
        <p class="twss-pick-problem">${escapeHtml(state.problem)}</p>
      </div>
      <h2 class="twss-start-title">${escapeHtml(say("Discover", "استكشاف"))}</h2>
      <div class="twss-start-row twss-start-chips">${chips()}</div>
      <p class="twss-start-source">${escapeHtml(source())}</p>
      <div class="twss-start-grid">${grid()}</div>
    </section>`;
}

/** Only what changed is drawn again, so the remote stays where it is. */
function redraw(screen, isMore = false) {
  const root = screen.container && screen.container.querySelector(".twss-start");
  if (!root) return;
  const box = root.querySelector(".twss-start-grid");
  if (isMore) {
    const drawn = box.children.length * COLUMNS;
    const from = box.children.length ? Math.floor((drawn - 1) / COLUMNS) * COLUMNS + COLUMNS : 0;
    box.insertAdjacentHTML("beforeend", grid(from));
  } else {
    box.innerHTML = grid();
  }
  const row = root.querySelector(".twss-start-chips");
  const at = Array.from(row.children).findIndex((node) => node.classList.contains("focused"));
  row.innerHTML = chips();
  if (at >= 0) screen.focusNode(null, row.children[at]);
  root.querySelector(".twss-start-source").textContent = source();
  screen.buildNavigationModel();
  screen.bindActionEvents();
}

/** More films come in before the last row is reached. */
export function searchStartFocused(screen, target) {
  const row = target.closest(".twss-start-films");
  if (row && state.hasMore && !state.isLoading && Number(row.getAttribute("data-from")) + COLUMNS * 3 > state.items.length) void load(screen, true);
}

export const searchStartRows = (container) =>
  Array.from(container?.querySelectorAll(".twss-start-row") || [])
    .map((row) => Array.from(row.querySelectorAll(".focusable")))
    .filter((row) => row.length);

function choose(screen, title, options, isChosen, onChoose, back) {
  screen.startDialog = new NuvioDialog({
    title,
    widthVw: 34,
    suppressEnterUntilKeyUp: true,
    initialFocusIndex: Math.max(0, options.findIndex(isChosen)),
    buttons: options.map((option) => ({
      label: option.name,
      key: option.id,
      onAction: () => {
        screen.startDialog?.destroy?.();
        screen.startDialog = null;
        onChoose(option);
        back();
      }
    })),
    onDismiss: () => {
      screen.startDialog = null;
      back();
    }
  }).mount(document.body);
}

/** What somebody keeps says what they like; the first kinds of a title say more than its last ones. */
function tastesOf(kept) {
  const weights = {};
  kept.forEach((item) => {
    (item.genres || []).slice(0, 3).forEach((genre, index) => {
      const taste = TASTES.find((it) => it[1].indexOf(String(genre).trim().toLowerCase()) >= 0);
      if (taste) weights[taste[0]] = (weights[taste[0]] || 0) + 3 - index;
    });
  });
  return weights;
}

function draw(weights, type) {
  const fitting = TASTES.filter((taste) => weights[taste[0]] && (type === "movie" || taste[2]));
  let left = Math.random() * fitting.reduce((sum, taste) => sum + weights[taste[0]], 0);
  return fitting.find((taste) => (left -= weights[taste[0]]) < 0) || null;
}

async function find() {
  const ours = (await lists()).find((list) => list.isOurs);
  if (!ours) return null;
  const kept = await LibraryStore.kept().catch(() => []);
  const seen = {};
  kept.forEach((item) => (seen[item.id] = true));
  const weights = tastesOf(kept);
  const most = TASTES.slice().sort((a, b) => (weights[b[0]] || 0) - (weights[a[0]] || 0))[0];
  for (let attempt = 0; attempt < 5; attempt += 1) {
    const type = state.kind === "any" ? (Math.random() < 0.5 ? "movie" : "series") : state.kind;
    const taste = draw(weights, type);
    const answer = await catalogRepository
      .getCatalog({
        addonBaseUrl: ours.addonBaseUrl, addonId: ours.addonId, addonName: ours.addonName, type,
        catalogId: taste ? "kinds" : type === "movie" && Math.random() < 0.5 ? "letterboxd" : "imdb",
        extraArgs: taste ? { genre: taste[0] } : {},
        skip: 20 * Math.floor(Math.random() * (attempt < 3 ? 5 : 1)), skipStep: 20, supportsSkip: true
      })
      .catch(() => null);
    const titles = ((answer && answer.status === "success" && answer.data.items) || []).filter((it) => it.poster && !seen[it.id] && !offered[it.id]);
    const title = titles[Math.floor(Math.random() * titles.length)];
    if (title) {
      const why = !taste
        ? say("From the top 250", "من توب 250")
        : say(`Because you watch ${taste[0]}${taste === most ? " the most" : ""}`, `لأنك تتابع ${taste[3]}${taste === most ? " أكثر شيء" : ""}`);
      return { title, why, type };
    }
  }
  return null;
}

async function pick(screen) {
  if (state.isPicking) return;
  state.isPicking = true;
  state.problem = "";
  const show = () => {
    const button = screen.container?.querySelector(".twss-pick-go");
    if (button) button.innerHTML = pickLabel();
    const problem = screen.container?.querySelector(".twss-pick-problem");
    if (problem) problem.textContent = state.problem;
  };
  show();
  const found = await find().catch(() => null);
  state.isPicking = false;
  if (!found) state.problem = say("Nothing came up. Try again.", "ما لقينا شيء. جرّب مرة ثانية.");
  show();
  if (!found || Router.getCurrent() !== "search") return;
  const { title, why, type } = found;
  offered[title.id] = true;
  const page = document.createElement("div");
  page.className = "twss-picked";
  page.innerHTML = `
    <img src="${escapeHtml(title.poster)}" alt="">
    <div><h2 dir="auto">${escapeHtml(title.name)}</h2>
      <p class="twss-picked-line">${escapeHtml([type === "series" ? say("Series", "مسلسل") : say("Movie", "فيلم"), (title.genres || [])[0], title.releaseInfo].filter(Boolean).join("  •  "))}</p>
      <p class="twss-picked-why">${escapeHtml(why)}</p>
      <p class="twss-picked-story" dir="auto">${escapeHtml(title.description || "")}</p></div>`;
  const close = () => {
    screen.startDialog?.destroy?.();
    screen.startDialog = null;
  };
  screen.startDialog = new NuvioDialog({
    title: "",
    content: page,
    widthVw: 70,
    usePlatformDefaultWidth: false,
    panelClassName: "twss-picked-panel",
    suppressEnterUntilKeyUp: true,
    buttons: [
      {
        label: say("Open it", "افتحه"), key: "open",
        onAction: () => {
          close();
          Router.navigate("detail", { itemId: title.id, itemType: type, fallbackTitle: title.name, fallbackPoster: title.poster, addonBaseUrl: title.addonBaseUrl || "", returnToSearchOnBack: true });
        }
      },
      {
        label: say("Another one", "غيره"), key: "again",
        onAction: () => {
          close();
          void pick(screen);
        }
      }
    ],
    onDismiss: () => {
      screen.startDialog = null;
      screen.focusNode(null, screen.container?.querySelector(".twss-pick-go"));
    }
  }).mount(document.body);
}

/** Answers a press on this part of the page; false when it is not its button. */
export function pressSearchStart(screen, node) {
  const action = String(node.dataset.action || "");
  if (action === "startKind") {
    state.kind = node.dataset.kind;
    Array.from(node.parentNode.children).forEach((it) => it.classList.toggle("is-picked", it === node));
  } else if (action === "startPick") {
    void pick(screen);
  } else if (action === "startType") {
    choose(
      screen, say("Type", "النوع"), [{ id: "movie", name: typeName("movie") }, { id: "series", name: typeName("series") }], (it) => it.id === state.type,
      (it) => {
        state.type = it.id;
        state.list = "";
        state.genre = "";
        state.items = [];
        void load(screen);
      },
      () => screen.focusNode(null, screen.container.querySelector(`[data-action="${action}"]`))
    );
  } else if (action === "startList") {
    void lists().then((all) => {
      const fitting = all.filter((list) => list.type === state.type).map((list) => ({ id: list.key, name: list.catalogName }));
      choose(
        screen, say("List", "القائمة"), fitting, (it) => it.id === state.list,
        (it) => {
          state.list = it.id;
          state.genre = "";
          state.items = [];
          void load(screen);
        },
        () => screen.focusNode(null, screen.container.querySelector(`[data-action="${action}"]`))
      );
    });
  } else if (action === "startGenre") {
    const options = [{ id: "", name: say("All genres", "جميع التصنيفات") }].concat(genres().map((name) => ({ id: name, name })));
    choose(
      screen, say("Genre", "التصنيف"), options, (it) => it.id === state.genre,
      (it) => {
        state.genre = it.id;
        state.items = [];
        void load(screen);
      },
      () => screen.focusNode(null, screen.container.querySelector('[data-action="startGenre"]'))
    );
  } else {
    return false;
  }
  return true;
}
