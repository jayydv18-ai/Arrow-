package com.yourname.arrowblast.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class AudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val slidePcm by lazy { SoundSynthesizer.synthesizeSlideWhoosh() }
    private val thudPcm by lazy { SoundSynthesizer.synthesizeBlockedThud() }
    private val clickPcm by lazy { SoundSynthesizer.synthesizeClick() }
    private val chimePcm by lazy { SoundSynthesizer.synthesizeHintChime() }
    private val winPcm by lazy { SoundSynthesizer.synthesizeWinFanfare() }
    private val musicPcm by lazy { SoundSynthesizer.synthesizeAmbientLoop() }

    // Preallocated static AudioTracks for instant, zero-latency, zero-allocation playback
    private val slideTracks by lazy {
        val pcm = slidePcm
        Array(3) { createStaticTrack(pcm) }
    }
    private val slideIndex = AtomicInteger(0)

    private val thudTrack by lazy { createStaticTrack(thudPcm) }
    private val clickTrack by lazy { createStaticTrack(clickPcm) }
    private val chimeTrack by lazy { createStaticTrack(chimePcm) }
    private val winTrack by lazy { createStaticTrack(winPcm) }

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    private var musicEnabled: Boolean = true

    @Volatile
    private var isForeground: Boolean = true

    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null

    private fun createStaticTrack(samples: ShortArray): AudioTrack? {
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SoundSynthesizer.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build().apply {
                    write(samples, 0, samples.size)
                }
        }.getOrNull()
    }

    private fun playStaticTrack(track: AudioTrack?, volume: Float) {
        if (!soundEnabled || track == null) return
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.pause()
                track.reloadStaticData()
                track.setVolume(volume)
                track.play()
            }
        }
    }

    fun playSlide() {
        if (!soundEnabled) return
        val tracks = slideTracks
        if (tracks.isNotEmpty()) {
            val idx = Math.floorMod(slideIndex.getAndIncrement(), tracks.size)
            playStaticTrack(tracks[idx], 0.72f)
        }
    }

    fun playBlocked() {
        if (soundEnabled) playStaticTrack(thudTrack, 0.78f)
    }

    fun playClick() {
        if (soundEnabled) playStaticTrack(clickTrack, 0.50f)
    }

    fun playChime() {
        if (soundEnabled) playStaticTrack(chimeTrack, 0.75f)
    }

    fun playWin() {
        if (soundEnabled) playStaticTrack(winTrack, 0.85f)
    }

    fun updateSettings(soundOn: Boolean, musicOn: Boolean) {
        soundEnabled = soundOn
        musicEnabled = musicOn
        syncMusicPlayback()
    }

    fun setForeground(foreground: Boolean) {
        isForeground = foreground
        syncMusicPlayback()
    }

    @Synchronized
    private fun syncMusicPlayback() {
        val shouldPlay = musicEnabled && isForeground
        if (shouldPlay && (musicJob == null || musicJob?.isActive != true)) {
            startMusicLoop()
        } else if (!shouldPlay) {
            stopMusicLoop()
        }
    }

    private fun startMusicLoop() {
        musicJob?.cancel()
        musicJob = scope.launch {
            runCatching {
                val samples = musicPcm
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SoundSynthesizer.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(
                        AudioTrack.getMinBufferSize(
                            SoundSynthesizer.SAMPLE_RATE,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT
                        ).coerceAtLeast(4096)
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                musicTrack = track
                track.setVolume(0.32f)
                track.play()

                while (isActive && musicEnabled && isForeground) {
                    val written = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) break
                }

                runCatching {
                    track.stop()
                    track.release()
                }
                if (musicTrack === track) musicTrack = null
            }
        }
    }

    private fun stopMusicLoop() {
        musicJob?.cancel()
        musicJob = null
        val t = musicTrack
        musicTrack = null
        if (t != null) {
            runCatching {
                t.pause()
                t.flush()
                t.stop()
                t.release()
            }
        }
    }

    fun release() {
        stopMusicLoop()
        scope.cancel()
        runCatching {
            for (t in slideTracks) t?.release()
            thudTrack?.release()
            clickTrack?.release()
            chimeTrack?.release()
            winTrack?.release()
        }
    }
}
