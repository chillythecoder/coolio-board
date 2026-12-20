package com.coolio.soundboard

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("coolio_prefs", Context.MODE_PRIVATE)

    var masterVolume: Float
        get() = sp.getFloat("master", 1f)
        set(v) = sp.edit().putFloat("master", v.coerceIn(0f, 1f)).apply()

    /** Index into Palette accents. */
    var accent: Int
        get() = sp.getInt("accent", 0)
        set(v) = sp.edit().putInt("accent", v).apply()

    /** Request transient audio focus while sounds play (may lower other apps' volume). */
    var useAudioFocus: Boolean
        get() = sp.getBoolean("focus", false)
        set(v) = sp.edit().putBoolean("focus", v).apply()

    /** Extra gain in dB (0..12) applied with LoudnessEnhancer. */
    var boostDb: Int
        get() = sp.getInt("boost", 0)
        set(v) = sp.edit().putInt("boost", v.coerceIn(0, 12)).apply()

    var lastCategory: Long
        get() = sp.getLong("last_category", -1L)
        set(v) = sp.edit().putLong("last_category", v).apply()

    fun clearAll() = sp.edit().clear().apply()
}
