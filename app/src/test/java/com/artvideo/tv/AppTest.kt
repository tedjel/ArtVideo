package com.artvideo.tv

import android.view.KeyEvent.KEYCODE_BACK
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real app on a 1080p TV, worked with the remote. */
@RunWith(RobolectricTestRunner::class)
class AppTest {
    @get:Rule(order = 0)
    val nativeGraphics = NativeGraphics()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()
    private val remote = Remote(rule) { rule.activity }

    private fun shows(text: String) = rule.onNodeWithText(text).assertIsDisplayed()
    private fun isGone(text: String) = rule.onNodeWithText(text).assertDoesNotExist()
    private fun focused(text: String) = rule.onNode(hasText(text)).assertIsFocused()

    @Before
    fun waitForLibrary() = remote.settle()

    @Test
    fun library() {
        focused("Evening tide")
        rule.onRoot().captureRoboImage("build/screens/library.png")
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_DOWN)
        focused("Dune, late light")
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_UP, KEYCODE_DPAD_UP)
        focused("Play all as slideshow")
    }

    @Test
    fun artSettings() {
        remote.press(KEYCODE_DPAD_CENTER)
        remote.settle()
        shows("Left and right choose a setting, up and down change it. The artwork behind updates as you go.")
        shows("Classic")
        rule.onRoot().captureRoboImage("build/screens/showing.png")
        remote.press(KEYCODE_DPAD_UP)
        remote.settle(200)
        shows("Wide")
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        remote.settle(200)
        shows("Stone")
        remote.press(KEYCODE_BACK)
        remote.settle()
        focused("Evening tide")

        // Each artwork keeps its own settings.
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        remote.settle()
        shows("Classic")
        remote.press(KEYCODE_BACK)
        remote.settle()
        focused("Four ridges")
    }

    @Test
    fun settingsHideAndTheFirstPressOnlyBringsThemBack() {
        remote.press(KEYCODE_DPAD_CENTER)
        remote.settle(300)
        rule.mainClock.advanceTimeBy(10_500)
        isGone("Mat colour")
        rule.onRoot().captureRoboImage("build/screens/showing-hidden.png")
        remote.press(KEYCODE_DPAD_UP)
        shows("Classic")
    }

    @Test
    fun turnsOffAndWakes() {
        remote.press(KEYCODE_DPAD_CENTER)
        remote.settle(300)
        rule.mainClock.advanceTimeBy(3_601_000)
        rule.onRoot().captureRoboImage("build/screens/off.png")
        isGone("Mat colour")
        remote.press(KEYCODE_BACK)
        shows("Mat colour")
    }

    @Test
    fun slideshowMovesOn() {
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_UP)
        focused("Play all as slideshow")
        remote.press(KEYCODE_DPAD_CENTER)
        remote.settle(300)
        shows("Image, 1 of 8")
        rule.mainClock.advanceTimeBy(60_500)
        remote.press(KEYCODE_DPAD_LEFT)
        shows("Image, 2 of 8")
        shows("Four ridges")
    }

    @Test
    fun holdingOkOpensTheMenuAndDeletes() {
        remote.press(KEYCODE_DPAD_RIGHT)
        remote.holdOk()
        remote.settle(200)
        focused("Set how it is shown")
        rule.onRoot().captureRoboImage("build/screens/menu.png")
        // Focus can't leave the menu.
        remote.press(KEYCODE_DPAD_UP, KEYCODE_DPAD_UP, KEYCODE_DPAD_LEFT)
        focused("Set how it is shown")
        remote.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        remote.settle(200)
        focused("Keep it")
        remote.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        remote.settle()
        isGone("Four ridges")
        focused("Harbour nocturne")
    }

    @Test
    fun renameKeepsTheOldTitleOnBack() {
        remote.holdOk()
        remote.settle(200)
        remote.press(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        remote.settle(200)
        rule.onRoot().captureRoboImage("build/screens/rename.png")
        remote.press(KEYCODE_DPAD_DOWN)
        focused("Save")
        rule.onRoot().captureRoboImage("build/screens/rename-save.png")
        remote.press(KEYCODE_BACK)
        remote.settle(300)
        focused("Evening tide")
    }

    @Test
    fun usbTabAsksForPermission() {
        remote.press(KEYCODE_DPAD_UP)
        remote.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        remote.settle(300)
        focused("Allow access")
        rule.onRoot().captureRoboImage("build/screens/usb-permission.png")
    }
}
