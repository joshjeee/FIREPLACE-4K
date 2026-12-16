package com.example.fireplace4k

import android.app.Activity
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

class MainActivity : Activity() {

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var cracklingPlayer: MediaPlayer? = null
    private var isActivityStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(createPlayerView())

        initializeVideoPlayer()
        prepareCracklingAudio()
    }

    private fun createPlayerView(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        playerView = PlayerView(this).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            setShutterBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        root.addView(playerView)
        return root
    }

    private fun initializeVideoPlayer() {
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            playerView?.player = exoPlayer

            exoPlayer.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    syncCracklingAudio()
                }
            })

            exoPlayer.setMediaItem(
                MediaItem.fromUri(Uri.parse("asset:///fireplace.mp4"))
            )
            exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
            exoPlayer.prepare()
        }
    }

    private fun prepareCracklingAudio() {
        try {
            assets.openFd("fire_crackling.mp3").use { descriptor ->
                cracklingPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(
                        descriptor.fileDescriptor,
                        descriptor.startOffset,
                        descriptor.length
                    )
                    isLooping = true
                    setVolume(0.8f, 0.8f)
                    setOnPreparedListener {
                        syncCracklingAudio()
                    }
                    setOnErrorListener { _, _, _ ->
                        releaseCracklingAudio()
                        true
                    }
                    prepareAsync()
                }
            }
        } catch (exception: Exception) {
            exception.printStackTrace()
            releaseCracklingAudio()
        }
    }

    private fun syncCracklingAudio() {
        val audioPlayer = cracklingPlayer ?: return
        val shouldPlay = isActivityStarted && player?.isPlaying == true

        try {
            if (shouldPlay && !audioPlayer.isPlaying) {
                audioPlayer.start()
            } else if (!shouldPlay && audioPlayer.isPlaying) {
                audioPlayer.pause()
            }
        } catch (exception: IllegalStateException) {
            exception.printStackTrace()
        }
    }

    private fun releaseCracklingAudio() {
        cracklingPlayer?.release()
        cracklingPlayer = null
    }

    private fun hideSystemUi() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        hideSystemUi()

        playerView?.player = player
        player?.let { exoPlayer ->
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            exoPlayer.playWhenReady = true
        }

        syncCracklingAudio()
    }

    override fun onStop() {
        isActivityStarted = false
        player?.playWhenReady = false

        cracklingPlayer?.let { audioPlayer ->
            try {
                if (audioPlayer.isPlaying) {
                    audioPlayer.pause()
                }
            } catch (exception: IllegalStateException) {
                exception.printStackTrace()
            }
        }

        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUi()
        }
    }

    override fun onDestroy() {
        playerView?.player = null
        player?.release()
        player = null
        releaseCracklingAudio()

        super.onDestroy()
    }
}
