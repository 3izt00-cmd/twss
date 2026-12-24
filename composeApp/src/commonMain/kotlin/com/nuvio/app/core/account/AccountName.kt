package com.nuvio.app.core.account

internal const val ACCOUNT_NAME_MIN = 3
internal const val ACCOUNT_NAME_MAX = 20
internal const val ACCOUNT_PASSWORD_MIN = 8

private val foldedName = Regex("[a-z0-9_\u0621\u0624\u0626-\u0628\u062A-\u063A\u0641-\u0648\u064A]{$ACCOUNT_NAME_MIN,$ACCOUNT_NAME_MAX}")

/**
 * The one spelling a name is known by, or null when it cannot be a name. Spellings that look alike
 * are one name, so nobody can take another person's, and a forgotten hamza still gets its owner in.
 * share-server/worker.js accepts only what comes out of here.
 */
internal fun foldAccountName(typed: String): String? = buildString {
    typed.trim().lowercase().forEach { letter ->
        when (letter) {
            '\u0622', '\u0623', '\u0625', '\u0671' -> append('\u0627')
            '\u0649', '\u06CC' -> append('\u064A')
            '\u0629' -> append('\u0647')
            '\u06A9' -> append('\u0643')
            '\u0640', in '\u064B'..'\u0652', in '\u200B'..'\u200F' -> Unit
            else -> append(letter.latinDigit())
        }
    }
}.takeIf(foldedName::matches)

/** An Arabic keyboard writes digits of its own; the password has to be the same on every device. */
internal fun tidyPassword(typed: String): String = typed.trim().map { it.latinDigit() }.joinToString("")

private fun Char.latinDigit(): Char = when (this) {
    in '\u0660'..'\u0669' -> '0' + (this - '\u0660')
    in '\u06F0'..'\u06F9' -> '0' + (this - '\u06F0')
    else -> this
}

/** Free names close to one that is gone. The numbers come from [pick], so they differ between people. */
internal fun namesNear(typed: String, pick: () -> Int): List<String> {
    val base = typed.trim().replace(' ', '_').take(ACCOUNT_NAME_MAX - 4)
    return generateSequence { "${base}_${10 + pick() % 90}" }.distinct().take(3).filter { foldAccountName(it) != null }.toList()
}
