package com.nuvio.app.core.ui

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.appearance.AppFontRepository
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.foundation.LocalIndication
import com.nuvio.app.features.appearance.on
import nuvio.composeapp.generated.resources.zilla_slab_bold
import nuvio.composeapp.generated.resources.zilla_slab_semibold
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.jetbrains_sans_bold
import nuvio.composeapp.generated.resources.jetbrains_sans_regular
import nuvio.composeapp.generated.resources.jetbrains_sans_semibold
import org.jetbrains.compose.resources.Font

val LocalAppTheme = staticCompositionLocalOf { AppTheme.WHITE }
val LocalThemePalette = staticCompositionLocalOf { ThemeColors.White }

val MaterialTheme.themePalette: ThemeColorPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalThemePalette.current

internal val LocalNuvioPlatformDensity = staticCompositionLocalOf<Density> {
    error("Platform density is unavailable outside NuvioTheme")
}

val MaterialTheme.appTheme: AppTheme
    @Composable
    @ReadOnlyComposable
    get() = LocalAppTheme.current

private fun contentColorFor(background: Color): Color =
    if (background.luminance() > 0.5f) Color(0xFF111111) else Color(0xFFF5F7F8)

private fun buildColorScheme(palette: ThemeColorPalette, amoled: Boolean = false) = darkColorScheme(
    primary = palette.secondary,
    onPrimary = palette.onSecondary,
    primaryContainer = palette.focusBackground,
    onPrimaryContainer = contentColorFor(palette.focusBackground),
    secondary = palette.secondaryVariant,
    onSecondary = palette.onSecondaryVariant,
    background = palette.background,
    onBackground = Color(0xFFEEF0F3),
    surface = palette.backgroundElevated,
    onSurface = Color(0xFFEEF0F3),
    surfaceVariant = palette.backgroundCard,
    onSurfaceVariant = Color(0xFFA3ACB9),
    outline = Color.White.copy(alpha = 0.08f),
    outlineVariant = Color.White.copy(alpha = 0.05f),
    surfaceTint = Color.Transparent,
    surfaceBright = palette.backgroundCard,
    surfaceDim = palette.background,
    surfaceContainerLowest = palette.background,
    surfaceContainerLow = palette.backgroundElevated,
    surfaceContainer = palette.backgroundElevated,
    surfaceContainerHigh = palette.backgroundCard,
    surfaceContainerHighest = palette.backgroundCard,
    secondaryContainer = palette.backgroundCard,
    onSecondaryContainer = Color(0xFFEEF0F3),
    error = Color(0xFFE36A8A),
    onError = Color(0xFFFCE5EC),
)

private val SignFont: FontFamily
    @Composable
    get() = LocalChosenFont.current ?: FontFamily(
        Font(Res.font.zilla_slab_bold, FontWeight.Bold, FontStyle.Normal),
        Font(Res.font.zilla_slab_semibold, FontWeight.SemiBold, FontStyle.Normal),
    )

/** The font picked in the settings, or null for the app's own two. */
private val LocalChosenFont = staticCompositionLocalOf<FontFamily?> { null }

/** Also reaches the styles the app leaves to Material. */
private fun Typography.writtenIn(family: FontFamily?): Typography = if (family == null) this else copy(
    displayMedium = displayMedium.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

private val JetBrainsSans: FontFamily
    @Composable
    get() = LocalChosenFont.current ?: FontFamily(
        Font(Res.font.jetbrains_sans_bold, FontWeight.Bold, FontStyle.Normal),
        Font(Res.font.jetbrains_sans_semibold, FontWeight.SemiBold, FontStyle.Normal),
        Font(Res.font.jetbrains_sans_regular, FontWeight.Normal, FontStyle.Normal),
    )

private val NuvioTypography: Typography
    @Composable
    get() = Typography(
        displayLarge = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.pageDisplay,
            lineHeight = NuvioTokens.LineHeight.pageDisplay,
            fontWeight = FontWeight.Bold,
            letterSpacing = NuvioTokens.LetterSpacing.pageDisplay,
        ),
        headlineLarge = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.headline,
            lineHeight = NuvioTokens.LineHeight.headline,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = NuvioTokens.LetterSpacing.headline,
        ),
        titleLarge = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.titleSm,
            lineHeight = NuvioTokens.LineHeight.materialTitleLarge,
            fontWeight = FontWeight.SemiBold,
        ),
        displaySmall = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.displaySm,
            lineHeight = NuvioTokens.LineHeight.displaySm,
            fontWeight = FontWeight.Bold,
        ),
        titleSmall = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.bodyApp,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.Bold,
        ),
        titleMedium = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.bodyLg,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyApp,
            lineHeight = NuvioTokens.LineHeight.bodyApp,
            fontWeight = FontWeight.Normal,
        ),
        bodyMedium = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.Normal,
        ),
        labelLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodySm,
            fontWeight = FontWeight.SemiBold,
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelSm,
            lineHeight = NuvioTokens.LineHeight.labelXs,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = NuvioTokens.LetterSpacing.label,
        ),
    )

private val NuvioTypeTokens: NuvioTypeScale
    @Composable
    get() = NuvioTypeScale(
        labelXs = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelXs,
            lineHeight = NuvioTokens.LineHeight.labelXs,
            fontWeight = FontWeight.SemiBold,
        ),
        labelSm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelSm,
            lineHeight = NuvioTokens.LineHeight.labelSm,
            fontWeight = FontWeight.SemiBold,
        ),
        bodySm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodySm,
            lineHeight = NuvioTokens.LineHeight.bodySm,
            fontWeight = FontWeight.Normal,
        ),
        bodyMd = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.Normal,
        ),
        bodyLg = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyLg,
            lineHeight = NuvioTokens.LineHeight.bodyLg,
            fontWeight = FontWeight.Normal,
        ),
        titleSm = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.titleSm,
            lineHeight = NuvioTokens.LineHeight.titleSm,
            fontWeight = FontWeight.SemiBold,
        ),
        titleMd = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.titleMd,
            lineHeight = NuvioTokens.LineHeight.titleMd,
            fontWeight = FontWeight.SemiBold,
        ),
        titleLg = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.titleLg,
            lineHeight = NuvioTokens.LineHeight.titleLg,
            fontWeight = FontWeight.SemiBold,
        ),
        displaySm = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.displaySm,
            lineHeight = NuvioTokens.LineHeight.displaySm,
            fontWeight = FontWeight.Bold,
        ),
        displayMd = TextStyle(
            fontFamily = SignFont,
            fontSize = NuvioTokens.Type.displayMd,
            lineHeight = NuvioTokens.LineHeight.displayMd,
            fontWeight = FontWeight.Bold,
        ),
    )

private val NuvioRippleConfiguration = RippleConfiguration(
    color = Color.Black,
)

/** Filled buttons have no frame of their own, so the one in focus is shaded clearly. */
private val TelevisionRippleConfiguration = RippleConfiguration(
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.16f,
        focusedAlpha = 0.22f,
        hoveredAlpha = 0.08f,
        pressedAlpha = 0.4f,
    ),
)

private const val NuvioDesktopFontScale = 1.08f
private const val NuvioDesktopBaseWidthDp = 1280f
private const val NuvioDesktopBaseHeightDp = 820f
private const val NuvioDesktopMinUiScale = 1f
private const val NuvioDesktopMaxUiScale = 1.18f

internal fun desktopUiScaleForWindow(widthDp: Float, heightDp: Float): Float {
    if (!isDesktop || widthDp <= 0f || heightDp <= 0f) return NuvioDesktopMinUiScale

    val rawScale = minOf(
        widthDp / NuvioDesktopBaseWidthDp,
        heightDp / NuvioDesktopBaseHeightDp,
    )
    return rawScale.coerceIn(NuvioDesktopMinUiScale, NuvioDesktopMaxUiScale)
}

@Composable
fun NuvioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.WHITE,
    amoled: Boolean = false,
    desktopUiScale: Float = NuvioDesktopMinUiScale,
    customThemeColors: CustomThemeColors = CustomThemeColors.Default,
    backdrop: Int? = null,
    content: @Composable () -> Unit,
) {
    val palette = remember(appTheme, customThemeColors, backdrop) {
        ThemeColors.getColorPalette(appTheme, customThemeColors).on(backdrop)
    }
    val colorScheme = buildColorScheme(palette, amoled = amoled)
    val tokens = defaultNuvioThemeTokens(palette, amoled = amoled, colorScheme = colorScheme)

    val density = LocalDensity.current
    val effectiveDesktopUiScale = if (isDesktop) {
        desktopUiScale.coerceIn(NuvioDesktopMinUiScale, NuvioDesktopMaxUiScale)
    } else {
        NuvioDesktopMinUiScale
    }
    val isTelevision = LocalIsTelevision.current
    val chosenFont by remember {
        AppFontRepository.ensureLoaded()
        AppFontRepository.font
    }.collectAsStateWithLifecycle()
    val importedFont by AppFontRepository.imported.collectAsStateWithLifecycle()
    val family = importedFont?.family ?: chosenFont.family()
    CompositionLocalProvider(LocalChosenFont provides family) {
    CompositionLocalProvider(
        LocalNuvioPlatformDensity provides density,
        LocalDensity provides Density(
            density = if (isTelevision) density.density * TELEVISION_SCALE else density.density * effectiveDesktopUiScale,
            fontScale = if (isDesktop) NuvioDesktopFontScale else 1f,
        ),
        LocalNuvioThemeTokens provides tokens,
        LocalNuvioTypeScale provides NuvioTypeTokens,
        LocalRippleConfiguration provides if (isTelevision) TelevisionRippleConfiguration else NuvioRippleConfiguration,
        LocalAppTheme provides appTheme,
        LocalThemePalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NuvioTypography.writtenIn(family),
        ) {
            if (isTelevision) {
                val focusFrame = remember(palette.background) { TelevisionFocusIndication(palette.background) }
                CompositionLocalProvider(LocalIndication provides focusFrame) {
                    SkeletonAnimationProvider(content = content)
                }
            } else {
                SkeletonAnimationProvider(content = content)
            }
        }
    }
    }
}
