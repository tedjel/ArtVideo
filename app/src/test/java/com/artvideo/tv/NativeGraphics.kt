package com.artvideo.tv

import android.graphics.Bitmap
import java.nio.IntBuffer
import org.junit.rules.ExternalResource

/** Goes before any rule that starts an activity. */
class NativeGraphics : ExternalResource() {
    override fun before() {
        // Robolectric's native graphics crash if a background thread, such as an image loader's, is the
        // first to pass them a buffer. So do that here, on the main thread.
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsFromBuffer(IntBuffer.allocate(1))
    }
}
