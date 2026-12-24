package com.nuvio.app.features.appearance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nuvio.app.core.ui.ThemeColorPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource

/** Ready colours, all dark enough for the app's light text. */
internal enum class Backdrop(val rgb: Int?, val label: StringResource) {
    Original(null, Res.string.backdrop_original),
    Black(0x000000, Res.string.backdrop_black),
    Charcoal(0x17181A, Res.string.backdrop_charcoal),
    Grey(0x2A2B2E, Res.string.backdrop_grey),
    Navy(0x0E1A2E, Res.string.backdrop_navy),
    Teal(0x0E2529, Res.string.backdrop_teal),
    Green(0x14251B, Res.string.backdrop_green),
    Brown(0x2A1E17, Res.string.backdrop_brown),
    Wine(0x2B141B, Res.string.backdrop_wine),
    Purple(0x221A33, Res.string.backdrop_purple),
}

/** Nothing chosen yet: black on a phone, the app's own colour on a television. */
internal const val BACKDROP_UNSET = -1
private const val ORIGINAL_KEY = "original"

internal fun backdropOrDefault(picked: Int?, isTelevision: Boolean): Int? = when {
    picked != BACKDROP_UNSET -> picked
    isTelevision -> null
    else -> Backdrop.Black.rgb
}

/** The colour behind every page; null keeps the app's own. */
internal object BackdropRepository {
    private val _color = MutableStateFlow<Int?>(BACKDROP_UNSET)
    val color: StateFlow<Int?> = _color.asStateFlow()
    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        val saved = BackdropStorage.load()
        _color.value = if (saved == ORIGINAL_KEY) null else saved?.toIntOrNull(16)?.takeIf { it in 0..0xFFFFFF } ?: BACKDROP_UNSET
    }

    fun set(rgb: Int?) {
        ensureLoaded()
        if (_color.value == rgb) return
        _color.value = rgb
        BackdropStorage.save(rgb?.toString(16)?.padStart(6, '0') ?: ORIGINAL_KEY)
    }

    fun clearLocalState() {
        hasLoaded = false
        _color.value = BACKDROP_UNSET
    }
}

/** Cards stay a step lighter than the page, as they are in the app's own colours. */
internal fun ThemeColorPalette.on(rgb: Int?): ThemeColorPalette {
    if (rgb == null) return this
    val page = Color(0xFF000000L or rgb.toLong())
    // On black a faint step cannot be seen, and the cards look as if they had no edge.
    val lift = if (rgb == Backdrop.Black.rgb) 0.04f else 0f
    return copy(
        background = page,
        backgroundElevated = lerp(page, Color.White, 0.045f + lift),
        backgroundCard = lerp(page, Color.White, 0.09f + lift),
    )
}
