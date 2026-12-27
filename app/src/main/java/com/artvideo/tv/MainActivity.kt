package com.artvideo.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.artvideo.tv.data.CopyState
import com.artvideo.tv.data.formatBytes
import com.artvideo.tv.ui.ArtSettingsEmptyScreen
import com.artvideo.tv.ui.LibraryScreen
import com.artvideo.tv.ui.ShowingScreen
import com.artvideo.tv.ui.Tab
import com.artvideo.tv.ui.TvStage
import com.artvideo.tv.ui.UsbScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels {
        viewModelFactory { initializer { AppViewModel(application as ArtVideoApp) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvStage { App(viewModel, ::openAppSettings) } }
    }

    private fun openAppSettings() {
        val uri = Uri.fromParts("package", packageName, null)
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
    }
}

@Composable
private fun App(viewModel: AppViewModel, openAppSettings: () -> Unit) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    val copy by viewModel.copier.state.collectAsStateWithLifecycle()
    val data = library ?: return

    val finished = copy as? CopyState.Finished
    LaunchedEffect(finished) {
        if (finished != null) {
            delay(8_000)
            viewModel.copier.dismiss()
        }
    }

    when (val screen = viewModel.screen) {
        is Screen.Showing -> ShowingScreen(
            items = screen.items,
            cameFrom = screen.cameFrom,
            turnOffAfter = data.turnOffAfter,
            displayFor = { viewModel.displayFor(it, data) },
            onChange = viewModel::change,
            onShown = viewModel::onShown,
            onExit = viewModel::leaveShowing,
        )

        is Screen.Browse -> {
            val free = remember(data.artworks, copy == null) { formatBytes(viewModel.freeBytes) + " free on TV" }
            BackHandler(enabled = screen.tab != Tab.LIBRARY) {
                if (screen.tab == Tab.USB && viewModel.usb.canGoUp) viewModel.goUp() else viewModel.openTab(Tab.LIBRARY)
            }
            when (screen.tab) {
                Tab.LIBRARY -> LibraryScreen(
                    artworks = data.artworks,
                    fileOf = viewModel::fileOf,
                    freeSpace = free,
                    initialFocus = viewModel.focusedArtwork,
                    onTab = viewModel::openTab,
                    onOpen = viewModel::show,
                    onPlayAll = { viewModel.showAll(data.artworks) },
                    onRename = viewModel::rename,
                    onDelete = viewModel::delete,
                )

                Tab.USB -> {
                    val askPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions(),
                    ) { result ->
                        // After a second refusal Android stops asking, so send them to settings.
                        if (result.values.any { granted -> !granted }) openAppSettings()
                        viewModel.refreshDrives()
                    }
                    // Permission may have changed in the TV's settings while we were away.
                    LifecycleResumeEffect(Unit) {
                        if (!viewModel.usb.hasPermission) viewModel.refreshDrives()
                        onPauseOrDispose {}
                    }
                    UsbScreen(
                        state = viewModel.usb,
                        copy = copy,
                        freeSpace = free,
                        onTab = viewModel::openTab,
                        onAllowAccess = { askPermission.launch(viewModel.usbPermissions) },
                        onOpenFolder = viewModel::openFolder,
                        onToggle = viewModel::toggle,
                        onToggleAll = viewModel::toggleAll,
                        onPlay = viewModel::playFromUsb,
                        onCopy = viewModel::copyToTv,
                        onCancelCopy = viewModel.copier::cancel,
                    )
                }

                Tab.ART_SETTINGS -> ArtSettingsEmptyScreen(free, viewModel::openTab)
            }
        }
    }
}
