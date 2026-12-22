package com.nuvio.app.features.stremio

import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.addons.httpPostJson
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.trakt.TraktPlatformClock
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.isWatchProgressComplete
import com.nuvio.app.features.watchprogress.shouldStoreWatchProgress
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal class StremioApiException(message: String, val code: Int?) : Exception(message) {
    /** Stremio answers 1 when the session was closed or never existed. */
    val isSessionGone: Boolean get() = code == 1
}

internal data class StremioLinkCode(val code: String, val link: String)

/** The part of Stremio's own account service the app needs. Passwords are typed on Stremio's page only. */
internal object StremioApi {
    private const val API = "https://api.strem.io/api"
    private const val LINK = "https://link.stremio.com/api/v2"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun createLinkCode(): StremioLinkCode {
        val result = resultOf(httpGetText("$LINK/create?type=Create")).jsonObject
        val link = result.text("link").orEmpty()
        val code = result.text("code").orEmpty()
        if (code.isBlank() || !link.startsWith("https://")) throw StremioApiException("No sign-in code", null)
        return StremioLinkCode(code = code, link = link)
    }

    /** The session key once the code was accepted, or null while Stremio still waits for it. */
    suspend fun readLinkedKey(code: String): String? {
        val result = resultOf(httpGetText("$LINK/read?type=Read&code=${code.encodeURLParameter()}"))
        return (result as? JsonObject)?.text("authKey")?.takeIf(String::isNotBlank)
    }

    suspend fun email(authKey: String): String? =
        (call("getUser", "GetUser", authKey) as? JsonObject)?.text("email")

    suspend fun logout(authKey: String) {
        call("logout", "Logout", authKey)
    }

    suspend fun addonUrls(authKey: String): List<String> =
        parseStremioAddonUrls(call("addonCollectionGet", "AddonCollectionGet", authKey) { put("update", true) })

    suspend fun libraryItems(authKey: String): List<JsonObject> {
        val result = call("datastoreGet", type = null, authKey = authKey) {
            put("collection", "libraryItem")
            put("ids", buildJsonArray {})
            put("all", true)
        }
        return (result as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    }

    private suspend fun call(
        path: String,
        type: String?,
        authKey: String,
        extra: JsonObjectBuilder.() -> Unit = {},
    ): JsonElement {
        val body = buildJsonObject {
            type?.let { put("type", it) }
            put("authKey", authKey)
            extra()
        }
        return resultOf(httpPostJson("$API/$path", body.toString()))
    }

    private fun resultOf(body: String): JsonElement {
        val answer = json.parseToJsonElement(body).jsonObject
        (answer["error"] as? JsonObject)?.let { error ->
            throw StremioApiException(error.text("message").orEmpty(), error.number("code")?.toInt())
        }
        return answer["result"] ?: throw StremioApiException("Empty answer", null)
    }
}

/** Addons that live on the internet; the one Stremio runs on the computer itself is left out. */
internal fun parseStremioAddonUrls(result: JsonElement): List<String> =
    ((result as? JsonObject)?.get("addons") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonObject)?.text("transportUrl") }
        .filter { url ->
            url.startsWith("https://") ||
                (url.startsWith("http://") && !url.startsWith("http://127.0.0.1") && !url.startsWith("http://localhost"))
        }
        .distinct()

/** A title kept in the Stremio library, or null for removed and temporary ones. */
internal fun JsonObject.toLibraryItemOrNull(): LibraryItem? {
    if (flag("removed") || flag("temp")) return null
    val type = text("type")?.takeIf { it == "movie" || it == "series" } ?: return null
    return LibraryItem(
        id = text("_id")?.takeIf(String::isNotBlank) ?: return null,
        type = type,
        name = text("name")?.takeIf(String::isNotBlank) ?: return null,
        poster = text("poster")?.takeIf(String::isNotBlank),
        savedAtEpochMs = time("_ctime") ?: time("_mtime") ?: 0L,
    )
}

/** Where a half-watched title stopped, or null when it was not started or is finished. */
internal fun JsonObject.toWatchProgressOrNull(): WatchProgressEntry? {
    val type = text("type")?.takeIf { it == "movie" || it == "series" } ?: return null
    if (flag("removed") && !flag("temp")) return null
    val id = text("_id")?.takeIf(String::isNotBlank) ?: return null
    val state = get("state") as? JsonObject ?: return null
    val position = state.number("timeOffset")?.toLong() ?: return null
    val duration = state.number("duration")?.toLong() ?: return null
    if (duration <= 0L || !shouldStoreWatchProgress(position, duration)) return null
    if (isWatchProgressComplete(position, duration, isEnded = false)) return null
    val videoId = state.text("video_id")?.takeIf(String::isNotBlank) ?: id
    val episode = if (type == "series") {
        val parts = videoId.split(':')
        val number = parts.lastOrNull()?.toIntOrNull() ?: return null
        val season = parts.getOrNull(parts.size - 2)?.toIntOrNull() ?: return null
        season to number
    } else {
        null
    }
    return WatchProgressEntry(
        contentType = type,
        parentMetaId = id,
        parentMetaType = type,
        videoId = videoId,
        title = text("name").orEmpty(),
        poster = text("poster")?.takeIf(String::isNotBlank),
        seasonNumber = episode?.first,
        episodeNumber = episode?.second,
        lastPositionMs = position,
        durationMs = duration,
        lastUpdatedEpochMs = state.time("lastWatched") ?: time("_mtime") ?: return null,
    )
}

private fun JsonObject.text(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

private fun JsonObject.number(name: String): Double? = (get(name) as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.flag(name: String): Boolean = (get(name) as? JsonPrimitive)?.booleanOrNull == true

private fun JsonObject.time(name: String): Long? =
    text(name)?.takeIf(String::isNotBlank)?.let(TraktPlatformClock::parseIsoDateTimeToEpochMs)
