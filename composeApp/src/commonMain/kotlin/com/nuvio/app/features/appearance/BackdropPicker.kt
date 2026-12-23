package com.nuvio.app.features.appearance

import com.nuvio.app.core.ui.LocalIsTelevision
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.HsvColor
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.backdrop_any
import org.jetbrains.compose.resources.stringResource

private val OriginalPage = Color(0xFF232A35)
private const val COLUMNS = 5
private const val ANY_SATURATION = 0.5f
private const val ANY_BRIGHTNESS = 0.18f

/** Ready colours, and a slider for any other; the app changes at once, so it is its own preview. */
@Composable
internal fun BackdropPicker() {
    val saved by remember {
        BackdropRepository.ensureLoaded()
        BackdropRepository.color
    }.collectAsStateWithLifecycle()
    val picked = backdropOrDefault(saved, LocalIsTelevision.current)
    var hue by remember { mutableStateOf(picked?.let { HsvColor.fromRgb(it).hue } ?: 220f) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Backdrop.entries.chunked(COLUMNS).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { choice ->
                    BackdropChip(choice, isPicked = choice.rgb == picked, modifier = Modifier.weight(1f))
                }
            }
        }
        Text(
            text = stringResource(Res.string.backdrop_any),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = hue,
            valueRange = 0f..359f,
            onValueChange = {
                hue = it
                BackdropRepository.set(HsvColor(it, ANY_SATURATION, ANY_BRIGHTNESS).toRgb())
            },
        )
    }
}

@Composable
private fun BackdropChip(choice: Backdrop, isPicked: Boolean, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected = isPicked, role = Role.RadioButton) { BackdropRepository.set(choice.rgb) }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(choice.rgb?.let { Color(0xFF000000L or it.toLong()) } ?: OriginalPage)
                .border(
                    width = if (isPicked) 3.dp else 1.dp,
                    color = if (isPicked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape,
                ),
        )
        Text(
            text = stringResource(choice.label),
            style = MaterialTheme.typography.labelMedium,
            color = if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
