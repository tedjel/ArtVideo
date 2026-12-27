package com.artvideo.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.artvideo.tv.UsbUiState
import com.artvideo.tv.data.CopyState
import com.artvideo.tv.data.MediaDetails
import com.artvideo.tv.data.MediaInspector
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.UsbEntry
import com.artvideo.tv.data.formatBytes
import com.artvideo.tv.data.formatDuration
import com.artvideo.tv.data.formatTimeLeft
import java.io.File
import java.util.Locale

@Composable
fun UsbScreen(
    state: UsbUiState,
    copy: CopyState?,
    freeSpace: String,
    onTab: (Tab) -> Unit,
    onAllowAccess: () -> Unit,
    onOpenFolder: (UsbEntry.Folder) -> Unit,
    onToggle: (UsbEntry.Media) -> Unit,
    onToggleAll: () -> Unit,
    onPlay: (UsbEntry.Media) -> Unit,
    onCopy: (List<UsbEntry.Media>) -> Unit,
    onCancelCopy: () -> Unit,
    inspect: suspend (File, MediaKind) -> MediaDetails = MediaInspector::inspect,
) {
    val tab = remember { FocusRequester() }
    val hasRows = state.entries.isNotEmpty()

    // With rows, the list takes focus itself.
    LaunchedEffect(hasRows, state.loading, state.hasPermission) {
        if (!hasRows && !state.loading && state.hasPermission) tab.focusWhenReady()
    }

    Box(Modifier.fillMaxSize()) {
        TopBar(Tab.USB, freeSpace, onTab, Modifier.focusRequester(tab))
        when {
            state.loading -> {}

            !state.hasPermission -> EmptyMessage(
                "USB drive",
                "ArtVideo needs your permission to look at the photos and videos on a USB drive.",
            ) { TvButton("Allow access", onAllowAccess, rememberInitialFocus()) }

            state.driveCount == 0 -> EmptyMessage("USB drive", "Plug a USB drive into the TV and it will show up here.")

            else -> {
                Column(Modifier.padding(start = 96.dp, top = 186.dp).width(1080.dp)) {
                    Label(state.drive?.name ?: "USB drives", size = 52, weight = FontWeight.SemiBold, lineHeight = 1.1f)
                    Label(
                        when {
                            state.drive == null -> "${state.driveCount} drives plugged in"
                            else -> state.path ?: "Everything on this drive"
                        },
                        Modifier.padding(top = 8.dp),
                        color = Palette.Muted,
                    )
                }
                if (hasRows) {
                    Browser(state, copy, onOpenFolder, onToggle, onToggleAll, onPlay, onCopy, inspect)
                } else {
                    Label("No artwork in this folder", Modifier.offset(96.dp, 332.dp), color = Palette.Muted)
                }
            }
        }
        CopyBar(copy, onCancelCopy)
    }
}

@Composable
private fun Browser(
    state: UsbUiState,
    copy: CopyState?,
    onOpenFolder: (UsbEntry.Folder) -> Unit,
    onToggle: (UsbEntry.Media) -> Unit,
    onToggleAll: () -> Unit,
    onPlay: (UsbEntry.Media) -> Unit,
    onCopy: (List<UsbEntry.Media>) -> Unit,
    inspect: suspend (File, MediaKind) -> MediaDetails,
) {
    val media = state.entries.filterIsInstance<UsbEntry.Media>()
    var previewFile by remember(state.folder) { mutableStateOf(state.focus) }
    val preview = media.find { it.file == previewFile } ?: media.firstOrNull()

    val list = rememberLazyListState()
    val target = remember { FocusRequester() }
    val targetIndex = state.entries.indexOfFirst { it.file == state.focus }.coerceAtLeast(0)
    LaunchedEffect(state.folder) {
        list.scrollToItem((targetIndex - 2).coerceAtLeast(0))
        target.focusWhenReady()
    }

    LazyColumn(
        Modifier.offset(82.dp, 318.dp).size(1080.dp, 630.dp).focusRestorer(),
        state = list,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(state.entries, key = { it.file.path }) { entry ->
            val requester = if (state.entries.getOrNull(targetIndex) == entry) Modifier.focusRequester(target) else Modifier
            when (entry) {
                is UsbEntry.Folder -> FolderRow(entry, requester) { onOpenFolder(entry) }
                is UsbEntry.Media -> MediaRow(
                    entry,
                    details = rememberDetails(entry, inspect),
                    isSelected = entry.file in state.selected,
                    isPreviewed = entry == preview,
                    onFocus = { previewFile = entry.file },
                    onClick = { onToggle(entry) },
                    modifier = requester,
                )
            }
        }
    }

    if (preview != null) {
        Column(
            Modifier.offset(1240.dp, 186.dp).width(584.dp).focusGroup(),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Thumbnail(preview.file, Modifier.fillMaxWidth().height(329.dp))
            Column {
                Label(preview.name, size = 34, weight = FontWeight.SemiBold)
                Label(describe(preview, rememberDetails(preview, inspect)), color = Palette.Muted)
            }
            TvButton(
                "Play from USB",
                { onPlay(preview) },
                Modifier.fillMaxWidth(),
                background = Palette.Accent,
                color = Palette.OnAccent,
                weight = FontWeight.SemiBold,
            )
            val copying = copy is CopyState.Running
            val chosen = state.selected.values.toList().ifEmpty { listOf(preview) }
            val size = formatBytes(chosen.sumOf { it.sizeBytes })
            TvButton(
                when {
                    copying -> "Copying to TV…"
                    state.selected.isEmpty() -> "Copy this to TV ($size)"
                    else -> "Copy ${chosen.size} selected to TV ($size)"
                },
                { if (!copying) onCopy(chosen) },
                Modifier.fillMaxWidth(),
            )
            TvButton(
                if (media.all { it.file in state.selected }) "Clear selection here" else "Select everything here",
                onToggleAll,
                Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun rememberDetails(
    media: UsbEntry.Media,
    inspect: suspend (File, MediaKind) -> MediaDetails,
): MediaDetails? =
    produceState<MediaDetails?>(null, media) {
        value = null
        value = inspect(media.file, media.kind)
    }.value

private fun codecOf(media: UsbEntry.Media, details: MediaDetails?): String = when (media.kind) {
    MediaKind.IMAGE -> "Image"
    // Until the codec is known, or if it can't be read, the file type is the next best thing.
    MediaKind.VIDEO -> details?.codec ?: media.name.substringAfterLast('.').uppercase(Locale.ROOT)
}

private fun describe(media: UsbEntry.Media, details: MediaDetails?): String = listOfNotNull(
    details?.width?.let { w -> details.height?.let { h -> "$w × $h" } },
    details?.durationMs?.let(::formatDuration),
    codecOf(media, details),
).joinToString(", ")

@Composable
private fun FolderRow(folder: UsbEntry.Folder, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val foreground = if (focused) Palette.Background else Palette.Text
    EntryRow(
        name = folder.name,
        info = folder.itemCount?.let { if (it == 1) "1 item" else "$it items" }.orEmpty(),
        focused = focused,
        background = if (focused) Palette.Text else Color.Transparent,
        modifier = modifier.remoteClickable(onFocus = { focused = it }, onClick = onClick),
        picture = {
            Box(
                Modifier.size(128.dp, 72.dp).background(if (focused) Color.Transparent else Palette.Surface),
                Alignment.Center,
            ) { FolderIcon(foreground) }
        },
    )
}

@Composable
private fun MediaRow(
    media: UsbEntry.Media,
    details: MediaDetails?,
    isSelected: Boolean,
    isPreviewed: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    EntryRow(
        name = media.name,
        info = "${codecOf(media, details)}, ${formatBytes(media.sizeBytes)}",
        focused = focused,
        background = when {
            focused -> Palette.Text
            // Focus is on the preview's buttons, or on a folder: show which file they act on.
            isPreviewed -> Palette.Surface
            else -> Color.Transparent
        },
        modifier = modifier
            .remoteClickable(
                onFocus = {
                    focused = it
                    if (it) onFocus()
                },
                onClick = onClick,
            )
            .semantics { selected = isSelected },
        picture = { Thumbnail(media.file, Modifier.size(128.dp, 72.dp)) },
        mark = { if (isSelected) CheckIcon() },
    )
}

@Composable
private fun EntryRow(
    name: String,
    info: String,
    focused: Boolean,
    background: Color,
    modifier: Modifier,
    picture: @Composable () -> Unit,
    mark: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().background(background).padding(14.dp, 14.dp, 24.dp, 14.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        picture()
        Label(
            name,
            Modifier.weight(1f),
            weight = FontWeight.Medium,
            color = if (focused) Palette.Background else Palette.Text,
        )
        Label(info, size = 26, color = if (focused) Palette.MutedOnLight else Palette.Muted)
        Box(Modifier.size(34.dp)) { mark() }
    }
}

@Composable
private fun Thumbnail(file: File, modifier: Modifier) {
    AsyncImage(file, null, modifier.background(Palette.Surface), contentScale = ContentScale.Crop)
}

@Composable
private fun FolderIcon(color: Color) {
    Canvas(Modifier.size(44.dp, 36.dp)) {
        scale(size.width / 44f, Offset.Zero) {
            val path = Path().apply {
                moveTo(2f, 4f)
                lineTo(16f, 4f)
                lineTo(21f, 10f)
                lineTo(42f, 10f)
                lineTo(42f, 34f)
                lineTo(2f, 34f)
                close()
            }
            drawPath(path, color, style = Stroke(3f, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun CheckIcon() {
    Canvas(Modifier.size(34.dp)) {
        scale(size.width / 34f, Offset.Zero) {
            drawCircle(Palette.Selected, 16f, Offset(17f, 17f))
            val tick = Path().apply {
                moveTo(9f, 17f)
                lineTo(15f, 23f)
                lineTo(25f, 11f)
            }
            drawPath(tick, Color.White, style = Stroke(3.5f))
        }
    }
}

@Composable
private fun BoxScope.CopyBar(copy: CopyState?, onCancel: () -> Unit) {
    if (copy == null) return
    Row(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(start = 96.dp, end = 96.dp, bottom = 54.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (copy) {
            is CopyState.Finished -> Label(copy.message)
            is CopyState.Running -> {
                Label("Copying ${copy.name}", Modifier.widthIn(max = 760.dp))
                Box(Modifier.weight(1f).height(8.dp).background(Palette.Surface, RoundedCornerShape(4.dp))) {
                    Box(
                        Modifier
                            .fillMaxWidth(copy.fraction)
                            .fillMaxHeight()
                            .background(Palette.Accent, RoundedCornerShape(4.dp)),
                    )
                }
                val percent = "${(copy.fraction * 100).toInt()}%"
                Label(copy.secondsLeft?.let { "$percent, ${formatTimeLeft(it)}" } ?: percent, color = Palette.Muted)
                TvButton("Cancel", onCancel, horizontal = 26.dp, vertical = 12.dp)
            }
        }
    }
}
