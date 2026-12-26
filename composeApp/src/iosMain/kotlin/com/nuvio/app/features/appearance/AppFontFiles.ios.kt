package com.nuvio.app.features.appearance

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.nuvio.app.features.player.SubtitleFontStorage

internal actual object AppFontFiles {
    actual fun family(files: List<Pair<String, Int>>): FontFamily? = files
        .mapNotNull { (id, weight) -> SubtitleFontStorage.read(id)?.let { Font(identity = "app-$id", data = it, weight = FontWeight(weight)) } }
        .takeIf { it.isNotEmpty() }
        ?.let { FontFamily(it) }
}
