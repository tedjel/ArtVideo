package com.artvideo.tv

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.artvideo.tv.data.CopyState
import com.artvideo.tv.data.LibraryStore
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.UsbCopier
import com.artvideo.tv.data.UsbDrives
import com.artvideo.tv.data.UsbEntry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class StorageTest {
    @get:Rule
    val nativeGraphics = NativeGraphics()

    @get:Rule
    val usb = TemporaryFolder()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val artFolder = File(context.filesDir, "artworks")

    private fun media(name: String, bytes: ByteArray): UsbEntry.Media {
        val file = usb.newFile(name).apply { writeBytes(bytes) }
        return UsbEntry.Media(file, name, MediaKind.IMAGE, bytes.size.toLong())
    }

    @Test
    fun startsWithSamplesAndRemembersChanges() = runBlocking {
        val store = LibraryStore(context).apply { load() }
        val first = store.data.value!!.artworks.first()
        assertEquals(8, store.data.value!!.artworks.size)
        store.rename(first.id, "  Low tide ")
        store.rename(first.id, "   ")
        val second = store.data.value!!.artworks[1]
        store.delete(second)
        assertFalse(store.fileOf(second).exists())

        val reopened = LibraryStore(context).apply { load() }.data.value!!
        assertEquals("Low tide", reopened.artworks.first().title)
        assertEquals(7, reopened.artworks.size)
    }

    @Test
    fun deletedSamplesStayDeleted() = runBlocking {
        val store = LibraryStore(context).apply { load() }
        store.data.value!!.artworks.forEach { store.delete(it) }
        assertTrue(LibraryStore(context).apply { load() }.data.value!!.artworks.isEmpty())
    }

    @Test
    fun keepsArtworkWhenTheIndexIsDamaged() = runBlocking {
        LibraryStore(context).load()
        File(context.filesDir, "library.json").writeText("{ nope")
        assertEquals(8, LibraryStore(context).apply { load() }.data.value!!.artworks.size)
    }

    @Test
    fun copiesAWholeBatch() = runBlocking {
        val store = LibraryStore(context).apply { load() }
        val copier = UsbCopier(store, CoroutineScope(Dispatchers.IO))
        val bytes = ByteArray(3_000_000) { (it % 251).toByte() }
        copier.start(listOf(media("big_one.jpg", bytes), media("small.jpg", byteArrayOf(1, 2))))
        val done = withTimeout(10_000) { copier.state.first { it is CopyState.Finished } } as CopyState.Finished
        assertEquals("Copied 2 artworks to the library", done.message)
        val copied = store.data.value!!.artworks.first { it.title == "Big one" }
        assertArrayEquals(bytes, store.fileOf(copied).readBytes())
        assertEquals(10, store.data.value!!.artworks.size)
    }

    @Test
    fun aDrivePulledOutLeavesNothingBehind() = runBlocking {
        val store = LibraryStore(context).apply { load() }
        val copier = UsbCopier(store, CoroutineScope(Dispatchers.IO))
        val gone = media("gone.jpg", byteArrayOf(1)).also { it.file.delete() }
        copier.start(listOf(gone))
        val done = withTimeout(10_000) { copier.state.first { it is CopyState.Finished } } as CopyState.Finished
        assertTrue(done.message.startsWith("Couldn't copy gone.jpg"))
        assertEquals(8, artFolder.listFiles()!!.size)
    }

    @Test
    fun listsFoldersFirstAndHidesOtherFiles() = runBlocking {
        usb.newFolder("Zebra").also { File(it, "a.jpg").createNewFile(); File(it, "b.txt").createNewFile() }
        usb.newFolder("LOST.DIR")
        usb.newFile("notes.txt")
        usb.newFile(".hidden.jpg")
        usb.newFile("b.mkv")
        usb.newFile("A.jpg")
        val entries = UsbDrives(context).list(usb.root)
        assertEquals(listOf("Zebra", "A.jpg", "b.mkv"), entries.map { it.name })
        assertEquals(1, (entries.first() as UsbEntry.Folder).itemCount)
    }
}
