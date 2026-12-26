package com.nuvio.app.features.appearance

import androidx.compose.ui.text.font.FontFamily
import com.nuvio.app.features.player.SubtitleFont
import com.nuvio.app.features.player.SubtitleFonts

/** A font the person brought. It stays on the device; the subtitles choose from the same ones. */
internal data class ImportedAppFont(val id: String, val name: String, val family: FontFamily)

internal expect object AppFontFiles {
    /** From the files' ids and how heavy each one is. */
    fun family(files: List<Pair<String, Int>>): FontFamily?
}

private val fontWeights = listOf(
    "extralight" to 200, "ultralight" to 200, "semibold" to 600, "demibold" to 600, "extrabold" to 800, "ultrabold" to 800,
    "thin" to 100, "light" to 300, "regular" to 400, "book" to 400, "medium" to 500, "bold" to 700, "black" to 900, "heavy" to 900,
)
private val fontWeightAtEnd = Regex(
    "[ _-]+(?:(?:extra|ultra|semi|demi)[ _-]?)?(?:thin|light|regular|book|medium|bold|black|heavy)$",
    RegexOption.IGNORE_CASE,
)

/** "Thing-Bold" and "Thing-Regular" are both "Thing". */
internal fun fontFamilyName(name: String): String = name.replace(fontWeightAtEnd, "").ifBlank { name }

internal fun fontWeightOf(name: String): Int {
    val ending = fontWeightAtEnd.find(name)?.value.orEmpty().lowercase().filter(Char::isLetter)
    return fontWeights.firstOrNull { it.first == ending }?.second ?: 400
}

/** One for each family, whatever number of weights was brought of it. */
internal fun importedFamilies(fonts: List<SubtitleFont>): Map<String, List<SubtitleFont>> = fonts.groupBy { fontFamilyName(it.name) }

internal fun loadImportedFont(id: String): ImportedAppFont? = runCatching {
    val (name, files) = importedFamilies(SubtitleFonts.installed()).entries.first { (_, files) -> files.any { it.id == id } }
    AppFontFiles.family(files.map { it.id to fontWeightOf(it.name) }.distinctBy { it.second })?.let { ImportedAppFont(id, name, it) }
}.getOrNull()
