package com.artvideo.tv.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The artworks on this TV: media files in private storage plus one JSON index. */
class LibraryStore(private val context: Context) {
    private val artFolder = File(context.filesDir, "artworks")
    private val index = AtomicFile(File(context.filesDir, "library.json"))
    private val json = Json { ignoreUnknownKeys = true }
    private val writes = Mutex()

    private val _data = MutableStateFlow<LibraryData?>(null)

    /** Null until [load] has finished. */
    val data: StateFlow<LibraryData?> = _data.asStateFlow()

    val freeBytes: Long get() = context.filesDir.usableSpace

    fun fileOf(artwork: Artwork) = File(artFolder, artwork.fileName)

    suspend fun load() = withContext(Dispatchers.IO) {
        writes.withLock {
            if (_data.value != null) return@withLock
            artFolder.mkdirs()
            // Left behind if the app was stopped in the middle of a copy.
            artFolder.listFiles { f -> f.name.endsWith(PART) }?.forEach { it.delete() }

            val saved = if (index.baseFile.exists()) readIndex() else null
            if (saved != null) {
                _data.value = saved.copy(artworks = saved.artworks.filter { fileOf(it).exists() })
            } else {
                val first = LibraryData(artworks = copySamples())
                write(first)
                _data.value = first
            }
        }
    }

    suspend fun update(change: (LibraryData) -> LibraryData) = withContext(Dispatchers.IO) {
        writes.withLock {
            val old = _data.value ?: return@withLock
            val new = change(old)
            if (new != old) {
                // Shown at once; the write follows.
                _data.value = new
                write(new)
            }
        }
    }

    suspend fun rename(id: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        update { data ->
            data.copy(artworks = data.artworks.map { if (it.id == id) it.copy(title = clean) else it })
        }
    }

    suspend fun delete(artwork: Artwork) {
        update { data ->
            data.copy(
                artworks = data.artworks.filterNot { it.id == artwork.id },
                display = data.display - artwork.id,
                lastShownId = data.lastShownId.takeIf { it != artwork.id },
            )
        }
        withContext(Dispatchers.IO) { fileOf(artwork).delete() }
    }

    /** A new, empty place to copy a file into. Hand it to [add] once it is complete. */
    fun newPartFile(): File = File(artFolder, UUID.randomUUID().toString() + PART)

    suspend fun add(part: File, originalName: String, kind: MediaKind) = withContext(Dispatchers.IO) {
        val id = part.name.removeSuffix(PART)
        val file = File(artFolder, "$id.${originalName.substringAfterLast('.').lowercase()}")
        check(part.renameTo(file)) { "Could not store $originalName" }
        val artwork = Artwork(
            id = id,
            title = titleFromFileName(originalName),
            fileName = file.name,
            kind = kind,
            durationMs = MediaInspector.inspect(file, kind).durationMs,
        )
        update { it.copy(artworks = it.artworks + artwork) }
    }

    private fun readIndex(): LibraryData? = try {
        json.decodeFromString<LibraryData>(index.readFully().decodeToString())
    } catch (e: SerializationException) {
        Log.e("LibraryStore", "The library index is damaged; rebuilding it from the files", e)
        rebuild()
    }

    /** Titles are lost with the index, but nobody's artwork should disappear with it. */
    private fun rebuild(): LibraryData {
        val artworks = artFolder.listFiles().orEmpty().sortedBy { it.lastModified() }.mapNotNull { file ->
            val kind = mediaKindOf(file.name) ?: return@mapNotNull null
            Artwork(file.nameWithoutExtension, "Untitled", file.name, kind)
        }
        return LibraryData(artworks).also(::write)
    }

    private fun write(data: LibraryData) {
        val out = index.startWrite()
        try {
            out.write(json.encodeToString(LibraryData.serializer(), data).encodeToByteArray())
            index.finishWrite(out)
        } catch (e: Exception) {
            index.failWrite(out)
            throw e
        }
    }

    private fun copySamples(): List<Artwork> = samples.map { (name, title) ->
        val file = File(artFolder, "$name.png")
        context.assets.open("samples/$name.png").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        Artwork(id = name, title = title, fileName = file.name, kind = MediaKind.IMAGE)
    }

    private companion object {
        const val PART = ".part"

        val samples = listOf(
            "evening-tide" to "Evening tide",
            "four-ridges" to "Four ridges",
            "harbour-nocturne" to "Harbour nocturne",
            "red-over-ochre" to "Red over ochre",
            "composition-7" to "Composition 7",
            "dune-late-light" to "Dune, late light",
            "lily-pond" to "Lily pond",
            "sunrise-arcs" to "Sunrise arcs",
        )
    }
}
