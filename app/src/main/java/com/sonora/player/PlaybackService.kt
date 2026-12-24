package com.sonora.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlin.math.abs
import kotlin.math.ln

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this).build()
        player = exoPlayer
        instance = this
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    fun applyAudioEffects(bands: List<Float>, bassLevel: Float, spatialLevel: Float, enabled: Boolean) {
        val audioPlayer = player ?: return
        val sessionId = audioPlayer.audioSessionId
        if (sessionId == 0) return
        try {
            if (equalizer == null) equalizer = Equalizer(0, sessionId)
            if (bass == null) bass = BassBoost(0, sessionId)
            if (virtualizer == null) virtualizer = Virtualizer(0, sessionId)
            equalizer?.let { eq ->
                eq.enabled = enabled
                val range = eq.bandLevelRange
                val frequencies = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
                for (band in 0 until eq.numberOfBands.toInt()) {
                    val centerHz = (eq.getCenterFreq(band.toShort()) / 1000f).coerceAtLeast(1f)
                    val index = frequencies.indices.minByOrNull { abs(ln(frequencies[it] / centerHz)) } ?: continue
                    val normalized = bands.getOrElse(index) { 0f }.coerceIn(-1f, 1f)
                    val level = if (normalized < 0f) normalized * -range[0] else normalized * range[1]
                    eq.setBandLevel(band.toShort(), level.toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                }
            }
            bass?.let { it.setStrength((bassLevel * 1000).toInt().coerceIn(0, 1000).toShort()); it.enabled = enabled }
            virtualizer?.let { it.setStrength((spatialLevel * 1000).toInt().coerceIn(0, 1000).toShort()); it.enabled = enabled }
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        instance = null
        equalizer?.release()
        bass?.release()
        virtualizer?.release()
        mediaSession?.release()
        player?.release()
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: PlaybackService? = null
            private set
    }
}
