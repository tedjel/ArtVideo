package com.artvideo.tv

import com.artvideo.tv.data.ArtControl
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.codecName
import com.artvideo.tv.data.formatBytes
import com.artvideo.tv.data.formatDuration
import com.artvideo.tv.data.formatTimeLeft
import com.artvideo.tv.data.mediaKindOf
import com.artvideo.tv.data.titleFromFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {
    @Test
    fun bytes() {
        assertEquals("412 MB", formatBytes(412_000_000))
        assertEquals("1.8 GB", formatBytes(1_800_000_000))
        assertEquals("8.0 GB", formatBytes(8_000_000_000))
        assertEquals("41 GB", formatBytes(41_200_000_000))
        assertEquals("1.0 GB", formatBytes(999_900_000))
        assertEquals("10 GB", formatBytes(9_980_000_000))
        assertEquals("58 KB", formatBytes(57_300))
        assertEquals("0 KB", formatBytes(0))
    }

    @Test
    fun durations() {
        assertEquals("0:24", formatDuration(24_000))
        assertEquals("2:05", formatDuration(125_000))
        assertEquals("1:01:01", formatDuration(3_661_000))
        assertEquals("1 second left", formatTimeLeft(0))
        assertEquals("14 seconds left", formatTimeLeft(14))
        assertEquals("2 minutes left", formatTimeLeft(61))
    }

    @Test
    fun names() {
        assertEquals("Evening tide 4k", titleFromFileName("evening-tide-4k.mkv"))
        assertEquals("Harbour nocturne", titleFromFileName("harbour_nocturne.mov"))
        assertEquals(MediaKind.VIDEO, mediaKindOf("A.MKV"))
        assertEquals(MediaKind.IMAGE, mediaKindOf("a.jpg"))
        assertNull(mediaKindOf("notes.txt"))
        assertEquals("HEVC", codecName("video/hevc"))
    }

    @Test
    fun upMakesThePictureBrighterAndTheMatWider() {
        assertEquals(1, ArtControl.BRIGHTNESS.step(2, up = true))
        assertEquals(0, ArtControl.BRIGHTNESS.step(0, up = true))
        assertEquals(3, ArtControl.MAT.step(2, up = true))
        assertEquals(3, ArtControl.MAT.step(3, up = true))
        assertEquals(0, ArtControl.MAT.cycle(3))
    }
}
