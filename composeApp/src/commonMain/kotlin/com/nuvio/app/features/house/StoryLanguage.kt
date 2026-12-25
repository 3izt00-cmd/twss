package com.nuvio.app.features.house

import com.nuvio.app.core.storage.ProfileScopedKey
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.settings.AppLanguage
import com.nuvio.app.features.settings.ThemeSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What films, series and episodes are told about in, whatever the app itself is in. Names stay as they are. */
internal object StoryLanguage {
    const val KEY = "story_language"
    val choices = listOf(AppLanguage.ARABIC, AppLanguage.ENGLISH)

    /** Goes up when another one is chosen, for what is already on the screen. */
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    /** Null until someone chooses. */
    private fun chosen(): AppLanguage? =
        HouseStorage.load(ProfileScopedKey.of(KEY))?.let { code -> choices.firstOrNull { it.code == code } }

    fun current(appLanguage: AppLanguage = ThemeSettingsRepository.selectedAppLanguage.value): AppLanguage =
        storyLanguage(chosen(), appLanguage)

    /** What has to be asked for; null leaves the story as its source tells it. */
    fun wanted(): String? {
        val appLanguage = ThemeSettingsRepository.selectedAppLanguage.value
        return if (chosen() != null || appLanguage.isRightToLeft()) current(appLanguage).code else null
    }

    fun choose(language: AppLanguage) {
        if (language !in choices || language == chosen()) return
        HouseStorage.save(ProfileScopedKey.of(KEY), language.code)
        MetaDetailsRepository.clear()
        _changes.value += 1
    }
}

internal fun storyLanguage(chosen: AppLanguage?, appLanguage: AppLanguage): AppLanguage =
    chosen ?: if (appLanguage.isRightToLeft()) AppLanguage.ARABIC else AppLanguage.ENGLISH
