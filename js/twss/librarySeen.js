// What this person keeps in the library, for choosing something they would like.
import { SavedLibraryStore } from "../data/local/savedLibraryStore.js";
import { ProfileManager } from "../core/profile/profileManager.js";

export const LibraryStore = {
  async kept() {
    const items = SavedLibraryStore.listForProfile(ProfileManager.getActiveProfileId()) || [];
    return items.map((item) => ({ id: String(item.contentId || item.id || ""), genres: Array.isArray(item.genres) ? item.genres : [] }));
  }
};
