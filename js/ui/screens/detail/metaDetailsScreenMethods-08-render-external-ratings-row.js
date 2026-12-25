import { sectionName } from "../../../twss/filmWords.js";
import * as internals from "./metaDetailsScreenContext.js";
import { MdbListSettingsStore, MDBLIST_PROVIDER_SETTINGS } from "../../../data/local/mdbListSettingsStore.js";

const RATING_ICONS = {
  trakt: "assets/icons/mdblist_trakt.svg",
  imdb: "assets/icons/imdb_logo_2016.svg",
  tmdb: "assets/icons/mdblist_tmdb.svg",
  letterboxd: "assets/icons/mdblist_letterboxd.svg",
  metacritic: "assets/icons/mdblist_metacritic.png",
  mal: "assets/icons/mdblist_mal.svg"
};

export function createMetaDetailsScreenMethods08() {
  const {
    ScreenUtils,
    mdbListRatingIcon,
    renderLoadingIndicator,
    EPISODE_VIRTUALIZATION_THRESHOLD,
    isRtlDetailLocale,
    resolveDetailBackdropUrl,
    isSeriesDetailMeta,
    isSeriesLikeType,
    formatMdbListRating,
    escapeHtml,
    escapeAttribute,
    captureHorizontalScrollMap
  } = internals;

  return {
    renderExternalRatingsRow(meta = {}) {
      const ratings = meta?.mdbListRatings || {};
      const settings = MdbListSettingsStore.get();
      // Android: MDBListSettings.enabledRatingOrder() drives the detail hero row.
      const items = settings.ratingOrder
        .filter(
          (provider) =>
            settings[MDBLIST_PROVIDER_SETTINGS[provider]] !== false && ratings[provider] != null && String(ratings[provider]).trim() !== ""
        )
        .map((provider) => [
          provider,
          RATING_ICONS[provider] || mdbListRatingIcon(provider, ratings[provider], ratings),
          ratings[provider]
        ]);
      if (!items.length) {
        return "";
      }
      return `
          <div class="detail-ratings-row">
            ${items
              .map(
                ([label, icon, value]) => `
              <span class="detail-rating-item">
                <img src="${icon}" alt="${escapeHtml(label)}" />
                <span>${escapeHtml(formatMdbListRating(label, value))}</span>
              </span>
            `
              )
              .join("")}
          </div>
        `;
    },
    renderCompanySections(meta = {}) {
      const production = this.renderCompanyLogosSection(
        meta.productionCompanies || meta.production_companies || [],
        sectionName("production"),
        "company"
      );
      const networks = this.renderCompanyLogosSection(meta.networks || [], sectionName("networks"), "network");
      // One row, as on Android: who shows a series, who made a film.
      return isSeriesLikeType(meta.type) ? networks || production : production || networks;
    },
    renderMovieLayout(meta) {
      const backdrop = resolveDetailBackdropUrl(meta);
      const heroMarkup = this.renderMovieHeroMarkup(meta);
      const detailDirectionClass = isRtlDetailLocale() ? " detail-rtl" : "";
      const insightMarkup = this.renderMovieInsightSection(meta);
      const commentsMarkup = this.renderStandaloneCommentsSection();
      const companyMarkup = this.renderCompanySections(meta);
      const moreMarkup = this.renderMoreSections("movie");

      const safeBackdrop = backdrop ? escapeAttribute(backdrop.replace(/'/g, "%27")) : "";
      this.container.innerHTML = `
          <div class="series-detail-shell movie-detail-shell${detailDirectionClass}${this.getTrailerShellStateClasses()}">
            <div class="series-detail-backdrop" data-backdrop-url="${escapeAttribute(backdrop || "")}"${safeBackdrop ? ` style="background-image:url('${safeBackdrop}')"` : ""}></div>
            <div class="detail-trailer-layer"></div>
            <div class="detail-trailer-loading-spinner" aria-hidden="true">${renderLoadingIndicator({ className: "player-loading-spinner-ring" })}</div>
            <div class="series-detail-vignette"></div>
            <div class="detail-bottom-shadow"></div>

            <div class="series-detail-content movie-detail-content">
              <div id="detailHeroSection">${heroMarkup}</div>
              <div id="detailCompanySectionsMount">${companyMarkup}</div>
              <div id="detailInsightSectionMount">${insightMarkup}</div>
              <div id="detailCommentsSectionMount">${commentsMarkup}</div>
              <div id="detailMoreSectionMount">${moreMarkup}</div>
            </div>
            <div id="movieStreamChooserMount"></div>
          </div>
        `;

      ScreenUtils.indexFocusables(this.container);
      if (!this.pendingFocusRestore) {
        ScreenUtils.setInitialFocus(this.container, ".movie-detail-content .focusable");
      }
      this._detailHeroMarkup = heroMarkup;
      this._detailInsightMarkup = insightMarkup;
      this._detailCommentsMarkup = commentsMarkup;
      this._detailCompanyMarkup = companyMarkup;
      this._detailMoreMarkup = moreMarkup;
      this.bindDetailChrome();
    },
    captureRenderedChromeState() {
      const content = this.getDetailContentScroller();
      this.restoredContentScrollTop = Number(content?.scrollTop || 0);
      this.restoredTrackScrollLeftByKey = captureHorizontalScrollMap(this.container);
    },
    applyDetailBackdrop(meta) {
      const node = this.container?.querySelector(".series-detail-backdrop");
      if (!(node instanceof HTMLElement)) {
        return;
      }
      const desired = resolveDetailBackdropUrl(meta);
      if (node.dataset.backdropUrl === desired) {
        return;
      }
      node.dataset.backdropUrl = desired;
      if (!desired) {
        node.style.backgroundImage = "";
        return;
      }
      const token = this.detailLoadToken;
      const apply = () => {
        if (this.detailLoadToken !== token) {
          return;
        }
        const current = this.container?.querySelector(".series-detail-backdrop");
        if (current instanceof HTMLElement && current.dataset.backdropUrl === desired) {
          current.style.backgroundImage = `url('${desired.replace(/'/g, "%27")}')`;
        }
      };
      if (typeof Image === "function") {
        const preload = new Image();
        preload.onload = apply;
        preload.onerror = apply;
        preload.src = desired;
      } else {
        apply();
      }
    },
    updateRenderedDetailSections(meta, focusRestoreOverride = null) {
      if (!this.container || !meta || !this.container.querySelector(".series-detail-shell")) {
        this.render(meta, focusRestoreOverride || null);
        return;
      }
      this._pendingSectionsMeta = meta;
      if (focusRestoreOverride) {
        this._pendingSectionsFocusRestore = focusRestoreOverride;
      }
      if (this._sectionsUpdateRaf) {
        return;
      }
      const raf = typeof requestAnimationFrame === "function" ? requestAnimationFrame : (cb) => setTimeout(cb, 16);
      this._sectionsUpdateRaf = raf(() => {
        this._sectionsUpdateRaf = null;
        const pendingMeta = this._pendingSectionsMeta;
        const pendingFocus = this._pendingSectionsFocusRestore || null;
        this._pendingSectionsMeta = null;
        this._pendingSectionsFocusRestore = null;
        if (pendingMeta) {
          this._renderDetailSectionsNow(pendingMeta, pendingFocus);
        }
      });
    },
    _renderDetailSectionsNow(meta, focusRestoreOverride = null) {
      if (!this.container || !this.container.querySelector(".series-detail-shell")) {
        return;
      }
      const focusRestore = focusRestoreOverride || this.captureDetailFocus();
      this.captureRenderedChromeState();
      const isSeries = isSeriesDetailMeta(meta, this.episodes);
      this.applyDetailBackdrop(meta);

      const heroMount = this.container.querySelector("#detailHeroSection");
      if (heroMount) {
        const heroMarkup = isSeries ? this.renderSeriesHeroMarkup(meta) : this.renderMovieHeroMarkup(meta);
        if (heroMarkup !== this._detailHeroMarkup) {
          heroMount.innerHTML = heroMarkup;
          this._detailHeroMarkup = heroMarkup;
        }
      }

      const seasonMount = this.container.querySelector("#detailSeasonRowMount");
      if (isSeries && seasonMount && !this.syncRenderedSeasonButtons()) {
        seasonMount.innerHTML = `<div class="series-season-row" data-scroll-key="season-tabs">${this.renderSeasonButtons()}</div>`;
      }

      const episodeMount = this.container.querySelector("#detailEpisodeTrackMount");
      if (isSeries && episodeMount && !this.syncRenderedEpisodeTrack()) {
        episodeMount.innerHTML = `<div class="series-episode-track${this.getSelectedSeasonEpisodes().length > EPISODE_VIRTUALIZATION_THRESHOLD ? " is-virtualized" : ""}" data-scroll-key="episodes:${this.selectedSeason ?? 1}">${this.renderEpisodeCards()}</div>`;
      }

      const insightMount = this.container.querySelector("#detailInsightSectionMount");
      if (insightMount) {
        // Tizen fast path: blind re-parses destroy live focus nodes and
        // force full layout per data arrival. Write only on change.
        const insightMarkup = isSeries ? this.renderSeriesInsightSection() : this.renderMovieInsightSection(meta);
        if (insightMarkup !== this._detailInsightMarkup) {
          insightMount.innerHTML = insightMarkup;
          this._detailInsightMarkup = insightMarkup;
        }
      }

      const commentsMount = this.container.querySelector("#detailCommentsSectionMount");
      if (commentsMount) {
        const commentsMarkup = this.renderStandaloneCommentsSection();
        if (commentsMarkup !== this._detailCommentsMarkup) {
          commentsMount.innerHTML = commentsMarkup;
          this._detailCommentsMarkup = commentsMarkup;
        }
      }

      const companyMount = this.container.querySelector("#detailCompanySectionsMount");
      if (companyMount) {
        const companyMarkup = this.renderCompanySections(meta);
        if (companyMarkup !== this._detailCompanyMarkup) {
          companyMount.innerHTML = companyMarkup;
          this._detailCompanyMarkup = companyMarkup;
        }
      }

      const moreMount = this.container.querySelector("#detailMoreSectionMount");
      if (moreMount) {
        const moreMarkup = this.renderMoreSections(isSeries ? "series" : "movie");
        if (moreMarkup !== this._detailMoreMarkup) {
          moreMount.innerHTML = moreMarkup;
          this._detailMoreMarkup = moreMarkup;
        }
      }

      ScreenUtils.indexFocusables(this.container);
      this.pendingFocusRestore = focusRestore;
      this.bindDetailChrome();
      this.scheduleEpisodeVirtualizationSync(this.getRememberedEpisodeIndex());
    },
    renderMovieInsightSection() {
      return this.renderPeopleAndTrailers("movie");
    }
  };
}
