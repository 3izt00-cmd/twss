import { SettingsScreen } from "../ui/screens/settings/settingsScreen.js";
import { TraktScreen } from "../ui/screens/trakt/traktScreen.js";
import { SupportersContributorsScreen } from "../ui/screens/supporters/supportersContributorsScreen.js";

const registry =
  typeof globalThis !== "undefined" && globalThis.TwssRouteChunks
    ? globalThis.TwssRouteChunks
    : null;

if (!registry || typeof registry.register !== "function") {
  throw new Error("TWSS route chunk runtime is not available");
}

registry.register("settings", { SettingsScreen });
registry.register("trakt", { TraktScreen });
registry.register("supportersContributors", { SupportersContributorsScreen });
