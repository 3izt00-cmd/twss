// The menu lies along the top, as on our Android TVs: Up from the first row goes to it, Left and
// Right move along it, Down leaves it. The pages still think of a menu at their side.

const state = { isBlocked: false };

/** True while Left or Right is being answered: those no longer lead to the menu. */
export function isMenuBlocked() {
  return state.isBlocked;
}

const focusedIn = (screen) => screen?.container?.querySelector?.(".focusable.focused, .focused") || null;
const isInMenu = (node) => Boolean(node && node.closest && node.closest(".root-sidebar"));

function moveAlong(screen, current, step) {
  const nodes = Array.from(screen.container.querySelectorAll(".root-sidebar .focusable"))
    .map((node) => ({ node, at: node.getBoundingClientRect().left }))
    .sort((a, b) => a.at - b.at)
    .map((it) => it.node);
  const next = nodes[nodes.indexOf(current) + step];
  if (!next) return;
  current.classList.remove("focused");
  next.classList.add("focused");
  try {
    next.focus({ preventScroll: true });
  } catch (_) {
    next.focus();
  }
}

function openMenu(screen, from) {
  const open = screen.openSidebar || screen.focusSidebarNode;
  if (!open) return;
  if ("lastMainFocus" in screen && from) screen.lastMainFocus = from;
  open.call(screen);
}

const pressed = (event, code, key) => Object.assign({}, event, { keyCode: code, which: code, originalKeyCode: code, key, code: key, keyName: key });

/** Answers the key for the page; what comes back is what the page's own answer was. */
export function throughTopMenu(screen, event) {
  const answer = (one) => screen.onKeyDown(one);
  const code = event.keyCode;
  if ((code !== 13 && (code < 37 || code > 40)) || !screen.container?.querySelector?.(".root-sidebar-legacy")) return answer(event);
  const before = focusedIn(screen);
  if (isInMenu(before)) {
    event.preventDefault();
    event.stopPropagation();
    if (code === 13 && !event.repeat) before.click();
    if (code === 37 || code === 39) moveAlong(screen, before, code === 39 ? 1 : -1);
    if (code === 40) return answer(pressed(event, 39, "ArrowRight"));
    return true;
  }
  if (code === 37 || code === 39) {
    state.isBlocked = true;
    const done = () => {
      state.isBlocked = false;
    };
    let result;
    try {
      result = answer(event);
    } catch (error) {
      done();
      throw error;
    }
    if (result && typeof result.then === "function") result.then(done, done);
    else done();
    return result;
  }
  if (code === 40 || code === 13) return answer(event);
  const result = answer(event);
  const look = () => {
    if (focusedIn(screen) === before && before && before.isConnected !== false && !event.repeat) openMenu(screen, before);
  };
  if (result && typeof result.then === "function") result.then(look, look);
  else look();
  return result;
}
