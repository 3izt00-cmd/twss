package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.nuvio.app.core.ui.LocalIsTelevision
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

private class SettingsTile(
    val title: StringResource,
    val hint: StringResource,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
)

private val Red = Color(0xFFD2483A)
private val Orange = Color(0xFFC96B3B)
private val Gold = Color(0xFFB5831C)
private val Green = Color(0xFF3B7A58)
private val Teal = Color(0xFF2A7480)
private val Blue = Color(0xFF3568A0)
private val Purple = Color(0xFF6E4F96)
private val Grey = Color(0xFF5B6472)

/** Every page by its name and a colour of its own, in one card for each group. */
internal fun LazyListScope.settingsRootContent(
    onPageClick: (SettingsPage) -> Unit,
    onSwitchProfileClick: (() -> Unit)? = null,
    onWatchPartyClick: (() -> Unit)? = null,
    onCheckForUpdatesClick: (() -> Unit)? = null,
    category: SettingsCategory? = null,
) {
    fun page(page: SettingsPage, hint: StringResource, icon: ImageVector, tint: Color) =
        SettingsTile(page.titleRes, hint, icon, tint) { onPageClick(page) }

    if (category == null || category == SettingsCategory.You) item(key = "my-page") { MyPage() }

    SettingsCategory.entries.filter { category == null || it == category }.forEach { group ->
        val tiles = when (group) {
            SettingsCategory.You -> listOfNotNull(
                page(SettingsPage.Account, Res.string.settings_tile_account, Icons.Rounded.Person, Blue),
                onSwitchProfileClick?.let {
                    SettingsTile(
                        Res.string.compose_settings_root_switch_profile_title,
                        Res.string.settings_tile_switch_profile,
                        Icons.Rounded.SwapHoriz,
                        Purple,
                        it,
                    )
                },
                onWatchPartyClick?.let {
                    SettingsTile(Res.string.party_title, Res.string.settings_tile_party, Icons.Rounded.Groups, Green, it)
                },
            )
            SettingsCategory.Look -> listOf(
                page(SettingsPage.Appearance, Res.string.settings_tile_appearance, Icons.Default.Palette, Purple),
                page(SettingsPage.Layout, Res.string.settings_tile_layout, Icons.Default.Dashboard, Teal),
            )
            SettingsCategory.Watch -> listOf(
                page(SettingsPage.ContentDiscovery, Res.string.settings_tile_addons, Icons.Rounded.Extension, Green),
                page(SettingsPage.Playback, Res.string.settings_tile_playback, Icons.Rounded.PlayArrow, Red),
            )
            SettingsCategory.Services -> listOf(
                page(SettingsPage.Integrations, Res.string.settings_tile_integrations, Icons.Rounded.Star, Gold),
                page(SettingsPage.TraktAuthentication, Res.string.settings_tile_tracking, Icons.Default.History, Blue),
            )
            SettingsCategory.System -> listOfNotNull(
                onCheckForUpdatesClick?.let {
                    SettingsTile(
                        Res.string.compose_settings_root_check_updates_title,
                        Res.string.compose_settings_root_check_updates_description,
                        Icons.Rounded.SystemUpdate,
                        Blue,
                        it,
                    )
                },
                page(SettingsPage.Notifications, Res.string.settings_tile_notifications, Icons.Rounded.Notifications, Orange),
                page(SettingsPage.Advanced, Res.string.settings_tile_advanced, Icons.Rounded.Tune, Grey),
                page(SettingsPage.About, Res.string.about_app_designer, Icons.Rounded.Info, Teal),
            )
        }
        item(key = group.name) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (category == null) {
                    Text(
                        text = stringResource(group.labelRes),
                        modifier = Modifier.padding(horizontal = 14.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.nuvio.colors.textMuted,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (LocalIsTelevision.current) {
                    tiles.forEach { tile -> TileRow(tile, Modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.nuvio.colors.surface)) }
                } else {
                    TileGroup(tiles)
                }
            }
        }
    }
}

@Composable
private fun TileGroup(tiles: List<SettingsTile>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.nuvio.colors.surface),
    ) {
        tiles.forEachIndexed { index, tile ->
            if (index > 0) {
                // Starts under the words, so the icons read as one column.
                HorizontalDivider(
                    modifier = Modifier.padding(start = ROW_SIDE + ICON_PLATE + ICON_GAP),
                    thickness = 0.7.dp,
                    color = MaterialTheme.nuvio.colors.textMuted.copy(alpha = 0.18f),
                )
            }
            TileRow(tile, Modifier)
        }
    }
}

@Composable
private fun TileRow(tile: SettingsTile, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = tile.onClick)
            .padding(horizontal = ROW_SIDE, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(ICON_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ICON_PLATE)
                .clip(RoundedCornerShape(11.dp))
                .background(tile.tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = tile.icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = Color.White)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(tile.title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.nuvio.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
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
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.nuvio.colors.textMuted.copy(alpha = 0.7f),
        )
    }
}

private val ROW_SIDE = 14.dp
private val ICON_PLATE = 38.dp
private val ICON_GAP = 14.dp
