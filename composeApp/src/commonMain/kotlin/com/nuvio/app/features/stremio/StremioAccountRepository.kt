package com.nuvio.app.features.stremio

import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.AddonsLock
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class StremioSession(val authKey: String, val email: String? = null)

internal enum class StremioProblem { SignIn, Expired, Import, SessionGone }

/** What came over in the last import. [skippedAddons] did not answer or need a yes of their own. */
internal data class StremioImport(val addons: Int, val skippedAddons: Int, val titles: Int, val addonsLocked: Boolean = false)

internal data class StremioAccountState(
    val isSignedIn: Boolean = false,
    val email: String? = null,
    val isStarting: Boolean = false,
    val link: StremioLinkCode? = null,
    val isImporting: Boolean = false,
    val lastImport: StremioImport? = null,
    val problem: StremioProblem? = null,
)

/**
 * Signs in with a Stremio account and copies its addons, library and unfinished titles into the
 * active profile. It only reads from Stremio: nothing done in the app changes the Stremio account.
 */
internal object StremioAccountRepository {
    private const val POLL_MS = 3_000L
    private const val POLL_LIMIT_MS = 10 * 60_000L
    private const val ADDON_TIMEOUT_MS = 15_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(StremioAccountState())
    val state: StateFlow<StremioAccountState> = _state.asStateFlow()

    private var session: StremioSession? = null
    private var hasLoaded = false
    private var importWaiting = false
    private var signInJob: Job? = null
    private var importJob: Job? = null

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        session = StremioAccountStorage.loadSession()
            ?.let { payload -> runCatching { json.decodeFromString<StremioSession>(payload) }.getOrNull() }
        _state.update { it.copy(isSignedIn = session != null, email = session?.email) }
    }

    fun startSignIn() {
        ensureLoaded()
        signInJob?.cancel()
        _state.update { it.copy(isStarting = true, link = null, problem = null) }
        signInJob = scope.launch {
            val link = attempt { StremioApi.createLinkCode() }
            if (link == null) {
                _state.update { it.copy(isStarting = false, problem = StremioProblem.SignIn) }
                return@launch
            }
            _state.update { it.copy(isStarting = false, link = link) }
            val authKey = withTimeoutOrNull(POLL_LIMIT_MS) {
                var key: String? = null
                while (key == null) {
                    delay(POLL_MS)
                    key = attempt { StremioApi.readLinkedKey(link.code) }
                }
                key
            }
            if (authKey == null) {
                _state.update { it.copy(link = null, problem = StremioProblem.Expired) }
                return@launch
            }
            store(StremioSession(authKey = authKey, email = attempt { StremioApi.email(authKey) }))
            importWaiting = true
            _state.update { it.copy(isSignedIn = true, email = session?.email, link = null) }
        }
    }

    fun cancelSignIn() {
        signInJob?.cancel()
        _state.update { it.copy(isStarting = false, link = null, problem = null) }
    }

    /** Runs the import a fresh sign-in asked for; called once a profile is open to receive it. */
    fun importIfWaiting() {
        if (importWaiting) import()
    }

    fun import() {
        ensureLoaded()
        val authKey = session?.authKey ?: return
        if (importJob?.isActive == true) return
        importWaiting = false
        _state.update { it.copy(isImporting = true, problem = null) }
        importJob = scope.launch {
            val problem = try {
                val result = copyAccount(authKey)
                _state.update { it.copy(lastImport = result) }
                null
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if ((error as? StremioApiException)?.isSessionGone == true) {
                    store(null)
                    StremioProblem.SessionGone
                } else {
                    StremioProblem.Import
                }
            }
            _state.update { it.copy(isImporting = false, isSignedIn = session != null, problem = problem) }
        }
    }

    fun signOut() {
        ensureLoaded()
        val authKey = session?.authKey
        clearLocalState()
        StremioAccountStorage.saveSession(null)
        if (authKey != null) scope.launch { attempt { StremioApi.logout(authKey) } }
    }

    fun clearLocalState() {
        signInJob?.cancel()
        importJob?.cancel()
        importWaiting = false
        session = null
        hasLoaded = false
        _state.value = StremioAccountState()
    }

    private suspend fun copyAccount(authKey: String): StremioImport {
        val addonUrls = StremioApi.addonUrls(authKey)
        val items = StremioApi.libraryItems(authKey)

        val titles = LibraryRepository.importLocal(items.mapNotNull { it.toLibraryItemOrNull() })
        WatchProgressRepository.applyExternalProgress(items.mapNotNull { it.toWatchProgressOrNull() })

        if (AddonsLock.isLocked) {
            return StremioImport(addons = 0, skippedAddons = 0, titles = titles, addonsLocked = addonUrls.isNotEmpty())
        }
        AddonRepository.initialize()
        val installed = AddonRepository.uiState.value.addons.mapTo(mutableSetOf()) { it.manifestUrl }
        var added = 0
        var skipped = 0
        addonUrls.filterNot(installed::contains).forEach { url ->
            when (withTimeoutOrNull(ADDON_TIMEOUT_MS) { AddonRepository.addAddon(url) }) {
                is AddAddonResult.Success -> added++
                else -> skipped++
            }
        }
        return StremioImport(addons = added, skippedAddons = skipped, titles = titles)
    }

    private fun store(value: StremioSession?) {
        session = value
        StremioAccountStorage.saveSession(value?.let { json.encodeToString(it) })
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
}
