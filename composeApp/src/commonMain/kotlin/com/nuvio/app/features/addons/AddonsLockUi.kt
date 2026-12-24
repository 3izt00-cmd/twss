package com.nuvio.app.features.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.features.profiles.PinEntryDialog
import com.nuvio.app.features.profiles.PinVerifyResult
import com.nuvio.app.features.settings.SettingsGroup
import com.nuvio.app.features.settings.SettingsSwitchRow
import com.nuvio.app.features.share.ShareRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.addons_lock_again
import nuvio.composeapp.generated.resources.addons_lock_description
import nuvio.composeapp.generated.resources.addons_lock_mismatch
import nuvio.composeapp.generated.resources.addons_lock_new
import nuvio.composeapp.generated.resources.addons_lock_open
import nuvio.composeapp.generated.resources.addons_lock_remove
import nuvio.composeapp.generated.resources.addons_lock_shut
import nuvio.composeapp.generated.resources.addons_lock_title
import nuvio.composeapp.generated.resources.share_guest
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun rememberAddonsLocked(): Boolean {
    val state by remember {
        AddonsLock.ensureLoaded()
        AddonsLock.state
    }.collectAsStateWithLifecycle()
    val share by remember {
        ShareRepository.ensureLoaded()
        ShareRepository.state
    }.collectAsStateWithLifecycle()
    return state.isLocked || share.isGuest
}

/** Stands where the addons would be until the code is given. */
internal fun LazyListScope.addonsLockedContent() {
    item(key = "addons_locked") {
        if (ShareRepository.isGuest) {
            Text(
                text = stringResource(Res.string.share_guest),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            return@item
        }
        var asks by remember { mutableStateOf(true) }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = stringResource(Res.string.addons_lock_shut),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            NuvioPrimaryButton(text = stringResource(Res.string.addons_lock_open), onClick = { asks = true })
        }
        if (asks) {
            PinEntryDialog(
                profileName = stringResource(Res.string.addons_lock_shut),
                onVerify = { pin -> AddonsLock.unlock(pin) },
                onVerified = { asks = false },
                onDismiss = { asks = false },
            )
        }
    }
}

/** The switch that puts the code on the addons, or takes it off again. */
internal fun LazyListScope.addonsLockSetting(isTablet: Boolean) {
    item(key = "addons_lock_setting") {
        val state by AddonsLock.state.collectAsStateWithLifecycle()
        var isChanging by remember { mutableStateOf(false) }
        SettingsGroup(isTablet = isTablet) {
            SettingsSwitchRow(
                title = stringResource(Res.string.addons_lock_title),
                description = stringResource(Res.string.addons_lock_description),
                checked = state.hasCode,
                isTablet = isTablet,
                onCheckedChange = { isChanging = true },
            )
        }
        if (isChanging) {
            if (state.hasCode) {
                PinEntryDialog(
                    profileName = stringResource(Res.string.addons_lock_remove),
                    onVerify = { pin -> AddonsLock.unlock(pin) },
                    onVerified = {
                        isChanging = false
                        AddonsLock.removeCode()
                    },
                    onDismiss = { isChanging = false },
                )
            } else {
                NewCodeDialog(onDone = { isChanging = false })
            }
        }
    }
}

@Composable
private fun NewCodeDialog(onDone: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    val chosen = first
    key(chosen == null) {
        PinEntryDialog(
            profileName = stringResource(
                if (chosen == null) Res.string.addons_lock_new else Res.string.addons_lock_again,
            ),
            onVerify = { pin ->
                if (chosen == null || pin == chosen) {
                    PinVerifyResult(unlocked = true)
                } else {
                    PinVerifyResult(message = getString(Res.string.addons_lock_mismatch))
                }
            },
            onVerified = { pin ->
                if (chosen == null) {
                    first = pin
                } else {
                    onDone()
                    AddonsLock.setCode(pin)
                }
            },
            onDismiss = onDone,
        )
    }
}
