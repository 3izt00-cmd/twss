import { FolderDetailScreen } from "../ui/screens/collection/folderDetailScreen.js";

const registry =
  typeof globalThis !== "undefined" && globalThis.TwssRouteChunks
    ? globalThis.TwssRouteChunks
    : null;

if (!registry || typeof registry.register !== "function") {
  throw new Error("TWSS route chunk runtime is not available");
}

registry.register("folderDetail", { FolderDetailScreen });
