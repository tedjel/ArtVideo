package com.artvideo.tv.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Tab(val label: String) { LIBRARY("Library"), USB("USB drive"), ART_SETTINGS("Art settings") }

fun isOk(keyCode: Int) = keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
    keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
    keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER ||
    keyCode == AndroidKeyEvent.KEYCODE_BUTTON_A

/**
 * Focus and OK for the remote. A press acts when OK is let go, and only if it also went down here,
 * so holding OK can open a menu without the release then choosing the menu's first item.
 */
@Composable
fun Modifier.remoteClickable(
    onFocus: (Boolean) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val currentClick by rememberUpdatedState(onClick)
    val currentLongClick by rememberUpdatedState(onLongClick)
    var pressed by remember { mutableStateOf(false) }
    return this
        .onFocusChanged {
            if (!it.isFocused) pressed = false
            onFocus(it.isFocused)
        }
        .onKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (!isOk(key.keyCode)) return@onKeyEvent false
            when (key.action) {
                AndroidKeyEvent.ACTION_DOWN -> {
                    val longClick = currentLongClick
                    if (key.repeatCount == 0) {
                        pressed = true
                    } else if (pressed && longClick != null && key.eventTime - key.downTime >= LONG_PRESS_MS) {
                        pressed = false
                        longClick()
                    }
                }

                AndroidKeyEvent.ACTION_UP -> if (pressed) {
                    pressed = false
                    if (!key.isCanceled) currentClick()
                }
            }
            true
        }
        .focusable()
        .pointerInput(onLongClick != null) {
            detectTapGestures(
                onLongPress = currentLongClick?.let { { _ -> currentLongClick?.invoke() } },
                onTap = { currentClick() },
            )
        }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            onClick { currentClick(); true }
            if (onLongClick != null) onLongClick { currentLongClick?.invoke(); true }
        }
}

private const val LONG_PRESS_MS = 500L

/** An outline outside the element, like CSS `outline`. It takes up no space in the layout. */
fun Modifier.focusRing(
    visible: Boolean,
    color: Color = Palette.Focus,
    thickness: Dp = 4.dp,
    offset: Dp = 6.dp,
    radius: Dp = 0.dp,
): Modifier = drawWithContent {
    drawContent()
    if (visible) {
        val out = (offset + thickness / 2).toPx()
        val corner = if (radius > 0.dp) radius.toPx() + out else 0f
        drawRoundRect(
            color = color,
            topLeft = Offset(-out, -out),
            size = Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = CornerRadius(corner),
            style = Stroke(thickness.toPx()),
        )
    }
}

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Palette.Surface,
    color: Color = Palette.Text,
    weight: FontWeight = FontWeight.Normal,
    horizontal: Dp = 28.dp,
    vertical: Dp = 20.dp,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .focusRing(focused, radius = 12.dp)
            .remoteClickable(onFocus = { focused = it }, onClick = onClick)
            .background(background, RoundedCornerShape(12.dp))
            .padding(horizontal, vertical),
    ) {
        Label(text, weight = weight, color = color)
    }
}

@Composable
fun TopBar(current: Tab, freeSpace: String, onTab: (Tab) -> Unit, currentTabModifier: Modifier = Modifier) {
    Row(
        Modifier.fillMaxWidth().padding(start = 96.dp, top = 54.dp, end = 96.dp).focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label("ArtVideo", Modifier.padding(end = 36.dp), size = 36, weight = FontWeight.SemiBold)
        Tab.entries.forEach { tab ->
            val isCurrent = tab == current
            var focused by remember { mutableStateOf(false) }
            val pill = RoundedCornerShape(40.dp)
            Box(
                (if (isCurrent) currentTabModifier else Modifier)
                    .focusRing(focused, radius = 32.dp)
                    .remoteClickable(onFocus = { focused = it }) { onTab(tab) }
                    .semantics { selected = isCurrent }
                    .background(if (isCurrent) Palette.Text else Color.Transparent, pill)
                    .padding(30.dp, 14.dp),
            ) {
                Label(
                    tab.label,
                    weight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrent) Palette.Background else Palette.Muted,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Label(freeSpace, color = Palette.Muted)
    }
}

/** A panel over the current screen that keeps focus inside it until it is closed. */
@Composable
fun Overlay(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = .6f))
            .pointerInput(Unit) { detectTapGestures { } },
        Alignment.Center,
    ) {
        Column(
            Modifier
                .width(760.dp)
                .background(Palette.Background, RoundedCornerShape(12.dp))
                .padding(48.dp)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Label(title, size = 36, weight = FontWeight.SemiBold, maxLines = 2)
            content()
        }
    }
}

/** What a tab shows when it has nothing to list. */
@Composable
fun EmptyMessage(title: String, message: String, action: @Composable () -> Unit = {}) {
    Column(
        Modifier.padding(start = 96.dp, top = 186.dp).width(1080.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Label(title, size = 52, weight = FontWeight.SemiBold, lineHeight = 1.1f)
        Label(message, color = Palette.Muted, maxLines = 4)
        action()
    }
}

@Composable
fun ArtSettingsEmptyScreen(freeSpace: String, onTab: (Tab) -> Unit) {
    val tab = rememberInitialFocus()
    Box(Modifier.fillMaxSize()) {
        TopBar(Tab.ART_SETTINGS, freeSpace, onTab, tab)
        EmptyMessage("Art settings", "Copy an artwork from a USB drive first, then set how it is shown here.")
    }
}
