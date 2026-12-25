package com.nuvio.app.core.time

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970

/** For dates that are kept and sent: always the common calendar and digits, whatever the phone is set to. */
internal fun isoFormatter(): NSDateFormatter = NSDateFormatter().apply { locale = NSLocale(localeIdentifier = "en_US_POSIX") }

internal actual object EpisodeReleaseDatePlatform {
    actual fun nowEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1_000.0).toLong()

    actual fun localIsoDateAtEpochMs(epochMs: Long): String? {
        val formatter = isoFormatter().apply {
            dateFormat = "yyyy-MM-dd"
        }
        return formatter.stringFromDate(
            NSDate.dateWithTimeIntervalSince1970(epochMs.toDouble() / 1_000.0),
        )
    }

    actual fun localDateTimeToEpochMs(normalizedIsoDateTime: String): Long? {
        val formatter = isoFormatter().apply {
            dateFormat = "yyyy-MM-dd'T'HH:mm:ss.SSS"
        }
        return formatter.dateFromString(normalizedIsoDateTime)
            ?.timeIntervalSince1970
            ?.times(1_000.0)
            ?.toLong()
    }
}
