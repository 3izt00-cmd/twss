package com.nuvio.app.features.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.font_sample
import nuvio.composeapp.generated.resources.font_title
import org.jetbrains.compose.resources.stringResource

/** Every font shown in its own letters; the app behind the sheet changes with the tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FontPickerSheet(onDismiss: () -> Unit) {
    val chosen by AppFontRepository.font.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    NuvioModalBottomSheet(
        onDismissRequest = { scope.launch { dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss) } },
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = nuvioSafeBottomPadding(16.dp)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.font_title),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(AppFont.entries, key = { it.name }) { font ->
                FontRow(font, selected = font == chosen, onClick = { AppFontRepository.choose(font) })
            }
        }
    }
}

@Composable
private fun FontRow(font: AppFont, selected: Boolean, onClick: () -> Unit) {
    val family = font.family()
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = font.arabicName, style = MaterialTheme.typography.titleMedium.writtenIn(family), color = ink, fontWeight = FontWeight.Bold)
            Text(text = font.latinName, style = MaterialTheme.typography.titleMedium.writtenIn(family), color = ink, fontWeight = FontWeight.Bold)
        }
        Text(
            text = stringResource(Res.string.font_sample),
            style = MaterialTheme.typography.bodyMedium.writtenIn(family),
            color = ink.copy(alpha = 0.8f),
        )
    }
}

private fun androidx.compose.ui.text.TextStyle.writtenIn(family: androidx.compose.ui.text.font.FontFamily?) =
    if (family == null) this else copy(fontFamily = family)
