package com.alfirqah.majuwalah.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable

enum class SoundEffect(val assetPath: String, val minIntervalMs: Long, val baseGain: Float) {
    UI_CLICK("audio/ui_click.wav", 40L, 0.55f),
    UNIT_SELECT("audio/unit_select.wav", 90L, 0.65f),
    ORDER_ACK("audio/order_ack.wav", 110L, 0.65f),
    RIFLE_FIRE("audio/rifle_fire.wav", 75L, 0.42f),
    CANNON_FIRE("audio/cannon_fire.wav", 110L, 0.68f),
    EXPLOSION("audio/explosion.wav", 110L, 0.78f),
    BUILD_COMPLETE("audio/build_complete.wav", 250L, 0.80f),
    ALERT_LOW_POWER("audio/alert_low_power.wav", 4500L, 0.72f),
    VICTORY("audio/victory.wav", 1000L, 0.85f),
    DEFEAT("audio/defeat.wav", 1000L, 0.85f)
}

/**
 * Coordinates original synthesized military SFX and seamless battlefield ambient loop,
 * respecting master volume, cooldown throttling, and Android pause/resume lifecycle.
 */
class AudioManager(
    initialVolume: Float = 0.8f,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : Disposable {

    var masterVolume: Float = initialVolume.coerceIn(0f, 1f)
        private set

    private val sounds = mutableMapOf<SoundEffect, Sound>()
    private val lastPlayedAt = mutableMapOf<SoundEffect, Long>()
    private var ambientMusic: Music? = null
    private var initialized = false

    fun initializeIfReady() {
        if (initialized) return
        val audio = Gdx.audio ?: return
        val files = Gdx.files ?: return
        initialized = true

        for (sfx in SoundEffect.entries) {
            try {
                val handle = files.internal(sfx.assetPath)
                if (handle.exists()) {
                    sounds[sfx] = audio.newSound(handle)
                }
            } catch (_: Exception) {
                // Keep gameplay safe on headless/test runs or missing audio devices
            }
        }

        try {
            val musicHandle = files.internal("audio/ambient_battle.wav")
            if (musicHandle.exists()) {
                ambientMusic = audio.newMusic(musicHandle).apply {
                    isLooping = true
                    volume = (masterVolume * 0.28f).coerceIn(0f, 1f)
                }
            }
        } catch (_: Exception) {
            ambientMusic = null
        }
    }

    fun setMasterVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
        ambientMusic?.volume = (masterVolume * 0.28f).coerceIn(0f, 1f)
    }

    fun startBattleAmbient() {
        initializeIfReady()
        val m = ambientMusic ?: return
        m.volume = (masterVolume * 0.28f).coerceIn(0f, 1f)
        if (masterVolume > 0.01f && !m.isPlaying) {
            m.play()
        }
    }

    fun stopBattleAmbient() {
        ambientMusic?.let {
            if (it.isPlaying) it.pause()
        }
    }

    fun pauseAll() {
        ambientMusic?.let {
            if (it.isPlaying) it.pause()
        }
    }

    fun resumeBattleAmbient() {
        if (masterVolume > 0.01f) {
            ambientMusic?.let {
                it.volume = (masterVolume * 0.28f).coerceIn(0f, 1f)
                if (!it.isPlaying) it.play()
            }
        }
    }

    fun play(effect: SoundEffect, pitch: Float = 1.0f): Boolean {
        if (masterVolume <= 0.01f) return false
        val now = clockMs()
        val prev = lastPlayedAt[effect] ?: Long.MIN_VALUE
        if (now - prev < effect.minIntervalMs) return false
        lastPlayedAt[effect] = now

        val sound = sounds[effect] ?: return false
        val gain = (masterVolume * effect.baseGain).coerceIn(0f, 1f)
        sound.play(gain, pitch.coerceIn(0.7f, 1.3f), 0f)
        return true
    }

    fun shouldAllowPlayback(effect: SoundEffect): Boolean {
        if (masterVolume <= 0.01f) return false
        val now = clockMs()
        val prev = lastPlayedAt[effect] ?: Long.MIN_VALUE
        if (now - prev < effect.minIntervalMs) return false
        lastPlayedAt[effect] = now
        return true
    }

    override fun dispose() {
        ambientMusic?.dispose()
        ambientMusic = null
        sounds.values.forEach { it.dispose() }
        sounds.clear()
        initialized = false
    }
}
