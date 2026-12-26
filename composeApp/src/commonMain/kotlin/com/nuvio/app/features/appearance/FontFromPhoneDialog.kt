package com.nuvio.app.features.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.features.phonesetup.Barcode
import com.nuvio.app.features.player.SubtitleFont
import com.nuvio.app.features.player.SubtitleFonts
import com.nuvio.app.features.player.isSupportedSubtitleFont
import kotlinx.coroutines.flow.MutableSharedFlow
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.font_from_phone_bad
import nuvio.composeapp.generated.resources.font_from_phone_got
import nuvio.composeapp.generated.resources.font_from_phone_page_help
import nuvio.composeapp.generated.resources.font_from_phone_page_pick
import nuvio.composeapp.generated.resources.font_from_phone_page_sending
import nuvio.composeapp.generated.resources.font_from_phone_page_title
import nuvio.composeapp.generated.resources.font_from_phone_scan
import nuvio.composeapp.generated.resources.phone_setup_done
import nuvio.composeapp.generated.resources.phone_setup_no_network
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * A television has no files to pick from, so it shows a barcode; the phone that reads it opens a
 * page on the television and sends the font file from there. Each font that arrives is added.
 */
@Composable
internal fun FontFromPhoneDialog(onAdded: (SubtitleFont) -> Unit, onDismiss: () -> Unit) {
    val texts = FontFromPhoneTexts(
        title = stringResource(Res.string.font_from_phone_page_title),
        help = stringResource(Res.string.font_from_phone_page_help),
        pick = stringResource(Res.string.font_from_phone_page_pick),
        sending = stringResource(Res.string.font_from_phone_page_sending),
        rejected = stringResource(Res.string.font_from_phone_bad, "%NAME%"),
        rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl,
    )
    val arrivals = remember { MutableSharedFlow<SubtitleFont>(extraBufferCapacity = 8) }
    var latest by remember { mutableStateOf<String?>(null) }
    val address = remember {
        FontFromPhoneServer.start(texts) { name, bytes ->
            val font = if (isSupportedSubtitleFont(name, bytes)) runCatching { SubtitleFonts.import(name, bytes) }.getOrNull() else null
            if (font == null) {
                FontFromPhoneAnswer(isAdded = false, message = getString(Res.string.font_from_phone_bad, name))
            } else {
                arrivals.tryEmit(font)
                FontFromPhoneAnswer(isAdded = true, message = getString(Res.string.font_from_phone_got, font.name))
            }
        }
    }
    DisposableEffect(Unit) { onDispose { FontFromPhoneServer.stop() } }
    LaunchedEffect(arrivals) {
        arrivals.collect { font ->
            latest = font.name
            onAdded(font)
        }
    }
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
                    text = stringResource(Res.string.font_from_phone_scan),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                latest?.let { name ->
                    Text(
                        text = stringResource(Res.string.font_from_phone_got, name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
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
