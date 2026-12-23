package com.nuvio.app.features.pick

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.takesRemote
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.settings.ThemeSettingsRepository
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** On the search page, for whoever does not know what to look for. */
@Composable
internal fun PickCard(onOpen: (MetaPreview) -> Unit, modifier: Modifier = Modifier) {
    val state by PickForMe.state.collectAsStateWithLifecycle()
    val isArabic = ThemeSettingsRepository.selectedAppLanguage.collectAsStateWithLifecycle().value.isRightToLeft()
    val paper = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(paper)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(text = stringResource(Res.string.pick_title), style = MaterialTheme.typography.headlineSmall, color = ink, fontWeight = FontWeight.Bold)
            Text(text = stringResource(Res.string.pick_help), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
        }
        Row(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickKind.entries.forEach { kind ->
                val isPicked = kind == state.kind
                Text(
                    text = stringResource(
                        when (kind) {
                            PickKind.Any -> Res.string.pick_any
                            PickKind.Film -> Res.string.pick_film
                            PickKind.Series -> Res.string.pick_series
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isPicked) ink else ink.copy(alpha = 0.1f))
                        .selectable(selected = isPicked, role = Role.RadioButton) { PickForMe.choose(kind) }
                        .padding(vertical = 11.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPicked) paper else ink,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        DiceButton(
            text = stringResource(Res.string.pick_go),
            background = ink,
            content = paper,
            isBusy = state.isBusy && state.pick == null,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        ) { PickForMe.pick(isArabic) }
        if (state.hasFailed && state.pick == null) {
            Text(text = stringResource(Res.string.pick_failed), style = MaterialTheme.typography.bodyMedium, color = ink)
        }
    }
    state.pick?.let { pick ->
        Dialog(onDismissRequest = PickForMe::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            PickPage(
                pick = pick,
                isBusy = state.isBusy,
                onOpen = {
                    PickForMe.close()
                    onOpen(pick.title)
                },
                onAgain = { PickForMe.pick(isArabic) },
            )
        }
    }
}

@Composable
private fun PickPage(pick: Pick, isBusy: Boolean, onOpen: () -> Unit, onAgain: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val posterWidth = minOf(250.dp, maxHeight * 0.5f)
        if (maxWidth >= 640.dp) {
            Row(
                modifier = Modifier.widthIn(max = 900.dp).padding(40.dp),
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickPoster(pick.title, Modifier.width(posterWidth))
                PickWords(pick, isBusy, isCentred = false, onOpen, onAgain, Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                PickPoster(pick.title, Modifier.width(230.dp))
                PickWords(pick, isBusy, isCentred = true, onOpen, onAgain, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PickPoster(title: MetaPreview, modifier: Modifier) {
    AsyncImage(
        model = title.poster,
        contentDescription = title.name,
        modifier = modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun PickWords(pick: Pick, isBusy: Boolean, isCentred: Boolean, onOpen: () -> Unit, onAgain: () -> Unit, modifier: Modifier) {
    val title = pick.title
    val align = if (isCentred) TextAlign.Center else TextAlign.Start
    Column(
        modifier = modifier,
        horizontalAlignment = if (isCentred) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title.name,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            textAlign = align,
        )
        Text(
            text = listOfNotNull(
                stringResource(if (title.type == "movie") Res.string.pick_film else Res.string.pick_series),
                title.genres.firstOrNull(),
                title.releaseInfo,
            ).joinToString("  •  "),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val accent = MaterialTheme.colorScheme.primary
        Text(
            text = when (pick.reason) {
                PickReason.Favourite -> stringResource(Res.string.pick_why_favourite, stringResource((pick.taste ?: Taste.Drama).label))
                PickReason.Often -> stringResource(Res.string.pick_why_often, stringResource((pick.taste ?: Taste.Drama).label))
                PickReason.Best -> stringResource(Res.string.pick_why_best)
            },
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(accent.copy(alpha = 0.13f))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        title.description?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(top = 8.dp).takesRemote(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DiceButton(
                text = stringResource(Res.string.pick_open),
                background = accent,
                content = MaterialTheme.colorScheme.onPrimary,
                hasDice = false,
                modifier = Modifier.weight(1f),
                onClick = onOpen,
            )
            DiceButton(
                text = stringResource(Res.string.pick_again),
                background = MaterialTheme.colorScheme.surfaceVariant,
                content = MaterialTheme.colorScheme.onSurface,
                isBusy = isBusy,
                modifier = Modifier.weight(1f),
                onClick = onAgain,
            )
        }
    }
}

@Composable
private fun DiceButton(
    text: String,
    background: Color,
    content: Color,
    modifier: Modifier = Modifier,
    hasDice: Boolean = true,
    isBusy: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(role = Role.Button) { if (!isBusy) onClick() }
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isBusy) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { NuvioLoadingIndicator(modifier = Modifier.size(22.dp), color = content) }
        } else if (hasDice) {
            Icon(imageVector = Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(24.dp), tint = content)
        }
        Text(text = text, style = MaterialTheme.typography.titleMedium, color = content, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private val Taste.label: StringResource
    get() = when (this) {
        Taste.Action -> Res.string.taste_action
        Taste.Comedy -> Res.string.taste_comedy
        Taste.Crime -> Res.string.taste_crime
        Taste.Drama -> Res.string.taste_drama
        Taste.ScienceFiction -> Res.string.taste_science_fiction
        Taste.Horror -> Res.string.taste_horror
        Taste.Mystery -> Res.string.taste_mystery
        Taste.Thriller -> Res.string.taste_thriller
        Taste.Romance -> Res.string.taste_romance
        Taste.War -> Res.string.taste_war
        Taste.Western -> Res.string.taste_western
        Taste.Animation -> Res.string.taste_animation
        Taste.History -> Res.string.taste_history
        Taste.Documentary -> Res.string.taste_documentary
    }
