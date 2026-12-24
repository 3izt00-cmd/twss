package com.nuvio.app.features.house

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalIsTelevision
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private class LookSample(val label: StringResource, val page: Color, val ink: Color, val frame: Color)

private fun sampleOf(look: PlatformLook): LookSample = when (look) {
    PlatformLook.Own -> LookSample(Res.string.platform_look_own, Color(0xFF000000), Color(0xFFE50914), Color(0x33FFFFFF))
    PlatformLook.Colour -> LookSample(Res.string.platform_look_colour, Color(0xFF7A1F24), Color(0xFFF4EBD8), Color.Transparent)
    PlatformLook.Dark -> LookSample(Res.string.platform_look_dark, Color(0xFF1B1B1D), Color(0xFFF2F2F2), Color.Transparent)
    PlatformLook.Light -> LookSample(Res.string.platform_look_light, Color(0xFFE8DDC4), Color(0xFF232A35), Color.Transparent)
    PlatformLook.Line -> LookSample(Res.string.platform_look_line, Color(0xFF0B0B0C), Color(0xFFF4EBD8), Color(0xFF7A1F24))
}

/** The ways the platforms' tiles can look: their own signs, or one style for all of them. */
@Composable
internal fun PlatformLookPicker(picked: PlatformLook) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val inRow = if (LocalIsTelevision.current) PlatformLook.entries.size else 2
        PlatformLook.entries.chunked(inRow).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { look -> LookTile(look, isPicked = look == picked, modifier = Modifier.weight(1f)) }
                repeat(inRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LookTile(look: PlatformLook, isPicked: Boolean, modifier: Modifier) {
    val sample = sampleOf(look)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = isPicked, role = Role.RadioButton) { HouseAddon.setLook(look) }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, if (isPicked) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(15.dp))
                .padding(4.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(11.dp))
                .background(sample.page)
                .border(2.dp, sample.frame, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "Netflix", style = MaterialTheme.typography.titleMedium, color = sample.ink, fontWeight = FontWeight.Bold)
        }
        Text(
            text = stringResource(sample.label),
            style = MaterialTheme.typography.labelMedium,
            color = if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
