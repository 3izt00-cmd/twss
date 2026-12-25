export const APP_ICON_SETTINGS_KEY = "appIconOption";

export const APP_ICON_OPTIONS = Object.freeze([
  {
    id: "original",
    labelKey: "appearance_app_icon_original",
    labelFallback: "Original",
    icon: "assets/brand/app_icon_original.png",
    banner: "assets/brand/app_banner_original.png",
    splashIcon: "assets/brand/twss_mark.png",
    splashAnimation: "assets/brand/twss_mark.png"
  }
]);

export function normalizeAppIconOption(value) {
  const id = String(value || "")
    .trim()
    .toLowerCase();
  return APP_ICON_OPTIONS.some((option) => option.id === id) ? id : "original";
}

export function getAppIconOption() {
  try {
    return normalizeAppIconOption(globalThis.localStorage?.getItem(APP_ICON_SETTINGS_KEY));
  } catch (_) {
    return "original";
  }
}

export function setAppIconOption(value) {
  const id = normalizeAppIconOption(value);
  try {
    globalThis.localStorage?.setItem(APP_ICON_SETTINGS_KEY, id);
  } catch (_) {}
  return id;
}

export function getAppIconOptionById(value) {
  const id = normalizeAppIconOption(value);
  return APP_ICON_OPTIONS.find((option) => option.id === id) || APP_ICON_OPTIONS[0];
}
