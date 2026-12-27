package com.artvideo.tv.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

data class UsbDrive(val root: File, val name: String)

/** Finds plugged-in drives and lists what is on them. */
class UsbDrives(private val context: Context) {
    val permissions: Array<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun hasPermission(): Boolean = permissions.all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    /** Emits each time a drive is plugged in or pulled out. */
    val changes: Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        }
        context.registerReceiver(receiver, filter)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    suspend fun drives(): List<UsbDrive> = withContext(Dispatchers.IO) {
        val storage = context.getSystemService(StorageManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            storage.storageVolumes
                .filter { it.isRemovable && it.state in readableStates }
                .mapNotNull { volume ->
                    volume.directory?.let { UsbDrive(it, volume.getDescription(context)) }
                }
        } else {
            // StorageVolume.getDirectory arrived in Android 11. Before that, each volume's root is
            // the part of our own folder on it that comes before "/Android/data".
            context.getExternalFilesDirs(null).filterNotNull()
                .filter {
                    Environment.isExternalStorageRemovable(it) &&
                        Environment.getExternalStorageState(it) in readableStates
                }
                .map { own ->
                    val root = File(own.path.substringBefore("/Android/data"))
                    UsbDrive(root, storage.getStorageVolume(root)?.getDescription(context) ?: "USB drive")
                }
        }
    }

    /** Folders first, then artwork, each by name. Files we can't show are left out. */
    suspend fun list(folder: File): List<UsbEntry> = withContext(Dispatchers.IO) {
        visibleChildren(folder).map { file ->
            if (file.isDirectory) {
                UsbEntry.Folder(file, file.name, visibleChildren(file).size)
            } else {
                UsbEntry.Media(file, file.name, mediaKindOf(file.name)!!, file.length())
            }
        }.sortedWith(compareBy<UsbEntry> { it is UsbEntry.Media }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    private fun visibleChildren(folder: File): List<File> =
        folder.listFiles { file ->
            !file.name.startsWith(".") && file.name !in systemFolders &&
                (file.isDirectory || mediaKindOf(file.name) != null)
        }.orEmpty().toList()

    private companion object {
        val readableStates = setOf(Environment.MEDIA_MOUNTED, Environment.MEDIA_MOUNTED_READ_ONLY)
        val systemFolders = setOf("Android", "LOST.DIR", "System Volume Information", "\$RECYCLE.BIN")
    }
}
