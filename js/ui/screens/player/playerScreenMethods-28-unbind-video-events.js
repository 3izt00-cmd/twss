import { playerControls, renderPlayerControl } from "../../../twss/playerBar.js";
import * as internals from "./playerScreenContext.js";

import { isTvPlaybackIntentActive, resolvePlaybackControlPaused } from "./playerPlaybackState.js";

export function createPlayerScreenMethods28() {
  const { PlayerController, Environment, clamp } = internals;

  return {
    unbindVideoEvents() {
      this.videoListeners.forEach(({ target, eventName, handler }) => {
        target?.removeEventListener?.(eventName, handler);
      });
      this.videoListeners = [];
    },
    isTvPlaybackIntentActive() {
      const ended =
        typeof PlayerController.isPlaybackEnded === "function"
          ? PlayerController.isPlaybackEnded()
          : Boolean(PlayerController.video?.ended);
      return isTvPlaybackIntentActive({
        isTvPlatform: Environment.isTv(),
        isPlaying: PlayerController.isPlaying === true,
        ended
      });
    },
    getPlaybackControlPaused() {
      return resolvePlaybackControlPaused({
        paused: this.paused,
        conversion: PlayerController.webOsDtsAudioState,
        playbackIntentActive: this.isTvPlaybackIntentActive()
      });
    },
    getControlDefinitions() {
      const next = this.resolveNextEpisodeInfo();
      const uiState = this.getPlayerUiState();
      if (this.moreActionsVisible) this.syncAspectModesForEngine?.();
      return playerControls(this, {
        isPaused: this.getPlaybackControlPaused(),
        next: Boolean(next?.hasAired && !this.nextEpisodeLaunching),
        chapters: Array.isArray(this.playerChapters) && this.playerChapters.length > 1 && this.isLivePlayback?.() !== true,
        episodes: Boolean(Array.isArray(uiState.episodesAll) && uiState.episodesAll.length),
        hasParty: Boolean(this.isPartyButtonAvailable?.()),
        speeds: this.moreActionsVisible ? this.getPlaybackSpeedOptions().length : 0,
        speed: this.moreActionsVisible ? this.getPlaybackSpeed() : 1,
        aspects: this.aspectModes,
        canSwitch: true
      });
    },
    getControlRenderSignature(controls = this.getControlDefinitions()) {
      return JSON.stringify(
        controls.map((control) => [
          control.action || "",
          control.label || "",
          control.icon || "",
          control.title || "",
          control.html || "",
          Boolean(control.isAccent)
        ])
      );
    },
    renderControlButtons() {
      if (this.isExternalFrameMode()) {
        return;
      }
      const wrap = this.uiRefs?.controlButtons;
      if (!wrap) {
        return;
      }

      if (this.isPostPlayVisible() || this.isPostPlayLoading()) {
        wrap.innerHTML = "";
        this.renderedControlSignature = "";
        this.syncPlayerOverlayLayoutState();
        return;
      }

      const controls = this.getControlDefinitions();
      const controlRenderSignature = this.getControlRenderSignature(controls);
      if (this.stickyProgressFocus && this.controlsVisible && !this.isDialogOpen() && this.isSeekBarAvailable()) {
        this.controlFocusZone = "progress";
      }
      this.controlFocusIndex = clamp(this.controlFocusIndex, 0, Math.max(0, controls.length - 1));

      const mountedButtons = Array.from(wrap.querySelectorAll(".player-control-btn"));
      const controlsMatchDom =
        mountedButtons.length === controls.length &&
        mountedButtons.every((button, index) => button.dataset.action === String(controls[index]?.action || ""));
      if (!controlsMatchDom || this.renderedControlSignature !== controlRenderSignature) {
        wrap.innerHTML = controls
          .map(renderPlayerControl)
          .join("");
      }
      this.renderedControlSignature = controlRenderSignature;

      const buttons = Array.from(wrap.querySelectorAll(".player-control-btn"));
      buttons.forEach((button, index) => {
        button.classList.toggle("focused", this.controlFocusZone === "buttons" && index === this.controlFocusIndex);
      });
      const progressShell = this.uiRefs?.progressShell;
      if (progressShell) {
        progressShell.classList.toggle("focused", this.controlFocusZone === "progress");
      }

      if (this.controlFocusZone === "progress") {
        buttons.forEach((button) => {
          if (typeof button.blur === "function") {
            button.blur();
          }
        });
        if (progressShell && document.activeElement !== progressShell && typeof progressShell.focus === "function") {
          progressShell.focus();
        }
      } else if (this.controlFocusZone === "buttons") {
        if (progressShell && document.activeElement === progressShell && typeof progressShell.blur === "function") {
          progressShell.blur();
        }
        const focusedButton = buttons[this.controlFocusIndex] || null;
        if (focusedButton && document.activeElement !== focusedButton && typeof focusedButton.focus === "function") {
          focusedButton.focus();
        }
      } else if (this.controlFocusZone === "skipIntro" || this.controlFocusZone === "nextEpisode") {
        buttons.forEach((button) => {
          if (typeof button.blur === "function") {
            button.blur();
          }
        });
        if (progressShell && document.activeElement === progressShell && typeof progressShell.blur === "function") {
          progressShell.blur();
        }
      }
      this.syncSkipIntroFocusState();
      this.renderNextEpisodeCard();
      this.syncNextEpisodeCardFocusState();
      this.syncPlayerOverlayLayoutState();
      this.renderBitmapSubtitleAtCurrentTime();
    },
    syncControlFocusDom() {
      if (this.isExternalFrameMode()) {
        return;
      }
      const wrap = this.uiRefs?.controlButtons;
      if (!wrap) {
        return;
      }

      const controls = this.getControlDefinitions();
      const buttons = Array.from(wrap.querySelectorAll(".player-control-btn"));
      const controlsMatchDom = buttons.every((button, index) => button.dataset.action === String(controls[index]?.action || ""));
      // This path is used only when focus moves. If playback state changed the
      // available controls without rendering them first, fall back to the full
      // state render instead of focusing a stale button.
      if (
        buttons.length !== controls.length ||
        !controlsMatchDom ||
        this.renderedControlSignature !== this.getControlRenderSignature(controls)
      ) {
        this.renderControlButtons();
        return;
      }

      this.controlFocusIndex = clamp(this.controlFocusIndex, 0, Math.max(0, controls.length - 1));
      buttons.forEach((button, index) => {
        button.classList.toggle("focused", this.controlFocusZone === "buttons" && index === this.controlFocusIndex);
      });

      const progressShell = this.uiRefs?.progressShell;
      progressShell?.classList.toggle("focused", this.controlFocusZone === "progress");

      if (this.controlFocusZone === "progress") {
        buttons.forEach((button) => button.blur?.());
        if (progressShell && document.activeElement !== progressShell) {
          progressShell.focus?.();
        }
      } else if (this.controlFocusZone === "buttons") {
        if (progressShell && document.activeElement === progressShell) {
          progressShell.blur?.();
        }
        const focusedButton = buttons[this.controlFocusIndex] || null;
        if (focusedButton && document.activeElement !== focusedButton) {
          focusedButton.focus?.();
        }
      } else if (this.controlFocusZone === "skipIntro" || this.controlFocusZone === "nextEpisode") {
        buttons.forEach((button) => button.blur?.());
        if (progressShell && document.activeElement === progressShell) {
          progressShell.blur?.();
        }
      }

      // Preserve the non-markup side effects of renderControlButtons().
      this.syncSkipIntroFocusState();
      this.renderNextEpisodeCard();
      this.syncNextEpisodeCardFocusState();
      this.syncPlayerOverlayLayoutState();
      this.renderBitmapSubtitleAtCurrentTime();
    },
    isDialogOpen() {
      return (
        this.subtitleDialogVisible ||
        this.subtitleTimingDialogVisible ||
        this.subtitleDelayOverlayVisible ||
        this.audioDialogVisible ||
        this.sourcesPanelVisible ||
        this.chaptersPanelVisible ||
        this.episodePanelVisible ||
        this.speedDialogVisible ||
        Boolean(this.partyPanelVisible)
      );
    },
    syncPlayerOverlayLayoutState() {
      const root = this.uiRefs?.root;
      if (!root) {
        return;
      }
      const postPlayState = this.getPostPlayState();
      const postPlayVisible = Boolean(postPlayState.isVisible);
      this.postPlayVisibleForLayout = postPlayVisible;
      const postPlayTrailer = Boolean(postPlayState.isTrailerPlaying);
      const postPlayTrailerConsumed = Boolean(postPlayVisible && postPlayState.hasAutoPlayedTrailer);
      root.classList.toggle("controls-visible", Boolean(this.controlsVisible) && !this.isExternalFrameMode() && !postPlayVisible);
      root.classList.toggle("post-play-visible", postPlayVisible);
      root.classList.toggle("post-play-loading", Boolean(postPlayState.isLoadingRecommendation));
      root.classList.toggle("post-play-trailer", postPlayTrailer);
      root.classList.toggle("post-play-trailer-consumed", postPlayTrailerConsumed);
      root.classList.toggle("post-play-returning", Boolean(postPlayState.hasReturnedToPlayer));
      this.container?.classList.toggle("post-play-visible", postPlayVisible);
      this.container?.classList.toggle("post-play-trailer", postPlayTrailer);
      this.container?.classList.toggle("post-play-trailer-consumed", postPlayTrailerConsumed);
      this.container?.classList.toggle("post-play-returning", Boolean(postPlayState.hasReturnedToPlayer));
      this.syncPostPlayPlayerSurface(postPlayState);
      this.setPostPlaySubtitleOutputHidden(postPlayVisible);
      this.syncPlayerActionOverlayOffset();
    },
    cancelPostPlayPlayerSurfaceAnimation() {
      if (this.postPlayPlayerSurfaceAnimationFrame == null) {
        return;
      }
      if (this.postPlayPlayerSurfaceAnimationUsesRaf) {
        globalThis.cancelAnimationFrame?.(this.postPlayPlayerSurfaceAnimationFrame);
      } else {
        clearTimeout(this.postPlayPlayerSurfaceAnimationFrame);
      }
      this.postPlayPlayerSurfaceAnimationFrame = null;
    }
  };
}
