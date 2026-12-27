package com.artvideo.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/** Focuses the element this is put on as soon as it appears. */
@Composable
fun rememberInitialFocus(): Modifier {
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) { requester.focusWhenReady() }
    return Modifier.focusRequester(requester)
}

/** Items in a scrolling list only exist once they have been laid out, so give them a few frames. */
suspend fun FocusRequester.focusWhenReady() {
    repeat(10) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.getOrDefault(false)) return
    }
}
