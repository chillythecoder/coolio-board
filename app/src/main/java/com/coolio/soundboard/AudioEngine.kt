package com.coolio.soundboard

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import java.io.File

/**
 * Plays any number of sounds at once (up to MAX_VOICES). Each play is its own MediaPlayer
 * that is released as soon as it finishes, errors, or is stopped. Main-thread only.
 */
class AudioEngine(ctx: Context, private val prefs: Prefs) {
    companion object {
        const val MAX_VOICES = 24
        const val PREVIEW_ID = -1L
    }

    private class Active(val soundId: Long, val player: MediaPlayer) {
        var enhancer: LoudnessEnhancer? = null
        var individual: Float = 1f
    }

    private val audioManager = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val active = ArrayList<Active>()
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private var focusRequest: AudioFocusRequest? = null

    var onError: ((String) -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS) stopAll()
    }

    fun play(soundId: Long, file: File, individual: Float): Boolean {
        if (!file.exists()) return false
        while (active.size >= MAX_VOICES) release(active.first())
        requestFocus()
        val player = MediaPlayer()
        val a = Active(soundId, player)
        a.individual = individual
        return try {
            player.setAudioAttributes(attrs)
            player.setDataSource(file.absolutePath)
            if (prefs.boostDb > 0) {
                try {
                    val enh = LoudnessEnhancer(player.audioSessionId)
                    enh.setTargetGain(prefs.boostDb * 100)
                    enh.setEnabled(true)
                    a.enhancer = enh
                } catch (e: Exception) {
                    a.enhancer = null
                }
            }
            applyVolume(a)
            player.setOnPreparedListener { it.start() }
            player.setOnCompletionListener { release(a) }
            player.setOnErrorListener { _, _, _ ->
                release(a)
                onError?.invoke("This sound could not be played.")
                true
            }
            active.add(a)
            player.prepareAsync()
            true
        } catch (e: Exception) {
            try {
                a.enhancer?.release()
            } catch (e2: Exception) {
            }
            try {
                player.release()
            } catch (e2: Exception) {
            }
            active.remove(a)
            if (active.isEmpty()) abandonFocus()
            false
        }
    }

    fun isPlaying(soundId: Long): Boolean = active.any { it.soundId == soundId }

    fun stopSound(soundId: Long) {
        ArrayList(active).filter { it.soundId == soundId }.forEach { release(it) }
    }

    fun stopAll() {
        ArrayList(active).forEach { release(it) }
    }

    fun applyMaster() = active.forEach { applyVolume(it) }

    fun setIndividual(soundId: Long, v: Float) {
        active.filter { it.soundId == soundId }.forEach {
            it.individual = v
            applyVolume(it)
        }
    }

    fun shutdown() {
        stopAll()
        abandonFocus()
    }

    private fun applyVolume(a: Active) {
        val v = (prefs.masterVolume * a.individual).coerceIn(0f, 1f)
        try {
            a.player.setVolume(v, v)
        } catch (e: Exception) {
        }
    }

    private fun release(a: Active) {
        if (!active.remove(a)) return
        try {
            a.enhancer?.release()
        } catch (e: Exception) {
        }
        try {
            a.player.setOnCompletionListener(null)
            a.player.setOnErrorListener(null)
            a.player.release()
        } catch (e: Exception) {
        }
        if (active.isEmpty()) abandonFocus()
    }

    private fun requestFocus() {
        if (!prefs.useAudioFocus || focusRequest != null) return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioManager.requestAudioFocus(req)
        focusRequest = req
    }

    private fun abandonFocus() {
        val r = focusRequest ?: return
        audioManager.abandonAudioFocusRequest(r)
        focusRequest = null
    }
}
