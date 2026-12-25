import { LicensesAttributionsScreen } from "../ui/screens/settings/licensesAttributionsScreen.js";

const registry =
  typeof globalThis !== "undefined" && globalThis.TwssRouteChunks
    ? globalThis.TwssRouteChunks
    : null;

if (!registry || typeof registry.register !== "function") {
  throw new Error("TWSS route chunk runtime is not available");
}

registry.register("licensesAttributions", { LicensesAttributionsScreen });
