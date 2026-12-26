package com.nuvio.app.features.phonesetup

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.shown
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** Adding addons with the phone instead of the remote; only a television needs it. */
internal fun LazyListScope.phoneSetupContent() {
    item(key = "phone_setup") {
        if (LocalIsTelevision.current && PhoneSetupServer.isSupported) {
            var isOpen by remember { mutableStateOf(false) }
            NuvioSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(Res.string.phone_setup_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(Res.string.phone_setup_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NuvioPrimaryButton(
                        text = stringResource(Res.string.phone_setup_show),
                        onClick = { isOpen = true },
                    )
                }
            }
            if (isOpen) PhoneSetupDialog(onDismiss = { isOpen = false })
        }
    }
}

@Composable
private fun PhoneSetupDialog(onDismiss: () -> Unit) {
    val texts = PhoneSetupTexts(
        title = stringResource(Res.string.phone_setup_page_title),
        help = stringResource(Res.string.phone_setup_page_help),
        placeholder = "https://…/manifest.json",
        add = stringResource(Res.string.phone_setup_page_add),
        installed = stringResource(Res.string.phone_setup_page_installed),
        remove = stringResource(Res.string.phone_setup_page_remove),
        rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl,
    )
    val address = remember { PhoneSetupServer.start(texts, addonActions()) }
    DisposableEffect(Unit) { onDispose { PhoneSetupServer.stop() } }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (address != null) {
                Barcode(address, Modifier.size(230.dp))
                Text(
                    text = stringResource(Res.string.phone_setup_scan),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(
                    text = stringResource(Res.string.phone_setup_no_network),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            NuvioPrimaryButton(
                text = stringResource(Res.string.phone_setup_done),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Dark on white whatever the theme is, because cameras expect that. */
@Composable
internal fun Barcode(text: String, modifier: Modifier) {
    val rows = remember(text) { PhoneSetupServer.barcode(text) }
    Canvas(modifier.clip(RoundedCornerShape(18.dp)).background(Color.White)) {
        if (rows.isEmpty()) return@Canvas
        val square = size.minDimension / rows.size
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, isDark ->
                if (isDark) {
                    // A hair larger, so that no light line shows between neighbours.
                    drawRect(Color.Black, Offset(x * square, y * square), Size(square + 0.6f, square + 0.6f))
                }
            }
        }
    }
}

private fun addonActions() = PhoneSetupActions(
    addons = {
        AddonRepository.uiState.value.addons.shown().map { PhoneSetupAddon(it.manifestUrl, it.manifest?.name ?: "…") }
    },
    add = { url ->
        when (val result = AddonRepository.addAddon(url)) {
            is AddAddonResult.Success -> getString(Res.string.phone_setup_added, result.manifest.name)
            is AddAddonResult.TrackingConsentRequired -> getString(Res.string.phone_setup_on_tv, result.manifest.name)
            is AddAddonResult.Error -> result.message
        }
    },
    remove = { id ->
        AddonRepository.removeAddon(id)
        ""
    },
)
