package com.example.parallaxwallpaper

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/**
 * 桌布專用短音效：不播放背景音樂、不建立長時間 MediaPlayer，僅在使用者觸控時觸發。
 * 這樣可保留 WallpaperService 的低打擾與低耗能原則。
 */
class WallpaperSoundEffects(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val hit = pool.load(context, R.raw.asset_hit, 1)
    private val fire = pool.load(context, R.raw.asset_fire, 1)
    private val ice = pool.load(context, R.raw.asset_ice, 1)
    private val lightning = pool.load(context, R.raw.asset_lightning, 1)
    private val poison = pool.load(context, R.raw.asset_poison, 1)

    fun playTap(element: Int = 0) {
        val sound = when (element.mod(5)) {
            1 -> fire
            2 -> ice
            3 -> lightning
            4 -> poison
            else -> hit
        }
        pool.play(sound, 0.34f, 0.34f, 1, 0, 1f)
    }

    fun release() = pool.release()
}
