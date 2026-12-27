package com.artvideo.tv.ui

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.artvideo.tv.data.PlayItem

/** Plays one video, filling [modifier]'s box and cropping what doesn't fit. */
@OptIn(UnstableApi::class)
@Composable
fun VideoArt(
    item: PlayItem,
    loop: Boolean,
    onEnded: () -> Unit,
    onProblem: (String) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val currentEnded by rememberUpdatedState(onEnded)
    val currentProblem by rememberUpdatedState(onProblem)

    val player = remember(item.key) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(item.file)))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) currentEnded()
            }

            override fun onPlayerError(error: PlaybackException) = report()

            override fun onTracksChanged(tracks: Tracks) {
                // Without a decoder for the picture, ExoPlayer would carry on with sound alone.
                if (tracks.containsType(C.TRACK_TYPE_VIDEO) && !tracks.isTypeSupported(C.TRACK_TYPE_VIDEO)) {
                    player.pause()
                    report()
                }
            }

            private fun report() = currentProblem("This TV can't play ${item.title}")
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Stop when the person leaves for the TV's home screen, and pick up again after.
    LifecycleStartEffect(player) {
        player.play()
        onStopOrDispose { player.pause() }
    }

    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                isFocusable = false
                descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
        },
        update = { it.player = player },
        modifier = modifier,
    )
}
