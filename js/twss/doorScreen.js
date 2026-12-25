// The door: signing in, making an account, coming in with a code or without anything. It is also the
// account page, once somebody is in.
import "./sharedParts.js";
import { Router } from "../ui/navigation/routerState.js";
import { ScreenUtils } from "../ui/navigation/screen.js";
import { focusWithoutScroll } from "../ui/navigation/focusWithoutScroll.js";
import { LocalStore } from "../core/storage/localStore.js";
import { I18n } from "../i18n/index.js";
import { TwssAccount } from "./account.js";
import { doorWords } from "./doorWords.js";

const GATE_KEY = "skipAuthQrGate";

const escapeHtml = (value) =>
  String(value == null ? "" : value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");

function isArabic() {
  const language = I18n.getLocale ? I18n.getLocale() : document.documentElement.lang;
  return /^ar/i.test(String(language || navigator.language || ""));
}

export const TwssDoorScreen = {
  async mount() {
    this.container = document.getElementById("account");
    this.words = doorWords(isArabic());
    this.isBusy = false;
    this.problem = "";
    this.typed = { name: "", password: "", code: "" };
    this.page = TwssAccount.record() ? "account" : "choice";
    this.canGoBack = Router.stack.length > 0;
    ScreenUtils.show(this.container);
    this.render();
  },

  render(focus) {
    const w = this.words;
    const button = (action, label, kind = "") =>
      `<button type="button" class="twss-door-button ${kind} focusable" data-action="${action}"${this.isBusy ? " disabled" : ""}>${escapeHtml(label)}</button>`;
    const field = (name, label, type = "text") =>
      `<input class="twss-door-field focusable" data-field="${name}" type="${type}" placeholder="${escapeHtml(label)}" value="${escapeHtml(this.typed[name])}" autocomplete="off" autocapitalize="none" spellcheck="false"${this.isBusy ? " readonly" : ""}/>`;
    const problem = `<p class="twss-door-problem">${escapeHtml(this.isBusy ? (this.page === "account" ? w.leaving : w.wait) : this.problem)}</p>`;
    const pages = {
      choice: () =>
        button("page:enter", w.enter, "full") + button("page:make", w.make) + button("page:code", w.code) + button("guest", w.guest, "plain") + problem,
      enter: () =>
        `<p class="twss-door-hint">${escapeHtml(w.enterHint)}</p>` + field("name", w.name) + field("password", w.password, "password") + button("submit", w.enter, "full") + button("page:choice", w.back, "plain") + problem,
      make: () =>
        `<p class="twss-door-hint">${escapeHtml(w.makeHint)}</p>` + field("name", w.name) + field("password", w.password, "password") + button("submit", w.make, "full") + button("page:choice", w.back, "plain") + problem,
      code: () =>
        `<p class="twss-door-hint">${escapeHtml(w.codeHint)}</p>` + field("code", w.codeField) + button("submit", w.code, "full") + button("page:choice", w.back, "plain") + problem,
      account: () => {
        const me = TwssAccount.record() || {};
        return (
          `<p class="twss-door-hint">${escapeHtml(w.signedIn)} <b>${escapeHtml(me.name)}</b><br>${escapeHtml(w.saved)}</p>` +
          button("stay", w.stay, "full") + button("leave", w.leave) + problem
        );
      }
    };
    this.container.innerHTML = `
      <div class="twss-door twss-door-${this.page}" dir="${isArabic() ? "rtl" : "ltr"}">
        <img class="twss-door-mark" src="assets/brand/twss_mark.png" alt="">
        <h1 class="twss-door-name">TWSS</h1>
        <div class="twss-door-body">${pages[this.page]()}</div>
      </div>`;
    Array.from(this.container.querySelectorAll("[data-action]")).forEach((node) => {
      node.addEventListener("click", () => this.act(node.getAttribute("data-action")));
    });
    Array.from(this.container.querySelectorAll("[data-field]")).forEach((node) => {
      // Typing goes on where it stopped, not in front of it.
      node.addEventListener("focus", () => {
        try {
          node.setSelectionRange(node.value.length, node.value.length);
        } catch (_) {
          // Some TVs' keyboards place the mark by themselves.
        }
      });
      node.addEventListener("input", () => {
        this.typed[node.getAttribute("data-field")] = node.value;
      });
    });
    ScreenUtils.indexFocusables(this.container);
    ScreenUtils.setInitialFocus(this.container, focus || ".focusable");
  },

  act(action) {
    if (this.isBusy) return;
    this.problem = "";
    if (action.indexOf("page:") === 0) {
      this.page = action.slice(5);
      this.render();
    } else if (action === "guest") {
      void this.pass(() => TwssAccount.asGuest());
    } else if (action === "stay") {
      this.leaveDoor();
    } else if (action === "leave") {
      void this.leave();
    } else if (action === "submit") {
      const { name, password, code } = this.typed;
      if (this.page === "enter") void this.pass(() => TwssAccount.enter(name, password));
      else if (this.page === "make") void this.pass(() => TwssAccount.create(name, password));
      else void this.pass(() => TwssAccount.withCode(code));
    }
  },

  tell(error) {
    const w = this.words;
    const kind = error && error.kind;
    if (!kind) console.warn("The door did not open", error);
    this.problem = { name: w.name_, code: w.codeWrong }[kind] || w[kind] || w.connection;
  },

  async pass(work) {
    this.isBusy = true;
    this.render("[data-action='submit'], .focusable");
    try {
      await work();
    } catch (error) {
      this.isBusy = false;
      this.tell(error);
      const isPassword = error && error.kind === "wrong" && this.page === "enter";
      if (isPassword) this.typed.password = "";
      this.render(isPassword ? "[data-field='password']" : error && error.kind === "connection" ? "[data-action='submit']" : ".focusable");
      return;
    }
    this.isBusy = false;
    this.typed = { name: "", password: "", code: "" };
    LocalStore.set(GATE_KEY, true);
    LocalStore.set("hasSeenAuthQrOnFirstLaunch", true);
    await globalThis.__TWSS_OPEN_APP__();
  },

  async leave() {
    this.isBusy = true;
    this.render();
    try {
      await TwssAccount.signOut();
      LocalStore.remove(GATE_KEY);
      // Everything starts over, as on a TV where nobody was.
      globalThis.location.reload();
    } catch (error) {
      this.isBusy = false;
      this.tell(error);
      this.render();
    }
  },

  leaveDoor() {
    if (this.canGoBack) Router.back();
    else void globalThis.__TWSS_OPEN_APP__();
  },

  /** True keeps the page: one step back inside the door comes before leaving it. */
  consumeBackRequest() {
    if (this.isBusy) return true;
    if (this.page === "choice" || this.page === "account") return false;
    this.page = "choice";
    this.problem = "";
    this.render();
    return true;
  },

  onKeyDown(event) {
    const code = Number(event?.keyCode || 0);
    const focused = this.container.querySelector(".focusable.focused");
    const isField = Boolean(focused && focused.hasAttribute("data-field"));
    if (code === 38 || code === 40) {
      event.preventDefault?.();
      const list = Array.from(this.container.querySelectorAll(".focusable"));
      const at = Math.max(0, list.indexOf(focused)) + (code === 40 ? 1 : -1);
      const next = list[Math.min(list.length - 1, Math.max(0, at))];
      if (focused && focused !== next) {
        focused.classList.remove("focused");
        focused.blur?.();
      }
      next.classList.add("focused");
      focusWithoutScroll(next);
      return true;
    }
    if (code === 13 && focused) {
      if (isField) {
        // OK on a field that is already open goes on to the next; the TV's keyboard opens by itself.
        if (document.activeElement !== focused) focused.focus();
        return true;
      }
      event.preventDefault?.();
      this.act(focused.getAttribute("data-action"));
      return true;
    }
    return false;
  },

  cleanup() {
    if (this.container) ScreenUtils.hide(this.container);
  }
};
