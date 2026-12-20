package com.coolio.soundboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.graphics.ColorUtils

class Palette(val accent: Int) {
    val bg = 0xFF000000.toInt()
    val card = 0xFF1C1C1C.toInt()
    val cardHover = 0xFF2C2C2C.toInt()
    val text = 0xFFFFFFFF.toInt()
    val sub = 0xFF9E9E9E.toInt()
    val onAccent = 0xFF000000.toInt()

    companion object {
        val NAMES = listOf("White", "Blue", "Green", "Orange")
        private val ACCENTS = intArrayOf(
            0xFFFFFFFF.toInt(), 0xFF4FA3FF.toInt(), 0xFF4CD08A.toInt(), 0xFFFFA24C.toInt()
        )

        fun of(index: Int) = Palette(ACCENTS[index.coerceIn(0, ACCENTS.size - 1)])
        fun accentAt(index: Int) = ACCENTS[index.coerceIn(0, ACCENTS.size - 1)]
    }
}

/** Small view factory shared by the activity and the adapter. Everything is built in code. */
class Ui(val ctx: Context, val pal: Palette) {
    fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    fun stateBg(base: Int, hover: Int, radius: Int) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), shape(hover, radius))
        addState(intArrayOf(android.R.attr.state_hovered), shape(hover, radius))
        addState(intArrayOf(android.R.attr.state_focused), shape(hover, radius))
        addState(intArrayOf(), shape(base, radius))
    }

    fun pill(label: String, filled: Boolean = false, danger: Boolean = false): TextView = TextView(ctx).apply {
        text = label
        textSize = 18f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        minHeight = dp(56)
        setPadding(dp(24), dp(8), dp(24), dp(8))
        isClickable = true
        isFocusable = true
        val base = if (danger) 0xFFB3261E.toInt() else if (filled) pal.accent else pal.card
        val hover = if (danger) 0xFFD0392F.toInt()
        else if (filled) ColorUtils.blendARGB(pal.accent, 0xFFFFFFFF.toInt(), 0.25f)
        else pal.cardHover
        background = stateBg(base, hover, dp(28))
        setTextColor(if (filled && !danger) pal.onAccent else pal.text)
    }

    fun styleSeek(sb: SeekBar) {
        sb.progressTintList = ColorStateList.valueOf(pal.accent)
        sb.thumbTintList = ColorStateList.valueOf(pal.accent)
        sb.progressBackgroundTintList = ColorStateList.valueOf(0xFF3A3A3A.toInt())
        sb.setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    fun edit(initial: String, hintText: String): EditText = EditText(ctx).apply {
        setText(initial)
        hint = hintText
        isSingleLine = true
        textSize = 18f
        setTextColor(pal.text)
        setHintTextColor(pal.sub)
        setSelectAllOnFocus(true)
        setPadding(dp(20), dp(10), dp(20), dp(10))
        background = shape(pal.cardHover, dp(28))
    }
}
