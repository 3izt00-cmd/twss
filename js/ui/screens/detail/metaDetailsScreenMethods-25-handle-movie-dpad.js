import * as internals from "./metaDetailsScreenContext.js";
import { moveOnFilmPage } from "../../../twss/filmRemote.js";

export function createMetaDetailsScreenMethods25() {
  const { isSeriesDetailMeta } = internals;

  return {
    handleMovieDpad(event) {
      if (!this.meta || isSeriesDetailMeta(this.meta, this.episodes) || this.pendingEpisodeSelection || this.pendingMovieSelection) {
        return false;
      }
      return moveOnFilmPage(this, event);
    }
  };
}
