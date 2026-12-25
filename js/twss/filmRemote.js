// The remote on the film page: the rows stand one under the other, Up and Down go from row to row
// and Left and Right along one. A row that is come back to is entered where it was left.
import { getDpadDirection } from "../ui/screens/detail/metaDetailsScreenContext.js";

const ROWS = [
  ".series-detail-description.focusable",
  ".series-detail-actions",
  ".detail-company-track",
  ".movie-cast-track",
  ".series-cast-track",
  ".detail-comments-modes",
  ".detail-comments-track",
  ".detail-morelike-track",
  ".series-season-row",
  ".series-episode-track"
].join(",");

function rowsOf(screen) {
  return Array.from(screen.container.querySelectorAll(ROWS))
    .map((root) => ({ root, items: root.classList.contains("focusable") ? [root] : Array.from(root.querySelectorAll(".focusable")) }))
    .filter((row) => row.items.length);
}

function enter(screen, row) {
  if (row.root.classList.contains("series-episode-track")) {
    return screen.focusEpisodeByIndex(screen.getRememberedEpisodeIndex(row.items), { preserveVerticalScroll: false });
  }
  const chosen = row.root.classList.contains("series-season-row") ? row.items.findIndex((item) => item.classList.contains("selected")) : -1;
  const left = Number(row.root.dataset.twssAt || 0);
  return screen.focusInList(row.items, chosen >= 0 ? chosen : Math.min(left, row.items.length - 1));
}

export function moveOnFilmPage(screen, event) {
  const direction = getDpadDirection(event);
  if (!direction || !screen.container) return false;
  const current = screen.container.querySelector(".focusable.focused");
  if (!current) return false;
  const rows = rowsOf(screen);
  const at = rows.findIndex((row) => row.items.indexOf(current) >= 0);
  if (at < 0) return false;
  event.preventDefault?.();
  const row = rows[at];
  const index = row.items.indexOf(current);
  if (direction === "up" || direction === "down") {
    row.root.dataset.twssAt = String(index);
    const next = rows[at + (direction === "down" ? 1 : -1)];
    if (next) enter(screen, next);
    return true;
  }
  const step = direction === "right" ? 1 : -1;
  if (row.root.classList.contains("series-episode-track")) {
    const total = screen.getSelectedSeasonEpisodes().length;
    const wanted = Number(current.dataset.episodeIndex || index) + step;
    if (wanted >= 0 && wanted < total) screen.focusEpisodeByIndex(wanted, { preserveVerticalScroll: true });
    return true;
  }
  if (row.items[index + step]) screen.focusInList(row.items, index + step, { preserveVerticalScroll: true });
  return true;
}
