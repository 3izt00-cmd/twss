// The names of the film page's parts, the same as on the Android TVs.
import { I18n } from "../i18n/index.js";

const NAMES = {
  production: ["Production", "الإنتاج"],
  networks: ["Networks", "الشبكات"],
  cast: ["Cast", "الممثلون"],
  trailers: ["Trailers", "المقاطع الدعائية"],
  seasons: ["Seasons", "المواسم"],
  collection: ["Collection", "المجموعة"],
  more: ["More actions", "خيارات أكثر"]
};

const isArabic = () => /^ar/i.test(String(I18n.getLocale ? I18n.getLocale() : ""));

export const sectionName = (key) => NAMES[key][isArabic() ? 1 : 0];

export function seasonCount(count) {
  if (!isArabic()) return count === 1 ? "1 Season" : `${count} Seasons`;
  if (count === 1) return "موسم واحد";
  if (count === 2) return "موسمان";
  return count <= 10 ? `${count} مواسم` : `${count} موسمًا`;
}

/** What a tab of a folder holds. */
export function kindName(kind) {
  if (kind === "series") return isArabic() ? "مسلسلات" : "Series";
  return isArabic() ? "أفلام" : "Movies";
}
