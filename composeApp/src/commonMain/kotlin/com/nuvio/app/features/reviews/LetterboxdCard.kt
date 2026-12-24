package com.nuvio.app.features.reviews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.components.RatingStars
import com.nuvio.app.features.details.imdbIdOrNull
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.CancellationException
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal val MetaDetails.isOnLetterboxd: Boolean
    get() = type.equals("movie", ignoreCase = true) && imdbIdOrNull() != null

/** The film's own place on Letterboxd: rate it there, see that rating here. */
@Composable
internal fun LetterboxdCard(
    meta: MetaDetails,
    review: MyReview?,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imdbId = meta.imdbIdOrNull() ?: return
    val state by remember {
        LetterboxdRepository.ensureLoaded()
        LetterboxdRepository.state
    }.collectAsStateWithLifecycle()
    // Also when coming back from rating it there.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { LetterboxdRepository.refresh() }

    val tmdbId by produceState<String?>(null, meta.id, state.member) {
        if (state.member == null) return@produceState
        value = try {
            TmdbService.ensureTmdbId(meta.id, "movie", fallbackImdbId = imdbId)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
    }
    val entry = remember(state.entries, tmdbId, meta.name) {
        state.entries.entryFor(title = meta.name, year = meta.releaseInfo?.take(4), tmdbId = tmdbId)
    }
    val uriHandler = LocalUriHandler.current
    var isEditingName by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    NuvioSurfaceCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.letterboxd_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = {
                        name = state.member.orEmpty()
                        isEditingName = !isEditingName
                    },
                ) {
                    Text(state.member?.let { "@$it" } ?: stringResource(Res.string.letterboxd_connect))
                }
            }
            if (entry != null) {
                ReviewMarks(
                    MyReview(
                        id = meta.id,
                        type = meta.type,
                        name = meta.name,
                        rating = entry.rating,
                        liked = entry.liked,
                        date = entry.date,
                    ),
                )
            } else {
                // The app's own stars, for whoever is not on Letterboxd; friends see these too.
                RatingStars(value = review?.rating ?: 0, onValueChange = onRate, starSize = 36.dp)
                Text(
                    text = stringResource(
                        when {
                            state.member == null -> Res.string.letterboxd_hint_connect
                            state.hasFailed -> Res.string.letterboxd_failed
                            else -> Res.string.letterboxd_unrated
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isEditingName) {
                val member = letterboxdMemberName(name)
                NuvioInputField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(Res.string.letterboxd_name),
                    trailingContent = {
                        TextButton(
                            enabled = member != null,
                            onClick = {
                                member?.let(LetterboxdRepository::connect)
                                isEditingName = false
                            },
                        ) { Text(stringResource(Res.string.action_save)) }
                    },
                )
                if (state.member != null) {
                    TextButton(
                        onClick = {
                            LetterboxdRepository.disconnect()
                            isEditingName = false
                        },
                    ) { Text(stringResource(Res.string.letterboxd_disconnect)) }
                }
            }
            NuvioPrimaryButton(
                text = stringResource(if (entry == null) Res.string.letterboxd_rate else Res.string.letterboxd_change),
                modifier = Modifier.fillMaxWidth(),
                onClick = { runCatching { uriHandler.openUri("https://letterboxd.com/imdb/$imdbId/") } },
            )
        }
    }
}
