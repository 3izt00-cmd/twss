// The settings as on our Android TVs: five groups at the side, each with its pages as coloured
// tiles, and a page opens in the same place with a way back.
import { Router } from "../ui/navigation/routerState.js";
import { I18n } from "../i18n/index.js";

const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));
const say = (words) => words[isArabic() ? 1 : 0];
const escapeHtml = (value) => String(value == null ? "" : value).replace(/[&<>"]/g, (it) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[it]);

const RED = "#d2483a";
const GOLD = "#b5831c";
const GREEN = "#3b7a58";
const TEAL = "#2a7480";
const BLUE = "#3568a0";
const PURPLE = "#6e4f96";
const GREY = "#5b6472";

export const SETTINGS_ROOT = ["Settings", "الضبط"];

export const SETTINGS_GROUPS = [
  {
    id: "group:you", icon: "person", name: ["You", "أنت"],
    tiles: [
      { id: "account", icon: "person", tint: BLUE, name: ["Account", "حسابي"], hint: ["Sign-out", "الخروج من الحساب"] },
      { id: "switch", icon: "swap_horiz", tint: PURPLE, name: ["Switch Profile", "مين يشاهد؟"], hint: ["Change who watches", "غيّر الشخص"], route: "profileSelection" },
      { id: "watchParty", icon: "groups", tint: GREEN, name: ["Watch party", "نشوف سوا"], hint: ["Join friends with a code", "ادخل مع أخوياك برمز"], route: "watchParty" }
    ]
  },
  {
    id: "group:look", icon: "palette", name: ["Look", "الشكل"],
    tiles: [
      { id: "appearance", icon: "palette", tint: PURPLE, name: ["Appearance", "الألوان"], hint: ["Colour, icon, language", "اللون والأيقونة واللغة"] },
      { id: "layout", icon: "dashboard", tint: TEAL, name: ["Layout", "ترتيب الصفحات"], hint: ["Home, cards, pages", "الرئيسية والبطاقات"] }
    ]
  },
  {
    id: "group:watch", icon: "play_arrow", name: ["Media", "المشاهدة"],
    tiles: [
      { id: "contentDiscovery", icon: "extension", tint: GREEN, name: ["Content & Discovery", "الإضافات"], hint: ["Add and lock them", "ضيفها واقفلها"] },
      { id: "playback", icon: "play_arrow", tint: RED, name: ["Playback", "المشغل"], hint: ["Subtitles and autoplay", "الترجمة والتشغيل التلقائي"] }
    ]
  },
  {
    id: "group:services", icon: "link", name: ["Services", "الربط"],
    tiles: [
      { id: "integration", icon: "star", tint: GOLD, name: ["Integrations", "التقييمات والخدمات"], hint: ["Linked sites", "المواقع المربوطة"] },
      { id: "trakt", icon: "history", tint: BLUE, name: ["Tracking", "سجل مشاهداتي"], hint: ["Where it is recorded", "وين يتسجل اللي شفته"] }
    ]
  },
  {
    id: "group:system", icon: "settings", name: ["System", "التطبيق"],
    tiles: [
      { id: "advanced", icon: "tune", tint: GREY, name: ["Advanced", "خيارات أكثر"], hint: ["Start-up and profiles", "البداية والملفات"] },
      { id: "about", icon: "info", tint: TEAL, name: ["About", "عن التطبيق"], hint: ["Version and updates", "النسخة والتحديثات"] }
    ]
  }
];

export const settingsRootName = () => say(SETTINGS_ROOT);

/** The group a page belongs to; a group belongs to itself. */
export function groupOf(id) {
  return SETTINGS_GROUPS.find((group) => group.id === id || group.tiles.some((tile) => tile.id === id || (tile.id === "contentDiscovery" && id === "plugins")));
}

export const isGroup = (id) => String(id || "").indexOf("group:") === 0;

const tileOf = (id) => groupOf(id)?.tiles.find((tile) => tile.id === id);

export function renderGroupNav(activeId) {
  const active = groupOf(activeId)?.id;
  const items = SETTINGS_GROUPS.map(
    (group, index) => `
      <button class="settings-nav-item focusable${group.id === active ? " selected" : ""}" data-zone="nav" role="tab"
              aria-selected="${group.id === active}" data-nav-index="${index}" data-focus-key="nav:${group.id}" data-section="${group.id}">
        <span class="material-icons">${group.icon}</span><span class="settings-nav-label">${escapeHtml(say(group.name))}</span>
      </button>`
  );
  return `<h1 class="twss-settings-root">${escapeHtml(settingsRootName())}</h1><div class="twss-settings-groups">${items.join("")}</div>`;
}

function profileCard(screen) {
  const profile = screen.sidebarProfile || {};
  const name = String(profile.activeProfileName || "");
  const picture = profile.activeProfileAvatarUrl || "";
  return `
    <div class="twss-me">
      <div class="twss-me-band"></div>
      <span class="twss-me-picture">${picture ? `<img src="${escapeHtml(picture)}" alt="">` : escapeHtml(profile.activeProfileInitial || name.slice(0, 1).toUpperCase())}</span>
      <p class="twss-me-name">${escapeHtml(name)}</p>
    </div>`;
}

export function renderGroup(screen, id) {
  const group = groupOf(id);
  const tiles = group.tiles.filter((tile) => tile.id !== "watchParty" || screen.isWatchPartyShown);
  tiles.forEach((tile) => {
    screen.actionMap.set(`tile:${tile.id}`, () => (tile.route ? Router.navigate(tile.route) : screen.openSettingsPage(tile.id)));
  });
  return `
    <div class="twss-settings-page">
      <h2 class="twss-settings-title">${escapeHtml(say(group.name))}</h2>
      ${group.id === "group:you" ? profileCard(screen) : ""}
      ${tiles
        .map(
          (tile) => `
        <button class="twss-tile settings-content-focusable focusable" data-zone="content" data-role="page" data-focus-key="tile:${tile.id}">
          <span class="twss-tile-icon material-icons" style="background:${tile.tint}">${tile.icon}</span>
          <span class="twss-tile-words"><b>${escapeHtml(say(tile.name))}</b><i>${escapeHtml(say(tile.hint))}</i></span>
          <span class="twss-tile-more material-icons icon-directional">chevron_right</span>
        </button>`
        )
        .join("")}
    </div>`;
}

/** The head of an open page: a way back and its name. */
export function renderPageHead(id) {
  const tile = tileOf(id === "plugins" ? "contentDiscovery" : id);
  return `
    <header class="twss-settings-head">
      <button class="twss-back settings-content-focusable focusable" data-zone="content" data-role="page" data-focus-key="page:back"><span class="material-icons icon-directional">arrow_back</span></button>
      <h2 class="twss-settings-title">${escapeHtml(tile ? say(tile.name) : "")}</h2>
    </header>`;
}
