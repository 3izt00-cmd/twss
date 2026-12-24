package com.nuvio.app.features.settings

import com.nuvio.app.core.ui.AppTheme
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

internal val AppIconOption.labelResource: StringResource
    get() = when (this) {
        AppIconOption.ORIGINAL -> Res.string.app_icon_name_original
        AppIconOption.GOLD -> Res.string.app_icon_name_gold
        AppIconOption.ARCTIC_BLUE -> Res.string.app_icon_name_arctic_blue
        AppIconOption.EMERALD -> Res.string.app_icon_name_emerald
        AppIconOption.ROSE_GOLD -> Res.string.app_icon_name_rose_gold
        AppIconOption.COPPER -> Res.string.app_icon_name_copper
        AppIconOption.GRAPHITE -> Res.string.app_icon_name_graphite
        AppIconOption.WHITE -> Res.string.app_icon_name_white
    }

internal val AppIconOption.previewResource: DrawableResource
    get() = when (this) {
        AppIconOption.ORIGINAL -> Res.drawable.app_icon_original
        AppIconOption.GOLD -> Res.drawable.app_icon_gold
        AppIconOption.ARCTIC_BLUE -> Res.drawable.app_icon_arctic_blue
        AppIconOption.EMERALD -> Res.drawable.app_icon_emerald
        AppIconOption.ROSE_GOLD -> Res.drawable.app_icon_rose_gold
        AppIconOption.COPPER -> Res.drawable.app_icon_copper
        AppIconOption.GRAPHITE -> Res.drawable.app_icon_graphite
        AppIconOption.WHITE -> Res.drawable.app_icon_white
    }

internal val AppIconOption.wordmarkResource: DrawableResource
    get() = when (this) {
        AppIconOption.ORIGINAL -> Res.drawable.app_logo_wordmark_original
        AppIconOption.GOLD -> Res.drawable.app_logo_wordmark_gold
        AppIconOption.ARCTIC_BLUE -> Res.drawable.app_logo_wordmark_arctic_blue
        AppIconOption.EMERALD -> Res.drawable.app_logo_wordmark_emerald
        AppIconOption.ROSE_GOLD -> Res.drawable.app_logo_wordmark_rose_gold
        AppIconOption.COPPER -> Res.drawable.app_logo_wordmark_copper
        AppIconOption.GRAPHITE -> Res.drawable.app_logo_wordmark_graphite
        AppIconOption.WHITE -> Res.drawable.app_logo_wordmark_original
    }


internal val AppIconOption.transparentPreviewResource: DrawableResource
    get() = when (this) {
        AppIconOption.ORIGINAL -> Res.drawable.app_icon_original_transparent
        AppIconOption.GOLD -> Res.drawable.app_icon_gold_transparent
        AppIconOption.ARCTIC_BLUE -> Res.drawable.app_icon_arctic_blue_transparent
        AppIconOption.EMERALD -> Res.drawable.app_icon_emerald_transparent
        AppIconOption.ROSE_GOLD -> Res.drawable.app_icon_rose_gold_transparent
        AppIconOption.COPPER -> Res.drawable.app_icon_copper_transparent
        AppIconOption.GRAPHITE -> Res.drawable.app_icon_graphite_transparent
        AppIconOption.WHITE -> Res.drawable.app_icon_original_transparent
    }

internal fun AppTheme.wordmarkResource(fallback: AppIconOption): DrawableResource =
    when (this) {
        AppTheme.GOLD -> AppIconOption.GOLD.wordmarkResource
        AppTheme.JADE -> AppIconOption.EMERALD.wordmarkResource
        AppTheme.ROSE_GOLD -> AppIconOption.ROSE_GOLD.wordmarkResource
        AppTheme.ARCTIC_BLUE -> AppIconOption.ARCTIC_BLUE.wordmarkResource
        AppTheme.GRAPHITE -> AppIconOption.GRAPHITE.wordmarkResource
        else -> fallback.wordmarkResource
    }
