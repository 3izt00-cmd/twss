package com.nuvio.app.features.settings

import com.nuvio.app.features.social.MyPage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private class SettingsTile(val title: StringResource, val hint: StringResource, val onClick: () -> Unit)

/** Every page as a round-ended row, one under the other, under the name of its group. */
internal fun LazyListScope.settingsRootContent(
    onPageClick: (SettingsPage) -> Unit,
    onSwitchProfileClick: (() -> Unit)? = null,
    onWatchPartyClick: (() -> Unit)? = null,
    category: SettingsCategory? = null,
) {
    fun page(page: SettingsPage, hint: StringResource) = SettingsTile(page.titleRes, hint) { onPageClick(page) }

    if (category == null || category == SettingsCategory.You) item(key = "my-page") { MyPage() }

    SettingsCategory.entries.filter { category == null || it == category }.forEach { group ->
        val tiles = when (group) {
            SettingsCategory.You -> listOfNotNull(
                page(SettingsPage.Account, Res.string.settings_tile_account),
                onSwitchProfileClick?.let {
                    SettingsTile(
                        Res.string.compose_settings_root_switch_profile_title,
                        Res.string.settings_tile_switch_profile,
                        it,
                    )
                },
                onWatchPartyClick?.let {
                    SettingsTile(Res.string.party_title, Res.string.settings_tile_party, it)
                },
            )
            SettingsCategory.Look -> listOf(
                page(SettingsPage.Appearance, Res.string.settings_tile_appearance),
                page(SettingsPage.Layout, Res.string.settings_tile_layout),
            )
            SettingsCategory.Watch -> listOf(
                page(SettingsPage.ContentDiscovery, Res.string.settings_tile_addons),
                page(SettingsPage.Playback, Res.string.settings_tile_playback),
            )
            SettingsCategory.Services -> listOf(
                page(SettingsPage.Integrations, Res.string.settings_tile_integrations),
                page(SettingsPage.TraktAuthentication, Res.string.settings_tile_tracking),
            )
            SettingsCategory.System -> listOf(
                page(SettingsPage.Notifications, Res.string.settings_tile_notifications),
                page(SettingsPage.Advanced, Res.string.settings_tile_advanced),
                page(SettingsPage.About, Res.string.settings_tile_about),
            )
        }
        item(key = group.name) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (category == null) {
                    Text(
                        text = stringResource(group.labelRes),
                        modifier = Modifier.padding(horizontal = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                tiles.forEach { tile -> TileCard(tile, Modifier.fillMaxWidth()) }
            }
        }
    }
    settingsFooterContent(isTablet = category != null)
}

@Composable
private fun TileCard(tile: SettingsTile, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.nuvio.colors.surface)
            .clickable(role = Role.Button, onClick = tile.onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(tile.title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.nuvio.colors.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(tile.hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.nuvio.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
