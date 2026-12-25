import { httpRequest } from "../../../core/network/httpClient.js";
import { withTwssUserAgentFallback } from "../../../core/network/twssClientHeaders.js";

function request(url, options = {}) {
  return withTwssUserAgentFallback(url, options.headers, (headers) =>
    httpRequest(url, {
      ...options,
      headers,
      includeSessionAuth: false
    })
  );
}

export const AddonApi = {
  async getManifest(url, options = {}) {
    return request(url, options);
  },

  async getMeta(url) {
    return request(url);
  },

  async getStreams(url) {
    return request(url);
  },

  async getSubtitles(url) {
    return request(url);
  }
};
