/* global __TWSS_APP_VERSION__ */

// Smart TV fetch cannot set User-Agent (browser forbidden header), so addon and
// plugin requests carry the same identity in a custom header instead.
export const TWSS_USER_AGENT = `TwssTV/${
  typeof __TWSS_APP_VERSION__ !== "undefined" ? __TWSS_APP_VERSION__ : "0.0.0"
}`;

// A custom header triggers a CORS preflight. Remember origins that reject it so
// later requests skip the header instead of failing again.
const twssHeaderUnsupportedOrigins = new Set();

function originOf(url) {
  try {
    return new URL(String(url || "")).origin;
  } catch (_) {
    return "";
  }
}

export function shouldSendTwssUserAgentHeader(url) {
  const origin = originOf(url);
  return Boolean(origin) && !twssHeaderUnsupportedOrigins.has(origin);
}

export function markTwssUserAgentHeaderUnsupported(url) {
  const origin = originOf(url);
  if (origin) twssHeaderUnsupportedOrigins.add(origin);
}

export function withTwssUserAgentHeader(headers = {}) {
  return { ...headers, "X-User-Agent": TWSS_USER_AGENT };
}

export async function withTwssUserAgentFallback(url, headers, request) {
  const baseHeaders = headers || {};
  if (!shouldSendTwssUserAgentHeader(url)) return request(baseHeaders);
  try {
    return await request(withTwssUserAgentHeader(baseHeaders));
  } catch (error) {
    if (!(error instanceof TypeError)) throw error;
    markTwssUserAgentHeaderUnsupported(url);
    return request(baseHeaders);
  }
}
