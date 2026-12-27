package com.artvideo.tv.data

import java.io.File
import kotlinx.serialization.Serializable

@Serializable
enum class MediaKind { VIDEO, IMAGE }

/** One artwork stored on the TV. [fileName] is relative to the library's artwork folder. */
@Serializable
data class Artwork(
    val id: String,
    val title: String,
    val fileName: String,
    val kind: MediaKind,
    val durationMs: Long? = null,
)

/** How one artwork is shown. Each value is an index into the matching list in [ArtSettings]. */
@Serializable
data class DisplaySettings(
    val brightness: Int = 2,
    val warmth: Int = 1,
    val mat: Int = 2,
    val matColour: Int = 0,
)

@Serializable
data class LibraryData(
    val artworks: List<Artwork> = emptyList(),
    val display: Map<String, DisplaySettings> = emptyMap(),
    /** Index into [ArtSettings.turnOffAfter]; applies to every artwork. */
    val turnOffAfter: Int = 1,
    val lastShownId: String? = null,
)

/** Something that can be put on screen, from the library or straight from a USB drive. */
data class PlayItem(
    val key: String,
    val title: String,
    val file: File,
    val kind: MediaKind,
)

data class MediaDetails(
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val codec: String? = null,
)

sealed interface UsbEntry {
    val file: File
    val name: String

    data class Folder(
        override val file: File,
        override val name: String,
        val itemCount: Int?,
    ) : UsbEntry

    data class Media(
        override val file: File,
        override val name: String,
        val kind: MediaKind,
        val sizeBytes: Long,
    ) : UsbEntry
}

sealed interface CopyState {
    data class Running(
        val name: String,
        val copiedBytes: Long,
        val totalBytes: Long,
        val secondsLeft: Long?,
    ) : CopyState {
        val fraction: Float
            get() = if (totalBytes <= 0) 0f else (copiedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
    }

    data class Finished(val message: String) : CopyState
}
