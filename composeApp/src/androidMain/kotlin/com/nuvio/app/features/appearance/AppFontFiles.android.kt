package com.nuvio.app.features.appearance

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.app.features.player.PlayerSettingsStorage
import java.io.File

internal actual object AppFontFiles {
    actual fun family(files: List<Pair<String, Int>>): FontFamily? {
        val folder = File(PlayerSettingsStorage.applicationContext()?.filesDir ?: return null, "subtitle-fonts")
        return files
            .filter { (id, _) -> folder.resolve(id).isFile }
            .map { (id, weight) -> Font(folder.resolve(id), FontWeight(weight)) }
            .takeIf { it.isNotEmpty() }
            ?.let { FontFamily(it) }
    }
}
