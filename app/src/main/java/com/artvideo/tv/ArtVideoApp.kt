package com.artvideo.tv

import android.app.Application
import com.artvideo.tv.data.LibraryStore
import com.artvideo.tv.data.UsbCopier
import com.artvideo.tv.data.UsbDrives
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ArtVideoApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val library by lazy { LibraryStore(this) }
    val drives by lazy { UsbDrives(this) }

    /** Lives with the app rather than a screen, so a copy carries on while artwork is showing. */
    val copier by lazy { UsbCopier(library, scope) }
}
