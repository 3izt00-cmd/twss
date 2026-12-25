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
import { foldAccountName, tidyPassword } from "./parcelMapping.js";
import { ThemeStore } from "../data/local/themeStore.js";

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
    this.isShown = false;
    this.isCodeOpen = false;
    this.nameState = "";
    this.freeNames = [];
    this.page = TwssAccount.record() ? "account" : "choice";
    this.canGoBack = Router.stack.length > 0;
    ScreenUtils.show(this.container);
    this.render();
  },

  render(focus) {
    const w = this.words;
    const isNew = this.page === "make";
    const button = (action, label, kind = "", off = false) =>
      `<button type="button" class="twss-door-button ${kind}${off || this.isBusy ? " off" : ""} focusable" data-action="${action}">${escapeHtml(label)}</button>`;
    const field = (key, label, type = "text") =>
      `<input class="twss-door-field focusable" data-field="${key}" type="${type}" placeholder="${escapeHtml(label)}" value="${escapeHtml(this.typed[key])}" autocomplete="off" autocapitalize="none" spellcheck="false"${this.isBusy ? " readonly" : ""}/>`;
    const secret = () =>
      `<div class="twss-door-secret">${field("password", w.password, this.isShown ? "text" : "password")}<button type="button" class="twss-door-eye focusable" data-action="eye" aria-label="${escapeHtml(w.show)}"><span class="material-icons">${this.isShown ? "visibility_off" : "visibility"}</span></button></div>`;
    const hint = (text, kind = "") => `<p class="twss-door-hint ${kind}">${escapeHtml(text)}</p>`;
    const problem = this.problem ? `<p class="twss-door-problem">${escapeHtml(this.problem)}</p>` : "";
    const form = () =>
      `<h2 class="twss-door-title">${escapeHtml(isNew ? w.make : w.enter)}</h2>` +
      field("name", w.name) +
      (isNew ? `<div data-hint="name">${this.nameHint()}</div>` : "") +
      secret() +
      (isNew ? hint(w.passwordHint) : "") +
      problem +
      button("submit", this.isBusy ? w.wait : isNew ? w.submitMake : w.submitEnter, "full", !this.isReady()) +
      button("page:choice", w.back, "plain");
    const pages = {
      choice: () =>
        button("page:enter", w.enter, "full") +
        button("page:make", w.make) +
        (this.isCodeOpen
          ? `<div class="twss-door-code">${field("code", w.codeField)}${problem}${button("submit", this.isBusy ? w.wait : w.open, "full", !this.isReady())}</div>`
          : button("code", this.isBusy ? w.wait : w.code, "full")) +
        button("guest", w.guest, "plain muted") +
        (this.isCodeOpen ? "" : problem),
      enter: form,
      make: form,
      account: () => {
        const me = TwssAccount.record() || {};
        return (
          `<h2 class="twss-door-title">${escapeHtml(w.signedIn)} ${escapeHtml(me.name)}</h2>` +
          hint(w.saved, "middle") +
          problem +
          button("stay", w.stay, "full") +
          button("leave", this.isBusy ? w.leaving : w.leave)
        );
      }
    };
    this.container.innerHTML = `
      <div class="twss-door twss-door-${this.page}" dir="${isArabic() ? "rtl" : "ltr"}">
        <button type="button" class="twss-door-language focusable" data-action="language">${isArabic() ? "English" : "العربية"}</button>
        <div class="twss-door-column">
          <img class="twss-door-mark" src="assets/brand/twss_mark.png" alt="">
          <h1 class="twss-door-name">TWSS</h1>
          <div class="twss-door-body">${pages[this.page]()}</div>
        </div>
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
      node.addEventListener("input", () => this.write(node.getAttribute("data-field"), node));
    });
    this.bindNames();
    ScreenUtils.indexFocusables(this.container);
    ScreenUtils.setInitialFocus(this.container, focus || ".twss-door-body .focusable");
  },

  /** What is written so far is enough to be sent. */
  isReady() {
    const { name, password, code } = this.typed;
    if (this.page === "choice") return code.replace(/[^A-Z0-9]/gi, "").length === 8;
    return Boolean(foldAccountName(name)) && tidyPassword(password).length >= 8 && !(this.page === "make" && this.nameState === "taken");
  },

  write(key, node) {
    if (key === "code") node.value = node.value.toUpperCase().slice(0, 9);
    if (key === "name") node.value = node.value.slice(0, 20);
    this.typed[key] = node.value;
    if (key === "name" && this.page === "make") this.askName();
    this.refresh();
  },

  /** The button wakes and the hint changes without the page being drawn again under the keyboard. */
  refresh() {
    const submit = this.container.querySelector("[data-action='submit']");
    if (submit) submit.classList.toggle("off", !this.isReady());
    const spot = this.container.querySelector("[data-hint='name']");
    if (spot) {
      spot.innerHTML = this.nameHint();
      this.bindNames();
    }
  },

  nameHint() {
    const w = this.words;
    const line = (text, kind = "") => `<p class="twss-door-hint ${kind}">${escapeHtml(text)}</p>`;
    if (this.typed.name.trim() && !foldAccountName(this.typed.name)) return line(w.nameHint, "bad");
    if (this.nameState === "free") return line(w.nameFree, "good");
    if (this.nameState !== "taken") return line(w.nameHint);
    const names = this.freeNames.map((it) => `<button type="button" class="twss-door-pick focusable" data-pick="${escapeHtml(it)}">${escapeHtml(it)}</button>`);
    return line(w.nameTaken, "bad") + `<div class="twss-door-picks">${names.join("")}</div>`;
  },

  bindNames() {
    Array.from(this.container.querySelectorAll("[data-pick]")).forEach((node) => {
      node.addEventListener("click", () => this.pick(node.getAttribute("data-pick")));
    });
  },

  pick(name) {
    this.typed.name = name;
    this.nameState = "free";
    this.render("[data-field='password']");
  },

  askName() {
    clearTimeout(this.nameTimer);
    this.nameState = "";
    this.freeNames = [];
    const typed = this.typed.name;
    if (!foldAccountName(typed)) return;
    this.nameTimer = setTimeout(async () => {
      const isTaken = await TwssAccount.isTaken(typed);
      const names = [];
      if (isTaken) {
        const base = typed.trim().replace(/ /g, "_").slice(0, 16);
        for (let i = 0; i < 3; i += 1) {
          const near = `${base}_${10 + Math.floor(Math.random() * 90)}`;
          if (names.indexOf(near) < 0 && (await TwssAccount.isTaken(near)) === false) names.push(near);
        }
      }
      if (this.typed.name !== typed || this.page !== "make") return;
      this.nameState = isTaken === null ? "" : isTaken ? "taken" : "free";
      this.freeNames = names;
      this.refresh();
    }, 500);
  },

  async turnLanguage() {
    ThemeStore.set({ language: isArabic() ? "en" : "ar" });
    await I18n.init();
    I18n.apply();
    this.words = doorWords(isArabic());
    this.problem = "";
    this.render("[data-action='language']");
  },

  act(action) {
    if (this.isBusy) return;
    if (action === "eye") {
      this.isShown = !this.isShown;
      this.render("[data-action='eye']");
      return;
    }
    if (action === "language") {
      void this.turnLanguage();
      return;
    }
    if (action === "submit" && !this.isReady()) return;
    this.problem = "";
    if (action.indexOf("page:") === 0) {
      this.page = action.slice(5);
      this.isShown = false;
      this.render();
    } else if (action === "code") {
      this.isCodeOpen = true;
      this.render("[data-field='code']");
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
    this.render("[data-action='submit'], [data-action='guest']");
    try {
      await work();
    } catch (error) {
      this.isBusy = false;
      this.tell(error);
      const isPassword = error && error.kind === "wrong" && this.page === "enter";
      if (isPassword) this.typed.password = "";
      this.render(isPassword ? "[data-field='password']" : error && error.kind === "connection" ? "[data-action='submit']" : ".twss-door-body .focusable");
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
    if (this.page === "choice" && this.isCodeOpen) {
      this.isCodeOpen = false;
      this.problem = "";
      this.render("[data-action='code']");
      return true;
    }
    if (this.page === "choice" || this.page === "account") return false;
    this.page = "choice";
    this.problem = "";
    this.render();
    return true;
  },

  moveTo(from, to) {
    if (from && from !== to) {
      from.classList.remove("focused");
      from.blur?.();
    }
    to.classList.add("focused");
    focusWithoutScroll(to);
  },

  onKeyDown(event) {
    const code = Number(event?.keyCode || 0);
    const focused = this.container.querySelector(".focusable.focused");
    const isField = Boolean(focused && focused.hasAttribute("data-field"));
    // Left and Right move the mark in a field; past its end they reach the eye beside it.
    const isSideways = code === 37 || code === 39;
    if (isSideways && !focused) return false;
    if (isSideways) {
      const isOnward = (code === 39) !== isArabic();
      const line = focused.closest(".twss-door-secret, .twss-door-picks");
      const beside = line ? Array.from(line.querySelectorAll(".focusable")) : [];
      const next = beside[beside.indexOf(focused) + (isOnward ? 1 : -1)];
      const isInside = isField && document.activeElement === focused && focused.value && (isOnward ? focused.selectionEnd < focused.value.length : true);
      if (!next || isInside) return false;
      event.preventDefault?.();
      this.moveTo(focused, next);
      return true;
    }
    if (code === 38 || code === 40) {
      event.preventDefault?.();
      const isDown = code === 40;
      const all = Array.from(this.container.querySelectorAll(".focusable"));
      // The eye and the free names stand beside something: the way up and down passes them by.
      const list = all.filter((node) => node === focused || !(node.classList.contains("twss-door-eye") || node.matches(".twss-door-pick:not(:first-child)")));
      const step = focused && focused.classList.contains("twss-door-eye") && !isDown ? -2 : isDown ? 1 : -1;
      const at = Math.max(0, list.indexOf(focused)) + step;
      const next = list[Math.min(list.length - 1, Math.max(0, at))];
      this.moveTo(focused, next);
      return true;
    }
    if (code === 13 && focused) {
      if (isField) {
        // OK on a field that is already open goes on to the next; the TV's keyboard opens by itself.
        if (document.activeElement !== focused) focused.focus();
        return true;
      }
      event.preventDefault?.();
      if (focused.hasAttribute("data-pick")) this.pick(focused.getAttribute("data-pick"));
      else this.act(focused.getAttribute("data-action"));
      return true;
    }
    return false;
  },

  cleanup() {
    if (this.container) ScreenUtils.hide(this.container);
  }
};
