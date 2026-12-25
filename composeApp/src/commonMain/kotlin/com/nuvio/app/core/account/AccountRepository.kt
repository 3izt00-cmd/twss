package com.nuvio.app.core.account

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.isAnonymous
import com.nuvio.app.core.storage.LocalAccountDataCleaner
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.profiles.ProfilePinCrypto
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.social.percentEncoded
import com.nuvio.app.features.watched.WatchedClock
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class AccountRecord(
    /** As it was typed; [folded] is what the server knows it by. */
    val name: String,
    val folded: String,
    val key: String,
    val seal: String,
    val version: Int,
    val savedAt: Long,
    /** What every entry looked like at the last save, to tell what changed since. */
    val saved: Map<String, String> = emptyMap(),
    /** Entries a newer version of the app put there: kept and sent back, never dropped. */
    val others: Map<String, String> = emptyMap(),
    /** What the server counts this device by; an account is open on six at most. */
    val device: String = "",
)

/** What the server keeps, locked. [user] ties the profiles to the account on every device. */
@Serializable
private data class AccountParcel(val name: String, val user: String, val entries: Map<String, String> = emptyMap())

@Serializable
private data class VersionAnswer(val version: Int = 0, val savedAt: Long = 0L, val devices: Int = 0)

@Serializable
private data class OpenAnswer(val version: Int, val savedAt: Long, val parcel: String)

@Serializable
private data class TakenAnswer(val taken: Boolean)

internal enum class AccountProblem { NameTaken, WrongPassword, TooManyTries, Full, NoConnection, NotSaved, Gone, TooManyDevices, SentAway }

internal enum class NameCheck { Unknown, Checking, Free, Taken }

internal data class AccountState(
    val name: String? = null,
    val savedAtEpochMs: Long = 0L,
    /** How many devices the account is open on; 0 until the server said. */
    val devices: Int = 0,
    val isBusy: Boolean = false,
    val problem: AccountProblem? = null,
    val nameCheck: NameCheck = NameCheck.Unknown,
    /** Free names close to the one that was taken. */
    val suggestions: List<String> = emptyList(),
)

private const val LONG_AWAY_MS = 30L * 60L * 1000L

/** Only someone who left the app for a good while finds it opening afresh. */
internal fun opensAgainAfter(awayMs: Long): Boolean = awayMs >= LONG_AWAY_MS

/**
 * A name and a password that bring everything back on any device. The server (share-server/) only
 * holds a locked parcel: the key is made here from the password, and the password goes nowhere.
 */
internal object AccountRepository {
    private const val ROUNDS = 20_000
    private const val LOOK_EVERY_MS = 30_000L
    private const val SAVE_EVERY_MS = 90_000L
    private const val CATCH_UP_MS = 4_000L
    private const val FRESH_MS = 60_000L
    private const val SAVE_TRIES = 3
    private const val MAX_ANSWER_BYTES = 9 * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(AccountState())
    val state: StateFlow<AccountState> = _state.asStateFlow()

    /** Saving, opening and leaving never overlap. */
    private val turn = Mutex()
    private var record: AccountRecord? = null
    private var hasLoaded = false
    private var checkedAt = 0L
    /** Set after a save that went in beside another device's: what that one changed is not here yet. */
    private var sentBeside: Map<String, String>? = null
    private var work: Job? = null
    private var checking: Job? = null
    private var keeping: Job? = null
    private val start = CompletableDeferred<Unit>()

    val isAvailable: Boolean get() = ShareConfig.SERVER_URL.startsWith("https://")

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        record = AccountStorage.load()?.let { payload -> runCatching { json.decodeFromString<AccountRecord>(payload) }.getOrNull() }
        record?.takeIf { it.device.isEmpty() }?.let { store(it.copy(device = newDevice())) }
        show()
    }

    // ---- the front door ----

    fun checkName(typed: String) {
        checking?.cancel()
        val folded = foldAccountName(typed)
        _state.update { it.copy(problem = null, suggestions = emptyList(), nameCheck = if (folded == null) NameCheck.Unknown else NameCheck.Checking) }
        if (folded == null) return
        checking = scope.launch {
            delay(500)
            val isTaken = attempt { isTaken(folded) }
            val near = if (isTaken == true) {
                namesNear(typed) { Random.nextInt(90) }.filter { attempt { isTaken(foldAccountName(it)!!) } == false }
            } else {
                emptyList()
            }
            _state.update {
                it.copy(
                    nameCheck = when (isTaken) {
                        true -> NameCheck.Taken
                        false -> NameCheck.Free
                        null -> NameCheck.Unknown
                    },
                    suggestions = near,
                )
            }
        }
    }

    private suspend fun isTaken(folded: String): Boolean? {
        val answer = ask("GET", "/vault/names/" + folded.percentEncoded())
        return if (answer.status == 200) json.decodeFromString<TakenAnswer>(answer.body).taken else null
    }

    /** Makes an account out of what is on this device now, which is nothing at the front door. */
    @OptIn(ExperimentalUuidApi::class)
    fun create(typedName: String, typedPassword: String) = run {
        val folded = foldAccountName(typedName) ?: return@run null
        val here = (AuthRepository.state.value as? AuthState.Authenticated)?.takeIf { it.isAnonymous }?.userId
        val user = here ?: Uuid.random().toString()
        val (key, seal) = keysOf(folded, typedPassword)
        val name = typedName.trim()
        val entries = AccountEntries.read()
        val device = newDevice()
        val answer = ask("POST", "/vault", folded, key, lock(seal, AccountParcel(name, user, entries)), device = device)
        if (answer.status != 200) return@run problemOf(answer.status)
        val made = json.decodeFromString<VersionAnswer>(answer.body)
        store(AccountRecord(name, folded, key, seal, made.version, made.savedAt, entries.digests(), device = device))
        if (here == null) AuthRepository.signInWithLocalId(user)
        keepSaved()
        null
    }

    fun enter(typedName: String, typedPassword: String) = run {
        val folded = foldAccountName(typedName) ?: return@run AccountProblem.WrongPassword
        val (key, seal) = keysOf(folded, typedPassword)
        val device = newDevice()
        val (version, parcel) = when (val opened = open(folded, key, seal, enteringDevice = device)) {
            is Opened.Here -> opened.version to opened.parcel
            is Opened.Not -> return@run opened.problem
        }
        LocalAccountDataCleaner.replaceWith(parcel.entries)
        store(recordOf(parcel.name, folded, key, seal, version, parcel.entries, device))
        checkedAt = WatchedClock.nowEpochMs()
        AuthRepository.signInWithLocalId(parcel.user)
        keepSaved()
        null
    }

    // ---- while signed in ----

    /** Before anything is shown: what another device saved since comes first. Never holds the app back for long. */
    suspend fun catchUpAtStart() {
        try {
            ensureLoaded()
            if (record != null && isAvailable) {
                withContext(Dispatchers.Default) { turn.withLock { fetchNewer(CATCH_UP_MS)?.let { putInPlace(it) } } }
                keepSaved()
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
        } finally {
            start.complete(Unit)
        }
    }

    suspend fun awaitStart() = start.await()

    /**
     * On coming back to the main pages: asks how the account stands, and changes nothing on the screen.
     * What another device saved comes in at the next opening, or by [comeBack]; opening the app again
     * under someone who is using it took them out of what they were doing.
     */
    fun refresh() {
        ensureLoaded()
        val now = WatchedClock.nowEpochMs()
        if (record == null || !isAvailable || !start.isCompleted || now - checkedAt in 0 until FRESH_MS) return
        scope.launch { attempt { turn.withLock { fetchNewer(null, isOnlyLooking = true) } } }
    }

    /** After the app was away for [awayMs]. [isAtRest] is asked again once the answer is here: nobody is taken out of a film. */
    fun comeBack(awayMs: Long, isAtRest: () -> Boolean) {
        ensureLoaded()
        if (!opensAgainAfter(awayMs) || record == null || !isAvailable || !start.isCompleted || !isAtRest()) return
        scope.launch {
            attempt {
                turn.withLock {
                    val newer = withTimeoutOrNull(CATCH_UP_MS) { fetchNewer(null) } ?: return@withLock
                    if (!withContext(Dispatchers.Main) { isAtRest() }) return@withLock
                    val user = (AuthRepository.state.value as? AuthState.Authenticated)?.userId ?: return@withLock
                    if (putInPlace(newer)) AuthRepository.openAgain(user)
                }
            }
        }
    }

    /** For when the app is about to be put away. */
    fun saveSoon() {
        if (record == null) return
        scope.launch { attempt { turn.withLock { save() } } }
    }

    private fun keepSaved() {
        if (keeping?.isActive == true) return
        keeping = scope.launch {
            while (true) {
                delay(LOOK_EVERY_MS)
                val me = record ?: return@launch
                if (WatchedClock.nowEpochMs() - me.savedAt in 0 until SAVE_EVERY_MS) continue
                attempt { turn.withLock { save() } }
            }
        }
    }

    /** Saves, and only then leaves: a sign-out never loses anything. */
    fun signOut() = run {
        delay(600) // The last change may still be on its way to the device's own storage.
        turn.withLock {
            val outcome = save()
            when (outcome) {
                null -> {
                    // Gives its place to another device; the server takes it back by itself if this fails.
                    record?.let { me -> attempt { ask("DELETE", "/vault/device", me.folded, me.key) } }
                    keeping?.cancel()
                    keeping = null
                    AuthRepository.signOut()
                    null
                }
                // Removed from another device: nothing was saved, so nothing here is erased either.
                AccountProblem.Gone, AccountProblem.SentAway -> outcome
                else -> AccountProblem.NotSaved
            }
        }
    }

    /** Removes the account from the server. What is on this device stays. */
    fun delete() = run {
        turn.withLock {
            val me = record ?: return@withLock null
            val answer = ask("DELETE", "/vault", me.folded, me.key)
            if (answer.status != 200) return@withLock problemOf(answer.status)
            keeping?.cancel()
            keeping = null
            store(null)
            null
        }
    }

    /** Signs every other device out; what is on them stays there. */
    fun leaveOthers() = run {
        val me = record ?: return@run null
        val answer = ask("DELETE", "/vault/others", me.folded, me.key)
        if (answer.status != 200) return@run problemOf(answer.status)
        _state.update { it.copy(devices = json.decodeFromString<VersionAnswer>(answer.body).devices) }
        null
    }

    /** Null when everything here is on the server. */
    private suspend fun save(): AccountProblem? {
        repeat(SAVE_TRIES) {
            val me = record ?: return AccountProblem.Gone
            val here = AccountEntries.read()
            val digests = here.digests()
            if (digests == me.saved || digests == sentBeside) return null
            val user = (AuthRepository.state.value as? AuthState.Authenticated)?.userId ?: return AccountProblem.NoConnection
            val answer = ask("PUT", "/vault", me.folded, me.key, lock(me.seal, AccountParcel(me.name, user, here + me.others)), me.version)
            when (answer.status) {
                200 -> {
                    val made = json.decodeFromString<VersionAnswer>(answer.body)
                    store(me.copy(version = made.version, savedAt = made.savedAt, saved = digests))
                    sentBeside = null
                    return null
                }
                409 -> {
                    // Another device was faster: its changes and these go in together.
                    val there = when (val opened = open(me.folded, me.key, me.seal)) {
                        is Opened.Here -> opened
                        is Opened.Not -> return opened.problem
                    }
                    val both = mergeAccount(me.saved, here, there.parcel.entries.known())
                    val again = ask("PUT", "/vault", me.folded, me.key, lock(me.seal, there.parcel.copy(entries = both + there.parcel.entries.unknown())), there.version)
                    if (again.status == 409) return@repeat
                    if (again.status != 200) return problemOf(again.status)
                    // What came from there is not on this device yet, so its version is left behind on
                    // purpose: the next refresh sees something newer and brings it in.
                    val made = json.decodeFromString<VersionAnswer>(again.body)
                    store(me.copy(version = there.version, savedAt = made.savedAt))
                    sentBeside = digests
                    checkedAt = 0L
                    return null
                }
                403 -> {
                    store(null)
                    return AccountProblem.Gone
                }
                423 -> {
                    store(null)
                    return AccountProblem.SentAway
                }
                else -> return problemOf(answer.status)
            }
        }
        return AccountProblem.NoConnection
    }

    private suspend fun fetchNewer(withinMs: Long?, isOnlyLooking: Boolean = false): Opened.Here? {
        val me = record ?: return null
        val look: suspend () -> Opened.Here? = {
            val answer = ask("GET", "/vault/version", me.folded, me.key)
            when {
                answer.status == 403 || answer.status == 423 -> {
                    store(null)
                    _state.update { it.copy(problem = if (answer.status == 423) AccountProblem.SentAway else AccountProblem.Gone) }
                    null
                }
                answer.status != 200 -> null
                else -> {
                    checkedAt = WatchedClock.nowEpochMs()
                    val there = json.decodeFromString<VersionAnswer>(answer.body)
                    _state.update { it.copy(devices = there.devices) }
                    if (isOnlyLooking || there.version == me.version) null else open(me.folded, me.key, me.seal) as? Opened.Here
                }
            }
        }
        return if (withinMs == null) look() else withTimeoutOrNull(withinMs) { attempt { look() } }
    }

    /** True when something here is different now. */
    private suspend fun putInPlace(newer: Opened.Here): Boolean {
        val me = record ?: return false
        val here = AccountEntries.read()
        val there = newer.parcel.entries.known()
        val both = mergeAccount(me.saved, here, there)
        val isDifferent = both != here
        if (isDifferent) LocalAccountDataCleaner.replaceWith(both)
        sentBeside = null
        store(recordOf(newer.parcel.name, me.folded, me.key, me.seal, newer.version, newer.parcel.entries, me.device, newer.savedAt))
        return isDifferent
    }

    private fun recordOf(
        name: String,
        folded: String,
        key: String,
        seal: String,
        version: Int,
        entries: Map<String, String>,
        device: String,
        savedAt: Long = WatchedClock.nowEpochMs(),
    ) = AccountRecord(name, folded, key, seal, version, savedAt, entries.known().digests(), entries.unknown(), device)

    private fun Map<String, String>.known() = filterKeys { accountEntryOf(it) != null }

    private fun Map<String, String>.unknown() = filterKeys { accountEntryOf(it) == null }

    // ---- the parcel ----

    private sealed interface Opened {
        class Here(val version: Int, val savedAt: Long, val parcel: AccountParcel) : Opened
        class Not(val problem: AccountProblem) : Opened
    }

    @OptIn(ExperimentalEncodingApi::class, ExperimentalStdlibApi::class)
    private suspend fun open(folded: String, key: String, seal: String, enteringDevice: String? = null): Opened {
        val answer = ask("GET", "/vault", folded, key, device = enteringDevice ?: record?.device, isEntering = enteringDevice != null)
        if (answer.status != 200) return Opened.Not(problemOf(answer.status))
        val found = json.decodeFromString<OpenAnswer>(answer.body)
        val plain = AccountCipher.open(seal.hexToByteArray(), Base64.decode(found.parcel)) ?: return Opened.Not(AccountProblem.WrongPassword)
        return Opened.Here(found.version, found.savedAt, json.decodeFromString<AccountParcel>(plain.decodeToString()))
    }

    @OptIn(ExperimentalEncodingApi::class, ExperimentalUuidApi::class, ExperimentalStdlibApi::class)
    private fun lock(seal: String, parcel: AccountParcel): String {
        // The two ends of a random id: its middle holds a few fixed bits.
        val nonce = (Uuid.random().toByteArray().copyOf(6) + Uuid.random().toByteArray().copyOf(6))
        return Base64.encode(AccountCipher.seal(seal.hexToByteArray(), nonce, json.encodeToString(parcel).encodeToByteArray()))
    }

    /** One to be let in with, one to lock the parcel with; neither tells anything about the other. */
    private suspend fun keysOf(folded: String, typedPassword: String): Pair<String, String> = withContext(Dispatchers.Default) {
        var key = "account:$folded:${tidyPassword(typedPassword)}"
        repeat(ROUNDS) { key = ProfilePinCrypto.sha256Hex(key) }
        ProfilePinCrypto.sha256Hex("enter:$key") to ProfilePinCrypto.sha256Hex("lock:$key")
    }

    // ---- small tools ----

    fun forgetProblem() = _state.update { it.copy(problem = null, nameCheck = NameCheck.Unknown, suggestions = emptyList()) }

    /** Keeps what is known of the name, which has not changed. */
    fun forgetTrouble() = _state.update { it.copy(problem = null) }

    /** The account is left on this device only. */
    fun clearLocalState() {
        checking?.cancel()
        record = null
        sentBeside = null
        hasLoaded = true
        AccountStorage.save(null)
        _state.update { AccountState(isBusy = it.isBusy) }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newDevice(): String = Uuid.random().toString()

    private fun problemOf(status: Int) = when (status) {
        403 -> AccountProblem.WrongPassword
        409 -> AccountProblem.NameTaken
        423 -> AccountProblem.TooManyDevices
        429 -> AccountProblem.TooManyTries
        507 -> AccountProblem.Full
        else -> AccountProblem.NoConnection
    }

    private fun run(block: suspend () -> AccountProblem?) {
        ensureLoaded()
        if (work?.isActive == true) return
        _state.update { it.copy(isBusy = true, problem = null) }
        work = scope.launch {
            val problem = try {
                block()
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                AccountProblem.NoConnection
            }
            _state.update { it.copy(isBusy = false, problem = problem) }
        }
    }

    private suspend fun ask(
        method: String,
        path: String,
        folded: String? = null,
        key: String? = null,
        body: String = "",
        version: Int? = null,
        device: String? = record?.device,
        isEntering: Boolean = false,
    ) = httpRequestRaw(
        method = method,
        url = ShareConfig.SERVER_URL.trimEnd('/') + path,
        headers = buildMap {
            put("Accept", "application/json")
            if (body.isNotEmpty()) put("Content-Type", "text/plain")
            folded?.let { put("X-Name", it.percentEncoded()) }
            key?.let { put("X-Key", it) }
            version?.let { put("X-Version", it.toString()) }
            if (key != null && !device.isNullOrEmpty()) put("X-Device", device)
            if (isEntering) put("X-Enter", "1")
        },
        body = body,
        maxResponseBodyBytes = MAX_ANSWER_BYTES,
    )

    private suspend fun <T> attempt(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }

    private fun store(value: AccountRecord?) {
        record = value
        AccountStorage.save(value?.let { json.encodeToString(it) })
        show()
    }

    private fun show() = _state.update { it.copy(name = record?.name, savedAtEpochMs = record?.savedAt ?: 0L) }
}
