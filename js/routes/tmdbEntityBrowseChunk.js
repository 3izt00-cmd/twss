import { TmdbEntityBrowseScreen } from "../ui/screens/tmdb/tmdbEntityBrowseScreen.js";

const registry =
  typeof globalThis !== "undefined" && globalThis.TwssRouteChunks
    ? globalThis.TwssRouteChunks
    : null;

if (!registry || typeof registry.register !== "function") {
  throw new Error("TWSS route chunk runtime is not available");
}

registry.register("tmdbEntityBrowse", { TmdbEntityBrowseScreen });
