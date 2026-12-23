package com.nuvio.app.features.auth

import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.settings.AppLanguage
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.key
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.ui.BubbleTail
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.SmileMark
import com.nuvio.app.core.ui.OfficePlayIcon
import com.nuvio.app.core.ui.SpeechBubbleShape
import com.nuvio.app.features.share.ShareCodeEntry
import com.nuvio.app.features.stremio.StremioAccountRepository
import com.nuvio.app.features.stremio.StremioSignIn
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_auth_continue_without_account
import nuvio.composeapp.generated.resources.compose_auth_store_locally
import org.jetbrains.compose.resources.stringResource

internal val AuthTextPrimary = Color(0xFFEEF0F3)
internal val AuthTextSecondary = Color(0xFFA3ACB9)
private val AuthPrimaryButtonBackground = Color(0xFFF5F5F5)
private val AuthPrimaryButtonText = Color(0xFF111111)
internal val AuthFieldBackground = Color.White.copy(alpha = 0.04f)
internal val AuthFieldBorder = Color.White.copy(alpha = 0.08f)
private val AuthSecondaryButtonBackground = Color.White.copy(alpha = 0.05f)
private val AuthSecondaryButtonBorder = Color.White.copy(alpha = 0.09f)

/** The front door: the whole window is the sign, with one way in. */
@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
) {
    val language by ThemeSettingsRepository.selectedAppLanguage.collectAsStateWithLifecycle()
    // Read again in the new language as soon as it is changed here.
    key(language) { FrontDoor(language, modifier) }
}

@Composable
private fun FrontDoor(language: AppLanguage, modifier: Modifier) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        val markSize = minOf(maxHeight * 0.24f, maxWidth * 0.36f, 180.dp)
        val nameSize = if (maxWidth >= 700.dp) 54.sp else 34.sp
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SmileMark(Modifier.size(markSize))
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "That\u2019s What She Said",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = nameSize,
                    lineHeight = nameSize * 1.15f,
                ),
                color = AuthTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(36.dp))
            Row(
                modifier = Modifier
                    .height(72.dp)
                    .widthIn(min = 300.dp)
                    .background(MaterialTheme.colorScheme.primary, SpeechBubbleShape(BubbleTail.BottomCenter, tail = 12.dp, radius = 16.dp))
                    .clickable(role = Role.Button) {
                        DeviceLinkAuthRepository.cancel()
                        AuthRepository.signInAnonymously()
                    }
                    .padding(start = 32.dp, end = 32.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OfficePlayIcon(MaterialTheme.colorScheme.onPrimary, size = 18.dp)
                Text(
                    text = stringResource(Res.string.compose_auth_continue_without_account),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(Res.string.compose_auth_store_locally),
                style = MaterialTheme.typography.bodyMedium,
                color = AuthTextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(28.dp))
            val stremio by remember {
                StremioAccountRepository.ensureLoaded()
                StremioAccountRepository.state
            }.collectAsStateWithLifecycle()
            StremioSignIn(state = stremio, modifier = Modifier.widthIn(max = 360.dp))
            Spacer(modifier = Modifier.height(10.dp))
            ShareCodeEntry(
                onOpened = {
                    DeviceLinkAuthRepository.cancel()
                    AuthRepository.signInAnonymously()
                },
                modifier = Modifier.widthIn(max = 360.dp),
            )
            var wasSignedIn by remember { mutableStateOf(stremio.isSignedIn) }
            LaunchedEffect(stremio.isSignedIn) {
                // Stremio's yes opens the app; its things are copied once a profile is open.
                if (stremio.isSignedIn && !wasSignedIn) {
                    DeviceLinkAuthRepository.cancel()
                    AuthRepository.signInAnonymously()
                }
                wasSignedIn = stremio.isSignedIn
            }
        }
        val isArabic = language == AppLanguage.ARABIC ||
            (language == AppLanguage.DEVICE && LocalLayoutDirection.current == LayoutDirection.Rtl)
        Text(
            text = if (isArabic) "English" else "\u0627\u0644\u0639\u0631\u0628\u064a\u0629",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(role = Role.Button) {
                    ThemeSettingsRepository.setAppLanguage(if (isArabic) AppLanguage.ENGLISH else AppLanguage.ARABIC)
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = AuthTextPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun AuthPrimaryButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    height: Dp,
    scale: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AuthPrimaryButtonBackground,
            contentColor = AuthPrimaryButtonText,
            disabledContainerColor = if (isLoading) {
                AuthPrimaryButtonBackground
            } else {
                AuthPrimaryButtonBackground.copy(alpha = 0.45f)
            },
            disabledContentColor = AuthPrimaryButtonText.copy(alpha = 0.55f),
        ),
    ) {
        if (isLoading) {
            NuvioLoadingIndicator(
                modifier = Modifier.size(20.dp * scale),
                color = AuthPrimaryButtonText,
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = (16f * scale).sp,
                    lineHeight = (22f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
internal fun AuthSecondaryButton(
    text: String,
    enabled: Boolean,
    height: Dp,
    scale: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AuthSecondaryButtonBorder),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AuthSecondaryButtonBackground,
            contentColor = AuthTextPrimary,
            disabledContainerColor = AuthSecondaryButtonBackground.copy(alpha = 0.45f),
            disabledContentColor = AuthTextPrimary.copy(alpha = 0.55f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (15f * scale).sp,
                lineHeight = (21f * scale).sp,
                fontWeight = FontWeight.Medium,
            ),
            textAlign = TextAlign.Center,
        )
    }
}
