package com.artvideo.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artvideo.tv.data.ArtControl
import com.artvideo.tv.data.Artwork
import com.artvideo.tv.data.DisplaySettings
import com.artvideo.tv.data.LibraryData
import com.artvideo.tv.data.PlayItem
import com.artvideo.tv.data.UsbDrive
import com.artvideo.tv.data.UsbEntry
import com.artvideo.tv.ui.Tab
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface Screen {
    /** One of the pages behind the tabs at the top. */
    data class Browse(val tab: Tab) : Screen

    /** Artwork filling the TV. More than one item makes it a slideshow. */
    data class Showing(val items: List<PlayItem>, val cameFrom: Tab) : Screen
}

data class UsbUiState(
    val hasPermission: Boolean = false,
    /** Null at the top level when several drives are plugged in. */
    val drive: UsbDrive? = null,
    val driveCount: Int = 0,
    val folder: File? = null,
    val entries: List<UsbEntry> = emptyList(),
    val selected: Map<File, UsbEntry.Media> = emptyMap(),
    /** The row to focus: the folder we just came out of, for example. */
    val focus: File? = null,
    val loading: Boolean = true,
) {
    val canGoUp: Boolean get() = folder != null && (folder != drive?.root || driveCount > 1)

    /** "Exhibition / Spring", or null at the top of the drive. */
    val path: String? get() = drive?.let { drive ->
        folder?.toRelativeString(drive.root)?.takeIf { it.isNotEmpty() }?.replace(File.separator, " / ")
    }
}

class AppViewModel(app: ArtVideoApp) : ViewModel() {
    private val store = app.library
    private val drives = app.drives
    val copier = app.copier

    val library = store.data
    val usbPermissions: Array<String> get() = drives.permissions

    var screen by mutableStateOf<Screen>(Screen.Browse(Tab.LIBRARY))
        private set
    var usb by mutableStateOf(UsbUiState())
        private set

    /** The tile to focus when the library opens. */
    var focusedArtwork by mutableStateOf<String?>(null)
        private set

    /** Settings for artwork played straight from a drive. Forgotten when the app closes. */
    private var usbDisplay by mutableStateOf(emptyMap<String, DisplaySettings>())

    private var usbJob: Job? = null

    init {
        viewModelScope.launch { store.load() }
        viewModelScope.launch { drives.changes.collect { refreshDrives() } }
        refreshDrives()
    }

    val freeBytes: Long get() = store.freeBytes

    fun fileOf(artwork: Artwork): File = store.fileOf(artwork)

    // Moving around

    fun openTab(tab: Tab) {
        if (tab == Tab.ART_SETTINGS) {
            val data = library.value ?: return
            val artwork = data.artworks.find { it.id == data.lastShownId } ?: data.artworks.firstOrNull()
            if (artwork != null) {
                show(artwork)
                return
            }
        }
        if (tab == Tab.USB) refreshDrives()
        screen = Screen.Browse(tab)
    }

    fun show(artwork: Artwork) = showAll(listOf(artwork))

    fun showAll(artworks: List<Artwork>) {
        if (artworks.isEmpty()) return
        if (artworks.size == 1) focusedArtwork = artworks.first().id
        screen = Screen.Showing(
            artworks.map { PlayItem(it.id, it.title, store.fileOf(it), it.kind) },
            cameFrom = Tab.LIBRARY,
        )
    }

    fun playFromUsb(media: UsbEntry.Media) {
        usb = usb.copy(focus = media.file)
        screen = Screen.Showing(
            listOf(PlayItem(USB_KEY + media.file.path, media.name, media.file, media.kind)),
            cameFrom = Tab.USB,
        )
    }

    fun leaveShowing() {
        (screen as? Screen.Showing)?.let { screen = Screen.Browse(it.cameFrom) }
    }

    // Library

    fun rename(artwork: Artwork, title: String) {
        viewModelScope.launch { store.rename(artwork.id, title) }
    }

    fun delete(artwork: Artwork) {
        viewModelScope.launch { store.delete(artwork) }
    }

    // How artwork is shown

    fun displayFor(item: PlayItem, data: LibraryData): DisplaySettings =
        (if (item.fromUsb) usbDisplay[item.key] else data.display[item.key]) ?: DisplaySettings()

    fun onShown(item: PlayItem) {
        if (!item.fromUsb) viewModelScope.launch { store.update { it.copy(lastShownId = item.key) } }
    }

    fun change(item: PlayItem, control: ArtControl, index: Int) {
        if (item.fromUsb && control != ArtControl.TURN_OFF_AFTER) {
            val old = usbDisplay[item.key] ?: DisplaySettings()
            usbDisplay = usbDisplay + (item.key to control.write(old, index))
            return
        }
        viewModelScope.launch {
            store.update { data ->
                if (control == ArtControl.TURN_OFF_AFTER) {
                    data.copy(turnOffAfter = index)
                } else {
                    val old = data.display[item.key] ?: DisplaySettings()
                    data.copy(display = data.display + (item.key to control.write(old, index)))
                }
            }
        }
    }

    // USB drive

    fun refreshDrives() {
        usbJob?.cancel()
        usbJob = viewModelScope.launch {
            if (!drives.hasPermission()) {
                usb = UsbUiState(hasPermission = false, loading = false)
                return@launch
            }
            val found = drives.drives()
            val current = usb.drive?.let { old -> found.find { it.root == old.root } }
            when {
                // Still there: keep the person's place, unless the folder itself has gone.
                current != null && usb.folder?.isDirectory == true -> load(current, usb.folder!!, found.size)
                found.size == 1 -> load(found.first(), found.first().root, 1)
                else -> loadDriveList(found)
            }
        }
    }

    fun openFolder(folder: UsbEntry.Folder) {
        usbJob?.cancel()
        usbJob = viewModelScope.launch {
            val drive = usb.drive ?: UsbDrive(folder.file, folder.name)
            load(drive, folder.file, usb.driveCount)
        }
    }

    fun goUp() {
        val state = usb
        val drive = state.drive ?: return
        val folder = state.folder ?: return
        if (!state.canGoUp) return
        usbJob?.cancel()
        usbJob = viewModelScope.launch {
            if (folder == drive.root) {
                loadDriveList(drives.drives(), focus = folder)
            } else {
                load(drive, folder.parentFile ?: drive.root, state.driveCount, focus = folder)
            }
        }
    }

    fun toggle(media: UsbEntry.Media) {
        usb = usb.copy(
            selected = if (media.file in usb.selected) usb.selected - media.file else usb.selected + (media.file to media),
        )
    }

    fun toggleAll() {
        val here = usb.entries.filterIsInstance<UsbEntry.Media>().associateBy { it.file }
        val all = usb.selected.keys.containsAll(here.keys)
        usb = usb.copy(selected = if (all) usb.selected - here.keys else usb.selected + here)
    }

    fun copyToTv(files: List<UsbEntry.Media>) {
        copier.start(files)
        usb = usb.copy(selected = emptyMap())
    }

    private suspend fun load(drive: UsbDrive, folder: File, driveCount: Int, focus: File? = usb.focus) {
        val entries = drives.list(folder)
        val sameDrive = usb.drive?.root == drive.root
        usb = UsbUiState(
            hasPermission = true,
            drive = drive,
            driveCount = driveCount,
            folder = folder,
            entries = entries,
            selected = if (sameDrive) usb.selected else emptyMap(),
            focus = focus,
            loading = false,
        )
    }

    private suspend fun loadDriveList(found: List<UsbDrive>, focus: File? = null) {
        usb = UsbUiState(
            hasPermission = true,
            driveCount = found.size,
            entries = found.map { UsbEntry.Folder(it.root, it.name, drives.list(it.root).size) },
            focus = focus,
            loading = false,
        )
    }

    private val PlayItem.fromUsb get() = key.startsWith(USB_KEY)

    private companion object {
        const val USB_KEY = "usb:"
    }
}
