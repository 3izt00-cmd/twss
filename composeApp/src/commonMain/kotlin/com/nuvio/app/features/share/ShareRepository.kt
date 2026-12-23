package com.nuvio.app.features.share

import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.httpRequestRaw
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.share_stopped
import org.jetbrains.compose.resources.getString

@Serializable
data class GivenCode(val code: String, val name: String = "", val created: Long = 0L)

@Serializable
private data class GuestPass(
    val code: String,
    val addons: List<String> = emptyList(),
    /** Came in through the front door with it, so nothing here is the visitor's own. */
    val onlyWatches: Boolean = true,
)

@Serializable
private data class ShareRecord(
    val ownerKey: String? = null,
    val given: List<GivenCode> = emptyList(),
    /** What the friends' list holds now, so it is only sent again after a change. */
    val sent: List<String> = emptyList(),
    val guest: GuestPass? = null,
)

@Serializable
private data class ShareInput(val name: String, val addons: List<String>)

@Serializable
private data class GuestList(val addons: List<String> = emptyList())

internal enum class ShareProblem { NoAddons, Failed, WrongCode, NoConnection }

internal data class ShareState(
    val given: List<GivenCode> = emptyList(),
    val isGuest: Boolean = false,
    /** The friend's code this device watches with, if any. */
    val enteredCode: String? = null,
    val isBusy: Boolean = false,
    val problem: ShareProblem? = null,
)

/**
 * Lets a friend in with a code. The addons stay on the owner's own small server (share-server/):
 * the friend's app asks it for lists and films and never learns the addons' addresses.
 */
internal object ShareRepository {
    private const val SEND_AFTER_MS = 3_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(ShareState())
    val state: StateFlow<ShareState> = _state.asStateFlow()

    private var record = ShareRecord()
    private var hasLoaded = false
    private var work: Job? = null

    val isAvailable: Boolean get() = ShareConfig.SERVER_URL.startsWith("https://")

    val isGuest: Boolean
        get() {
            ensureLoaded()
            return record.guest?.onlyWatches == true
        }

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        record = ShareStorage.load()
            ?.let { payload -> runCatching { json.decodeFromString<ShareRecord>(payload) }.getOrNull() }
            ?: ShareRecord()
        show()
    }

    // ---- giving codes out ----

    fun give(name: String) = run(ShareProblem.Failed) {
        val addons = shareableAddons()
        if (addons.isEmpty()) return@run ShareProblem.NoAddons
        // This device's own key: whoever holds it can change and stop the codes it made.
        val key = record.ownerKey ?: newOwnerKey().also { store(record.copy(ownerKey = it)) }
        val answer = ask("POST", "/shares", key, json.encodeToString(ShareInput(name.trim(), addons)))
        if (answer.status != 200) return@run ShareProblem.Failed
        val given = json.decodeFromString<GivenCode>(answer.body)
        store(record.copy(given = record.given + given, sent = if (record.given.isEmpty()) addons else record.sent))
        null
    }

    fun stop(code: String) = run(ShareProblem.Failed) {
        val key = record.ownerKey ?: return@run ShareProblem.Failed
        val answer = ask("DELETE", "/shares/$code", key)
        if (answer.status != 200 && answer.status != 404) return@run ShareProblem.Failed
        store(record.copy(given = record.given.filterNot { it.code == code }))
        null
    }

    /** Sends the addons again whenever they change; runs for as long as the caller does. */
    suspend fun keepFriendsUpToDate() {
        ensureLoaded()
        if (!isAvailable || isGuest) return
        AddonRepository.uiState.map { shareableAddons() }.distinctUntilChanged().collectLatest { addons ->
            delay(SEND_AFTER_MS)
            val key = record.ownerKey
            if (key == null || record.given.isEmpty() || addons.isEmpty() || addons == record.sent) return@collectLatest
            val allSent = record.given.all { given ->
                attempt { ask("PUT", "/shares/${given.code}", key, json.encodeToString(ShareInput(given.name, addons))) }
                    ?.status == 200
            }
            if (allSent) store(record.copy(sent = addons))
        }
    }

    /** What came from a friend's code stays out: it is not this person's to pass on. */
    private fun shareableAddons(): List<String> {
        val visiting = record.guest?.addons.orEmpty()
        return AddonRepository.uiState.value.addons.filter { it.enabled }.map { it.manifestUrl }.filterNot(visiting::contains)
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newOwnerKey(): String = Uuid.random().toHexString() + Uuid.random().toHexString()

    // ---- coming in with one ----

    /** Adds a friend's addons beside this person's own. */
    fun join(typed: String) = run(ShareProblem.NoConnection) {
        val code = tidyShareCode(typed) ?: return@run ShareProblem.WrongCode
        if (record.given.any { it.code == code }) return@run ShareProblem.WrongCode
        val answer = ask("GET", "/g/$code")
        when (answer.status) {
            200 -> {
                record.guest?.addons?.forEach(AddonRepository::removeAddon)
                store(record.copy(guest = GuestPass(code, onlyWatches = false)))
                refreshGuest()
                null
            }
            404 -> ShareProblem.WrongCode
            else -> ShareProblem.NoConnection
        }
    }

    fun leave() {
        val guest = record.guest?.takeUnless { it.onlyWatches } ?: return
        guest.addons.forEach(AddonRepository::removeAddon)
        store(record.copy(guest = null))
    }

    fun enter(typed: String, onOpened: () -> Unit) = run(ShareProblem.NoConnection) {
        val code = tidyShareCode(typed) ?: return@run ShareProblem.WrongCode
        val answer = ask("GET", "/g/$code")
        when (answer.status) {
            200 -> {
                store(ShareRecord(guest = GuestPass(code)))
                scope.launch(Dispatchers.Main) { onOpened() }
                null
            }
            404 -> ShareProblem.WrongCode
            else -> ShareProblem.NoConnection
        }
    }

    /** Matches this device's addons to what the owner shares now. Called once a profile is open. */
    suspend fun refreshGuest() {
        ensureLoaded()
        val guest = record.guest ?: return
        val answer = attempt { ask("GET", "/g/${guest.code}") } ?: return
        AddonRepository.initialize()
        when (answer.status) {
            200 -> {
                val current = attempt { json.decodeFromString<GuestList>(answer.body).addons } ?: return
                guest.addons.filterNot(current::contains).forEach(AddonRepository::removeAddon)
                val here = AddonRepository.uiState.value.addons.mapTo(mutableSetOf()) { it.manifestUrl }
                current.filterNot(here::contains).forEach { AddonRepository.addAddon(it) }
                store(record.copy(guest = guest.copy(addons = current)))
            }
            404 -> {
                guest.addons.forEach(AddonRepository::removeAddon)
                store(record.copy(guest = null))
                NuvioToastController.show(getString(Res.string.share_stopped))
            }
        }
    }

    fun forgetProblem() = _state.update { it.copy(problem = null) }

    fun clearLocalState() {
        work?.cancel()
        hasLoaded = false
        record = ShareRecord()
        _state.value = ShareState()
    }

    private fun run(onError: ShareProblem, block: suspend () -> ShareProblem?) {
        ensureLoaded()
        if (work?.isActive == true) return
        _state.update { it.copy(isBusy = true, problem = null) }
        work = scope.launch {
            val problem = try {
                block()
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                onError
            }
            _state.update { it.copy(isBusy = false, problem = problem) }
        }
    }

    private suspend fun ask(method: String, path: String, ownerKey: String? = null, body: String = "") =
        httpRequestRaw(
            method = method,
            url = ShareConfig.SERVER_URL.trimEnd('/') + path,
            headers = buildMap {
                put("Accept", "application/json")
                if (body.isNotEmpty()) put("Content-Type", "application/json")
                ownerKey?.let { put("X-Owner-Key", it) }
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

    private fun store(value: ShareRecord) {
        record = value
        ShareStorage.save(json.encodeToString(value))
        show()
    }

    private fun show() = _state.update { 
        it.copy(given = record.given, isGuest = isGuest, enteredCode = record.guest?.code)
     }
}

internal fun tidyShareCode(typed: String): String? =
    typed.uppercase().filter { it.isLetterOrDigit() }.takeIf { it.matches(Regex("[A-HJKMNP-Z2-9]{8}")) }

internal fun spacedShareCode(code: String): String = code.chunked(4).joinToString("-")
