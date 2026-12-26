// Asked once, the first time something is played: by itself, or picked by hand.
import { I18n } from "../i18n/index.js";
import { PlayerSettingsStore } from "../data/local/playerSettingsStore.js";
import { TwssDialog } from "../ui/components/twssDialog.js";

export function askPlayMode(screen, onAnswer) {
  let isOver = false;
  const over = (mode) => {
    if (isOver) return;
    isOver = true;
    const dialog = screen.arrangeDialog;
    screen.arrangeDialog = null;
    dialog?.destroy?.();
    if (mode) PlayerSettingsStore.set({ streamAutoPlayMode: mode, streamAutoPlayModeChosen: true });
    onAnswer(mode);
  };
  screen.arrangeDialog = new TwssDialog({
    title: I18n.t("play_mode_question", {}, { fallback: "How should films start?" }),
    subtitle: I18n.t("play_mode_question_later", {}, { fallback: "You can change this later in Settings, under Playback." }),
    // The press that opened this may still be held down; it is not an answer.
    onKey: (key, event) => Boolean(event?.repeat && (key.isEnter || key.isSelect || Number(event?.keyCode || 0) === 13)),
    buttons: [
      { label: I18n.t("play_mode_smart", {}, { fallback: "Automatic: the best for your internet and this TV" }), key: "smart", onAction: () => over("SMART") },
      { label: I18n.t("play_mode_manual", {}, { fallback: "Manual: I pick the source" }), key: "manual", onAction: () => over("MANUAL") }
    ],
    onDismiss: () => over(null)
  }).mount(document.body);
}
