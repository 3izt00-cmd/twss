#include <apmf/process.h>
#include <apmf/iface/com/amazon/kepler/uitoolkit/react/IReactModule.h>
#include <apmf/iface/com/amazon/kepler/uitoolkit/react/IUIManager.h>
#include <apmf/iface/com/amazon/kepler/uitoolkit/view/IKeplerWindowProvider.h>
#include <apmf/iface/com/amazon/kepler/uitoolkit/view/IView.h>
#include <apmf/iface/com/amazon/kepler/graphics/IWindow.h>

#include <dlfcn.h>

#include <cmath>
#include "VideoCrop.h"
#include "TwssEngine.h"

#include <cstdint>
#include <cstdio>
#include <ctime>

namespace TwssEngineTurboModule {
namespace {

std::string quote(const char* text) {
  std::string out = "\"";
  for (const char* at = text; *at; ++at) {
    const auto byte = static_cast<unsigned char>(*at);
    if (byte == '"' || byte == '\\') {
      out += '\\';
      out += *at;
    } else if (byte < 0x20) {
      char escaped[8];
      std::snprintf(escaped, sizeof(escaped), "\\u%04x", byte);
      out += escaped;
    } else {
      out += *at;
    }
  }
  return out + '"';
}

std::string failure(twss_engine_status status) {
  return "{\"error\":" + quote(twss_engine_status_message(status)) + "}";
}

std::string queued(twss_engine_status status, uint64_t requestId) {
  if (status != TWSS_ENGINE_STATUS_OK) return failure(status);
  return "{\"requestId\":" + std::to_string(requestId) + "}";
}

const std::string kStopped = "{\"error\":\"Engine is not running\"}";

}  // namespace

TwssEngine::~TwssEngine() noexcept {
  stop();
  if (closing_.joinable()) closing_.join();
}

std::string TwssEngine::start(std::string dataDirectory, std::string cacheDirectory,
                               std::string caBundlePath, double profile, bool uploadEnabled,
                               double diskCacheBytes) {
  stop();
  if (closing_.joinable()) closing_.join();
  twss_engine_config config;
  twss_engine_config_init(&config);
  config.data_directory = dataDirectory.c_str();
  config.cache_directory = cacheDirectory.c_str();
  config.tls_ca_bundle_path = caBundlePath.c_str();
  config.torrent_profile = static_cast<twss_engine_torrent_profile>(profile);
  config.upload_mode = uploadEnabled ? TWSS_ENGINE_UPLOAD_UNLIMITED : TWSS_ENGINE_UPLOAD_DISABLED;
  config.disk_cache_capacity_bytes = static_cast<uint64_t>(diskCacheBytes);
  config.stream_inactivity_timeout_milliseconds = 0;
  const auto status = twss_engine_create(&config, &engine_);
  if (status != TWSS_ENGINE_STATUS_OK) {
    engine_ = nullptr;
    return failure(status);
  }
  return "{\"version\":" + quote(twss_engine_version_string()) +
         ",\"backend\":" + quote(twss_engine_protocol_backend_version()) + "}";
}

void TwssEngine::stop() {
  if (!engine_) return;
  if (closing_.joinable()) closing_.join();
  closing_ = std::thread(twss_engine_destroy, engine_);
  engine_ = nullptr;
}

std::string TwssEngine::add(std::string magnet) {
  if (!engine_) return kStopped;
  twss_engine_torrent_request request;
  twss_engine_torrent_request_init(&request);
  request.magnet_uri = magnet.c_str();
  uint64_t id = 0;
  return queued(twss_engine_add_torrent(engine_, &request, &id), id);
}

std::string TwssEngine::files(std::string torrentId) {
  if (!engine_) return kStopped;
  size_t count = 0;
  const auto status = twss_engine_get_file_count(engine_, torrentId.c_str(), &count);
  if (status != TWSS_ENGINE_STATUS_OK) return failure(status);
  std::string out = "{\"files\":[";
  twss_engine_file file;
  for (size_t index = 0; index < count; ++index) {
    twss_engine_file_init(&file);
    if (twss_engine_get_file(engine_, torrentId.c_str(), index, &file) !=
        TWSS_ENGINE_STATUS_OK) {
      continue;
    }
    if (out.back() != '[') out += ',';
    out += "{\"index\":" + std::to_string(file.index) + ",\"size\":" + std::to_string(file.size) +
           ",\"path\":" + quote(file.path) + "}";
  }
  return out + "]}";
}

std::string TwssEngine::prepare(std::string torrentId, double fileIndex,
                                 std::string filenameHint) {
  if (!engine_) return kStopped;
  twss_engine_stream_request request;
  twss_engine_stream_request_init(&request);
  request.torrent_id = torrentId.c_str();
  if (fileIndex >= 0) request.file_index = static_cast<uint32_t>(fileIndex);
  if (!filenameHint.empty()) request.filename_hint = filenameHint.c_str();
  uint64_t id = 0;
  return queued(twss_engine_prepare_stream(engine_, &request, &id), id);
}

std::string TwssEngine::stopStream(std::string streamId) {
  if (!engine_) return kStopped;
  uint64_t id = 0;
  return queued(twss_engine_stop_stream(engine_, streamId.c_str(), &id), id);
}

std::string TwssEngine::remove(std::string torrentId) {
  if (!engine_) return kStopped;
  uint64_t id = 0;
  return queued(twss_engine_remove_torrent(engine_, torrentId.c_str(), &id), id);
}

std::string TwssEngine::reclaim(double bytes) {
  if (!engine_) return kStopped;
  uint64_t id = 0;
  return queued(twss_engine_reclaim_disk_cache(engine_, static_cast<uint64_t>(bytes), &id), id);
}

std::string TwssEngine::poll() {
  if (!engine_) return "";
  twss_engine_event event;
  twss_engine_event_init(&event);
  if (twss_engine_poll_event(engine_, &event) != TWSS_ENGINE_STATUS_OK) return "";
  return "{\"type\":" + std::to_string(event.type) +
         ",\"requestId\":" + std::to_string(event.request_id) +
         ",\"torrentId\":" + quote(event.torrent_id) + ",\"message\":" + quote(event.message) +
         ",\"fileIndex\":" + std::to_string(event.file_index) +
         ",\"fileSize\":" + std::to_string(event.file_size) +
         ",\"streamId\":" + quote(event.stream_id) + ",\"url\":" + quote(event.stream_url) + "}";
}

std::string TwssEngine::stats(std::string streamId) {
  if (!engine_) return kStopped;
  twss_engine_stats stats;
  twss_engine_stats_init(&stats);
  const auto status = twss_engine_get_stats(engine_, &stats);
  if (status != TWSS_ENGINE_STATUS_OK) return failure(status);
  twss_engine_stream_stats stream;
  twss_engine_stream_stats_init(&stream);
  if (!streamId.empty()) twss_engine_get_stream_stats(engine_, streamId.c_str(), &stream);
  return "{\"peers\":" + std::to_string(stats.connected_peers) +
         ",\"seeds\":" + std::to_string(stats.connected_seeds) +
         ",\"downloadRate\":" + std::to_string(stats.download_rate_bytes_per_second) +
         ",\"uploadRate\":" + std::to_string(stats.upload_rate_bytes_per_second) +
         ",\"downloaded\":" + std::to_string(stats.total_payload_download_bytes) +
         ",\"knownPeers\":" + std::to_string(stats.known_peers) +
         ",\"cacheUsed\":" + std::to_string(stats.disk_cache_used_bytes) +
         ",\"fileSize\":" + std::to_string(stream.file_size) +
         ",\"verified\":" + std::to_string(stream.verified_file_bytes) +
         ",\"ready\":" + std::to_string(stream.contiguous_ready_bytes) + "}";
}

}  // namespace TwssEngineTurboModule

namespace TwssEngineTurboModule {
// The WebView may be terminated before localStorage reaches disk. Write once
// on background and consume once on return, even if a different title opens.
double TwssEngine::resumePoint(std::string source, double seconds) {
  constexpr auto path = "/data/twss-resume";
  const auto now = static_cast<long long>(std::time(nullptr));
  if (seconds > 0 && !source.empty()) {
    if (auto* file = std::fopen(path, "w")) {
      std::fprintf(file, "%lld %.3f %.8s\n", now, seconds, source.c_str());
      std::fclose(file);
    }
    return 0;
  }
  char id[9] = {};
  long long saved = 0;
  double position = 0;
  auto* file = std::fopen(path, "r");
  if (!file) return 0;
  const auto fields = std::fscanf(file, "%lld %lf %8s", &saved, &position, id);
  std::fclose(file);
  std::remove(path);
  return fields == 3 && source == id && saved <= now && now - saved < 90 && position > 0
             ? position : 0;
}

std::string TwssEngine::convertAudio(std::string operation, std::string data) {
  const bool meter = operation.compare(0, 6, "meter:") == 0;
  if (meter) operation.erase(0, 6);
  auto& session = meter ? meter_ : converter_;
  if (operation == "push") return session ? session->push(data) : "!";
  session.reset();
  if (operation == "close") return "";
  const bool surround = operation.compare(0, 4, "5.1:") == 0;
  if (surround) operation.erase(0, 4);
  auto next = std::make_unique<AudioConverter>();
  if (!next->open(operation, data, surround ? 6 : 2, meter)) return "!";
  session = std::move(next);
  return "";
}
}

std::string TwssEngineTurboModule::TwssEngine::cropVideo(
    std::string codec, std::string config, double width, double height, double zoom) {
  if (!(width >= 64 && width <= 8192 && height >= 64 && height <= 8192 &&
        (zoom == 115 || zoom == 133))) return "";
  return croppedConfig(codec, config, width, height, zoom);
}

// Resolve only the mounted video view. The controls and subtitles live in a
// separate modal window. Never retain a view or window across surface changes.
bool TwssEngineTurboModule::TwssEngine::videoViewport(double tag, double zoom) {
  using namespace apmf;
  using namespace apmf::iface::com::amazon::kepler;
  if (!(tag > 0 && tag <= UINT32_MAX && tag == std::floor(tag)) ||
      !(zoom == 100 || zoom == 115 || zoom == 133)) return false;
  try {
    auto process = GetProcessObject();
    if (!process) return false;
    auto component = process->tryGetComponent("/com.amazon.kepler.uitoolkit.react");
    if (!component) return false;
    auto module = component.TryQueryInterface<uitoolkit::react::IReactModule>();
    if (!module) return false;
    auto manager = module->getUIManager();
    if (!manager) return false;
    auto view = manager->tryGetViewFromTag(static_cast<uint32_t>(tag));
    if (!view) return false;
    auto provider = view.TryQueryInterface<uitoolkit::view::IKeplerWindowProvider>();
    if (!provider) return false;
    auto window = provider->getWindow();
    if (!window) return false;
    const int width = window->getWidth();
    const int height = window->getHeight();
    if (width < 2 || height < 2) return false;
    const auto inset = [zoom](int size) {
      return static_cast<int>(std::lround(size * (zoom - 100) / (2 * zoom)));
    };
    const int x = inset(width), y = inset(height);
    return window->setViewportSource(x, y, width - 2 * x, height - 2 * y);
  } catch (...) {
    return false;
  }
}

// The local services are a library of their own: their Go runtime needs static
// thread storage, which is too small for that of everything linked here. They
// load on first use and stay loaded, as a Go runtime cannot be unloaded.
std::string TwssEngineTurboModule::TwssEngine::local(std::string operation, std::string data) {
  static char* (*call)(const char*, const char*) = nullptr;
  static void (*release)(char*) = nullptr;
  if (!release) {
#ifdef __aarch64__
    constexpr auto path = "/pkg/lib/aarch64/libtwss_local.so";
#else
    constexpr auto path = "/pkg/lib/armv7/libtwss_local.so";
#endif
    auto* library = dlopen(path, RTLD_NOW | RTLD_LOCAL);
    if (!library) {
      const auto* reason = dlerror();
      return "{\"error\":" + quote(reason ? reason : "Local services missing") + "}";
    }
    call = reinterpret_cast<decltype(call)>(dlsym(library, "twss_local_call"));
    release = reinterpret_cast<decltype(release)>(dlsym(library, "twss_local_free"));
    if (!call || !release) return "{\"error\":\"Local services invalid\"}";
  }
  char* text = call(operation.c_str(), data.c_str());
  std::string answer = text;
  release(text);
  return answer;
}
