package com.nuvio.app.features.social

import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.profiles.ProfilePinCrypto
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.reviews.LetterboxdEntry
import com.nuvio.app.features.reviews.LetterboxdRepository
import com.nuvio.app.features.reviews.MyReview
import com.nuvio.app.features.reviews.MyReviewsRepository
import com.nuvio.app.features.reviews.isFor
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.watched.WatchedClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.social_asked
import nuvio.composeapp.generated.resources.social_now_friends
import nuvio.composeapp.generated.resources.social_top_full
import org.jetbrains.compose.resources.getString

/** What friends may see: four favourites and the reviews. */
@Serializable
data class SocialPage(val top: List<MyReview> = emptyList(), val reviews: List<MyReview> = emptyList())

@Serializable
data class Friend(val name: String, val page: SocialPage? = null)

@Serializable
private data class SocialRecord(
    val name: String,
    val key: String,
    /** Each profile has reviews of its own; only the one that signed in is shown to friends. */
    val profile: Int = 1,
    val top: List<MyReview> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val asked: List<String> = emptyList(),
    val sent: SocialPage? = null,
    /** Scenes this person marked, by title: start, end, start, end... in seconds. */
    val scenes: Map<String, List<Int>> = emptyMap(),
)

@Serializable
private data class EnterAnswer(val name: String, val page: SocialPage? = null)

@Serializable
private data class FriendsAnswer(val friends: List<Friend> = emptyList(), val asked: List<String> = emptyList())

@Serializable
private data class ScenesBody(val scenes: List<Int> = emptyList())

@Serializable
private data class AskAnswer(val state: String = "")

internal enum class SocialProblem { NameTaken, NobodyByThatName, Full, NoConnection }

internal data class SocialState(
    val name: String? = null,
    val top: List<MyReview> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val asked: List<String> = emptyList(),
    val isBusy: Boolean = false,
    val problem: SocialProblem? = null,
)

/** Friends and their reviews, kept on the owner's own small server (share-server/). */
internal object SocialRepository {
    const val PASSWORD_LENGTH = 8
    const val TOP_SIZE = 4
    private const val PASSWORD_ROUNDS = 5_000
    private const val SEND_AFTER_MS = 4_000L
    private const val FRESH_MS = 60_000L
    private const val MAX_SENT = 300
    private const val MAX_MARKS = 120

    /** The four are kept here even before there is an account; nothing goes to the server without one. */
    private val signedIn: SocialRecord? get() = record?.takeIf { it.name.isNotEmpty() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val _state = MutableStateFlow(SocialState())
    val state: StateFlow<SocialState> = _state.asStateFlow()

    private var record: SocialRecord? = null
    private var hasLoaded = false
    private var readAtEpochMs = 0L
    private var work: Job? = null
    private var reading: Job? = null

    val isAvailable: Boolean get() = ShareConfig.SERVER_URL.startsWith("https://")

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        record = SocialStorage.load()
            ?.let { payload -> runCatching { json.decodeFromString<SocialRecord>(payload) }.getOrNull() }
        show()
    }

    /** The first time makes the account; the same name and password open it on any other device. */
    fun enter(typedName: String, password: String) = run {
        val name = typedName.trim().lowercase()
        var key = "friend:$name:${password.trim()}"
        repeat(PASSWORD_ROUNDS) { key = ProfilePinCrypto.sha256Hex(key) }
        val answer = ask("POST", "/social/enter", name, key)
        if (answer.status == 403) return@run SocialProblem.NameTaken
        if (answer.status == 409) return@run SocialProblem.Full
        if (answer.status != 200) return@run SocialProblem.NoConnection
        val entered = json.decodeFromString<EnterAnswer>(answer.body)
        val page = entered.page ?: SocialPage()
        // Films come from Letterboxd by themselves; the rest was written in this app on another device.
        MyReviewsRepository.addMissing(page.reviews.filterNot { it.isFromLetterboxd })
        store(SocialRecord(name = entered.name, key = key, profile = ProfileRepository.activeProfileId, top = page.top.ifEmpty { record?.top.orEmpty() }, scenes = record?.scenes.orEmpty()))
        read()
        null
    }

    fun ask(typedName: String) = run {
        val me = signedIn ?: return@run null
        val other = typedName.trim().removePrefix("@").lowercase()
        val answer = ask("POST", "/social/friends/" + other.percentEncoded(), me.name, me.key)
        when (answer.status) {
            200 -> {
                val isFriend = json.decodeFromString<AskAnswer>(answer.body).state == "friends"
                NuvioToastController.show(
                    getString(if (isFriend) Res.string.social_now_friends else Res.string.social_asked, other),
                )
                read()
                null
            }
            404 -> SocialProblem.NobodyByThatName
            409 -> SocialProblem.Full
            else -> SocialProblem.NoConnection
        }
    }

    /** Ends a friendship, or turns down someone who asked. */
    fun remove(name: String) = run {
        val me = signedIn ?: return@run null
        val answer = ask("DELETE", "/social/friends/" + name.percentEncoded(), me.name, me.key)
        if (answer.status != 200) return@run SocialProblem.NoConnection
        record?.let { now ->
            store(now.copy(friends = now.friends.filterNot { it.name == name }, asked = now.asked - name))
        }
        null
    }

    fun refresh() {
        ensureLoaded()
        val now = WatchedClock.nowEpochMs()
        if (signedIn == null || !isAvailable || reading?.isActive == true || now - readAtEpochMs in 0 until FRESH_MS) return
        reading = scope.launch { attempt { read() } }
    }

    /** What this person and the friends marked in a film or an episode. */
    suspend fun scenesOf(titleId: String): List<Int> {
        ensureLoaded()
        val mine = record?.scenes?.get(titleId).orEmpty()
        val me = signedIn?.takeIf { isAvailable } ?: return mine
        val answer = attempt { ask("GET", "/social/scenes/" + titleId.percentEncoded(), me.name, me.key) }
        val all = answer?.takeIf { it.status == 200 }
            ?.let { runCatching { json.decodeFromString<ScenesBody>(it.body).scenes }.getOrNull() }
        return mine + all.orEmpty()
    }

    /** Kept on this device at once; friends get it too when there is an account. */
    suspend fun markScene(titleId: String, startSec: Int, endSec: Int) {
        ensureLoaded()
        val now = record ?: SocialRecord(name = "", key = "")
        val mine = now.scenes[titleId].orEmpty() + listOf(startSec, endSec)
        store(now.copy(scenes = now.scenes + (titleId to mine)))
        val me = signedIn?.takeIf { isAvailable } ?: return
        attempt {
            ask("POST", "/social/scenes/" + titleId.percentEncoded(), me.name, me.key, json.encodeToString(ScenesBody(mine.takeLast(MAX_MARKS))))
        }
    }

    fun toggleTop(title: MyReview) {
        val me = record ?: SocialRecord(name = "", key = "")
        val isThere = me.top.any { it.isFor(title.id, title.type) }
        when {
            isThere -> store(me.copy(top = me.top.filterNot { it.isFor(title.id, title.type) }))
            me.top.size >= TOP_SIZE -> scope.launch { NuvioToastController.show(getString(Res.string.social_top_full)) }
            else -> store(me.copy(top = me.top + title.copy(rating = 0, liked = false, text = "", date = "")))
        }
    }

    /** Leaves on this device only; the account and the friends stay. */
    fun leave() {
        val top = record?.top.orEmpty()
        val scenes = record?.scenes.orEmpty()
        clearLocalState()
        hasLoaded = true
        store(SocialRecord(name = "", key = "", top = top, scenes = scenes))
    }

    fun forgetProblem() = _state.update { it.copy(problem = null) }

    fun clearLocalState() {
        work?.cancel()
        reading?.cancel()
        hasLoaded = false
        readAtEpochMs = 0L
        record = null
        _state.value = SocialState()
    }

    /** Sends the page again a moment after it changes; runs for as long as the caller does. */
    suspend fun keepPublished() {
        ensureLoaded()
        if (!isAvailable) return
        MyReviewsRepository.ensureLoaded()
        LetterboxdRepository.ensureLoaded()
        combine(state, MyReviewsRepository.reviews, LetterboxdRepository.state) { social, written, films ->
            if (social.name == null) null else SocialPage(top = social.top, reviews = allReviews(written, films.entries))
        }.distinctUntilChanged().collectLatest { page ->
            delay(SEND_AFTER_MS)
            val me = signedIn ?: return@collectLatest
            if (page == null || page == me.sent || me.profile != ProfileRepository.activeProfileId) return@collectLatest
            val answer = attempt { ask("PUT", "/social/page", me.name, me.key, json.encodeToString(page)) }
            if (answer?.status == 200) record?.let { now -> store(now.copy(sent = page)) }
        }
    }

    private fun allReviews(written: List<MyReview>, films: List<LetterboxdEntry>): List<MyReview> =
        (written + films.map { it.asReview() }).sortedByDescending { it.date }.take(MAX_SENT)

    private suspend fun read() {
        val me = signedIn ?: return
        val answer = ask("GET", "/social", me.name, me.key)
        if (answer.status != 200) return
        val all = json.decodeFromString<FriendsAnswer>(answer.body)
        readAtEpochMs = WatchedClock.nowEpochMs()
        record?.let { now -> store(now.copy(friends = all.friends, asked = all.asked)) }
    }

    private fun run(block: suspend () -> SocialProblem?) {
        ensureLoaded()
        if (work?.isActive == true) return
        _state.update { it.copy(isBusy = true, problem = null) }
        work = scope.launch {
            val problem = try {
                block()
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                SocialProblem.NoConnection
            }
            _state.update { it.copy(isBusy = false, problem = problem) }
        }
    }

    private suspend fun ask(method: String, path: String, name: String, key: String, body: String = "") = httpRequestRaw(
        method = method,
        url = ShareConfig.SERVER_URL.trimEnd('/') + path,
        headers = buildMap {
            put("Accept", "application/json")
            if (body.isNotEmpty()) put("Content-Type", "application/json")
            put("X-Name", name.percentEncoded())
            put("X-Key", key)
        },
        body = body,
    )

    private suspend fun <T> attempt(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }

    private fun store(value: SocialRecord) {
        record = value
        SocialStorage.save(json.encodeToString(value))
        show()
    }

    private fun show() = _state.update {
        it.copy(
            name = signedIn?.name,
            top = record?.top.orEmpty(),
            friends = record?.friends.orEmpty(),
            asked = record?.asked.orEmpty(),
        )
    }
}

private const val LETTERBOXD_ID = "letterboxd:"

private val MyReview.isFromLetterboxd: Boolean
    get() = type == "movie" && (id.startsWith("tmdb:") || id.startsWith(LETTERBOXD_ID))

internal fun LetterboxdEntry.asReview() = MyReview(
    id = tmdbId?.let { "tmdb:$it" } ?: "$LETTERBOXD_ID$title:${year.orEmpty()}",
    type = "movie",
    name = title,
    poster = poster,
    releaseInfo = year,
    rating = rating,
    liked = liked,
    text = text,
    date = date,
)

/** The same film can carry another id on the friend's side, so name and year count too. */
internal fun MyReview.isAbout(id: String, type: String, name: String, year: String?): Boolean =
    isFor(id, type) || (
        this.type == type && year != null && releaseInfo?.take(4) == year &&
            this.name.lowercase().filter(Char::isLetterOrDigit).let { it.isNotEmpty() && it == name.lowercase().filter(Char::isLetterOrDigit) }
        )

internal fun String.percentEncoded(): String = buildString {
    this@percentEncoded.encodeToByteArray().forEach { byte ->
        val value = byte.toInt() and 0xFF
        val letter = value.toChar()
        if (letter in 'a'..'z' || letter in 'A'..'Z' || letter in '0'..'9' || letter == '_') {
            append(letter)
        } else {
            append('%').append(value.toString(16).uppercase().padStart(2, '0'))
        }
    }
}
