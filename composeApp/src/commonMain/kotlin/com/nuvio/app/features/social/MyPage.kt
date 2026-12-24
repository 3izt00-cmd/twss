package com.nuvio.app.features.social

import androidx.compose.material.icons.rounded.Star
import com.nuvio.app.core.ui.LocalIsTelevision
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.TelevisionFocusKeeper
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.profiles.ActiveProfileMiniAvatar
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileEditScreen
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.navigation.LocalNativeNavigationBarHidden
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val AVATAR = 96.dp

/** The first thing on the account's own page: the picture, the name, the top four and the friends. */
@Composable
internal fun MyPage() {
    val profile = ProfileRepository.state.collectAsStateWithLifecycle().value.activeProfile
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AvatarRepository.refreshAvatars() }
    val social = rememberSocialState()
    val colors = MaterialTheme.colorScheme
    var sheet by remember { mutableStateOf<SocialView?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    val isTelevision = LocalIsTelevision.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.15f), colors.primary.copy(alpha = 0.75f)))),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 132.dp - AVATAR / 2).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .size(AVATAR)
                        .clip(CircleShape)
                        .background(MaterialTheme.nuvio.colors.surface)
                        .border(4.dp, colors.background, CircleShape)
                        .clickable { isEditing = true },
                    contentAlignment = Alignment.Center,
                ) {
                    ActiveProfileMiniAvatar(profile, avatars, selected = false, size = 88)
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    if (isTelevision) {
                        PillButton(Icons.Rounded.Star, stringResource(Res.string.social_my_top)) { sheet = SocialView.PickTop }
                    } else if (SocialRepository.isAvailable) {
                        PillButton(Icons.Rounded.PersonAdd, stringResource(Res.string.social_title)) { sheet = SocialView.Everyone }
                    }
                    PillButton(Icons.Rounded.Edit, stringResource(Res.string.my_page_edit)) { isEditing = true }
                }
            }
        }
        Column(Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = profile?.name.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            social.name?.takeUnless { isTelevision }?.let {
                Text(text = "@$it", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (!isTelevision) Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.nuvio.colors.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TopFour(
                titles = social.top,
                label = stringResource(Res.string.social_my_top),
                onTitle = { sheet = SocialView.PickTop },
                onEmpty = { sheet = SocialView.PickTop },
                onRemove = SocialRepository::toggleTop,
            )
            if (SocialRepository.isAvailable) FriendsRow(social, onOpen = { sheet = it })
        }
    }

    sheet?.let { start -> SocialSheet(onOpen = null, start = start, onDismiss = { sheet = null }) }
    if (isEditing && profile != null) {
        Dialog(
            onDismissRequest = { isEditing = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            // The page shows a back button of its own here; the phone's own bar is behind the dialog.
            CompositionLocalProvider(LocalNativeNavigationBarHidden provides true) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    TelevisionFocusKeeper {
                        ProfileEditScreen(
                            profile = profile,
                            onBack = { isEditing = false },
                            onSaved = { isEditing = false },
                            canDelete = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsRow(social: SocialState, onOpen: (SocialView) -> Unit) {
    val chats by SocialChat.state.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(Res.string.social_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        social.asked.firstOrNull()?.let { name ->
            Text(
                text = stringResource(Res.string.social_wants_you, name),
                modifier = Modifier.clickable { onOpen(SocialView.Everyone) }.padding(vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            social.friends.forEach { friend ->
                val unread = chats.unreadFrom(friend.name)
                FriendMark(
                    name = friend.name,
                    onClick = { onOpen(if (unread > 0) SocialView.Chat(friend.name) else SocialView.One(friend.name)) },
                ) {
                    Box {
                        Initial(friend.name, 52.dp)
                        UnreadMark(unread, Modifier.align(Alignment.TopEnd))
                    }
                }
            }
            FriendMark(stringResource(Res.string.my_page_add_friend), onClick = { onOpen(SocialView.Everyone) }) {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun FriendMark(name: String, onClick: () -> Unit, mark: @Composable () -> Unit) {
    Column(
        modifier = Modifier.width(68.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        mark()
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PillButton(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.nuvio.colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
