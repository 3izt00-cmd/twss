import { I18n } from "../../../i18n/index.js";
import { renderCustomPosterSettings } from "./settingsCustomPosterSection.js";
import * as internals from "./settingsScreenContext.js";

// Android LayoutSettingsScreen: the same sections, rows, order and visibility rules.
export const CARD_WIDTH_PRESETS = [
  ["layout_preset_compact", 104],
  ["layout_preset_dense", 112],
  ["layout_preset_standard", 120],
  ["layout_preset_balanced", 126],
  ["layout_preset_comfort", 134],
  ["layout_preset_large", 140]
];
export const CARD_RADIUS_PRESETS = [
  ["layout_preset_sharp", 0],
  ["layout_preset_subtle", 4],
  ["layout_preset_classic", 8],
  ["layout_preset_rounded", 12],
  ["layout_preset_pill", 16]
];
export const CARD_DEPTH_EDGE_PRESETS = [
  ["settings_card_depth_edge_subtle", 28],
  ["settings_card_depth_edge_balanced", 42],
  ["settings_card_depth_edge_bold", 56]
];
export const CARD_DEPTH_SHEEN_PRESETS = [
  ["settings_card_depth_sheen_off", 0],
  ["settings_card_depth_sheen_soft", 10],
  ["settings_card_depth_sheen_bright", 16]
];
export const CARD_DEPTH_COVERAGE_PRESETS = [
  ["settings_card_depth_coverage_top", 0],
  ["settings_card_depth_coverage_half", 50],
  ["settings_card_depth_coverage_full", 100]
];

/** Android focusedPosterHasOptions: Grid has no focused poster options. */
export function layoutFocusedPosterHasOptions(layout = {}) {
  return String(layout.homeLayout || "").toLowerCase() !== "grid";
}

const sayLayout = (words) => words[I18n.isRtl() ? 1 : 0];

/** The rows as our Android TVs name them. */
const LAYOUT_CARDS = [
  {
    name: ["HOME", "الرئيسية"],
    rows: [
      ["homeContent", ["Home Layout", "ترتيب الرئيسية"], ["Home page, what shows on it, and how cards behave.", "ضبط تنسيق الصفحة الرئيسية، وظهور المحتوى، وسلوك البطاقات"]],
      ["continueWatching", ["Continue Watching", "كمّل مشاهدتك"], ["Settings of the row for going on.", "إعدادات قسم متابعة المشاهدة."]],
      ["posterCard", ["Poster Card Style", "شكل البوسترات"], ["Card width and corners.", "ضبط عرض البطاقة وزوايا الانحناء."]],
      ["customPosters", ["Custom posters", "بوسترات خاصة"], ["Posters from a service of yours.", "بوسترات من خدمة عندك"]]
    ]
  },
  { name: ["STREAMS", "مصادر البث"], rows: [["streams", ["Source list", "قائمة المصادر"], ["How streams are shown, and badge rules.", "طريقة عرض نتائج البث وقواعد روابط الشارات."]]] },
  { name: ["DETAIL PAGE", "صفحة التفاصيل"], rows: [["detailPage", ["Detail Page", "صفحة التفاصيل"], ["What a film's page shows.", "وش يطلع في صفحة الفيلم"]]] }
];

export function renderLayoutMarkup(model) {
  const { HOME_LAYOUT_OPTIONS, SECTION_META, t } = internals;
  const expanded = this.expandedSections.layout;
  const layout = model.layout;
  const selectedLayout = String(layout.homeLayout || "").toLowerCase();
  const isModern = selectedLayout === "modern";
  const isClassic = selectedLayout === "classic";
  const presets = (list) => list.map(([key, value]) => ({ label: t(key), value }));
  const setLayout = (partial) => internals.LayoutPreferences.set(partial);
  const label = (text) => this.renderSectionLabel(text);

  const homeLayoutBody = `
          <div class="settings-stack">
            <div class="settings-layout-grid">
              ${HOME_LAYOUT_OPTIONS.map((option) =>
                this.renderLayoutCard(option, selectedLayout === option.id, `layout:layout:${option.id}`)
              ).join("")}
            </div>
            ${
              isModern
                ? this.renderToggleRow({
                    focusKey: "layout:modernHeroFullScreenBackdrop",
                    title: t("layout_fullscreen_hero_backdrop"),
                    subtitle: t("layout_fullscreen_hero_backdrop_sub"),
                    checked: Boolean(layout.modernHeroFullScreenBackdropEnabled)
                  })
                : ""
            }
            ${
              isClassic
                ? this.renderToggleRow({
                    focusKey: "layout:classicFocusGradient",
                    title: t("layout_classic_focus_gradient"),
                    subtitle: t("layout_classic_focus_gradient_sub"),
                    checked: Boolean(layout.classicFocusGradientEnabled)
                  })
                : ""
            }
            ${
              !isModern
                ? this.renderToggleRow({
                    focusKey: "layout:heroSection",
                    title: t("layout_show_hero"),
                    subtitle: t("layout_show_hero_sub"),
                    checked: Boolean(layout.heroSectionEnabled)
                  })
                : ""
            }
            ${
              !isModern && layout.heroSectionEnabled
                ? this.renderActionRow({
                    focusKey: "layout:heroCatalogs",
                    title: t("layout_hero_catalogs"),
                    subtitle: t("layout_hero_catalogs_sub"),
                    value: layout.heroCatalogKeys?.length ? String(layout.heroCatalogKeys.length) : ""
                  })
                : ""
            }
          </div>
        `;

  if (model.experience?.mode === "ESSENTIAL") {
    return `
            ${this.renderSectionHeader({
              labelKey: "layout_title",
              subtitleKey: "layout_selection_subtitle"
            })}
            <div class="settings-group-card"><div class="settings-stack">${homeLayoutBody}</div></div>`;
  }

  const homeRatingsShown = layout.homeImdbRatingsVisibility !== "HIDE_ALL";
  const homeContentBody = `
          <div class="settings-stack">
            ${
              isModern
                ? this.renderToggleRow({
                    focusKey: "layout:modernPosterLabels",
                    title: t("layout_poster_labels"),
                    subtitle: t("layout_modern_poster_labels_sub"),
                    checked: Boolean(layout.modernPosterLabelsEnabled)
                  })
                : `${this.renderToggleRow({
                    focusKey: "layout:posterLabels",
                    title: t("layout_poster_labels"),
                    subtitle: t("layout_poster_labels_sub"),
                    checked: Boolean(layout.posterLabelsEnabled)
                  })}${this.renderToggleRow({
                    focusKey: "layout:addonName",
                    title: t("layout_addon_name"),
                    subtitle: t("layout_addon_name_sub"),
                    checked: Boolean(layout.catalogAddonNameEnabled)
                  })}`
            }
            ${this.renderToggleRow({
              focusKey: "layout:catalogType",
              title: t("layout_catalog_type"),
              subtitle: t("layout_catalog_type_sub"),
              checked: Boolean(layout.catalogTypeSuffixEnabled)
            })}
            ${this.renderToggleRow({
              focusKey: "layout:hideUnreleased",
              title: t("layout_hide_unreleased"),
              subtitle: t("layout_hide_unreleased_sub"),
              checked: Boolean(layout.hideUnreleasedContent)
            })}
            ${this.renderToggleRow({
              focusKey: "layout:homeImdbRatings",
              title: t("layout_overall_ratings"),
              subtitle: homeRatingsShown ? t("layout_overall_ratings_sub_on") : t("layout_overall_ratings_sub_off"),
              checked: homeRatingsShown
            })}
            ${
              // Grid only shows descriptions in the hero carousel, Classic also in expanded cards.
              isModern || layout.heroSectionEnabled || (isClassic && layout.focusedPosterBackdropExpandEnabled)
                ? this.renderToggleRow({
                    focusKey: "layout:heroDescriptionAutoScroll",
                    title: t("layout_hero_description_auto_scroll"),
                    subtitle: t("layout_hero_description_auto_scroll_sub"),
                    checked: Boolean(layout.heroDescriptionAutoScrollEnabled)
                  })
                : ""
            }
          </div>
        `;

  const continueWatchingEnabled = layout.continueWatchingEnabled !== false;
  const cwStyle = String(layout.continueWatchingCardStyle || "card");
  const episodeThumbnailsApply = cwStyle !== "poster";
  const cwClickAction = String(layout.continueWatchingClickAction || "STREAM");
  const cwSortMode = String(layout.continueWatchingSortMode || "default");
  const continueWatchingBody = `
          <div class="settings-stack">
            ${this.renderToggleRow({
              focusKey: "layout:continueWatchingEnabled",
              title: t("layout_cw_enabled"),
              subtitle: t("layout_cw_enabled_sub"),
              checked: continueWatchingEnabled
            })}
            ${
              continueWatchingEnabled
                ? `
            <div class="settings-layout-grid settings-cw-style-grid">
              ${["card", "wide", "poster"]
                .map((style) => {
                  const focusKey = `layout:continueWatchingCardStyle:${style}`;
                  this.actionMap.set(focusKey, () => setLayout({ continueWatchingCardStyle: style }));
                  return this.renderLayoutCard(
                    { id: `cw-${style}`, labelKey: `layout_cw_card_style_${style}` },
                    cwStyle === style,
                    focusKey
                  );
                })
                .join("")}
            </div>
            ${this.renderToggleRow({
              focusKey: "layout:useEpisodeThumbnailsInCw",
              title: t(episodeThumbnailsApply ? "layout_use_episode_thumbnails_cw" : "layout_use_episode_thumbnails_calendar"),
              subtitle: t(episodeThumbnailsApply ? "layout_use_episode_thumbnails_cw_sub" : "layout_use_episode_thumbnails_calendar_sub"),
              checked: layout.useEpisodeThumbnailsInCw !== false
            })}
            ${
              layout.useEpisodeThumbnailsInCw !== false
                ? this.renderToggleRow({
                    focusKey: "layout:blurContinueWatchingNextUp",
                    title: t(episodeThumbnailsApply ? "layout_blur_cw_next_up" : "layout_blur_calendar"),
                    subtitle: t(episodeThumbnailsApply ? "layout_blur_cw_next_up_sub" : "layout_blur_calendar_sub"),
                    checked: Boolean(layout.blurContinueWatchingNextUp)
                  })
                : ""
            }
            ${this.renderToggleRow({
              focusKey: "layout:nextUpFromFurthest",
              title: t("layout_next_up_furthest_episode"),
              subtitle: t("layout_next_up_furthest_episode_sub"),
              checked: layout.nextUpFromFurthestEpisode !== false
            })}
            ${this.renderToggleRow({
              focusKey: "layout:showUnairedNextUp",
              title: t("layout_show_unaired_next_up"),
              subtitle: t("layout_show_unaired_next_up_sub"),
              checked: layout.showUnairedNextUp !== false
            })}
            ${this.renderToggleRow({
              focusKey: "layout:showPremieresInCw",
              title: t("layout_show_premieres_in_cw"),
              subtitle: t("layout_show_premieres_in_cw_sub"),
              checked: layout.showPremieresInCw !== false
            })}
            ${this.renderActionRow({
              focusKey: "layout:continueWatchingClickAction",
              title: t("layout_cw_click_action"),
              subtitle: t("layout_cw_click_action_sub"),
              value: t(
                cwClickAction === "DETAILS"
                  ? "layout_cw_click_details"
                  : cwClickAction === "DETAILS_FOR_UPCOMING"
                    ? "layout_cw_click_details_upcoming"
                    : "layout_cw_click_stream"
              )
            })}
            ${this.renderActionRow({
              focusKey: "layout:continueWatchingSortMode",
              title: t("layout_cw_sort_mode"),
              subtitle: t("layout_cw_sort_mode_sub"),
              value: t(
                cwSortMode === "split_upcoming"
                  ? "layout_cw_sort_split_upcoming"
                  : cwSortMode === "streaming_style"
                    ? "layout_cw_sort_streaming"
                    : "layout_cw_sort_default"
              )
            })}`
                : ""
            }
          </div>
        `;

  const posterCardBody = `
          <div class="settings-stack">
            ${this.renderOptionChipRow({
              focusPrefix: "layout:posterWidth",
              title: t("layout_card_width"),
              options: presets(CARD_WIDTH_PRESETS),
              selectedValue: Number(layout.posterCardWidthDp),
              onSelect: (value) => setLayout({ posterCardWidthDp: value })
            })}
            ${this.renderOptionChipRow({
              focusPrefix: "layout:posterRadius",
              title: t("layout_card_radius"),
              options: presets(CARD_RADIUS_PRESETS),
              selectedValue: Number(layout.posterCardCornerRadiusDp),
              onSelect: (value) => setLayout({ posterCardCornerRadiusDp: value })
            })}
            ${this.renderToggleRow({
              focusKey: "layout:modernLandscapePosters",
              title: t("layout_landscape_posters"),
              subtitle: t("layout_landscape_posters_sub"),
              checked: Boolean(layout.modernLandscapePostersEnabled)
            })}
            ${this.renderToggleRow({
              focusKey: "layout:alwaysShowLandscapeClearlogo",
              title: t("layout_always_show_landscape_clearlogo"),
              subtitle: t("layout_always_show_landscape_clearlogo_sub"),
              checked: Boolean(layout.alwaysShowLandscapeClearlogo)
            })}
            ${this.renderToggleRow({
              focusKey: "layout:showLibraryBadge",
              title: t("layout_show_library_badge"),
              subtitle: t("layout_show_library_badge_sub"),
              checked: layout.showLibraryBadge !== false
            })}
            ${this.renderActionRow({ focusKey: "layout:posterCardReset", title: t("layout_reset_default"), icon: "" })}
          </div>
        `;

  const trailerAutoplayEnabled = Boolean(model.player?.trailerAutoplay);
  const detailRatings = String(layout.detailImdbRatingsVisibility || "SHOW_ALL");
  const overlayStyle = String(layout.episodeOptionsOverlayStyle || "BLUR");
  const detailPageBody = `
          <div class="settings-stack">
            ${label(t("layout_detail_group_episodes"))}
            ${this.renderActionRow({
              focusKey: "layout:detail:episodeOptionsOverlay",
              title: t("layout_episode_options_overlay"),
              subtitle: t("layout_episode_options_overlay_sub"),
              value: t(
                overlayStyle === "NONE"
                  ? "layout_episode_options_overlay_none"
                  : overlayStyle === "ARTWORK"
                    ? "layout_episode_options_overlay_artwork"
                    : "layout_episode_options_overlay_blur"
              )
            })}
            ${this.renderToggleRow({
              focusKey: "layout:detail:shuffle",
              title: t("random_episode_title"),
              subtitle: t("layout_random_episode_sub"),
              checked: Boolean(layout.randomEpisodeEnabled)
            })}
            ${this.renderToggleRow({
              focusKey: "layout:detail:seasonPosters",
              title: t("layout_season_posters"),
              subtitle: t("layout_season_posters_sub"),
              checked: layout.detailSeasonPostersEnabled === true
            })}
            ${this.renderToggleRow({
              focusKey: "layout:detail:blurUnwatched",
              title: t("layout_blur_unwatched"),
              subtitle: t("layout_blur_unwatched_sub"),
              checked: Boolean(layout.blurUnwatchedEpisodes)
            })}
            ${this.renderActionRow({
              focusKey: "layout:detail:episodeRatings",
              title: t("layout_episode_ratings"),
              subtitle: t("layout_episode_ratings_sub"),
              value: t(
                detailRatings === "HIDE_UNWATCHED_EPISODES"
                  ? "layout_ratings_hide_unwatched"
                  : detailRatings === "HIDE_EPISODES" || detailRatings === "HIDE_ALL"
                    ? "layout_ratings_hide"
                    : "layout_ratings_show"
              )
            })}
            ${label(t("layout_detail_group_trailers"))}
            ${this.renderToggleRow({
              focusKey: "layout:detail:trailerAutoplay",
              title: t("audio_autoplay_trailers"),
              subtitle: t("audio_autoplay_trailers_sub"),
              checked: trailerAutoplayEnabled
            })}
            ${
              trailerAutoplayEnabled
                ? `${this.renderToggleRow({
                    focusKey: "layout:detail:trailerBackground",
                    title: t("layout_trailer_play_in_background"),
                    subtitle: t("layout_trailer_play_in_background_sub"),
                    checked: layout.trailerPlayInBackground === true
                  })}${
                    layout.trailerPlayInBackground === true
                      ? this.renderToggleRow({
                          focusKey: "layout:detail:trailerPauseOnScroll",
                          title: t("layout_trailer_pause_on_scroll"),
                          subtitle: t("layout_trailer_pause_on_scroll_sub"),
                          checked: layout.trailerPauseOnScroll !== false
                        })
                      : ""
                  }${this.renderActionRow({
                    focusKey: "layout:detail:trailerDelay",
                    title: t("audio_trailer_delay"),
                    value: `${model.player?.trailerDelaySeconds ?? 7}s`
                  })}`
                : ""
            }
            ${this.renderToggleRow({
              focusKey: "layout:detail:trailerSubtitles",
              title: t("layout_trailer_subtitles"),
              subtitle: t("layout_trailer_subtitles_sub"),
              checked: model.player?.trailerSubtitles === true
            })}
            ${this.renderToggleRow({
              focusKey: "layout:detail:trailerButton",
              title: t("layout_trailer_button"),
              subtitle: t("layout_trailer_button_sub"),
              checked: Boolean(layout.detailPageTrailerButtonEnabled)
            })}
            ${label(t("layout_detail_group_metadata"))}
            ${this.renderToggleRow({
              focusKey: "layout:detail:preferExternalMeta",
              title: t("layout_prefer_external_meta"),
              subtitle: t("layout_prefer_external_meta_sub"),
              checked: layout.preferExternalMetaAddonDetail !== false
            })}
            ${this.renderToggleRow({
              focusKey: "layout:showFullReleaseDate",
              title: t("layout_show_full_release_date"),
              subtitle: t("layout_show_full_release_date_sub"),
              checked: layout.showFullReleaseDate !== false
            })}
          </div>
        `;

  const groups = [
    ["homeContent", "", "", "", homeContentBody],
    ["continueWatching", "", "", "", continueWatchingBody],
    ["posterCard", "", "", "", posterCardBody],
    [
      "customPosters",
      "photo_library",
      "layout_custom_poster_title",
      "layout_section_custom_poster_desc",
      `<div class="settings-stack">${renderCustomPosterSettings.call(this)}</div>`
    ],
    ["detailPage", "description", "layout_section_detail", "layout_section_detail_desc", detailPageBody],
    [
      "streams",
      "view_list",
      "layout_section_streams",
      "layout_section_streams_desc",
      `<div class="settings-stack">${this.renderStreamsGroupBody(model)}</div>`
    ]
  ].filter(Boolean);

  return `
          ${this.renderSectionHeader(SECTION_META.find((item) => item.id === "layout"))}
          ${LAYOUT_CARDS.map(
            (card) => `<div class="settings-group-card">
            <div class="settings-group-heading"><div class="settings-group-title">${sayLayout(card.name)}</div></div>
            <div class="settings-stack">${card.rows
              .map(([id, title, subtitle]) =>
                this.renderCollapsibleRow({
                  focusKey: `layout:toggle:${id}`,
                  title: sayLayout(title),
                  subtitle: sayLayout(subtitle),
                  expanded: Boolean(expanded[id]),
                  bodyHtml: groups.find((group) => group[0] === id)[4]
                })
              )
              .join("")}</div>
          </div>`
          ).join("")}
        `;
}
