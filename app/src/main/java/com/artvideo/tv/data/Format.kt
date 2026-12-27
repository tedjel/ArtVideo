package com.artvideo.tv.data

import java.util.Locale

/** Drive makers' units (1 GB = 1,000,000,000 bytes), as printed on the drive itself. */
fun formatBytes(bytes: Long): String {
    val mb = bytes / 1e6
    val gb = bytes / 1e9
    return when {
        gb >= 9.95 -> String.format(Locale.ROOT, "%.0f GB", gb)
        mb >= 999.5 -> String.format(Locale.ROOT, "%.1f GB", gb)
        mb >= 0.5 -> String.format(Locale.ROOT, "%.0f MB", mb)
        else -> "${(bytes + 999) / 1000} KB"
    }
}

fun formatDuration(millis: Long): String {
    val total = (millis + 500) / 1000
    val h = total / 3600
    val m = total / 60 % 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.ROOT, "%d:%02d", m, s)
    }
}

fun formatTimeLeft(seconds: Long): String {
    fun plural(n: Long, unit: String) = "$n $unit${if (n == 1L) "" else "s"} left"
    return when {
        seconds < 60 -> plural(seconds.coerceAtLeast(1), "second")
        seconds < 3600 -> plural((seconds + 59) / 60, "minute")
        else -> plural((seconds + 3599) / 3600, "hour")
    }
}

/** "evening-tide_4k.mkv" becomes "Evening tide 4k". */
fun titleFromFileName(name: String): String =
    name.substringBeforeLast('.')
        .replace(Regex("[-_\\s]+"), " ")
        .trim()
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
        .ifEmpty { name }

fun codecName(mime: String?): String? = when (mime) {
    null -> null
    "video/hevc" -> "HEVC"
    "video/avc" -> "H.264"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/av01" -> "AV1"
    "video/dolby-vision" -> "Dolby Vision"
    "video/mp4v-es" -> "MPEG-4"
    "video/mpeg2" -> "MPEG-2"
    "video/prores" -> "ProRes"
    else -> mime.substringAfter('/').uppercase(Locale.ROOT)
}
