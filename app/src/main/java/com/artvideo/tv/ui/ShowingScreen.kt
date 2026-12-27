package com.artvideo.tv.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artvideo.tv.data.ArtControl
import com.artvideo.tv.data.ArtSettings
import com.artvideo.tv.data.DisplaySettings
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.PlayItem
import kotlinx.coroutines.delay

/** How long the settings stay up after the last button press. */
private const val PANEL_MS = 10_000L

/** How long a slideshow stays on an image. Videos play to their end. */
private const val SLIDE_MS = 60_000L

/** How long a slideshow stays on something that can't be played. */
private const val PROBLEM_MS = 5_000L

/** Artwork filling the TV, with its settings along the bottom until they are left alone. */
@Composable
fun ShowingScreen(
    items: List<PlayItem>,
    cameFrom: Tab,
    turnOffAfter: Int,
    displayFor: (PlayItem) -> DisplaySettings,
    onChange: (PlayItem, ArtControl, Int) -> Unit,
    onShown: (PlayItem) -> Unit,
    onExit: () -> Unit,
) {
    var index by remember(items) { mutableIntStateOf(0) }
    val item = items[index]
    val display = displayFor(item)
    val slideshow = items.size > 1

    var selected by remember { mutableStateOf(ArtControl.MAT) }
    var panelVisible by remember { mutableStateOf(true) }
    var off by remember { mutableStateOf(false) }
    var presses by remember { mutableIntStateOf(0) }
    var problem by remember(item) { mutableStateOf<String?>(null) }

    fun next() {
        index = (index + 1) % items.size
    }

    LaunchedEffect(item) { onShown(item) }
    LaunchedEffect(presses, panelVisible) {
        if (panelVisible) {
            delay(PANEL_MS)
            panelVisible = false
        }
    }
    LaunchedEffect(presses, turnOffAfter, off) {
        val millis = ArtSettings.turnOffAfter[turnOffAfter].millis
        if (millis != null && !off) {
            delay(millis)
            off = true
        }
    }
    LaunchedEffect(item, problem, off) {
        if (slideshow && !off && (item.kind == MediaKind.IMAGE || problem != null)) {
            delay(if (problem != null) PROBLEM_MS else SLIDE_MS)
            next()
        }
    }

    // Once "turned off" the screen is black, and the TV is free to go to sleep by itself.
    val view = LocalView.current
    DisposableEffect(off) {
        view.keepScreenOn = !off
        onDispose { view.keepScreenOn = false }
    }

    fun wake() {
        presses++
        off = false
        panelVisible = true
    }
    BackHandler { if (off) wake() else onExit() }

    fun onKey(code: Int): Boolean {
        val direction = when (code) {
            AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
            AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN -> true
            else -> false
        }
        if (!direction && !isOk(code)) return false
        // The first press only brings the settings back; it never changes something unseen.
        if (off || !panelVisible) {
            wake()
            return true
        }
        presses++
        val value = selected.read(display, turnOffAfter)
        when (code) {
            AndroidKeyEvent.KEYCODE_DPAD_LEFT ->
                selected = ArtControl.entries[(selected.ordinal - 1).coerceAtLeast(0)]
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT ->
                selected = ArtControl.entries[(selected.ordinal + 1).coerceAtMost(ArtControl.entries.lastIndex)]
            AndroidKeyEvent.KEYCODE_DPAD_UP -> onChange(item, selected, selected.step(value, up = true))
            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> onChange(item, selected, selected.step(value, up = false))
            else -> onChange(item, selected, selected.cycle(value))
        }
        return true
    }

    Box(
        rememberInitialFocus()
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                if (key.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                // Holding OK shouldn't race through the choices.
                if (isOk(key.keyCode) && key.repeatCount > 0) true else onKey(key.keyCode)
            }
            .focusable()
            .pointerInput(Unit) { detectTapGestures { wake() } },
    ) {
        if (off) return@Box

        Artwork(
            item = item,
            display = display,
            loop = !slideshow,
            onEnded = { if (slideshow) next() },
            onProblem = { problem = it },
        )
        problem?.let {
            Label(it, Modifier.align(Alignment.Center).padding(horizontal = 200.dp), size = 36, maxLines = 3)
        }
        if (panelVisible) {
            SettingsPanel(
                title = item.title,
                subtitle = when {
                    slideshow -> "${kindLabel(item)}, ${index + 1} of ${items.size}"
                    item.kind == MediaKind.VIDEO -> "Video, looping"
                    else -> "Image"
                },
                backLabel = if (cameFrom == Tab.USB) "Back to USB drive" else "Back to library",
                selected = selected,
                valueOf = { it.options[it.read(display, turnOffAfter)] },
                onControl = { control ->
                    presses++
                    selected = control
                    onChange(item, control, control.cycle(control.read(display, turnOffAfter)))
                },
                onBack = onExit,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}

private fun kindLabel(item: PlayItem) = if (item.kind == MediaKind.VIDEO) "Video" else "Image"

@Composable
private fun Artwork(
    item: PlayItem,
    display: DisplaySettings,
    loop: Boolean,
    onEnded: () -> Unit,
    onProblem: (String) -> Unit,
) {
    val mat = ArtSettings.mat[ArtControl.MAT.read(display, 0)].width.dp
    val matColour = Color(ArtSettings.matColour[ArtControl.MAT_COLOUR.read(display, 0)].argb)
    val tint = ArtSettings.warmth[ArtControl.WARMTH.read(display, 0)].tint
    val dim = ArtSettings.brightness[ArtControl.BRIGHTNESS.read(display, 0)].dim

    Box(Modifier.fillMaxSize().background(matColour)) {
        val frame = Modifier
            .padding(mat)
            .fillMaxSize()
            .drawBehind {
                // The soft edge where the mat meets the artwork.
                if (mat > 0.dp) {
                    val edge = 3.dp.toPx()
                    drawRect(
                        Color.Black.copy(alpha = .18f),
                        Offset(-edge, -edge),
                        Size(size.width + edge * 2, size.height + edge * 2),
                    )
                }
            }
            .clipToBounds()
        when (item.kind) {
            MediaKind.IMAGE -> AsyncImage(
                model = item.file,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onError = { onProblem("This TV can't show ${item.title}") },
                modifier = frame,
            )
            MediaKind.VIDEO -> VideoArt(item, loop, onEnded, onProblem, frame)
        }
        Box(Modifier.fillMaxSize().background(Color(0xFFFF8A1E).copy(alpha = tint)))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
}

@Composable
private fun SettingsPanel(
    title: String,
    subtitle: String,
    backLabel: String,
    selected: ArtControl,
    valueOf: (ArtControl) -> String,
    onControl: (ArtControl) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Palette.Background.copy(alpha = .94f))
            .padding(start = 96.dp, top = 34.dp, end = 96.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(Modifier.alignByBaseline().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                // A long title is cut short so that what follows it still fits.
                Label(title, Modifier.alignByBaseline().weight(1f, fill = false), size = 36, weight = FontWeight.SemiBold)
                Label(subtitle, Modifier.alignByBaseline(), color = Palette.Muted)
            }
            // The remote's Back button does this; the label is also there for a mouse or touch.
            Label(backLabel, Modifier.alignByBaseline().tappable(onBack), color = Palette.Muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ArtControl.entries.forEach { control ->
                val current = control == selected
                val foreground = if (current) Palette.Background else Palette.Text
                Column(
                    Modifier
                        .weight(1f)
                        .tappable { onControl(control) }
                        .semantics { this.selected = current }
                        .background(if (current) Palette.Text else Palette.Surface, RoundedCornerShape(12.dp))
                        .padding(26.dp, 22.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Label(control.label, size = 26, color = foreground)
                    Label(valueOf(control), size = 32, weight = FontWeight.SemiBold, color = foreground)
                }
            }
        }
        Label(
            "Left and right choose a setting, up and down change it. The artwork behind updates as you go.",
            size = 26,
            color = Palette.Muted,
        )
    }
}

/** For a mouse, touch or a screen reader. The remote is handled by the whole screen instead. */
@Composable
private fun Modifier.tappable(action: () -> Unit): Modifier {
    val current by rememberUpdatedState(action)
    return pointerInput(Unit) { detectTapGestures { current() } }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            onClick { current(); true }
        }
}
