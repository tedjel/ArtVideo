package com.artvideo.tv.data

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/** Copies files from a drive into the library, one batch at a time. */
class UsbCopier(private val store: LibraryStore, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<CopyState?>(null)
    val state: StateFlow<CopyState?> = _state.asStateFlow()

    private var job: Job? = null

    fun start(files: List<UsbEntry.Media>) {
        if (files.isEmpty() || job?.isActive == true) return
        val total = files.sumOf { it.sizeBytes }
        if (total > store.freeBytes - RESERVED_BYTES) {
            _state.value = CopyState.Finished(
                "Not enough space: this needs ${formatBytes(total)} and the TV has ${formatBytes(store.freeBytes)} free",
            )
            return
        }
        _state.value = CopyState.Running(files.first().name, 0, total, null)
        job = scope.launch(Dispatchers.IO) { copyAll(files, total) }
    }

    /** Stops the batch. Files that had already finished stay in the library. */
    fun cancel() {
        job?.cancel()
        _state.value = null
    }

    fun dismiss() {
        if (_state.value is CopyState.Finished) _state.value = null
    }

    private suspend fun copyAll(files: List<UsbEntry.Media>, total: Long) {
        val started = System.nanoTime()
        var copied = 0L
        var part: File? = null
        var current = files.first()
        try {
            for (file in files) {
                current = file
                val target = store.newPartFile().also { part = it }
                var lastReport = 0L
                file.file.inputStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            val now = System.nanoTime()
                            if (now - lastReport > REPORT_NANOS) {
                                lastReport = now
                                report(file.name, copied, total, now - started)
                            }
                        }
                    }
                }
                store.add(target, file.name, file.kind)
                part = null
            }
            finish(
                if (files.size == 1) "Copied ${files.first().name} to the library"
                else "Copied ${files.size} artworks to the library",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            finish("Couldn't copy ${current.name}. Check that the drive is still plugged in.")
        } catch (_: IllegalStateException) {
            finish("Couldn't save ${current.name} on this TV")
        } finally {
            part?.delete()
        }
    }

    // cancel() clears the state; the two below never bring a cancelled batch back.
    private fun finish(message: String) =
        _state.update { it?.let { CopyState.Finished(message) } }

    private fun report(name: String, copied: Long, total: Long, nanos: Long) {
        // The first second is too short to guess a speed from.
        val left = if (nanos < 1_000_000_000L) null else {
            ((total - copied).toDouble() / copied * nanos / 1e9).toLong()
        }
        _state.update { it?.let { CopyState.Running(name, copied, total, left) } }
    }

    private companion object {
        const val BUFFER_BYTES = 1 shl 20
        const val REPORT_NANOS = 250_000_000L

        /** Kept free so that the TV itself doesn't run out of space. */
        const val RESERVED_BYTES = 200_000_000L
    }
}
