package com.artvideo.tv.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artvideo.tv.data.Artwork
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.formatDuration
import java.io.File

private enum class TileDialog { MENU, RENAME, DELETE }

@Composable
fun LibraryScreen(
    artworks: List<Artwork>,
    fileOf: (Artwork) -> File,
    freeSpace: String,
    initialFocus: String?,
    onTab: (Tab) -> Unit,
    onOpen: (Artwork) -> Unit,
    onPlayAll: () -> Unit,
    onRename: (Artwork, String) -> Unit,
    onDelete: (Artwork) -> Unit,
) {
    var dialog by remember { mutableStateOf<Pair<TileDialog, Artwork>?>(null) }
    var focusedId by remember { mutableStateOf(initialFocus) }
    // Bumped to move focus back to the tile `focusedId` names.
    var refocus by remember { mutableStateOf(0) }
    val target = remember { FocusRequester() }
    val tab = remember { FocusRequester() }
    val grid = rememberLazyGridState()
    val targetIndex = artworks.indexOfFirst { it.id == focusedId }.coerceAtLeast(0)

    LaunchedEffect(refocus, artworks.isEmpty()) {
        if (artworks.isEmpty()) {
            tab.focusWhenReady()
        } else {
            if (grid.layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) grid.scrollToItem(targetIndex)
            target.focusWhenReady()
        }
    }

    fun close() {
        dialog = null
        refocus++
    }

    Box(Modifier.fillMaxSize()) {
        TopBar(Tab.LIBRARY, freeSpace, onTab, Modifier.focusRequester(tab))
        if (artworks.isEmpty()) {
            EmptyMessage("Library", "Nothing here yet. Plug in a USB drive and open the USB drive tab to copy artwork to this TV.")
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 96.dp, top = 186.dp, end = 96.dp).height(68.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label("Library", size = 52, weight = FontWeight.SemiBold, lineHeight = 1.1f)
                Spacer(Modifier.weight(1f))
                TvButton("Play all as slideshow", onPlayAll, horizontal = 32.dp, vertical = 16.dp)
            }
            TileGrid(grid) {
                items(artworks, key = { it.id }) { artwork ->
                    Tile(
                        artwork = artwork,
                        file = fileOf(artwork),
                        onFocus = { focusedId = artwork.id },
                        onClick = { onOpen(artwork) },
                        onLongClick = { dialog = TileDialog.MENU to artwork },
                        modifier = if (artworks.getOrNull(targetIndex)?.id == artwork.id) {
                            Modifier.focusRequester(target)
                        } else {
                            Modifier
                        },
                    )
                }
            }
            Label(
                "Hold OK on an artwork to rename it, delete it or set how it is shown",
                Modifier.align(Alignment.BottomStart).padding(start = 96.dp, bottom = 28.dp),
                size = 26,
                color = Palette.Muted,
            )
        }

        dialog?.let { (kind, artwork) ->
            BackHandler { close() }
            when (kind) {
                TileDialog.MENU -> Overlay(artwork.title) {
                    TvButton("Set how it is shown", { onOpen(artwork) }, rememberInitialFocus().fillMaxWidth())
                    TvButton("Rename", { dialog = TileDialog.RENAME to artwork }, Modifier.fillMaxWidth())
                    TvButton("Delete", { dialog = TileDialog.DELETE to artwork }, Modifier.fillMaxWidth())
                }

                TileDialog.RENAME -> RenameOverlay(artwork.title, ::close) {
                    onRename(artwork, it)
                    close()
                }

                TileDialog.DELETE -> Overlay("Delete ${artwork.title}?") {
                    Label("It will be removed from this TV. Copies on a USB drive are not affected.", color = Palette.Muted, maxLines = 3)
                    TvButton("Keep it", ::close, rememberInitialFocus().fillMaxWidth())
                    TvButton(
                        "Delete",
                        {
                            val index = artworks.indexOf(artwork)
                            focusedId = (artworks.getOrNull(index + 1) ?: artworks.getOrNull(index - 1))?.id
                            onDelete(artwork)
                            close()
                        },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Room around the tiles for the focus outline, which the grid would otherwise cut off. */
private val GridMargin = 20.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TileGrid(
    state: LazyGridState,
    content: LazyGridScope.() -> Unit,
) {
    val margin = with(LocalDensity.current) { GridMargin.toPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides remember(margin) { MarginSpec(margin) }) {
        LazyVerticalGrid(
            GridCells.Fixed(4),
            Modifier
                .offset(96.dp - GridMargin, 306.dp - GridMargin)
                .size(1728.dp + GridMargin * 2, 720.dp)
                .focusRestorer(),
            state = state,
            contentPadding = PaddingValues(GridMargin),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalArrangement = Arrangement.spacedBy(44.dp),
            content = content,
        )
    }
}

/** Scrolls just far enough to show the focused tile with [margin] to spare. */
@OptIn(ExperimentalFoundationApi::class)
private class MarginSpec(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < margin -> offset - margin
        offset + size > containerSize - margin -> offset + size - containerSize + margin
        else -> 0f
    }
}

@Composable
private fun Tile(
    artwork: Artwork,
    file: File,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier.remoteClickable(
            onFocus = {
                focused = it
                if (it) onFocus()
            },
            onLongClick = onLongClick,
            onClick = onClick,
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .focusRing(focused, color = Palette.Text, thickness = 5.dp, offset = 10.dp)
                .fillMaxWidth()
                .height(229.dp)
                .background(Palette.Surface),
        )
        Column {
            Label(artwork.title, weight = FontWeight.SemiBold)
            Label(describe(artwork), size = 26, color = Palette.Muted)
        }
    }
}

private fun describe(artwork: Artwork): String = when (artwork.kind) {
    MediaKind.IMAGE -> "Image"
    MediaKind.VIDEO -> artwork.durationMs?.let { "Video, ${formatDuration(it)}" } ?: "Video"
}

@Composable
private fun RenameOverlay(title: String, onCancel: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(title, TextRange(title.length))) }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun save() = if (value.text.isBlank()) onCancel() else onSave(value.text)

    Overlay("Rename") {
        BasicTextField(
            value,
            { value = it },
            rememberInitialFocus()
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                // Text fields keep up and down for the cursor with some remotes, which would trap focus.
                .onPreviewKeyEvent { event ->
                    val key = event.nativeKeyEvent
                    val down = key.action == AndroidKeyEvent.ACTION_DOWN
                    when {
                        key.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (down) focusManager.moveFocus(FocusDirection.Down)
                            true
                        }
                        key.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER -> {
                            if (down) keyboard?.show()
                            true
                        }
                        else -> false
                    }
                }
                .focusRing(focused, radius = 12.dp)
                .background(Palette.Surface, RoundedCornerShape(12.dp))
                .padding(28.dp, 20.dp),
            textStyle = textStyle(),
            cursorBrush = SolidColor(Palette.Text),
            singleLine = true,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
        TvButton(
            "Save",
            { save() },
            Modifier.fillMaxWidth(),
            background = Palette.Accent,
            color = Palette.OnAccent,
            weight = FontWeight.SemiBold,
        )
        TvButton("Cancel", onCancel, Modifier.fillMaxWidth())
    }
}
