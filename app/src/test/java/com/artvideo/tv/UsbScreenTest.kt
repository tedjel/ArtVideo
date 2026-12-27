package com.artvideo.tv

import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import com.artvideo.tv.data.CopyState
import com.artvideo.tv.data.MediaDetails
import com.artvideo.tv.data.MediaKind
import com.artvideo.tv.data.UsbDrive
import com.artvideo.tv.data.UsbEntry
import com.artvideo.tv.ui.TvStage
import com.artvideo.tv.ui.UsbScreen
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The USB drive tab with the design's own content. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class UsbScreenTest {
    @get:Rule(order = 0)
    val nativeGraphics = NativeGraphics()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<ComponentActivity>()
    private val remote = Remote(rule) { rule.activity }

    private val folder = File("/drive/Exhibition/Spring")
    private fun media(name: String, bytes: Long, kind: MediaKind = MediaKind.VIDEO) =
        UsbEntry.Media(File(folder, name), name, kind, bytes)

    private val tide = media("evening-tide-4k.mkv", 1_800_000_000)
    private val harbour = media("harbour_nocturne.mov", 6_200_000_000)
    private val dune = media("dune-loop.mp4", 412_000_000)
    private val pond = media("pond.webm", 960_000_000)
    private val ridges = media("four-ridges.jpg", 18_000_000, MediaKind.IMAGE)
    private val codecs = mapOf(tide to "HEVC", harbour to "ProRes", dune to "H.264", pond to "VP9")
    private val pictures = mapOf(
        tide to "evening-tide", harbour to "harbour-nocturne", dune to "dune-late-light",
        pond to "lily-pond", ridges to "four-ridges",
    ).mapKeys { it.key.file }

    private var state by mutableStateOf(
        UsbUiState(
            hasPermission = true,
            drive = UsbDrive(File("/drive"), "Studio drive"),
            driveCount = 1,
            folder = folder,
            entries = listOf(
                UsbEntry.Folder(File(folder, "Commissions"), "Commissions", 12), tide, harbour, dune, pond, ridges,
            ),
            selected = listOf(tide, harbour).associateBy { it.file },
            focus = tide.file,
            loading = false,
        ),
    )
    private var copied = emptyList<UsbEntry.Media>()

    @OptIn(DelicateCoilApi::class)
    @Before
    fun setUp() {
        // The files above don't exist, so show the sample artworks in their place.
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(rule.activity).components {
                add(Interceptor { chain ->
                    val asset = File("src/main/assets/samples/${pictures[chain.request.data]}.png").absoluteFile
                    chain.withRequest(chain.request.newBuilder().data(asset).build()).proceed()
                })
            }.build(),
        )
        rule.setContent {
            TvStage {
                UsbScreen(
                    state = state,
                    copy = CopyState.Running(dune.name, 62, 100, 14),
                    freeSpace = "41 GB free on TV",
                    onTab = {},
                    onAllowAccess = {},
                    onOpenFolder = {},
                    onToggle = {
                        state = state.copy(
                            selected = if (it.file in state.selected) state.selected - it.file
                            else state.selected + (it.file to it),
                        )
                    },
                    onToggleAll = {},
                    onPlay = {},
                    onCopy = { copied = it },
                    onCancelCopy = {},
                    inspect = { file, _ ->
                        MediaDetails(3840, 2160, 24_000, codecs.entries.find { it.key.file == file }?.value)
                    },
                )
            }
        }
        remote.settle()
    }

    private fun focused(text: String) = rule.onNode(hasText(text)).assertIsFocused()

    @Test
    fun looksLikeTheDesign() {
        rule.onRoot().captureRoboImage("build/screens/usb.png")
    }

    @Test
    fun okSelectsAndTheButtonsActOnTheFocusedFile() {
        remote.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        assertEquals(setOf(tide.file, harbour.file, dune.file), state.selected.keys)
        remote.press(KEYCODE_DPAD_RIGHT)
        remote.settle(200)
        rule.onRoot().captureRoboImage("build/screens/usb-panel.png")
        rule.onNodeWithText("3840 × 2160, 0:24, H.264").assertExists()
        // Back to the row we left, not the nearest one.
        remote.press(KEYCODE_DPAD_LEFT)
        rule.onNode(hasText("dune-loop.mp4") and hasText("H.264, 412 MB")).assertIsFocused()
    }

    @Test
    fun tabsAreReachable() {
        remote.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_UP)
        focused("USB drive")
    }
}
