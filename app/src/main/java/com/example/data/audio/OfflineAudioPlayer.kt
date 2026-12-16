package com.example.data.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build

/**
 * Native offline Android audio playback engine built on [MediaPlayer] with full [AudioManager]
 * audio-focus handling, ducking support, and headphone-disconnect (`ACTION_AUDIO_BECOMING_NOISY`)
 * protection.
 */
class OfflineAudioPlayer(
    private val context: Context,
    private val onPrepared: (durationMs: Long) -> Unit,
    private val onCompleted: () -> Unit,
    private val onPlaybackStateChanged: (isPlaying: Boolean) -> Unit,
    private val onError: () -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared: Boolean = false
    private var currentSpeed: Float = 1.0f
    private var resumeOnFocusGain: Boolean = false
    private var noisyReceiverRegistered: Boolean = false

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                pauseInternal(abandonFocus = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = isPlaying()
                pauseInternal(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    resume()
                }
            }
        }
    }

    private val audioFocusRequest: AudioFocusRequest? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(audioFocusChangeListener)
            .build()
    } else {
        null
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    fun playUri(uriString: String, speed: Float = currentSpeed) {
        currentSpeed = speed
        releasePlayerOnly()

        if (!requestAudioFocus()) {
            onPlaybackStateChanged(false)
            return
        }

        val player = MediaPlayer()
        mediaPlayer = player
        isPrepared = false

        runCatching {
            player.setAudioAttributes(audioAttributes)
            player.setDataSource(context, Uri.parse(uriString))
            player.setOnPreparedListener { mp ->
                if (mediaPlayer !== mp) return@setOnPreparedListener
                isPrepared = true
                onPrepared(mp.duration.toLong().coerceAtLeast(1_000L))
                applySpeedSafely(mp, currentSpeed, shouldStayPlaying = true)
                if (!mp.isPlaying) {
                    mp.start()
                }
                registerNoisyReceiver()
                onPlaybackStateChanged(true)
            }
            player.setOnCompletionListener { mp ->
                if (mediaPlayer !== mp) return@setOnCompletionListener
                unregisterNoisyReceiver()
                onPlaybackStateChanged(false)
                onCompleted()
            }
            player.setOnErrorListener { mp, _, _ ->
                if (mediaPlayer !== mp) return@setOnErrorListener true
                isPrepared = false
                unregisterNoisyReceiver()
                onPlaybackStateChanged(false)
                onError()
                true
            }
            player.prepareAsync()
        }.onFailure {
            releasePlayerOnly()
            onPlaybackStateChanged(false)
            onError()
        }
    }

    fun resume() {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        if (!requestAudioFocus()) return
        runCatching {
            applySpeedSafely(player, currentSpeed, shouldStayPlaying = true)
            if (!player.isPlaying) {
                player.start()
            }
            registerNoisyReceiver()
            onPlaybackStateChanged(true)
        }
    }

    fun pause() {
        resumeOnFocusGain = false
        pauseInternal(abandonFocus = true)
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        runCatching {
            val safePos = positionMs.coerceAtLeast(0L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                player.seekTo(safePos, MediaPlayer.SEEK_CLOSEST_SYNC)
            } else {
                player.seekTo(safePos.toInt())
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        currentSpeed = speed
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        applySpeedSafely(player, speed, shouldStayPlaying = isPlaying())
    }

    fun isPlaying(): Boolean = runCatching { isPrepared && mediaPlayer?.isPlaying == true }.getOrDefault(false)

    fun currentPositionMs(): Long = runCatching {
        if (isPrepared) mediaPlayer?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: 0L else 0L
    }.getOrDefault(0L)

    fun durationMs(): Long = runCatching {
        if (isPrepared) mediaPlayer?.duration?.toLong()?.coerceAtLeast(0L) ?: 0L else 0L
    }.getOrDefault(0L)

    fun stopAndReset() {
        resumeOnFocusGain = false
        releasePlayerOnly()
        abandonAudioFocus()
        onPlaybackStateChanged(false)
    }

    fun release() {
        resumeOnFocusGain = false
        releasePlayerOnly()
        abandonAudioFocus()
    }

    private fun pauseInternal(abandonFocus: Boolean) {
        val player = mediaPlayer
        if (player != null && isPrepared) {
            runCatching {
                if (player.isPlaying) {
                    player.pause()
                }
            }
        }
        unregisterNoisyReceiver()
        if (abandonFocus) {
            abandonAudioFocus()
        }
        onPlaybackStateChanged(false)
    }

    private fun releasePlayerOnly() {
        isPrepared = false
        unregisterNoisyReceiver()
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                player.setOnPreparedListener(null)
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
    }

    private fun applySpeedSafely(player: MediaPlayer, speed: Float, shouldStayPlaying: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching {
            if (!shouldStayPlaying && kotlin.math.abs(speed - 1f) < 0.01f) return
            val params = player.playbackParams
            if (kotlin.math.abs(params.speed - speed) > 0.01f) {
                player.playbackParams = params.setSpeed(speed)
                if (!shouldStayPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocus(): Boolean {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
            audioManager.requestAudioFocus(audioFocusRequest)
        } else {
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                audioManager.abandonAudioFocusRequest(audioFocusRequest)
            } else {
                audioManager.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching {
            context.unregisterReceiver(becomingNoisyReceiver)
        }
        noisyReceiverRegistered = false
    }
}
