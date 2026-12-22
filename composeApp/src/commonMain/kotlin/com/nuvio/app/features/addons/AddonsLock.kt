package com.nuvio.app.features.addons

import com.nuvio.app.features.profiles.PinVerifyResult
import com.nuvio.app.features.profiles.ProfilePinCrypto
import com.nuvio.app.features.profiles.generateProfilePinSalt
import com.nuvio.app.features.share.ShareRepository
import com.nuvio.app.features.watched.WatchedClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** [failures] and [retryAtEpochMs] are kept on disk too, so closing the app does not reset the wait. */
@Serializable
private data class AddonsLockCode(
    val salt: String,
    val digest: String,
    val failures: Int = 0,
    val retryAtEpochMs: Long = 0L,
)

internal data class AddonsLockState(val hasCode: Boolean = false, val isLocked: Boolean = false)

/** A four digit code in front of the addons. Opening it lasts until the page is left, or three minutes. */
internal object AddonsLock {
    private const val OPEN_MS = 3 * 60_000L
    private const val FREE_TRIES = 5
    private const val WAIT_MS = 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(AddonsLockState())
    val state: StateFlow<AddonsLockState> = _state.asStateFlow()

    private var code: AddonsLockCode? = null
    private var hasLoaded = false
    private var closing: Job? = null

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        code = AddonsLockStorage.loadCode()
            ?.let { payload -> runCatching { json.decodeFromString<AddonsLockCode>(payload) }.getOrNull() }
        _state.value = AddonsLockState(hasCode = code != null, isLocked = code != null)
    }

    val isLocked: Boolean
        get() {
            ensureLoaded()
            return _state.value.isLocked || ShareRepository.isGuest
        }

    fun setCode(pin: String) {
        ensureLoaded()
        val salt = generateProfilePinSalt()
        store(AddonsLockCode(salt = salt, digest = digest(salt, pin)))
        open()
    }

    fun removeCode() {
        closing?.cancel()
        store(null)
        _state.value = AddonsLockState()
    }

    /** Checks the code and opens the addons when it is right; wrong tries in a row have to wait. */
    fun unlock(pin: String): PinVerifyResult {
        ensureLoaded()
        val current = code ?: return PinVerifyResult(unlocked = true)
        val now = WatchedClock.nowEpochMs()
        // A clock set back must not stretch the wait past its length.
        val waitMs = (current.retryAtEpochMs - now).coerceAtMost(WAIT_MS)
        if (waitMs > 0L) return PinVerifyResult(retryAfterSeconds = ((waitMs + 999L) / 1000L).toInt())
        if (digest(current.salt, pin) == current.digest) {
            if (current.failures > 0) store(current.copy(failures = 0, retryAtEpochMs = 0L))
            open()
            return PinVerifyResult(unlocked = true)
        }
        val failures = current.failures + 1
        val retryAt = if (failures >= FREE_TRIES) now + WAIT_MS else 0L
        store(current.copy(failures = failures, retryAtEpochMs = retryAt))
        return PinVerifyResult(retryAfterSeconds = if (retryAt > 0L) (WAIT_MS / 1000L).toInt() else 0)
    }

    fun lock() {
        ensureLoaded()
        closing?.cancel()
        _state.value = AddonsLockState(hasCode = code != null, isLocked = code != null)
    }

    fun clearLocalState() {
        closing?.cancel()
        code = null
        hasLoaded = false
        _state.value = AddonsLockState()
    }

    private fun open() {
        _state.value = AddonsLockState(hasCode = true, isLocked = false)
        closing?.cancel()
        closing = scope.launch {
            delay(OPEN_MS)
            _state.value = AddonsLockState(hasCode = code != null, isLocked = code != null)
        }
    }

    private fun store(value: AddonsLockCode?) {
        code = value
        AddonsLockStorage.saveCode(value?.let { json.encodeToString(it) })
    }

    private fun digest(salt: String, pin: String): String = ProfilePinCrypto.sha256Hex("addons:$salt:$pin")
}
