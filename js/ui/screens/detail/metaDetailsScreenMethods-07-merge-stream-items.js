import { hasWatchProgressStarted, isWatchProgressCompleted } from "../../../domain/model/watchProgress.js";
import { canShuffleDetailEpisodes, detailShuffleSettings } from "./detailEpisodeShuffle.js";
import { seasonCount, sectionName } from "../../../twss/filmWords.js";
import * as internals from "./metaDetailsScreenContext.js";

export function createMetaDetailsScreenMethods07() {
  const {
    ScreenUtils,
    getReleasedMainEpisodes,
    isSeriesType,
    LayoutPreferences,
    showStandardDetailRatings,
    formatHeroRuntime,
    mdbListRepository,
    localizedGenreLabel,
    contentTextDirection,
    renderLoadingIndicator,
    isWatchProgressInProgress,
    EPISODE_VIRTUALIZATION_THRESHOLD,
    t,
    isRtlDetailLocale,
    resolveDetailBackdropUrl,
    detailProgressFraction,
    formatResumeRemaining,
    isSeriesDetailMeta,
    resolvePlayableDetailType,
    metaWithRouteExternalIds,
    renderImdbBadge,
    hasMdbListRatings,
    normalizeGenreList,
    formatMovieReleaseDate,
    resolveImdbRating,
    formatRuntimeMinutes,
    resolveEpisodeRuntimeForSeason,
    renderPlayGlyph,
    renderLibraryGlyph,
    renderWatchedGlyph,
    escapeHtml,
    escapeAttribute,
    resolveTrailerSource
  } = internals;

  return {
    mergeStreamItems(existing = [], incoming = []) {
      const byKey = new Set();
      const merged = [];
      const push = (item) => {
        if (!item?.url) {
          return;
        }
        const key = [
          String(item.addonName || "Addon"),
          String(item.url || ""),
          String(item.sourceType || ""),
          String(item.label || "")
        ].join("::");
        if (byKey.has(key)) {
          return;
        }
        byKey.add(key);
        merged.push(item);
      };
      (existing || []).forEach(push);
      (incoming || []).forEach(push);
      return merged;
    },
    render(meta, focusRestore = undefined) {
      if (this._sectionsUpdateRaf) {
        const cancelRaf = typeof cancelAnimationFrame === "function" ? cancelAnimationFrame : clearTimeout;
        cancelRaf(this._sectionsUpdateRaf);
        this._sectionsUpdateRaf = null;
        this._pendingSectionsMeta = null;
        this._pendingSectionsFocusRestore = null;
      }
      if (focusRestore !== undefined) {
        this.pendingFocusRestore = focusRestore;
      } else if (!this.pendingFocusRestore) {
        this.pendingFocusRestore = this.captureDetailFocus();
      }
      const isSeries = isSeriesDetailMeta(meta, this.episodes);
      if (isSeries) {
        this.renderSeriesLayout(meta);
        if (this.pendingEpisodeSelection) {
          this.renderEpisodeStreamChooser();
        }
        return;
      }
      this.renderMovieLayout(meta);
      if (this.pendingMovieSelection) {
        this.renderMovieStreamChooser();
      }
    },
    renderSeriesHeroMarkup(meta) {
      const nextEpisodeLabel = this.getSeriesHeroPlayLabel();
      const creditLine =
        Array.isArray(meta.director) && meta.director.length
          ? meta.director.slice(0, 2).join(", ")
          : Array.isArray(meta.writer) && meta.writer.length
            ? meta.writer.slice(0, 2).join(", ")
            : meta.director || meta.writer || "";
      const creditPrefix =
        Array.isArray(meta.director) && meta.director.length ? t("detail.creator", {}, "Creator") : t("detail.writer", {}, "Writer");
      return this.renderHeroSection({
        meta,
        playLabel: nextEpisodeLabel,
        creditLine,
        creditPrefix,
        showWatchedButton: isSeriesType(meta.type || this.params?.itemType) && getReleasedMainEpisodes(meta).length > 0
      });
    },
    getSeriesHeroPlayLabel() {
      if (detailShuffleSettings(this).enabled && !this.nextEpisodeToWatch) return t("shuffle_change_selection");
      const progress = this.getActiveResumeProgress();
      if (progress) {
        const season = Number(progress.season || this.nextEpisodeToWatch?.season || 0);
        const episode = Number(progress.episode || this.nextEpisodeToWatch?.episode || 0);
        return season >= 0 && episode > 0
          ? t("detail.resumeEpisodeShort", { season, episode }, "Resume S{{season}}E{{episode}}")
          : t("detail.resume", {}, "Resume");
      }
      if (this.nextEpisodeToWatch && !this.watchedEpisodeKeys?.size) {
        const { season, episode } = this.nextEpisodeToWatch;
        return `${t("detail.play", {}, "Play")} S${season} E${episode}`;
      }
      return this.nextEpisodeToWatch
        ? t(
            "detail.nextEpisodeShort",
            { season: this.nextEpisodeToWatch.season, episode: this.nextEpisodeToWatch.episode },
            "Next S{{season}}E{{episode}}"
          )
        : t("detail.play", {}, "Play");
    },
    getMovieHeroPlayLabel() {
      return this.getActiveResumeProgress() ? t("detail.resume", {}, "Resume") : t("detail.play", {}, "Play");
    },
    renderMovieHeroMarkup(meta) {
      const directorLine = Array.isArray(meta.director) ? meta.director.slice(0, 2).join(", ") : meta.director || "";
      const playableType = resolvePlayableDetailType(this.params?.itemType || meta?.type, meta);
      return this.renderHeroSection({
        meta,
        playLabel: this.getMovieHeroPlayLabel(),
        creditLine: directorLine,
        creditPrefix: t("detail.director", {}, "Director"),
        showWatchedButton: playableType !== "tv"
      });
    },
    getTrailerShellStateClasses() {
      if (!this.isTrailerPlaying) {
        return "";
      }
      const mode = ["autoplay", "background"].includes(this.trailerPlaybackMode) ? this.trailerPlaybackMode : "manual";
      // "active" is the full-screen trailer that hides the page; a background trailer only replaces the backdrop.
      return `${mode === "background" ? "" : " detail-trailer-active"} detail-trailer-${mode}${this.trailerVisualReady ? " detail-trailer-ready" : ""}`;
    },
    renderSeriesLayout(meta) {
      const backdrop = resolveDetailBackdropUrl(meta);
      const heroMarkup = this.renderSeriesHeroMarkup(meta);
      const detailDirectionClass = isRtlDetailLocale() ? " detail-rtl" : "";
      if (!this.selectedRatingSeason || !this.seriesRatingsBySeason?.[this.selectedRatingSeason]) {
        this.selectedRatingSeason = this.selectedSeason || this.episodes?.[0]?.season || 1;
      }
      const insightMarkup = this.renderSeriesInsightSection();
      const commentsMarkup = this.renderStandaloneCommentsSection();
      const companyMarkup = this.renderCompanySections(meta);
      const moreMarkup = this.renderMoreSections("series");

      const safeBackdrop = backdrop ? escapeAttribute(backdrop.replace(/'/g, "%27")) : "";
      this.container.innerHTML = `
          <div class="series-detail-shell${detailDirectionClass}${this.getTrailerShellStateClasses()}">
            <div class="series-detail-backdrop" data-backdrop-url="${escapeAttribute(backdrop || "")}"${safeBackdrop ? ` style="background-image:url('${safeBackdrop}')"` : ""}></div>
            <div class="detail-trailer-layer"></div>
            <div class="detail-trailer-loading-spinner" aria-hidden="true">${renderLoadingIndicator({ className: "player-loading-spinner-ring" })}</div>
            <div class="series-detail-vignette"></div>
            <div class="detail-bottom-shadow"></div>

            <div class="series-detail-content">
              <div id="detailHeroSection">${heroMarkup}</div>
              <div id="detailCompanySectionsMount">${companyMarkup}</div>
              <div id="detailInsightSectionMount">${insightMarkup}</div>
              <div id="detailCommentsSectionMount">${commentsMarkup}</div>
              <h3 class="twss-section-title twss-seasons-title">${escapeHtml(sectionName("seasons"))}</h3>
              <div id="detailSeasonRowMount">
                <div class="series-season-row" data-scroll-key="season-tabs">${this.renderSeasonButtons()}</div>
              </div>
              <div id="detailEpisodeTrackMount">
                <div class="series-episode-track${this.getSelectedSeasonEpisodes().length > EPISODE_VIRTUALIZATION_THRESHOLD ? " is-virtualized" : ""}" data-scroll-key="episodes:${this.selectedSeason ?? 1}">${this.renderEpisodeCards()}</div>
              </div>
              <div id="detailMoreSectionMount">${moreMarkup}</div>
            </div>

            <div id="episodeStreamChooserMount"></div>
          </div>
        `;

      ScreenUtils.indexFocusables(this.container);
      if (!this.pendingFocusRestore) {
        ScreenUtils.setInitialFocus(this.container);
      }
      this._detailHeroMarkup = heroMarkup;
      this._detailInsightMarkup = insightMarkup;
      this._detailCommentsMarkup = commentsMarkup;
      this._detailCompanyMarkup = companyMarkup;
      this._detailMoreMarkup = moreMarkup;
      this.bindDetailChrome();
      this.scheduleEpisodeVirtualizationSync(this.getRememberedEpisodeIndex());
    },
    async loadMdbListRatings(meta, token = this.detailLoadToken, prefetchedRatings = null) {
      const lookupMeta = metaWithRouteExternalIds(meta, this.params);
      const prefetched = await prefetchedRatings;
      if (token !== this.detailLoadToken) return;
      const ratingsResult =
        prefetched ||
        (await mdbListRepository
          .getRatingsForMeta(lookupMeta, this.params?.itemId || "", this.params?.itemType || "movie")
          .catch(() => null));
      if (token !== this.detailLoadToken) {
        return;
      }
      this.meta = {
        ...(this.meta || meta || {}),
        mdbListRatings: ratingsResult?.ratings || null,
        showMdbListImdb: ratingsResult?.hasImdbRating === true
      };
      this.updateRenderedDetailSections(this.meta);
    },
    renderHeroSection({ meta, playLabel, creditLine = "", creditPrefix = "", showWatchedButton = false }) {
      const shuffleSettings = LayoutPreferences.get().randomEpisodeEnabled ? detailShuffleSettings(this) : null;
      const showShuffleButton = Boolean(shuffleSettings && canShuffleDetailEpisodes(this, shuffleSettings));
      const heroTitle = meta.name || "Untitled";
      const heroDescription = meta.description || t("detail.noDescription", {}, "No description.");
      const logoOrTitle = meta.logo
        ? `<img src="${escapeAttribute(meta.logo)}" class="series-detail-logo" alt="${escapeHtml(meta.name || "logo")}" decoding="async" fetchpriority="high" />`
        : `<h1 class="series-detail-title">${escapeHtml(heroTitle)}</h1>`;
      const externalRatings = this.renderExternalRatingsRow(meta);
      const trailerSource = this.trailerSource || resolveTrailerSource(meta);
      if (!this.trailerSource && trailerSource) {
        this.trailerSource = trailerSource;
      }
      const poster = String(meta.poster || this.params?.poster || "").trim();
      const isOpen = Boolean(this.areActionsOpen);
      const inside = isOpen ? " focusable" : "";
      const genres = normalizeGenreList(meta).slice(0, 4).map(localizedGenreLabel).join(" • ");
      return `
          <section class="detail-hero-section">
            <div class="detail-hero-brand">
              ${logoOrTitle}
              <p class="detail-trailer-hint">${escapeHtml(t("detail.pressBackToReturn", {}, "Press back to return to details"))}</p>
            </div>
            <div class="twss-film">
              ${poster ? `<img class="twss-film-poster" src="${escapeAttribute(poster)}" alt="" decoding="async">` : ""}
              <div class="detail-hero-body">
                ${this.renderHeroMetaRows(meta)}
                ${externalRatings}
                ${genres ? `<p class="twss-film-genres">${escapeHtml(genres)}</p>` : ""}
                ${creditLine ? `<p class="series-detail-support">${escapeHtml(creditPrefix)}: <b>${escapeHtml(creditLine)}</b></p>` : ""}
                <div class="series-detail-description" data-action="openSynopsis" dir="${contentTextDirection(heroDescription)}"><span class="detail-synopsis-preview">${escapeHtml(heroDescription)}</span><span class="detail-synopsis-more" hidden>${escapeHtml(t("hero_synopsis_read_more"))}</span></div>
                ${this.renderResumeIndicator()}
                <div class="series-detail-actions${isOpen ? " is-open" : ""}">
                  <button class="series-primary-btn focusable" data-action="playDefault">
                    <span class="series-btn-icon">${renderPlayGlyph()}</span>
                    <span>${escapeHtml(playLabel)}</span>
                  </button>
                  ${showShuffleButton ? `<button class="series-secondary-btn twss-more-action${inside}" data-action="shuffleEpisodes" aria-label="${escapeAttribute(t("random_episode_title"))}">${escapeHtml(t(shuffleSettings.enabled ? (shuffleSettings.includeWatched ? "shuffle_enabled_all" : "shuffle_enabled_unwatched") : "random_episode_title"))}</button>` : ""}
                  ${this.getActiveResumeProgress() ? `<button class="series-secondary-btn twss-more-action${inside}" data-action="playFromBeginning">${escapeHtml(t("detail.playFromBeginning", {}, "Play from Beginning"))}</button>` : ""}
                  ${showWatchedButton ? `<button class="series-circle-btn twss-more-action${inside}${this.isMarkedWatched ? " is-selected" : ""}" data-action="toggleWatched" aria-label="${escapeAttribute(this.isMarkedWatched ? t("common.markUnwatched", {}, "Mark Unwatched") : t("common.markWatched", {}, "Mark Watched"))}">${renderWatchedGlyph(this.isMarkedWatched)}</button>` : ""}
                  <button class="series-circle-btn twss-more-action${inside}${this.isSavedInLibrary ? " is-library-selected" : ""}" data-action="toggleLibrary">
                    ${renderLibraryGlyph(this.isSavedInLibrary)}
                  </button>
                  ${this.renderRatingButton().replace("series-rating-btn focusable", `series-rating-btn twss-more-action${inside}`)}
                  <button class="series-circle-btn twss-more focusable${isOpen ? " is-selected" : ""}" data-action="moreActions" aria-label="${escapeAttribute(sectionName("more"))}"><span class="material-icons">more_horiz</span></button>
                </div>
              </div>
            </div>
          </section>
        `;
    },
    getActiveResumeProgress() {
      if (
        detailShuffleSettings(this).enabled &&
        this.shuffleResumeProgress &&
        hasWatchProgressStarted(this.shuffleResumeProgress) &&
        !isWatchProgressCompleted(this.shuffleResumeProgress)
      )
        return this.shuffleResumeProgress;
      const progress = this.resumeProgress || null;
      return progress && isWatchProgressInProgress(progress) ? progress : null;
    },
    renderResumeIndicator() {
      const progress = this.getActiveResumeProgress();
      if (!progress) {
        return "";
      }
      const percent = Math.max(1, Math.min(99, Math.round(detailProgressFraction(progress) * 100)));
      const episodeParts = [];
      const season = Number(progress.season || 0);
      const episode = Number(progress.episode || 0);
      if (season >= 0 && episode > 0) {
        episodeParts.push(`S${season}E${episode}`);
      }
      const title = String(progress.episodeTitle || "").trim();
      if (title) {
        episodeParts.push(title);
      }
      const episodeText = episodeParts.join(" - ");
      const remaining = formatResumeRemaining(progress);
      const parts = [
        t("detail.resumeAvailable", {}, "Resume available"),
        `${percent}%`,
        episodeText ? t("detail.currentEpisode", { episode: episodeText }, "Episode {{episode}}") : "",
        remaining
      ].filter(Boolean);
      return `<div class="detail-resume-indicator">${parts.map((part) => `<span>${escapeHtml(part)}</span>`).join("")}</div>`;
    },
    renderHeroMetaRows(meta) {
      const seasons = isSeriesType(meta.type || this.params?.itemType)
        ? new Set((this.episodes || []).map((episode) => Number(episode.season || 0)).filter((season) => season > 0)).size
        : 0;
      const year = (String(meta?.releaseInfo || meta?.released || meta?.year || formatMovieReleaseDate(meta) || "").match(/(?:19|20)\d\d/) || [""])[0];
      const runtime =
        formatHeroRuntime(meta?.runtime) ||
        formatRuntimeMinutes(meta?.runtimeMinutes || resolveEpisodeRuntimeForSeason(this.episodes, this.selectedSeason));
      const imdb = resolveImdbRating(meta);
      const hasExternalRatings = hasMdbListRatings(meta?.mdbListRatings);
      const parts = [year, seasons ? seasonCount(seasons) : "", runtime].filter(Boolean).map((part) => `<span>${escapeHtml(part)}</span>`);
      const age = String(meta?.ageRating || "").trim();
      if (age) parts.push(`<span class="detail-meta-badge">${escapeHtml(age)}</span>`);
      if (imdb != null && String(imdb).trim() !== "" && showStandardDetailRatings(LayoutPreferences.get().homeImdbRatingsVisibility, hasExternalRatings))
        parts.push(renderImdbBadge(String(imdb).replace(",", ".")));
      return parts.length ? `<div class="detail-meta-stack"><div class="detail-meta-row">${parts.join("")}</div></div>` : "";
    }
  };
}
