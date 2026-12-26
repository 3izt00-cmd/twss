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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.player.SubtitleFonts
import com.nuvio.app.features.player.rememberSubtitleFontImporter
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.font_bring
import nuvio.composeapp.generated.resources.font_bring_hint
import nuvio.composeapp.generated.resources.font_from_phone
import nuvio.composeapp.generated.resources.font_from_phone_hint
import nuvio.composeapp.generated.resources.font_sample
import nuvio.composeapp.generated.resources.font_title
import nuvio.composeapp.generated.resources.subtitle_font_import_error
import nuvio.composeapp.generated.resources.subtitle_font_remove
import org.jetbrains.compose.resources.stringResource

/** Every font shown in its own letters; the app behind the sheet changes with the tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FontPickerSheet(onDismiss: () -> Unit) {
    val chosen by AppFontRepository.font.collectAsStateWithLifecycle()
    val chosenImport by AppFontRepository.imported.collectAsStateWithLifecycle()
    var imported by remember { mutableStateOf(importedFamilies(SubtitleFonts.installed())) }
    var hasFailed by remember { mutableStateOf(false) }
    var isPhoneOpen by remember { mutableStateOf(false) }
    val bringFont = rememberSubtitleFontImporter { result ->
        val id = result.getOrNull()?.id
        hasFailed = id == null || !AppFontRepository.chooseImported(id)
        imported = importedFamilies(SubtitleFonts.installed())
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val isTelevision = LocalIsTelevision.current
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
            // A television has no files to pick from: the phone sends them, through a barcode.
            if (isTelevision && FontFromPhoneServer.isSupported) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        DialogButton(text = stringResource(Res.string.font_from_phone), onClick = { isPhoneOpen = true }, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = stringResource(if (hasFailed) Res.string.subtitle_font_import_error else Res.string.font_from_phone_hint),
                            modifier = Modifier.padding(horizontal = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!isTelevision) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        DialogButton(text = stringResource(Res.string.font_bring), onClick = bringFont, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = stringResource(if (hasFailed) Res.string.subtitle_font_import_error else Res.string.font_bring_hint),
                            modifier = Modifier.padding(horizontal = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(imported.entries.toList(), key = { "imported-${it.key}" }) { (name, files) ->
                val isChosen = files.any { it.id == chosenImport?.id }
                val family = remember(files) { loadImportedFont(files.first().id)?.family }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FontRow(
                        name, "", family, isChosen,
                        onClick = { hasFailed = !AppFontRepository.chooseImported(files.first().id) },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (isChosen) AppFontRepository.choose(AppFont.ORIGINAL)
                        files.forEach { SubtitleFonts.remove(it.id) }
                        imported = importedFamilies(SubtitleFonts.installed())
                    }) {
                        Icon(
                            Icons.Rounded.DeleteOutline, stringResource(Res.string.subtitle_font_remove, name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(AppFont.entries, key = { it.name }) { font ->
                FontRow(
                    font.arabicName, font.latinName, font.family(),
                    selected = chosenImport == null && font == chosen,
                    onClick = { AppFontRepository.choose(font) },
                )
            }
        }
    }
    if (isPhoneOpen) {
        FontFromPhoneDialog(
            onAdded = { font ->
                // The family is read again with every file, so a Bold sent after it joins the font in use.
                val family = importedFamilies(SubtitleFonts.installed())[fontFamilyName(font.name)].orEmpty()
                val regular = family.firstOrNull { fontWeightOf(it.name) == 400 } ?: font
                hasFailed = !AppFontRepository.chooseImported(regular.id)
                imported = importedFamilies(SubtitleFonts.installed())
            },
            onDismiss = { isPhoneOpen = false },
        )
    }
}

@Composable
private fun FontRow(
    name: String,
    otherName: String,
    family: FontFamily?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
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
            Text(text = name, style = MaterialTheme.typography.titleMedium.writtenIn(family), color = ink, fontWeight = FontWeight.Bold)
            Text(text = otherName, style = MaterialTheme.typography.titleMedium.writtenIn(family), color = ink, fontWeight = FontWeight.Bold)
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
