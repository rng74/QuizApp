package kz.yers.quiz.ui.composable

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/** A track that hasn't started by now is reported as failed. */
private const val LOAD_TIMEOUT_MS = 15_000L
private const val MAX_MID_TRACK_RECOVERIES = 2

/**
 * Shared audio host for the quiz. Composable wrapper around ExoPlayer that:
 *  - requests audio focus via Media3's built-in handling (phone calls / other media pause us)
 *  - reports via [onPlaybackFailed] a track that never started: a load error (after ExoPlayer's
 *    own retries) or no sound within [LOAD_TIMEOUT_MS]
 *  - quietly reconnects when the network drops in the middle of a track
 *  - plays only while the app is on screen, and releases cleanly across lifecycle events.
 *
 * A new [url] or [attempt] tears down the previous player; other recompositions reuse it. The
 * callbacks are the ones passed when that player was created, so they always speak for its track.
 */
@Composable
fun AudioPlayer(
    url: String,
    attempt: Int = 0,
    paused: Boolean = false,
    onPlaybackReady: () -> Unit,
    onPlaybackFailed: (reason: String) -> Unit,
) {
    val context = LocalContext.current
    val exoPlayer =
        remember(url, attempt) {
            ExoPlayer.Builder(context)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_GAME)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    // handleAudioFocus =
                    true,
                )
                .build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                    prepare()
                    repeatMode = ExoPlayer.REPEAT_MODE_OFF
                }
        }
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPaused by rememberUpdatedState(paused)
    LaunchedEffect(exoPlayer, paused) {
        val onScreen = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (paused) {
            exoPlayer.pause()
        } else if (onScreen) {
            exoPlayer.play()
        }
    }
    DisposableEffect(exoPlayer) {
        val lifecycle = lifecycleOwner.lifecycle
        val handler = Handler(Looper.getMainLooper())
        var started = false
        var failed = false
        var recoveries = 0

        fun fail(reason: String) {
            if (started || failed) return
            failed = true
            exoPlayer.stop()
            onPlaybackFailed(reason)
        }
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> if (!currentPaused) exoPlayer.play()
                    Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                    else -> {}
                }
            }
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && !failed) {
                        started = true
                        onPlaybackReady()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (!started) {
                        fail(error.errorCodeName)
                    } else if (recoveries < MAX_MID_TRACK_RECOVERIES) {
                        recoveries += 1
                        exoPlayer.prepare() // resumes from the current position
                    }
                }
            }
        exoPlayer.addListener(listener)
        lifecycle.addObserver(observer) // replays ON_START, which starts playback
        handler.postDelayed({ fail("timeout") }, LOAD_TIMEOUT_MS)
        onDispose {
            handler.removeCallbacksAndMessages(null)
            exoPlayer.removeListener(listener)
            lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }
}
