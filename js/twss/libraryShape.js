// How the library is laid out: shelves of films side by side, or one grid with every filter.
import { I18n } from "../i18n/index.js";
import { MediaServerRepository } from "../data/mediaserver/mediaServerRepository.js";
import { Router } from "../ui/navigation/routerState.js";

const KEY = "twss.library.shape";
const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));

export function isGrid() {
  try {
    return localStorage.getItem(KEY) === "grid";
  } catch (_) {
    return false;
  }
}

export const hasServers = () => MediaServerRepository.connections().some((connection) => connection.enabled);

const button = (action, icon, label) =>
  `<button type="button" class="twss-round focusable" data-action="${action}" aria-label="${label}"><span class="material-icons">${icon}</span></button>`;

export function libraryButtons(isSaved) {
  const shape = isGrid() ? ["view_agenda", isArabic() ? "إظهار رفوف أفقية" : "Show shelves"] : ["grid_view", isArabic() ? "إظهار شبكة عمودية" : "Show a grid"];
  return `<div class="twss-round-row">${isSaved ? button("twssShape", shape[0], shape[1]) : ""}${button("twssCalendar", "calendar_month", isArabic() ? "التقويم" : "Calendar")}</div>`;
}

export function pressLibraryButton(screen, action) {
  if (action === "twssCalendar") {
    Router.navigate("calendar");
    return true;
  }
  if (action !== "twssShape") return false;
  try {
    localStorage.setItem(KEY, isGrid() ? "shelves" : "grid");
  } catch (_) {
    // The choice then lasts as long as this page does.
  }
  screen.render();
  const again = screen.container.querySelector('[data-action="twssShape"]');
  if (again) screen.setFocusedNode(again);
  return true;
}

/** A shelf follows the film the remote stands on. */
export function keepInShelf(node) {
  const shelf = node.closest && node.closest(".library-shelves .library-grid");
  if (!shelf) return;
  const box = shelf.getBoundingClientRect();
  const at = node.getBoundingClientRect();
  if (at.left < box.left + 26) shelf.scrollLeft += at.left - box.left - 26;
  else if (at.right > box.right - 26) shelf.scrollLeft += at.right - box.right + 26;
}

export const libraryEmpty = () =>
  isArabic()
    ? ["مكتبتك فارغة", "ستظهر العناوين المحفوظة هنا بعد الضغط على «حفظ» في شاشة التفاصيل."]
    : ["Your library is empty", "Saved titles will appear here after you tap Save on a details screen."];
