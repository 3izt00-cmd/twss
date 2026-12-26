package com.nuvio.app.features.appearance

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.cairo_bold
import nuvio.composeapp.generated.resources.cairo_regular
import nuvio.composeapp.generated.resources.tajawal_bold
import nuvio.composeapp.generated.resources.tajawal_regular
import nuvio.composeapp.generated.resources.almarai_bold
import nuvio.composeapp.generated.resources.almarai_regular
import nuvio.composeapp.generated.resources.plex_arabic_bold
import nuvio.composeapp.generated.resources.plex_arabic_regular
import nuvio.composeapp.generated.resources.changa_bold
import nuvio.composeapp.generated.resources.changa_regular
import nuvio.composeapp.generated.resources.readex_bold
import nuvio.composeapp.generated.resources.readex_regular
import nuvio.composeapp.generated.resources.rubik_bold
import nuvio.composeapp.generated.resources.rubik_regular
import nuvio.composeapp.generated.resources.vazirmatn_bold
import nuvio.composeapp.generated.resources.vazirmatn_regular
import nuvio.composeapp.generated.resources.noto_kufi_bold
import nuvio.composeapp.generated.resources.noto_kufi_regular
import nuvio.composeapp.generated.resources.reem_kufi_bold
import nuvio.composeapp.generated.resources.reem_kufi_regular
import nuvio.composeapp.generated.resources.el_messiri_bold
import nuvio.composeapp.generated.resources.el_messiri_regular
import nuvio.composeapp.generated.resources.baloo_bold
import nuvio.composeapp.generated.resources.baloo_regular
import nuvio.composeapp.generated.resources.marhey_bold
import nuvio.composeapp.generated.resources.marhey_regular
import nuvio.composeapp.generated.resources.lemonada_bold
import nuvio.composeapp.generated.resources.lemonada_regular
import nuvio.composeapp.generated.resources.lalezar_regular
import nuvio.composeapp.generated.resources.amiri_bold
import nuvio.composeapp.generated.resources.amiri_regular
import nuvio.composeapp.generated.resources.aref_ruqaa_bold
import nuvio.composeapp.generated.resources.aref_ruqaa_regular
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

/** The fonts to choose from. Each one carries Arabic and Latin letters, so the whole app changes together. */
enum class AppFont(
    val arabicName: String,
    val latinName: String,
    private val regular: FontResource? = null,
    private val bold: FontResource? = null,
) {
    ORIGINAL("\u0627\u0644\u0623\u0635\u0644\u064a", "Original"),
    CAIRO("القاهرة", "Cairo", Res.font.cairo_regular, Res.font.cairo_bold),
    TAJAWAL("تجوّل", "Tajawal", Res.font.tajawal_regular, Res.font.tajawal_bold),
    ALMARAI("المراعي", "Almarai", Res.font.almarai_regular, Res.font.almarai_bold),
    PLEX("بلكس", "IBM Plex", Res.font.plex_arabic_regular, Res.font.plex_arabic_bold),
    CHANGA("تشانقا", "Changa", Res.font.changa_regular, Res.font.changa_bold),
    READEX("ريدكس", "Readex Pro", Res.font.readex_regular, Res.font.readex_bold),
    RUBIK("روبيك", "Rubik", Res.font.rubik_regular, Res.font.rubik_bold),
    VAZIRMATN("وزير", "Vazirmatn", Res.font.vazirmatn_regular, Res.font.vazirmatn_bold),
    KUFI("كوفي", "Noto Kufi", Res.font.noto_kufi_regular, Res.font.noto_kufi_bold),
    REEM_KUFI("ريم كوفي", "Reem Kufi", Res.font.reem_kufi_regular, Res.font.reem_kufi_bold),
    EL_MESSIRI("المسيري", "El Messiri", Res.font.el_messiri_regular, Res.font.el_messiri_bold),
    BALOO("بالو", "Baloo", Res.font.baloo_regular, Res.font.baloo_bold),
    MARHEY("مرحي", "Marhey", Res.font.marhey_regular, Res.font.marhey_bold),
    LEMONADA("ليمونادة", "Lemonada", Res.font.lemonada_regular, Res.font.lemonada_bold),
    LALEZAR("لاله زار", "Lalezar", Res.font.lalezar_regular, Res.font.lalezar_regular),
    AMIRI("أميري", "Amiri", Res.font.amiri_regular, Res.font.amiri_bold),
    RUQAA("رقعة", "Aref Ruqaa", Res.font.aref_ruqaa_regular, Res.font.aref_ruqaa_bold),
    ;

    /** Null for the app's own two fonts. */
    @Composable
    internal fun family(): FontFamily? {
        val plain = regular ?: return null
        val heavy = bold ?: plain
        return FontFamily(
            Font(plain, FontWeight.Normal),
            Font(heavy, FontWeight.SemiBold),
            Font(heavy, FontWeight.Bold),
        )
    }
}

internal object AppFontRepository {
    private val _font = MutableStateFlow(AppFont.ORIGINAL)
    val font: StateFlow<AppFont> = _font.asStateFlow()
    private val _imported = MutableStateFlow<ImportedAppFont?>(null)

    /** The person's own font, which goes before [font]. */
    val imported: StateFlow<ImportedAppFont?> = _imported.asStateFlow()
    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        val saved = AppFontStorage.load()
        _font.value = AppFont.entries.firstOrNull { it.name == saved } ?: AppFont.ORIGINAL
        _imported.value = saved?.takeIf { it.startsWith("custom-") }?.let(::loadImportedFont)
    }

    fun choose(font: AppFont) {
        ensureLoaded()
        _font.value = font
        _imported.value = null
        AppFontStorage.save(font.name)
    }

    /** False when its file is gone or cannot be read. */
    fun chooseImported(id: String): Boolean {
        ensureLoaded()
        val found = loadImportedFont(id) ?: return false
        _imported.value = found
        AppFontStorage.save(id)
        return true
    }
}
