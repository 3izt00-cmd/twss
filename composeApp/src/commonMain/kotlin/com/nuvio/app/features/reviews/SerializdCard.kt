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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.components.RatingStars
import com.nuvio.app.features.details.imdbIdOrNull
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.CancellationException
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.my_review_edit
import nuvio.composeapp.generated.resources.serializd_open
import nuvio.composeapp.generated.resources.serializd_rate
import nuvio.composeapp.generated.resources.serializd_title
import nuvio.composeapp.generated.resources.serializd_unrated
import org.jetbrains.compose.resources.stringResource

internal val MetaDetails.isOnSerializd: Boolean
    get() = type.lowercase() in setOf("series", "tv", "show")

/**
 * The stars and words kept in this app for a series, and the way to its page on Serializd.
 * Serializd offers nothing to read a member's ratings from, so the two are not tied together.
 */
@Composable
internal fun SerializdCard(
    meta: MetaDetails,
    review: MyReview?,
    onRate: (Int) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val tmdbId by produceState<String?>(null, meta.id) {
        value = try {
            TmdbService.ensureTmdbId(meta.id, "series", fallbackImdbId = meta.imdbIdOrNull())
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
    }
    val isRated = (review?.rating ?: 0) > 0
    NuvioSurfaceCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.serializd_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = onEdit) { Text(stringResource(Res.string.my_review_edit)) }
            }
            RatingStars(value = review?.rating ?: 0, onValueChange = onRate, starSize = 34.dp)
            Text(
                text = review?.text?.takeIf(String::isNotBlank)
                    ?: if (isRated) "" else stringResource(Res.string.serializd_unrated),
                style = MaterialTheme.typography.bodyMedium,
                color = if (review?.text.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            LineButton(
                text = stringResource(if (isRated) Res.string.serializd_open else Res.string.serializd_rate),
                onClick = { runCatching { uriHandler.openUri(serializdAddress(meta.name, tmdbId)) } },
            )
        }
    }
}

/** Serializd names its pages by the title and the TMDB number. */
internal fun serializdAddress(name: String, tmdbId: String?): String {
    if (tmdbId == null) return "https://www.serializd.com/"
    val words = name.split(Regex("[^A-Za-z0-9]+")).filter(String::isNotEmpty).joinToString("-")
    return "https://www.serializd.com/show/" + if (words.isEmpty()) tmdbId else "$words-$tmdbId"
}
