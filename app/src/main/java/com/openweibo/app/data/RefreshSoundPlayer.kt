package com.openweibo.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.openweibo.app.R

import java.util.Collections
import java.util.EnumMap

/**
 * Plays a light pull-to-refresh sound effect when timeline refresh completes.
 * Supports multiple selectable styles and respects system silent/vibrate ringer mode.
 */
class RefreshSoundPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val soundPool: SoundPool
    private val soundIds = EnumMap<RefreshSoundStyle, Int>(RefreshSoundStyle::class.java)
    private val loadedIds: MutableSet<Int> = Collections.synchronizedSet(mutableSetOf())

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
        soundPool.setOnLoadCompleteListener { _, id, status ->
            if (status == 0) {
                loadedIds.add(id)
            }
        }
        RefreshSoundStyle.entries.forEach { style ->
            val resId = rawResFor(style)
            val id = runCatching { soundPool.load(appContext, resId, 1) }.getOrDefault(0)
            if (id != 0) {
                soundIds[style] = id
            }
        }
    }

    fun play(style: RefreshSoundStyle = RefreshSoundStyle.WaterDrop) {
        val soundId = soundIds[style] ?: return
        if (!loadedIds.contains(soundId)) return
        val am = audioManager
        if (am != null) {
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0) return
        }
        runCatching {
            soundPool.play(soundId, 0.55f, 0.55f, 1, 0, 1.0f)
        }
    }

    private fun rawResFor(style: RefreshSoundStyle): Int = when (style) {
        RefreshSoundStyle.WaterDrop -> R.raw.refresh_pop
        RefreshSoundStyle.BubblePop -> R.raw.refresh_bubble
        RefreshSoundStyle.CrispTick -> R.raw.refresh_tick
        RefreshSoundStyle.LightChime -> R.raw.refresh_chime
        RefreshSoundStyle.SoftSwoosh -> R.raw.refresh_swoosh
        RefreshSoundStyle.WoodTap -> R.raw.refresh_wood
    }
}
