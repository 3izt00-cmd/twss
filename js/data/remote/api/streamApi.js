import { httpRequest } from "../../../core/network/httpClient.js";
import { withTwssUserAgentFallback } from "../../../core/network/twssClientHeaders.js";

export const StreamApi = {
  async getStreams(url, options = {}) {
    return withTwssUserAgentFallback(url, options.headers, (headers) =>
      httpRequest(url, {
        ...options,
        headers,
        includeSessionAuth: false
      })
    );
  }
};
