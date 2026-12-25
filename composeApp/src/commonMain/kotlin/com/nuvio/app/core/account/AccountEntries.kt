package com.nuvio.app.core.account

import com.nuvio.app.features.profiles.MAX_PROFILES

internal enum class EntryKind { TEXT, SWITCH, NUMBER, DECIMAL, LIST }

/** Where Android keeps an entry, and what it is. On an iPhone all of them share one place. */
internal data class AccountEntry(val file: String, val base: String, val kind: EntryKind)

/**
 * Everything that belongs to a person rather than to the device: what goes along when they sign in
 * somewhere else. Left out on purpose: caches, downloads, what suits one device's screen and sound,
 * and sign-ins the system keeps locked to the device (media servers, Simkl, MDBList's own account).
 */
internal val accountEntries: List<AccountEntry> = buildList {
    fun file(name: String, kind: EntryKind, vararg keys: String) = keys.forEach { add(AccountEntry(name, it, kind)) }
    file("episode_shuffle", EntryKind.TEXT, "episode_shuffle")
    file("nuvio_addons", EntryKind.TEXT, "installed_manifest_urls", "installed_manifest_enabled_states")
    file("nuvio_addons_lock", EntryKind.TEXT, "addons_lock_code")
    file("nuvio_backdrop", EntryKind.TEXT, "backdrop_color")
    file("nuvio_card_depth_style", EntryKind.TEXT, "card_depth_style_payload")
    file("nuvio_collection_mobile_settings", EntryKind.TEXT, "collection_mobile_settings_payload")
    file("nuvio_collections", EntryKind.TEXT, "collections_payload")
    file("nuvio_continue_watching_preferences", EntryKind.TEXT, "continue_watching_preferences_payload")
    file("nuvio_custom_poster_url", EntryKind.TEXT, "custom_poster_url_pattern", "custom_poster_choices")
    file("nuvio_custom_poster_url", EntryKind.LIST, "custom_poster_enabled_screens")
    file(
        "nuvio_debrid_settings", EntryKind.TEXT,
        "debrid_preferred_resolver_provider_id", "debrid_torbox_api_key", "debrid_real_debrid_api_key",
        "debrid_stream_sort_mode", "debrid_stream_minimum_quality", "debrid_stream_dolby_vision_filter",
        "debrid_stream_hdr_filter", "debrid_stream_codec_filter", "debrid_stream_preferences",
        "debrid_stream_name_template", "debrid_stream_description_template", "debrid_stream_badge_rules",
        "debrid_premiumize_api_key",
    )
    file("nuvio_debrid_settings", EntryKind.SWITCH, "debrid_enabled", "debrid_cloud_library_enabled", "debrid_format_server_results")
    file("nuvio_debrid_settings", EntryKind.NUMBER, "debrid_instant_playback_preparation_limit", "debrid_stream_max_results")
    file("nuvio_discover_selection", EntryKind.TEXT, "discover_catalog_key")
    file("nuvio_episode_release_notifications", EntryKind.TEXT, "episode_release_notifications_payload")
    file("nuvio_home_catalog_settings", EntryKind.TEXT, "catalog_settings_payload")
    file("nuvio_house", EntryKind.TEXT, "house_given", "story_language")
    file("nuvio_letterboxd", EntryKind.TEXT, "letterboxd_account", "letterboxd_watchlist")
    file("nuvio_library", EntryKind.TEXT, "library_payload")
    file("nuvio_library_display_settings", EntryKind.TEXT, "library_display_settings_payload")
    file("nuvio_mdblist_settings", EntryKind.TEXT, "mdblist_api_key", "mdblist_rating_order")
    file(
        "nuvio_mdblist_settings", EntryKind.SWITCH,
        "mdblist_enabled", "mdblist_use_imdb", "mdblist_use_tmdb",
        "mdblist_use_tomatoes", "mdblist_use_metacritic", "mdblist_use_trakt",
        "mdblist_use_letterboxd", "mdblist_use_audience", "mdblist_use_mal",
        "mdblist_show_on_hero",
    )
    file("nuvio_meta_screen_settings", EntryKind.TEXT, "meta_screen_settings_payload")
    file("nuvio_my_reviews", EntryKind.TEXT, "my_reviews_payload")
    file(
        "nuvio_player_settings", EntryKind.TEXT,
        "resize_mode", "preferred_audio_language", "secondary_preferred_audio_language",
        "preferred_subtitle_language", "secondary_preferred_subtitle_language", "subtitle_text_color",
        "subtitle_appearance", "subtitle_ass_style", "subtitle_background_color",
        "subtitle_outline_color", "stream_auto_play_mode", "stream_auto_play_source",
        "stream_auto_play_regex", "animeskip_client_id", "introdb_api_key",
        "next_episode_threshold_mode",
    )
    file(
        "nuvio_player_settings", EntryKind.SWITCH,
        "use_legacy_player_layout", "show_loading_overlay", "show_player_loading_status",
        "pause_overlay_enabled", "show_parental_guide", "hold_to_speed_enabled",
        "touch_gestures_enabled", "remember_brightness", "subtitle_outline_enabled",
        "subtitle_bold", "subtitle_strip_sdh", "subtitle_use_forced_subtitles",
        "subtitle_show_only_preferred_languages", "stream_reuse_last_link_enabled", "stream_auto_play_fallback_on_failure",
        "chapter_title_enabled", "skip_intro_enabled", "skip_scenes_enabled", "auto_skip_movie_credits",
        "auto_skip_post_credits", "animeskip_enabled", "intro_submit_enabled",
        "stream_auto_play_next_episode_enabled", "stream_auto_play_next_episode_fallback_enabled", "stream_auto_play_prefer_binge_group",
        "stream_auto_play_reuse_binge_group", "preload_next_episode_sources", "still_watching_enabled",
    )
    file(
        "nuvio_player_settings", EntryKind.NUMBER,
        "subtitle_outline_width", "subtitle_font_size_sp", "subtitle_bottom_offset",
        "stream_reuse_last_link_cache_hours", "stream_auto_play_fallback_max_sources", "stream_auto_play_fallback_startup_timeout_seconds",
        "stream_auto_play_timeout_seconds", "still_watching_episode_threshold",
    )
    file("nuvio_player_settings", EntryKind.DECIMAL, "hold_to_speed_value", "next_episode_threshold_percent_v2", "next_episode_threshold_minutes_before_end_v2")
    file("nuvio_player_settings", EntryKind.LIST, "stream_auto_play_selected_addons", "stream_auto_play_selected_plugins", "auto_skip_segment_types")
    file("nuvio_poster_card_style", EntryKind.TEXT, "poster_card_style_payload")
    file("nuvio_profile_cache", EntryKind.TEXT, "profile_payload")
    file("nuvio_profile_pin_cache", EntryKind.TEXT, "profile_pin_cache")
    file("nuvio_search_history", EntryKind.TEXT, "search_history_payload")
    file("nuvio_search_history", EntryKind.SWITCH, "recent_searches_enabled")
    file("nuvio_season_view_mode", EntryKind.TEXT, "season_view_mode")
    file("nuvio_share", EntryKind.TEXT, "share_codes")
    file("nuvio_social", EntryKind.TEXT, "social_account")
    file("nuvio_stream_arrangement", EntryKind.TEXT, "stream_arrangement")
    file(
        "nuvio_stream_badge_settings", EntryKind.TEXT,
        "stream_badge_rules", "player_badge_source", "stream_background_mode",
        "stream_badge_placement",
    )
    file("nuvio_stream_badge_settings", EntryKind.SWITCH, "show_file_size_badges", "show_addon_logo", "show_badges_in_player")
    file("nuvio_stremio_account", EntryKind.TEXT, "stremio_account_session")
    file("nuvio_theme_settings", EntryKind.TEXT, "selected_theme", "custom_theme_colors", "nav_bar_style")
    file("nuvio_theme_settings", EntryKind.SWITCH, "amoled_enabled", "nav_bar_glow_enabled")
    file("nuvio_tmdb_settings", EntryKind.TEXT, "tmdb_api_key", "tmdb_language")
    file(
        "nuvio_tmdb_settings", EntryKind.SWITCH,
        "tmdb_enabled", "tmdb_use_trailers", "tmdb_use_artwork",
        "tmdb_use_basic_info", "tmdb_use_details", "tmdb_use_credits",
        "tmdb_use_productions", "tmdb_use_networks", "tmdb_use_episodes",
        "tmdb_use_season_posters", "tmdb_use_more_like_this", "tmdb_use_collections",
    )
    file("nuvio_trakt_auth", EntryKind.TEXT, "trakt_auth_payload")
    file("nuvio_trakt_comments", EntryKind.SWITCH, "comments_enabled")
    file("nuvio_trakt_settings", EntryKind.TEXT, "trakt_settings_payload")
    file("nuvio_watch_progress", EntryKind.TEXT, "watch_progress_payload")
    file("nuvio_watched", EntryKind.TEXT, "watched_payload")
    file("torrent_settings", EntryKind.TEXT, "torrent_profile")
    file("torrent_settings", EntryKind.SWITCH, "hide_torrent_stats")
}

private val entriesByBase = accountEntries.associateBy { it.base }
private val profileEnding = Regex("_\\d$")

/** An entry is kept once for the device or once for each profile, with the profile's number at the end. */
internal fun accountEntryOf(key: String): AccountEntry? =
    entriesByBase[key] ?: entriesByBase[key.replace(profileEnding, "")]

internal fun AccountEntry.possibleKeys(): List<String> = listOf(base) + (1..MAX_PROFILES).map { "${base}_$it" }

/** Tells whether an entry changed since the last save without keeping a second copy of it. */
internal fun digestOf(value: String): String {
    var hash = -0x340d631b7bdddcdbL
    value.forEach { hash = (hash xor it.code.toLong()) * 0x100000001b3L }
    return hash.toULong().toString(36) + value.length.toString(36)
}

internal fun Map<String, String>.digests(): Map<String, String> = mapValues { digestOf(it.value) }

/** What changed here since [saved] stays as it is here; everything else is taken from [there]. */
internal fun mergeAccount(
    saved: Map<String, String>,
    here: Map<String, String>,
    there: Map<String, String>,
): Map<String, String> = buildMap {
    (here.keys + there.keys).forEach { key ->
        val mine = here[key]
        val value = if (mine?.let(::digestOf) != saved[key]) mine else there[key]
        if (value != null) put(key, value)
    }
}

/** Reads and writes [accountEntries] as plain text, where this device keeps them. */
internal expect object AccountEntries {
    fun read(): Map<String, String>

    /** Entries missing from [values] are removed. */
    fun write(values: Map<String, String>)
}

/** The account this device is signed in to. */
internal expect object AccountStorage {
    fun load(): String?
    fun save(payload: String?)
}
