package com.nuvio.app.core.ui

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The same app on a television: a remote moves between the buttons, so the one in focus must show. */
internal val LocalIsTelevision = staticCompositionLocalOf { false }

/** A television is watched from across the room, but its screen counts as a small one. */
internal const val TELEVISION_SCALE = 0.82f

/** How long one page takes to fade into the next. */
internal const val TELEVISION_PAGE_MS = 300

/** Frames whatever the remote is on. [ground] is the page colour. */
internal class TelevisionFocusIndication(private val ground: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TelevisionFocusNode(interactionSource, ground)

    override fun equals(other: Any?): Boolean = other is TelevisionFocusIndication && other.ground == ground

    override fun hashCode(): Int = ground.hashCode()
}

private class TelevisionFocusNode(
    private val interactionSource: InteractionSource,
    private val ground: Color,
) : Modifier.Node(), DrawModifierNode {
    private var isFocused = false
    private var isPressed = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> isFocused = true
                    is FocusInteraction.Unfocus -> isFocused = false
                    is PressInteraction.Press -> isPressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> isPressed = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!isFocused && !isPressed) return
        drawFocusFrame(ground, isPressed)
    }
}

/** White with a line of the page colour inside it, so it shows on dark, light and coloured alike. */
private fun DrawScope.drawFocusFrame(ground: Color, isPressed: Boolean) {
    val line = 3.dp.toPx()
    val radius = minOf(16.dp.toPx(), size.minDimension / 2)
    fun frame(inset: Float, color: Color) = drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
        cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
        style = Stroke(line),
    )
    drawRoundRect(Color.White.copy(alpha = if (isPressed) 0.28f else 0.1f), cornerRadius = CornerRadius(radius))
    frame(line / 2, Color.White)
    frame(line * 1.5f, ground)
}

/** The same frame for buttons that bring their own look and take no indication. */
@Composable
internal fun Modifier.televisionFrame(): Modifier {
    if (!LocalIsTelevision.current) return this
    val ground = MaterialTheme.colorScheme.background
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.hasFocus }
        .drawWithContent {
            drawContent()
            if (isFocused) drawFocusFrame(ground, isPressed = false)
        }
}

/** Text boxes keep the arrows for themselves; on a television up and down have to lead out again. */
@Composable
internal fun Modifier.remoteLeavesUpAndDown(): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
        true
    }
}

/** Whether a text box is being written in: on a television only after OK, so passing by opens no keyboard. */
internal class RemoteTyping(private val television: Boolean) {
    private var typing by mutableStateOf(false)

    val readOnly: Boolean get() = television && !typing

    fun modifier(): Modifier = if (!television) Modifier else Modifier
        .onFocusChanged { if (!it.hasFocus) typing = false }
        .onPreviewKeyEvent { event ->
            val pressed = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
            if (typing || !pressed) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyUp) typing = true
            true
        }
}

@Composable
internal fun rememberRemoteTyping(): RemoteTyping {
    val television = LocalIsTelevision.current
    return remember(television) { RemoteTyping(television) }
}

/** For areas that only a finger needs, such as the shade behind a panel: the remote passes them by. */
@Composable
internal fun Modifier.touchOnly(): Modifier =
    if (LocalIsTelevision.current) focusProperties { canFocus = false } else this

/** A page under a floating bar. The bar lies over the page, so "down" from it has to be told where to go. */
@Composable
internal fun Modifier.remotePage(page: FocusRequester): Modifier =
    if (LocalIsTelevision.current) focusRequester(page).focusGroup() else this

/** Another tab takes the focus away, and the menu's first button would get it: the remote goes into the new page instead. */
@Composable
internal fun RemoteEntersNewTab(tab: Enum<*>, page: FocusRequester) {
    if (!LocalIsTelevision.current) return
    var enteredTab by rememberSaveable { mutableStateOf(tab.name) }
    LaunchedEffect(tab) {
        if (enteredTab == tab.name) return@LaunchedEffect
        enteredTab = tab.name
        delay(200)
        runCatching { page.requestFocus() }
    }
}

@Composable
internal fun Modifier.remoteLeadsDownTo(page: FocusRequester): Modifier =
    if (LocalIsTelevision.current) focusProperties { down = page } else this

/**
 * The remote starts on this very button as soon as it can be pressed. [ready] is whether it can: it
 * asks until it has the remote, since something else on the page may have taken it first.
 */
@Composable
internal fun Modifier.remoteStartsOn(ready: Boolean = true): Modifier {
    if (!LocalIsTelevision.current) return this
    val requester = remember { FocusRequester() }
    var hasStarted by rememberSaveable { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(requester, ready) {
        if (!ready) return@LaunchedEffect
        if (hasStarted) {
            // Back from the film, or the button could not be pressed for a moment and lost the remote.
            delay(600)
            repeat(15) {
                if (isFocused) return@LaunchedEffect
                runCatching { requester.requestFocus() }
                delay(80)
            }
            return@LaunchedEffect
        }
        var held = 0
        var asked = 0
        while (held < 3 && asked < 50) {
            if (isFocused) {
                held++
            } else {
                held = 0
                asked++
                runCatching { requester.requestFocus() }
            }
            delay(80)
        }
        hasStarted = true
    }
    return onFocusChanged { isFocused = it.hasFocus }.focusRequester(requester)
}

/** The same for a page whose list comes in later or is come back to: only the first time, which [hasStarted] remembers. */
@Composable
internal fun Modifier.remoteStartsHereOnce(hasStarted: MutableState<Boolean>): Modifier {
    if (!LocalIsTelevision.current) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        if (hasStarted.value) return@LaunchedEffect
        delay(350)
        hasStarted.value = true
        runCatching { requester.requestFocus() }
    }
    return focusRequester(requester).focusGroup()
}

/** The cards that were opened, the last one last, so that coming back lands on the card and not on the menu. */
private object OpenedCards {
    private val ids = ArrayDeque<Int>()

    fun open(id: Int) {
        ids.remove(id)
        if (ids.size >= 20) ids.removeFirst()
        ids.addLast(id)
    }

    fun isOpen(id: Int): Boolean = id in ids

    fun close(id: Int) {
        while (ids.isNotEmpty() && ids.removeLast() != id) Unit
    }
}

/** For a card on a television: [onClick] with a note of the card, and the remote back on it when its page is back. */
@Composable
internal fun rememberRemoteReturn(onClick: () -> Unit): Pair<Modifier, () -> Unit> {
    val id = currentCompositeKeyHash
    val isReturning = remember(id) { OpenedCards.isOpen(id) }
    val click = { OpenedCards.open(id); onClick() }
    if (!isReturning) return Modifier to click
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        repeat(8) {
            delay(120)
            if (runCatching { requester.requestFocus() }.isSuccess) {
                OpenedCards.close(id)
                return@LaunchedEffect
            }
        }
    }
    return Modifier.focusRequester(requester) to click
}

/** A panel that opens over the page takes the remote with it, and keeps it until it closes. */
@Composable
internal fun Modifier.takesRemote(): Modifier {
    if (!LocalIsTelevision.current) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        delay(300)
        runCatching { requester.requestFocus() }
    }
    return focusRequester(requester)
        .focusProperties { onExit = { cancelFocusChange() } }
        .focusGroup()
}

/** A new page starts with nothing in focus; on a television something always has to be. */
@Composable
internal fun TelevisionFocusKeeper(content: @Composable () -> Unit) {
    if (!LocalIsTelevision.current) {
        content()
        return
    }
    val focusManager = LocalFocusManager.current
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(hasFocus) {
        while (!hasFocus) {
            delay(450)
            runCatching { focusManager.moveFocus(FocusDirection.Next) }
        }
    }
    Box(Modifier.fillMaxSize().onFocusChanged { hasFocus = it.hasFocus }) { content() }
}
