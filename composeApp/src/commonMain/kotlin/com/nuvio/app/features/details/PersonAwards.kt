package com.nuvio.app.features.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.share.ShareConfig
import com.nuvio.app.features.settings.ThemeSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable

@Serializable
internal data class PersonPrize(val name: String, val year: Int = 0, val work: String = "")

@Serializable
internal data class PersonPrizes(val title: String, val won: List<PersonPrize> = emptyList())

/** What a person won, best known first. It comes from Wikidata by way of the app's own server. */
internal object PersonAwards {
    @Serializable
    private data class Answer(val groups: List<PersonPrizes> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }
    private val known = HashMap<String, List<PersonPrizes>>()

    suspend fun of(personId: Int): List<PersonPrizes> {
        if (!ShareConfig.SERVER_URL.startsWith("https://")) return emptyList()
        val language = if (ThemeSettingsRepository.selectedAppLanguage.value.isRightToLeft()) "ar" else "en"
        val key = "$language/$personId"
        known[key]?.let { return it }
        return try {
            val answer = httpRequestRaw(
                method = "GET",
                url = "${ShareConfig.SERVER_URL.trimEnd('/')}/addon/$language/awards/$personId.json",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
            if (answer.status != 200) return emptyList()
            json.decodeFromString<Answer>(answer.body).groups.filter { it.won.isNotEmpty() }.also { known[key] = it }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            emptyList()
        }
    }
}

private const val SHOWN_AT_FIRST = 4

/** One pill for each prize with how many times it was won; touching it opens what for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonAwardsSection(personId: Int, modifier: Modifier = Modifier) {
    val groups by produceState(emptyList<PersonPrizes>(), personId) { value = PersonAwards.of(personId) }
    if (groups.isEmpty()) return
    var chosen by remember(personId) { mutableStateOf(0) }
    var isWhole by remember(personId, chosen) { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            Text(
                text = stringResource(Res.string.person_awards),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEachIndexed { index, group ->
                val isChosen = index == chosen
                Text(
                    text = "${group.title}  ${group.won.size}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isChosen) colors.onPrimary else colors.onSurface,
                    modifier = Modifier
                        .clip(shape)
                        .background(if (isChosen) colors.primary else colors.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.dp, colors.outline.copy(alpha = 0.35f), shape)
                        .clickable { chosen = index }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
        val won = groups[chosen.coerceIn(groups.indices)].won
        (if (isWhole) won else won.take(SHOWN_AT_FIRST)).forEach { prize ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(prize.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                val about = listOf(prize.work, prize.year.takeIf { it > 0 }?.toString().orEmpty()).filter { it.isNotBlank() }
                if (about.isNotEmpty()) {
                    Text(about.joinToString(" \u2022 "), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        if (!isWhole && won.size > SHOWN_AT_FIRST) {
            Text(
                text = stringResource(Res.string.person_awards_more, won.size - SHOWN_AT_FIRST),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                modifier = Modifier.clip(shape).clickable { isWhole = true }.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}
