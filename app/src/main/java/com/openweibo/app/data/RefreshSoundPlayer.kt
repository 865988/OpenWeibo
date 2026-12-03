package com.openweibo.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.openweibo.app.R

/**
 * Plays a light Share-style water-drop chime when timeline refresh completes.
 * Respects system silent/vibrate ringer mode automatically.
 */
class RefreshSoundPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val soundPool: SoundPool
    private var soundId: Int = 0
    @Volatile
    private var loaded: Boolean = false

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(attrs)
            .build()
        soundPool.setOnLoadCompleteListener { _, id, status ->
            if (id == soundId && status == 0) {
                loaded = true
            }
        }
        soundId = runCatching {
            soundPool.load(appContext, R.raw.refresh_pop, 1)
        }.getOrDefault(0)
    }

    fun play() {
        if (!loaded || soundId == 0) return
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return
        runCatching {
            soundPool.play(soundId, 0.55f, 0.55f, 1, 0, 1.0f)
        }
    }
}
