// Our own server: accounts, codes, lists and the rooms for watching together.
const env = globalThis.__TWSS_ENV__ || {};
export const SERVER = String(
  env.TWSS_SERVER_URL || "https://twss-share.f6j2b4msvy.workers.dev"
).replace(/\/+$/, "");
