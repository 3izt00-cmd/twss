package com.nuvio.app.core.ui

import androidx.compose.runtime.Composable

internal const val MAX_PICKED_FILE_BYTES = 60_000_000

/** Opens the phone's own file chooser. Gives null when the chosen file could not be read, nothing when none was chosen. */
@Composable
internal expect fun rememberFilePicker(onPicked: (ByteArray?) -> Unit): () -> Unit
