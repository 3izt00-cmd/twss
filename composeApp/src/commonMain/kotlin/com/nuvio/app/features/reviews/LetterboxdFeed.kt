package com.nuvio.app.features.reviews

import kotlinx.serialization.Serializable

/** One film from a member's public feed. [rating] counts half stars, 0 when only logged. */
@Serializable
data class LetterboxdEntry(
    val title: String,
    val year: String? = null,
    val tmdbId: String? = null,
    val rating: Int = 0,
    val liked: Boolean = false,
    val date: String = "",
    val poster: String? = null,
    val text: String = "",
)

private val feedItem = Regex("<item>([\\s\\S]*?)</item>")

private fun String.tag(name: String): String? =
    Regex("<$name>([\\s\\S]*?)</$name>").find(this)?.groupValues?.get(1)
        ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")
        ?.replace("&#39;", "'")?.replace("&#039;", "'")?.replace("&quot;", "\"")?.replace("&amp;", "&")
        ?.trim()?.takeIf { it.isNotEmpty() }

/** Films only: the feed also carries lists, which name no film. */
internal fun parseLetterboxdFeed(xml: String): List<LetterboxdEntry> =
    feedItem.findAll(xml).mapNotNull { match ->
        val item = match.groupValues[1]
        val words = item.tag("description").orEmpty()
        LetterboxdEntry(
            title = item.tag("letterboxd:filmTitle") ?: return@mapNotNull null,
            year = item.tag("letterboxd:filmYear"),
            tmdbId = item.tag("tmdb:movieId"),
            rating = item.tag("letterboxd:memberRating")?.toDoubleOrNull()?.let { (it * 2).toInt() }?.coerceIn(0, 10) ?: 0,
            liked = item.tag("letterboxd:memberLike").equals("Yes", ignoreCase = true),
            date = item.tag("letterboxd:watchedDate").orEmpty(),
            poster = Regex("<img[^>]+src=\"(https://[^\"]+)\"").find(words)?.groupValues?.get(1),
            text = reviewWords(words),
        )
    }.toList()

/** The review without its markup. A film that was only logged says "Watched on …" instead. */
private fun reviewWords(html: String): String =
    html.replace(Regex("<br\\s*/?>|</p>\\s*<p>"), "\n").replace(Regex("<[^>]+>"), "").trim()
        .takeUnless { it.matches(Regex("Watched on [^\n]*")) }
        .orEmpty()

private fun String.plain(): String = lowercase().filter(Char::isLetterOrDigit)

internal fun List<LetterboxdEntry>.entryFor(title: String, year: String?, tmdbId: String?): LetterboxdEntry? =
    firstOrNull { tmdbId != null && it.tmdbId == tmdbId }
        ?: firstOrNull { it.title.plain() == title.plain() && it.title.plain().isNotEmpty() && year != null && it.year == year }

/** What someone may paste: a name, an @name, or the address of their page. */
internal fun letterboxdMemberName(input: String): String? =
    input.trim().substringBefore('?').trimEnd('/').substringAfter("letterboxd.com/").substringBefore('/').removePrefix("@")
        .lowercase()
        .takeIf { it.matches(Regex("[a-z0-9_]{2,40}")) }
