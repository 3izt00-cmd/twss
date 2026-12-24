package com.nuvio.app.features.streams

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.BubbleTail
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.OfficePlayIcon
import com.nuvio.app.core.ui.SpeechBubbleShape
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.core.ui.remoteStartsOn
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Sorts away from the main thread; until the first answer the sources show as they came. */
@Composable
internal fun rememberArrangedStreams(
    groups: List<AddonStreamGroup>,
    debridEnabled: Boolean,
): State<ArrangedStreams> {
    val arrangement by remember {
        StreamArrangementRepository.ensureLoaded()
        StreamArrangementRepository.arrangement
    }.collectAsStateWithLifecycle()
    val known = remember { HashMap<StreamItem, StreamFacts>() }
    return produceState(
        initialValue = ArrangedStreams(null, groups, null, null, 0),
        groups,
        arrangement,
        debridEnabled,
    ) {
        val snapshot = HashMap(known)
        val result = withContext(Dispatchers.Default) {
            arrangeStreams(
                groups = groups,
                arrangement = arrangement,
                factsOf = { stream -> snapshot.getOrPut(stream) { stream.readFacts() } },
                canPlay = { stream -> stream.isSelectableForPlayback(debridEnabled) },
            )
        }
        known.putAll(snapshot)
        value = result
    }
}

/** The best source on a speech bubble, with the way to sort and filter beside it. */
@Composable
internal fun StreamArrangementBar(arranged: ArrangedStreams, onPlayBest: (StreamItem) -> Unit) {
    val arrangement by StreamArrangementRepository.arrangement.collectAsStateWithLifecycle()
    var showsSheet by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val best = arranged.best
        val facts = arranged.bestFacts
        if (best != null && facts != null) {
            val bubble = remember { SpeechBubbleShape(BubbleTail.Bottom, tail = 8.dp, radius = 14.dp) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bubble)
                    .background(MaterialTheme.colorScheme.primary)
                    .remoteStartsOn()
                    .clickable(role = Role.Button) { onPlayBest(best) }
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OfficePlayIcon(MaterialTheme.colorScheme.onPrimary)
                Text(
                    text = stringResource(Res.string.arrange_play_best),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = facts.summary(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ArrangementChip(
                label = stringResource(Res.string.arrange_sorted_by, stringResource(arrangement.sort.label)),
                selected = false,
            ) { showsSheet = true }
            ArrangementChip(
                label = if (arrangement.filterCount == 0) {
                    stringResource(Res.string.arrange_filter)
                } else {
                    stringResource(Res.string.arrange_filter_count, arrangement.filterCount)
                },
                selected = arrangement.filterCount > 0,
            ) { showsSheet = true }
        }
        if (arranged.hiddenCount > 0) {
            Text(
                text = stringResource(Res.string.arrange_hidden, arranged.hiddenCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showsSheet) StreamArrangementSheet(arrangement = arrangement, onDismiss = { showsSheet = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamArrangementSheet(arrangement: StreamArrangement, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) }
    }
    val change = StreamArrangementRepository::set
    NuvioModalBottomSheet(onDismissRequest = close, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.arrange_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                if (arrangement != StreamArrangement()) {
                    TextButton(onClick = { change(StreamArrangement()) }) {
                        Text(stringResource(Res.string.arrange_reset))
                    }
                }
            }
            Choices(Res.string.arrange_section_sort, stringResource(arrangement.sort.hint)) {
                StreamSort.entries.forEach { sort ->
                    ArrangementChip(stringResource(sort.label), selected = sort == arrangement.sort) {
                        change(arrangement.copy(sort = sort))
                    }
                }
            }
            Choices(Res.string.arrange_section_subtitles) {
                StreamSubtitles.entries.forEach { item ->
                    ArrangementChip(
                        label = stringResource(
                            when (item) {
                                StreamSubtitles.ARABIC -> Res.string.arrange_subtitles_arabic
                                StreamSubtitles.BUILT_IN -> Res.string.arrange_subtitles_built_in
                            },
                        ),
                        selected = arrangement.subtitles == item,
                    ) { change(arrangement.copy(subtitles = item.takeIf { arrangement.subtitles != item })) }
                }
            }
            Choices(Res.string.arrange_section_clarity) {
                StreamClarity.entries.forEach { item ->
                    ArrangementChip(stringResource(item.label), selected = item in arrangement.clarity) {
                        change(arrangement.copy(clarity = arrangement.clarity.toggled(item)))
                    }
                }
            }
            Choices(Res.string.arrange_section_picture) {
                StreamPicture.entries.forEach { item ->
                    ArrangementChip(stringResource(item.label), selected = item in arrangement.picture) {
                        change(arrangement.copy(picture = arrangement.picture.toggled(item)))
                    }
                }
            }
            Choices(Res.string.arrange_section_sound) {
                StreamSound.entries.forEach { item ->
                    ArrangementChip(stringResource(item.label), selected = item in arrangement.sound) {
                        change(arrangement.copy(sound = arrangement.sound.toggled(item)))
                    }
                }
            }
            Choices(Res.string.arrange_section_size) {
                listOf(null, 2, 5, 10, 20).forEach { limit ->
                    ArrangementChip(
                        label = limit?.let { stringResource(Res.string.arrange_size_under, it) }
                            ?: stringResource(Res.string.arrange_size_any),
                        selected = arrangement.maxSizeGb == limit,
                    ) { change(arrangement.copy(maxSizeGb = limit)) }
                }
            }
            Choices(Res.string.arrange_section_more) {
                ArrangementChip(stringResource(Res.string.arrange_instant_only), selected = arrangement.instantOnly) {
                    change(arrangement.copy(instantOnly = !arrangement.instantOnly))
                }
                ArrangementChip(stringResource(Res.string.arrange_hide_poor), selected = arrangement.hidePoor) {
                    change(arrangement.copy(hidePoor = !arrangement.hidePoor))
                }
            }
            NuvioPrimaryButton(text = stringResource(Res.string.arrange_done), onClick = close)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(title: StringResource, hint: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArrangementChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            )
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun StreamFacts.summary(): String = listOfNotNull(
    clarity?.let { stringResource(it.label) },
    when (subtitles) {
        StreamSubtitles.ARABIC -> stringResource(Res.string.arrange_has_arabic)
        StreamSubtitles.BUILT_IN -> stringResource(Res.string.arrange_has_built_in)
        null -> null
    },
    if (isInstant) stringResource(Res.string.arrange_instant) else null,
    sizeGb?.let { stringResource(Res.string.arrange_size_gb, ((it * 10).roundToInt() / 10.0).toString()) },
).joinToString(" · ")

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

private val StreamSort.label: StringResource
    get() = when (this) {
        StreamSort.BEST -> Res.string.arrange_sort_best
        StreamSort.QUALITY -> Res.string.arrange_sort_quality
        StreamSort.SMALLEST -> Res.string.arrange_sort_smallest
        StreamSort.LARGEST -> Res.string.arrange_sort_largest
        StreamSort.ADDONS -> Res.string.arrange_sort_addons
    }

private val StreamSort.hint: StringResource
    get() = when (this) {
        StreamSort.BEST -> Res.string.arrange_sort_best_hint
        StreamSort.QUALITY -> Res.string.arrange_sort_quality_hint
        StreamSort.SMALLEST -> Res.string.arrange_sort_smallest_hint
        StreamSort.LARGEST -> Res.string.arrange_sort_largest_hint
        StreamSort.ADDONS -> Res.string.arrange_sort_addons_hint
    }

private val StreamClarity.label: StringResource
    get() = when (this) {
        StreamClarity.UHD -> Res.string.arrange_clarity_uhd
        StreamClarity.FULL_HD -> Res.string.arrange_clarity_full_hd
        StreamClarity.HD -> Res.string.arrange_clarity_hd
        StreamClarity.SD -> Res.string.arrange_clarity_sd
    }

private val StreamPicture.label: StringResource
    get() = when (this) {
        StreamPicture.DOLBY_VISION -> Res.string.arrange_picture_dolby
        StreamPicture.HDR -> Res.string.arrange_picture_hdr
        StreamPicture.SDR -> Res.string.arrange_picture_sdr
    }

private val StreamSound.label: StringResource
    get() = when (this) {
        StreamSound.ATMOS -> Res.string.arrange_sound_atmos
        StreamSound.SURROUND -> Res.string.arrange_sound_surround
        StreamSound.STEREO -> Res.string.arrange_sound_stereo
    }
