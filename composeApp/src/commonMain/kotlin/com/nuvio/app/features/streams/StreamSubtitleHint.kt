package com.nuvio.app.features.streams

/** Subtitles that come with a source, going by what it says about itself. */
enum class StreamSubtitles { ARABIC, BUILT_IN }

private val ignoreCase = RegexOption.IGNORE_CASE
private const val EDGE = "(?:^|[^\\p{L}\\p{N}])"
private const val END = "(?:\$|[^\\p{L}\\p{N}])"

// "MSubs", "Multi-Sub", "ESub", "Subs: ...", "Subtitles"; and the marks addons put before a list of them.
private val subtitleWord = Regex("$EDGE(?:multi[ ._-]?|m|e|ar(?:abic)?[ ._-]?|dual[ ._-]?)?sub(?:s|bed|titles?)?$END", ignoreCase)
private val subtitleMark = Regex("[\uD83D\uDCAC\uD83D\uDCDD]|ترجم")
private val arabicWithSubtitles = Regex(
    "$EDGE(?:arabic|ara?)[ ._-]?sub(?:s|bed|titles?)?$END|" +
        "$EDGE(?:sub(?:s|bed|titles?)?|\uD83D\uDCAC|\uD83D\uDCDD)[^\\n]{0,80}?$EDGE(?:arabic|ara?|عربي\\p{L}*|\uD83C\uDDF8\uD83C\uDDE6)$END",
    ignoreCase,
)
private val arabicWords = Regex("مترجم|ترجم\\p{L}*[^\\n]{0,40}عربي|عربي\\p{L}*[^\\n]{0,20}ترجم")

// Words burnt into the picture, usually in another language, are no help.
private val burntIn = Regex("$EDGE(?:kor|hc|hard|chi|chinese)[ ._-]?subs?$END", ignoreCase)

internal fun subtitlesIn(text: String, attachedLanguages: List<String> = emptyList()): StreamSubtitles? {
    if (attachedLanguages.any { it.trim().lowercase().let { code -> code == "ar" || code.startsWith("ar-") || code.startsWith("ara") } }) {
        return StreamSubtitles.ARABIC
    }
    val readable = burntIn.replace(text, " ")
    return when {
        arabicWords.containsMatchIn(readable) || arabicWithSubtitles.containsMatchIn(readable) -> StreamSubtitles.ARABIC
        attachedLanguages.isNotEmpty() || subtitleWord.containsMatchIn(readable) || subtitleMark.containsMatchIn(readable) ->
            StreamSubtitles.BUILT_IN
        else -> null
    }
}
