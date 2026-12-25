import { I18n } from "../../i18n/index.js";

import { BoundedCache } from "../../core/util/boundedCache.js";

// The Android TVs' own menu: home, search, library, and whoever is watching, whose page is the settings.
export const ROOT_SIDEBAR_ITEMS = [
  {
    action: "gotoHome",
    route: "home",
    labelKey: "sidebar.home",
    iconType: "svg",
    viewBox: "0 0 24 24",
    iconMarkup:
      '<path fill-rule="evenodd" d="M12 2.6L1.8 11.2L3.1 12.7L4.5 11.5V21.5H19.5V11.5L20.9 12.7L22.2 11.2ZM9.5 11V18L15.5 14.5Z"/>'
  },
  {
    action: "gotoSearch",
    route: "search",
    labelKey: "sidebar.search",
    iconType: "svg",
    viewBox: "0 0 20 20",
    iconMarkup:
      '<path fill-rule="evenodd" d="M4 9a5 5 0 1110 0A5 5 0 014 9zm5-7a7 7 0 104.2 12.6.999.999 0 00.093.107l3 3a1 1 0 001.414-1.414l-3-3a.999.999 0 00-.107-.093A7 7 0 009 2z"/>'
  },
  {
    action: "gotoLibrary",
    route: "library",
    labelKey: "sidebar.library",
    iconType: "svg",
    viewBox: "0 0 24 24",
    iconMarkup:
      '<path fill-rule="evenodd" d="M8 3H16V7H21V12H14V10.5H10V12H3V7H8ZM10 5V7H14V5ZM3 13.5H10V15H14V13.5H21V21H3Z"/>'
  },
  {
    action: "gotoSettings",
    route: "settings",
    labelKey: "sidebar.settings",
    iconType: "profile"
  }
];

export const DISCOVER_SIDEBAR_ITEM = {
  action: "gotoDiscover",
  route: "discover",
  labelKey: "discover_title",
  iconType: "material",
  iconName: "explore"
};

export function sidebarItems() {
  return ROOT_SIDEBAR_ITEMS;
}

export const sidebarAvatarCatalogPromises = new Map();

export function profileInitial(name) {
  const raw = String(name || "").trim();
  return raw ? raw.charAt(0).toUpperCase() : "P";
}

export function iconMarkup(item, className = "root-sidebar-icon") {
  if (item?.iconType === "material") {
    return `<span class="${className} root-sidebar-icon-material material-icons" aria-hidden="true">${item.iconName}</span>`;
  }

  return `
    <svg class="${className} root-sidebar-icon-svg"
         viewBox="${item?.viewBox || "0 0 24 24"}"
         aria-hidden="true"
         focusable="false">
      ${item?.iconMarkup || ""}
    </svg>
  `;
}

export function t(key, params = {}, fallback = key) {
  return I18n.t(key, params, { fallback });
}

export function getThemeAccentFallback() {
  const value = globalThis?.document ? getComputedStyle(document.documentElement).getPropertyValue("--secondary-color").trim() : "";
  return value || "#f5f5f5";
}

export function itemLabel(item) {
  return t(item?.labelKey, {}, String(item?.label || item?.route || ""));
}

export function syncSidebarStateClasses(container) {
  const rootSelector = ".home-shell, .settings-shell, .library-shell";
  const root =
    (container?.matches?.(rootSelector) && container) ||
    container?.closest?.(rootSelector) ||
    container?.querySelector?.(rootSelector) ||
    container;
  if (!root?.classList) {
    return;
  }

  const legacySidebar = root.querySelector?.(".root-sidebar-legacy");
  const modernSidebar = root.querySelector?.(".modern-sidebar-shell");
  root.classList.toggle("has-modern-sidebar", Boolean(modernSidebar));
  root.classList.toggle("has-hidden-pill", Boolean(modernSidebar && !root.querySelector(".modern-sidebar-pill")));
  root.classList.toggle("has-collapsible-sidebar", Boolean(legacySidebar?.getAttribute("data-collapsible") === "true"));
  root.classList.toggle(
    "has-expanded-sidebar",
    Boolean(legacySidebar?.classList?.contains("expanded") || modernSidebar?.classList?.contains("expanded"))
  );
}

export function getSidebarTextFitTargets(container) {
  return Array.from(
    container?.querySelectorAll(
      [
        ".home-sidebar .home-nav-label",
        ".modern-sidebar-panel .modern-sidebar-nav-label",
        ".modern-sidebar-panel .modern-sidebar-profile-name",
        ".modern-sidebar-pill-label"
      ].join(", ")
    ) || []
  );
}

const MAX_SIDEBAR_LABEL_FIT_CACHE = 128;
const fittedSidebarLabelState = new WeakMap();
const sidebarLabelFitCache = new BoundedCache(MAX_SIDEBAR_LABEL_FIT_CACHE);

export function fitSidebarLabel(node, minFontSizePx) {
  if (!node || !node.isConnected) {
    return false;
  }

  const targetWidth = node.getBoundingClientRect().width;
  if (!Number.isFinite(targetWidth) || targetWidth <= 0) {
    return false;
  }

  const minSize = Math.max(12, Number(minFontSizePx) || 12);
  const text = String(node.textContent || "").trim();
  const prevNodeState = fittedSidebarLabelState.get(node);
  if (prevNodeState && prevNodeState.text === text && prevNodeState.width === targetWidth && prevNodeState.minSize === minSize) {
    node.style.fontSize = prevNodeState.fontSize;
    return true;
  }

  // The fitted size only depends on the label text, the CSS class that sets the
  // base size, the viewport (vw sizing), the slot width and the floor. Reuse it
  // instead of paying the layout reflow again: the key carries the exact width,
  // so a reused entry can never bring back the sub-pixel overflow that #1335
  // fixed.
  const cacheKey = text ? `${globalThis?.innerWidth || 0}|${node.className || ""}|${text}|${targetWidth}|${minSize}` : "";
  if (cacheKey && sidebarLabelFitCache.has(cacheKey)) {
    const cachedFontSize = sidebarLabelFitCache.get(cacheKey);
    fittedSidebarLabelState.set(node, { text, width: targetWidth, minSize, fontSize: cachedFontSize });
    node.style.fontSize = cachedFontSize;
    return true;
  }

  const previousInlineSize = node.style.fontSize;
  node.style.fontSize = "";

  const computedSize = Number.parseFloat(globalThis?.getComputedStyle ? getComputedStyle(node).fontSize : "") || 0;
  if (!computedSize) {
    node.style.fontSize = previousInlineSize;
    return false;
  }

  // Do not tolerate a rounded 1px overflow: layout overflows fractionally and
  // an ellipsis replaces the tail of the label even for a sub-pixel overrun.
  const currentWidth = node.scrollWidth;
  if (currentWidth <= node.clientWidth) {
    node.style.fontSize = "";
    fittedSidebarLabelState.set(node, { text, width: targetWidth, minSize, fontSize: "" });
    if (cacheKey) {
      sidebarLabelFitCache.set(cacheKey, "");
    }
    return true;
  }

  let low = minSize;
  let high = computedSize;
  let best = minSize;

  for (let index = 0; index < 8 && high - low > 0.25; index += 1) {
    const mid = (low + high) / 2;
    node.style.fontSize = `${mid}px`;
    if (node.scrollWidth <= node.clientWidth) {
      best = mid;
      low = mid;
    } else {
      high = mid;
    }
  }

  const finalFontSize = `${best}px`;
  node.style.fontSize = finalFontSize;
  fittedSidebarLabelState.set(node, { text, width: targetWidth, minSize, fontSize: finalFontSize });
  if (cacheKey) {
    sidebarLabelFitCache.set(cacheKey, finalFontSize);
  }
  return true;
}

export function fitRootSidebarText(container) {
  const targets = getSidebarTextFitTargets(container);
  targets.forEach((node) => {
    if (node.matches(".modern-sidebar-pill-label")) {
      fitSidebarLabel(node, 28);
      return;
    }
    // Android TV AutoResizeText uses a 9sp floor; the Web TV canvas is 2x.
    fitSidebarLabel(node, 18);
  });
}

export function scheduleRootSidebarTextFit(container) {
  if (!container) {
    return;
  }
  if (container._rootSidebarTextFitRaf) {
    cancelAnimationFrame(container._rootSidebarTextFitRaf);
  }
  container._rootSidebarTextFitRaf = requestAnimationFrame(() => {
    container._rootSidebarTextFitRaf = null;
    fitRootSidebarText(container);
  });
}

export function getSelectedItem(routeName = "") {
  return [...ROOT_SIDEBAR_ITEMS, DISCOVER_SIDEBAR_ITEM].find((item) => item.route === String(routeName || "")) || ROOT_SIDEBAR_ITEMS[0];
}

export function getItemForAction(action = "") {
  return [...ROOT_SIDEBAR_ITEMS, DISCOVER_SIDEBAR_ITEM].find((item) => item.action === String(action || "")) || null;
}

export function getModernSidebarPresentation(selectedRoute = "") {
  const route = String(selectedRoute || "")
    .trim()
    .toLowerCase();
  return {
    showPill: true,
    keepPillExpanded: route === "settings"
  };
}
