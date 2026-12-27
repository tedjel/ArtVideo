package com.artvideo.tv.data

import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.LruCache
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val videoExtensions = setOf("mp4", "m4v", "mkv", "mov", "webm", "ts")
private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")

fun mediaKindOf(fileName: String): MediaKind? =
    when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        in videoExtensions -> MediaKind.VIDEO
        in imageExtensions -> MediaKind.IMAGE
        else -> null
    }

/** Reads size, length and codec from a file. Slow on USB, so results are cached. */
object MediaInspector {
    private val cache = LruCache<String, MediaDetails>(300)

    suspend fun inspect(file: File, kind: MediaKind): MediaDetails = withContext(Dispatchers.IO) {
        val key = "${file.path}:${file.lastModified()}"
        cache[key] ?: read(file, kind).also { cache.put(key, it) }
    }

    private fun read(file: File, kind: MediaKind): MediaDetails =
        if (kind == MediaKind.IMAGE) readImage(file) else readVideo(file)

    private fun readImage(file: File): MediaDetails {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        return MediaDetails(
            width = options.outWidth.takeIf { it > 0 },
            height = options.outHeight.takeIf { it > 0 },
        )
    }

    private fun readVideo(file: File): MediaDetails {
        var details = MediaDetails()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
            val sideways = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) in setOf(90L, 270L)
            val w = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()
            val h = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
            details = details.copy(
                width = if (sideways) h else w,
                height = if (sideways) w else h,
                durationMs = number(MediaMetadataRetriever.METADATA_KEY_DURATION),
            )
        } catch (_: Exception) {
            // Not every container can be read; the file is still listed by name.
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val mime = (0 until extractor.trackCount)
                .mapNotNull { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME) }
                .firstOrNull { it.startsWith("video/") }
            details = details.copy(codec = codecName(mime))
        } catch (_: Exception) {
            // Same as above.
        } finally {
            extractor.release()
        }
        return details
    }
}
