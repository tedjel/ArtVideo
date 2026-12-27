package com.artvideo.tv

import android.app.Activity
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.test.junit4.ComposeTestRule
import org.robolectric.Shadows.shadowOf

/** Presses buttons on a pretend remote, through the same path as a real one. */
class Remote(private val rule: ComposeTestRule, private val activity: () -> Activity) {
    fun press(vararg codes: Int) = codes.forEach { code ->
        val now = SystemClock.uptimeMillis()
        send(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        send(KeyEvent(now, now + 50, KeyEvent.ACTION_UP, code, 0))
    }

    fun holdOk() {
        val now = SystemClock.uptimeMillis()
        val ok = KeyEvent.KEYCODE_DPAD_CENTER
        send(KeyEvent(now, now, KeyEvent.ACTION_DOWN, ok, 0))
        for (i in 1..6) send(KeyEvent(now, now + 400 + i * 50, KeyEvent.ACTION_DOWN, ok, i))
        send(KeyEvent(now, now + 800, KeyEvent.ACTION_UP, ok, 0))
    }

    private fun send(event: KeyEvent) {
        rule.runOnUiThread { activity().dispatchKeyEvent(event) }
        rule.waitForIdle()
    }

    /** Lets work on other threads (files, images) finish and reach the screen. */
    fun settle(millis: Long = 1_200) {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
            rule.waitForIdle()
        }
    }
}
