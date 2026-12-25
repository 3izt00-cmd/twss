package com.nuvio.app.features.house

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.features.home.components.PatientImage
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun labelOf(look: PlatformLook): StringResource = when (look) {
    PlatformLook.Own -> Res.string.platform_look_own
    PlatformLook.Icon -> Res.string.platform_look_icon
    PlatformLook.Wall -> Res.string.platform_look_wall
    PlatformLook.Show -> Res.string.platform_look_show
}

/** The ways the platforms' tiles can look: one for all of them. */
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
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val isSign = look == PlatformLook.Own
            PatientImage(
                model = HouseAddon.sampleOf(look),
                contentDescription = null,
                modifier = if (isSign) Modifier.fillMaxSize(0.66f) else Modifier.fillMaxSize(),
                contentScale = if (isSign) ContentScale.Fit else ContentScale.Crop,
            )
        }
        Text(
            text = stringResource(labelOf(look)),
            style = MaterialTheme.typography.labelMedium,
            color = if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
