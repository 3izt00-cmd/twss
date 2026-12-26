package com.nuvio.app.features.downloads

import kotlin.coroutines.resume
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.downloads_error_finalize_file_failed
import nuvio.composeapp.generated.resources.network_request_failed_http
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDownloadDelegateProtocol
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSURLSessionDownloadTaskResumeData
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURLSessionTaskStateRunning
import platform.Foundation.NSURLSessionTaskStateSuspended
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.setValue
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

internal class IosDownloadHttpException(val statusCode: Int, message: String) : IllegalStateException(message)

/** iOS had the whole file and still did not give it to the app. Asking iOS again would only fetch it all once more. */
internal class IosDownloadNotHandedOverException(message: String, val dropped: Boolean) : IllegalStateException(message)

/** Worth another try by itself: the server was busy or the connection dropped, not a file that is gone. */
internal fun isWorthAnotherDownloadTry(error: Throwable): Boolean =
    error !is IosDownloadHttpException || error.statusCode == 408 || error.statusCode == 429 || error.statusCode >= 500

/**
 * Downloads that iOS itself carries on with while the phone is locked or the app is put away. All of
 * them share one session, and each task carries its file's name, so it is known again after the app
 * was closed and opened.
 */
@OptIn(ExperimentalForeignApi::class)
internal object IosBackgroundDownloads {
    const val SESSION = "twss.downloads"
    private const val RESOURCE_TIMEOUT_SECONDS = 7.0 * 24.0 * 60.0 * 60.0
    private const val MAX_FAILURES = 5
    private const val RETRY_AFTER_MS = 3_000L
    /** Timed out, connection lost, offline. */
    private val CONNECTION_ERRORS = setOf(-1001L, -1005L, -1009L)

    class Waiting(val onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit) {
        val done = CompletableDeferred<Unit>()
        var task: ULong? = null
        var problem: Throwable? = null
        var hasMoved = false
        var cameWhole = false
        var shownAt = 0.0
    }

    private val lock = SynchronizedObject()
    private val waiting = mutableMapOf<String, Waiting>()
    /** A pause is only over once iOS has handed over what is needed to go on from there. */
    private val pausing = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val discarded = mutableSetOf<String>()
    private var whenAllTold: (() -> Unit)? = null

    private val session: NSURLSession by lazy {
        NSURLSession.sessionWithConfiguration(
            configuration = NSURLSessionConfiguration.backgroundSessionConfigurationWithIdentifier(SESSION).apply {
                timeoutIntervalForResource = RESOURCE_TIMEOUT_SECONDS
                sessionSendsLaunchEvents = true
                discretionary = false
                allowsCellularAccess = true
                allowsExpensiveNetworkAccess = true
                allowsConstrainedNetworkAccess = true
            },
            delegate = IosBackgroundDownloadDelegate(),
            delegateQueue = NSOperationQueue().apply { maxConcurrentOperationCount = 1 },
        )
    }

    /** iOS woke the app to tell how its downloads went. */
    fun woken(completion: () -> Unit) {
        whenAllTold = completion
        session
    }

    fun allTold() {
        val tell = whenAllTold ?: return
        whenAllTold = null
        dispatch_async(dispatch_get_main_queue()) { tell() }
    }

    suspend fun transfer(
        url: String,
        headers: Map<String, String>,
        fileName: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) {
        synchronized(lock) { discarded.remove(fileName) }
        tryingAgain(fileName) { onMoved -> attempt(url, headers, fileName, onProgress, onMoved) }
    }

    /** Goes on after a dropped connection, as long as it gets further. */
    suspend fun <T> tryingAgain(fileName: String, attempt: suspend (onMoved: () -> Unit) -> T): T {
        var failures = 0
        while (true) {
            var hasMoved = false
            try {
                return attempt { hasMoved = true }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (notGiven: IosDownloadNotHandedOverException) {
                NSFileManager.defaultManager.removeItemAtPath(resumePath(fileName), null)
                throw notGiven
            } catch (error: Throwable) {
                failures = if (hasMoved) 1 else failures + 1
                if (failures > MAX_FAILURES || !isWorthAnotherDownloadTry(error)) throw error
                delay(RETRY_AFTER_MS * failures)
            }
        }
    }

    private suspend fun attempt(
        url: String,
        headers: Map<String, String>,
        fileName: String,
        onProgress: (Long, Long?) -> Unit,
        onMoved: () -> Unit,
    ) {
        synchronized(lock) { pausing[fileName] }?.await()
        val mine = Waiting(onProgress)
        synchronized(lock) { waiting[fileName] = mine }
        var task: NSURLSessionDownloadTask? = null
        try {
            // It may have finished while the app was away.
            if (isThere(fileName)) return
            task = running(fileName) ?: goOn(fileName) ?: afresh(url, headers)
            task.taskDescription = fileName
            synchronized(lock) { mine.task = task.taskIdentifier }
            if (isThere(fileName)) return
            task.resume()
            mine.done.await()
        } catch (cancelled: CancellationException) {
            task?.let { pause(it, fileName) }
            throw cancelled
        } finally {
            if (mine.hasMoved) onMoved()
            synchronized(lock) { if (waiting[fileName] === mine) waiting.remove(fileName) }
        }
    }

    private suspend fun running(fileName: String): NSURLSessionDownloadTask? = suspendCancellableCoroutine { next ->
        session.getAllTasksWithCompletionHandler { tasks ->
            val found = tasks.orEmpty().filterIsInstance<NSURLSessionDownloadTask>().firstOrNull {
                it.taskDescription == fileName &&
                    (it.state == NSURLSessionTaskStateRunning || it.state == NSURLSessionTaskStateSuspended)
            }
            if (next.isActive) next.resume(found)
        }
    }

    private fun goOn(fileName: String): NSURLSessionDownloadTask? {
        val path = resumePath(fileName)
        val data = NSData.dataWithContentsOfFile(path) ?: return null
        // Used once: if iOS cannot go on from it, the next try starts over.
        NSFileManager.defaultManager.removeItemAtPath(path, null)
        return session.downloadTaskWithResumeData(data)
    }

    private fun afresh(url: String, headers: Map<String, String>): NSURLSessionDownloadTask {
        val request = NSMutableURLRequest(uRL = requireNotNull(NSURL.URLWithString(url)) { url.substringBefore('?') })
        headers.forEach { (key, value) -> request.setValue(value, forHTTPHeaderField = key) }
        return session.downloadTaskWithRequest(request)
    }

    private fun pause(task: NSURLSessionDownloadTask, fileName: String) {
        val over = CompletableDeferred<Unit>()
        synchronized(lock) { pausing[fileName] = over }
        task.cancelByProducingResumeData { data ->
            keep(data, fileName)
            synchronized(lock) { if (pausing[fileName] === over) pausing.remove(fileName) }
            over.complete(Unit)
        }
    }

    fun discard(fileName: String) {
        synchronized(lock) { discarded.add(fileName) }
        NSFileManager.defaultManager.removeItemAtPath(resumePath(fileName), null)
    }

    private fun keep(data: NSData?, fileName: String) {
        if (data == null || synchronized(lock) { fileName in discarded }) return
        data.writeToFile(resumePath(fileName), atomically = true)
    }

    private fun resumePath(fileName: String) = "${downloadsDirectoryPath()}/$fileName.resume"

    private fun isThere(fileName: String) = NSFileManager.defaultManager.fileExistsAtPath("${downloadsDirectoryPath()}/$fileName")

    private fun waitingFor(task: NSURLSessionTask): Waiting? {
        val name = task.taskDescription ?: return null
        return synchronized(lock) { waiting[name]?.takeIf { it.task == task.taskIdentifier } }
    }

    // ---- what iOS tells ----

    fun moved(task: NSURLSessionDownloadTask, written: Long, expected: Long) {
        val one = waitingFor(task) ?: return
        one.hasMoved = true
        if (expected > 0L && written >= expected) one.cameWhole = true
        val now = NSDate().timeIntervalSince1970
        if (now - one.shownAt < 0.5 && written != expected) return
        one.shownAt = now
        one.onProgress(written, expected.takeIf { it > 0L })
    }

    /** iOS removes [from] as soon as this returns, so the file is moved right here, whoever waits for it. */
    fun arrived(task: NSURLSessionDownloadTask, from: NSURL) {
        val name = task.taskDescription ?: return
        val status = (task.response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 200
        if (status !in 200..299) {
            waitingFor(task)?.problem = IosDownloadHttpException(
                status, kotlinx.coroutines.runBlocking { getString(Res.string.network_request_failed_http, status) },
            )
            return
        }
        if (synchronized(lock) { name in discarded }) return
        waitingFor(task)?.cameWhole = true
        val to = NSURL.fileURLWithPath("${downloadsDirectoryPath()}/$name")
        val files = NSFileManager.defaultManager
        files.removeItemAtURL(to, null)
        if (!files.moveItemAtURL(from, toURL = to, error = null) && !files.copyItemAtURL(from, toURL = to, error = null)) {
            files.removeItemAtURL(to, null)
            waitingFor(task)?.problem = IllegalStateException(
                kotlinx.coroutines.runBlocking { getString(Res.string.downloads_error_finalize_file_failed) },
            )
        }
    }

    fun ended(task: NSURLSessionTask, error: NSError?) {
        val name = task.taskDescription ?: return
        (error?.userInfo?.get(NSURLSessionDownloadTaskResumeData) as? NSData)?.let { keep(it, name) }
        val one = waitingFor(task) ?: return
        val told = one.problem ?: error?.let { IllegalStateException(it.localizedDescription) }
        val problem = if (told == null || told is IosDownloadHttpException || !one.cameWhole) told else {
            IosDownloadNotHandedOverException(told.message.orEmpty(), dropped = one.problem == null && error?.code in CONNECTION_ERRORS)
        }
        if (problem == null) one.done.complete(Unit) else one.done.completeExceptionally(problem)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosBackgroundDownloadDelegate : NSObject(), NSURLSessionDownloadDelegateProtocol {
    override fun URLSession(
        session: NSURLSession,
        downloadTask: NSURLSessionDownloadTask,
        didWriteData: Long,
        totalBytesWritten: Long,
        totalBytesExpectedToWrite: Long,
    ) = IosBackgroundDownloads.moved(downloadTask, totalBytesWritten, totalBytesExpectedToWrite)

    override fun URLSession(session: NSURLSession, downloadTask: NSURLSessionDownloadTask, didFinishDownloadingToURL: NSURL) =
        IosBackgroundDownloads.arrived(downloadTask, didFinishDownloadingToURL)

    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) =
        IosBackgroundDownloads.ended(task, didCompleteWithError)

    override fun URLSessionDidFinishEventsForBackgroundURLSession(session: NSURLSession) = IosBackgroundDownloads.allTold()
}
