import { SETTINGS_GROUPS, groupOf, isGroup, renderGroup } from "../../../twss/settingsGroups.js";
import { isWatchPartySectionVisible } from "./settingsWatchPartySection.js";
import {
  getUpdateState,
  isUpdateControllerActive,
  requestManualUpdateCheck,
  setAutoInstallEnabled,
  setAutoInstallNoticeEnabled,
  setUpdateBannerEnabled
} from "../../../core/update/updateController.js";
import { renderWatchPartySection } from "./settingsWatchPartySection.js";
import * as internals from "./settingsScreenContext.js";

export function createSettingsScreenMethods12() {
  const {
    Router,
    ScreenUtils,
    Platform,
    renderMemberBrandWordmark,
    bindRootSidebarEvents,
    renderRootSidebar,
    getLatestAppUpdate,
    showAppUpdatePrompt,
    CURRENT_APP_VERSION,
    SETTINGS_VERSION_LABEL,
    PRIVACY_URL,
    SECTION_META,
    clamp,
    t,
    escapeHtml,
    syncLayoutPreviewMetricsSoon,
    updateSettingsScrollIndicatorsSoon,
    bindSettingsScrollIndicators,
    getSettingsSectionById,
    updateSettingsRailIndicators,
    updateSettingsRailIndicatorsSoon,
    captureSettingsScrollState,
    restoreSettingsScrollState
  } = internals;

  return {
    renderTraktStatsStrip(stats, isLoading) {
      const values = isLoading
        ? ["...", "...", "...", "..."]
        : [
            stats?.moviesWatched ?? "-",
            stats?.showsWatched ?? "-",
            stats?.episodesWatched ?? "-",
            stats?.totalWatchedHours == null ? "-" : `${stats.totalWatchedHours}h`
          ];
      const labels = [
        t("trakt_stat_movies", {}, "Movies"),
        t("trakt_stat_shows", {}, "Shows"),
        t("trakt_stat_episodes", {}, "Episodes"),
        t("trakt_stat_watched_hours", {}, "Watched Hours")
      ];
      return `
          <div class="settings-trakt-stats">
            <div class="settings-trakt-stats-label">${escapeHtml(t("trakt_cached_label", {}, "Cached"))}</div>
            <div class="settings-trakt-stats-line" aria-hidden="true"></div>
            <div class="settings-trakt-stats-row">
              ${values
                .map(
                  (value, index) => `
                <div class="settings-trakt-stat">
                  <strong>${escapeHtml(value)}</strong>
                  <span>${escapeHtml(labels[index])}</span>
                </div>
              `
                )
                .join("")}
            </div>
            <div class="settings-trakt-stats-line" aria-hidden="true"></div>
          </div>
        `;
    },
    renderAboutSection(model = this.model) {
      const updateControlsActive = Platform.isTizen() || isUpdateControllerActive();
      this.actionMap.set("about:privacy", () => {
        window.open?.(PRIVACY_URL, "_blank");
      });
      this.actionMap.set("about:supporters", () => Router.navigate("supportersContributors"));
      this.actionMap.set("about:licenses", () => Router.navigate("licensesAttributions"));
      if (updateControlsActive) {
        this.actionMap.set("about:updateBanner", async () => {
          setUpdateBannerEnabled(!getUpdateState().updateBannerEnabled);
          await this.render({ refreshModel: false });
        });
        this.actionMap.set("about:autoInstall", async () => {
          setAutoInstallEnabled(!getUpdateState().autoInstallEnabled);
          await this.render({ refreshModel: false });
        });
        this.actionMap.set("about:autoInstallNotice", async () => {
          setAutoInstallNoticeEnabled(!getUpdateState().autoInstallNoticeEnabled);
          await this.render({ refreshModel: false });
        });
      }
      this.actionMap.set("about:checkUpdates", async () => {
        if (updateControlsActive) {
          void requestManualUpdateCheck();
          return;
        }
        this.aboutUpdateStatus = t("update_checking", {}, "Checking for updates…");
        await this.render({ refreshModel: false });
        try {
          const update = await getLatestAppUpdate({ currentVersion: CURRENT_APP_VERSION });
          this.aboutUpdateStatus = update ? String(update.tag || "") : t("update_latest_version", {}, "You’re using the latest version.");
          if (update) showAppUpdatePrompt(update);
        } catch (_) {
          this.aboutUpdateStatus = t("update_error_check_failed", {}, "Update check failed");
        }
        await this.render({ refreshModel: false });
      });

      return `
          ${this.renderSectionHeader(SECTION_META.find((item) => item.id === "about"))}
          <div class="settings-group-card settings-group-card-fill">
            <div class="settings-about-brand">
              ${renderMemberBrandWordmark({
                access: model?.memberAccess,
                imageClass: "settings-about-logo",
                wrapperClass: "settings-about-wordmark"
              })}
              <p class="settings-about-copy">${t("settings.about.madeWithLove")}</p>
              <p class="settings-about-copy">${t("settings.about.version", { version: SETTINGS_VERSION_LABEL })}</p>
            </div>
            <div class="settings-stack">
              ${
                updateControlsActive
                  ? (() => {
                      const updateState = getUpdateState();
                      return `
                        ${this.renderToggleRow({
                          focusKey: "about:updateBanner",
                          title: t("about_update_banner_title", {}, "Automatic update banner"),
                          subtitle: t("about_update_banner_subtitle", {}, "Show a banner when a new version is available"),
                          checked: updateState.updateBannerEnabled
                        })}
                        ${
                          updateState.autoInstallSupported
                            ? this.renderToggleRow({
                                focusKey: "about:autoInstall",
                                title: t("about_update_auto_install_title", {}, "Install updates automatically"),
                                subtitle: t(
                                  "about_update_auto_install_subtitle",
                                  {},
                                  "Download new versions in the background and install them while the device is idle"
                                ),
                                checked: updateState.autoInstallEnabled
                              })
                            : ""
                        }
                        ${
                          updateState.autoInstallSupported && updateState.autoInstallEnabled
                            ? this.renderToggleRow({
                                focusKey: "about:autoInstallNotice",
                                title: t("about_update_auto_install_notice_title", {}, "Notify after automatic updates"),
                                subtitle: t(
                                  "about_update_auto_install_notice_subtitle",
                                  {},
                                  "Show a banner on the next launch after the app updates itself"
                                ),
                                checked: updateState.autoInstallNoticeEnabled
                              })
                            : ""
                        }
                      `;
                    })()
                  : ""
              }
              ${this.renderActionRow({
                focusKey: "about:checkUpdates",
                title: t("about_check_updates", {}, "Check for updates"),
                subtitle: updateControlsActive
                  ? t("about_check_updates_subtitle", {}, "Download latest release")
                  : this.aboutUpdateStatus || t("about_check_updates_subtitle", {}, "Check the latest release for manual installation")
              })}
              ${this.renderActionRow({
                focusKey: "about:licenses",
                title: t("about_licenses_attributions", {}, "Licenses & Attribution"),
                subtitle: t("licenses_attributions_section_data", {}, "Data & services")
              })}
            </div>
          </div>
        `;
    },
    /** A page takes the place of its group's tiles; the remote starts on the page's first row. */
    async openSettingsPage(sectionId) {
      this.setActiveSection(sectionId);
      this.integrationView = "hub";
      this.focusZone = "content";
      await this.render({ refreshModel: false });
      const rows = Array.from(this.container.querySelectorAll(".settings-content-focusable"));
      const first = rows.find((row) => row.dataset.focusKey !== "page:back") || rows[0];
      this.contentFocusKey = first ? String(first.dataset.focusKey || "") : null;
      this.applyFocus();
    },
    async closeSettingsPage() {
      const page = this.activeSection;
      this.setActiveSection(groupOf(page)?.id || SETTINGS_GROUPS[1].id);
      this.focusZone = "content";
      this.contentFocusKey = `tile:${page}`;
      await this.render({ refreshModel: false });
      this.applyFocus();
    },
    renderSection(section, model) {
      if (isGroup(section.id)) return renderGroup(this, section.id);
      if (section.id === "account") return this.renderAccountSection(model);
      if (section.id === "profiles") return this.renderProfilesSection(model);
      if (section.id === "watchParty") return renderWatchPartySection.call(this);
      if (section.id === "appearance") return this.renderAppearanceSection(model);
      if (section.id === "layout") return this.renderLayoutSection(model);
      if (section.id === "contentDiscovery") return this.renderContentDiscoverySection();
      if (section.id === "plugins") return this.renderPluginsSection(model);
      if (section.id === "integration") return this.renderIntegrationSection(model);
      if (section.id === "playback") return this.renderPlaybackSection(model);
      if (section.id === "trakt") return this.renderTrackingSection();
      if (section.id === "advanced") return this.renderAdvancedSection(model);
      return this.renderAboutSection(model);
    },
    async render({ refreshModel = true, skipUnchangedContent = false, cacheOnly = false } = {}) {
      if (!this.isMounted || !this.container) {
        return;
      }
      const mountToken = this.settingsMountToken;
      if (refreshModel || !this.model) {
        this.model = await this.collectModel({ cacheOnly });
      }
      if (!this.isMounted || !this.container || mountToken !== this.settingsMountToken) {
        return;
      }
      this.layoutPrefs = this.model.layout;
      this.sidebarExpanded = Boolean(this.layoutPrefs?.modernSidebar && this.sidebarExpanded);
      this.visibleSections = SETTINGS_GROUPS;
      this.isWatchPartyShown = isWatchPartySectionVisible();
      this.actionMap = new Map();
      if (!groupOf(this.activeSection)) this.setActiveSection("group:look");
      this.navIndex = clamp(
        Number.isFinite(this.navIndex) ? this.navIndex : SETTINGS_GROUPS.indexOf(groupOf(this.activeSection)),
        0,
        SETTINGS_GROUPS.length - 1
      );
      const section = isGroup(this.activeSection) ? groupOf(this.activeSection) : getSettingsSectionById(this.activeSection);
      this.actionMap.set("page:back", () => this.closeSettingsPage());
      this.ensureExpandedState(section.id);
      this.persistUiState();

      this.ensureShell();

      const shell = this.container.querySelector(".settings-shell");
      if (shell) {
        shell.dataset.settingsStyle = String(this.model.theme.settingsUiStyle || "CLASSIC").toLowerCase();
        const enterClass = ScreenUtils.routeEnterClass(this, this.settingsRouteEnterPending, " settings-route-enter");
        shell.classList.toggle("settings-route-enter", enterClass === " settings-route-enter");
        shell.classList.toggle("tizen-fade-enter", enterClass === " tizen-fade-enter");
        // No reflow to restart the enter animation: cleanup empties the
        // container, so the shell is new here and its animation starts on the
        // first style pass. The forced layout cost every settings open.
      }

      const rootSidebarSlot = this.container.querySelector("[data-settings-root-sidebar]");
      const navSlot = this.container.querySelector("[data-settings-nav]");
      const contentSlot = this.container.querySelector("[data-settings-content]");
      const dialogSlot = this.container.querySelector("[data-settings-dialog]");

      const rootSidebarHtml = renderRootSidebar({
        selectedRoute: "settings",
        profile: this.sidebarProfile,
        layout: this.layoutPrefs,
        expanded: Boolean(this.sidebarExpanded),
        pillIconOnly: Boolean(this.pillIconOnly)
      });
      if (rootSidebarSlot && rootSidebarSlot.innerHTML !== rootSidebarHtml) {
        rootSidebarSlot.innerHTML = rootSidebarHtml;
      }

      const navSignature = `${this.visibleSections.map((item) => item.id).join(",")}|${this.model?.theme?.language || ""}|${this.model?.experience?.mode || ""}`;
      if (navSlot) {
        const canUpdateNavInPlace = typeof navSlot.querySelectorAll === "function" && this.renderedNavSignature === navSignature;
        const navItems = canUpdateNavInPlace ? navSlot.querySelectorAll(".settings-nav-item") : null;
        if (navItems && navItems.length === this.visibleSections.length) {
          navItems.forEach((node, index) => {
            const isSelected = this.visibleSections[index]?.id === groupOf(this.activeSection)?.id;
            node.classList.toggle("selected", isSelected);
            node.setAttribute("aria-selected", isSelected ? "true" : "false");
          });
        } else {
          const navHtml = this.renderNav();
          if (navSlot.innerHTML !== navHtml) {
            navSlot.innerHTML = navHtml;
          }
          this.renderedNavSignature = navSignature;
        }
      }
      if (navSlot && this.railScrollNode !== navSlot) {
        if (this.railScrollNode && this.handleRailScrollBound) {
          this.railScrollNode.removeEventListener("scroll", this.handleRailScrollBound);
        }
        this.handleRailScrollBound = () => {
          if (navSlot._settingsRailSpringActiveX || navSlot._settingsRailSpringActiveY) {
            return;
          }
          this.railScrollTop = Number(navSlot.scrollTop || 0);
          updateSettingsRailIndicators(navSlot);
        };
        navSlot.addEventListener("scroll", this.handleRailScrollBound, { passive: true });
        this.railScrollNode = navSlot;
      }
      if (navSlot && Number.isFinite(this.restoreRailScrollTop)) {
        if (navSlot.settingsScrollAnimationFrame) {
          cancelAnimationFrame(navSlot.settingsScrollAnimationFrame);
          navSlot.settingsScrollAnimationFrame = null;
        }
        navSlot.scrollTop = clamp(this.restoreRailScrollTop, 0, Math.max(0, navSlot.scrollHeight - navSlot.clientHeight));
        this.railScrollTop = Number(navSlot.scrollTop || 0);
        this.restoreRailScrollTop = null;
      }
      updateSettingsRailIndicatorsSoon(navSlot);

      const sectionChanged = this.renderedSectionId !== section.id;
      this.renderedSectionId = section.id;
      if (contentSlot) {
        // Always build the markup: it also registers the section's actions.
        const rawSectionHtml = this.renderSection(section, this.model);
        const hadContent = Boolean(contentSlot.firstElementChild);
        const sectionHtml = !sectionChanged && hadContent ? rawSectionHtml.replace("settings-slide-panel ", "") : rawSectionHtml;
        // The mount-time background refresh usually yields the same section;
        // rebuilding it only re-ran the scroll capture and a full restyle.
        const contentUnchanged = skipUnchangedContent && hadContent && !sectionChanged && this.renderedSectionHtml === rawSectionHtml;
        if (!contentUnchanged) {
          // A freshly mounted slot has no scroll position to keep.
          const previousScrollState = !sectionChanged && hadContent ? captureSettingsScrollState(contentSlot) : null;
          contentSlot.innerHTML = sectionHtml;
          this.renderedSectionHtml = rawSectionHtml;
          if (previousScrollState) {
            restoreSettingsScrollState(contentSlot, previousScrollState);
          }
          if (sectionChanged) {
            contentSlot.classList.remove("is-section-transitioning");
            if (hadContent && !ScreenUtils.shouldSkipRouteEnter?.(this)) {
              // Restart the transition on reused content; new content animates anyway.
              void contentSlot.offsetWidth;
            }
            contentSlot.classList.add("is-section-transitioning");
          } else {
            contentSlot.classList.remove("is-section-transitioning");
          }
        }
      }

      const dialogHtml = this.optionDialog ? this.renderOptionDialog() : this.renderTextDialog();
      if (dialogSlot && dialogSlot.innerHTML !== dialogHtml) {
        dialogSlot.innerHTML = dialogHtml;
      }
      if (dialogSlot && typeof this.optionDialog?.onRender === "function") {
        this.optionDialog.onRender(dialogSlot);
      }
      this.bindTextDialogEvents();

      bindRootSidebarEvents(this.container, {
        currentRoute: "settings",
        onSelectedAction: () => this.closeSidebarToNav(),
        onExpandSidebar: () => this.openSidebar()
      });
      ScreenUtils.indexFocusables(this.container);
      bindSettingsScrollIndicators(this.container);
      this.settingsRouteEnterPending = false;
      this.applyFocus();
      syncLayoutPreviewMetricsSoon(this.container);
      updateSettingsRailIndicatorsSoon(navSlot);
      updateSettingsScrollIndicatorsSoon(contentSlot);
    }
  };
}
