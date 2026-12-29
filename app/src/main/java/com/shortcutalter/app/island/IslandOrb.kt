package com.shortcutalter.app.island

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.SystemClock
import android.view.View
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.FloatingButtonService

/**
 * The assistant's orb, small enough for the island: the same glass bead over an aurora as
 * [FloatingButtonService]'s. While [live] its colours turn and it swells with the voice.
 */
@SuppressLint("ViewConstructor")
class IslandOrb(context: Context, icon: Boolean) : View(context) {
    var live = false
        set(value) {
            field = value
            invalidate()
        }

    private val mic = if (icon) context.getDrawable(R.drawable.sym_mic)?.mutate()?.apply { setTint(Color.WHITE) } else null
    private val aurora = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frost = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x59FFFFFF }
    private val turn = Matrix()
    private var level = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        val c = w / 2f
        aurora.shader = SweepGradient(c, c, FloatingButtonService.AURORA, null)
        frost.shader = RadialGradient(c, c, c, intArrayOf(0, 0, 0x8C0A0A1A.toInt()), null, Shader.TileMode.CLAMP)
        gloss.shader = LinearGradient(0f, w * 0.06f, 0f, w * 0.5f, 0xA0FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
        rim.strokeWidth = resources.displayMetrics.density
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        // Follows the voice at once and settles slowly, so it moves but doesn't flicker.
        level = if (live) maxOf(IslandVoice.level.coerceIn(0f, 1f), level * 0.88f) else 0f
        val r = (c - rim.strokeWidth) * (if (live) 0.82f + 0.18f * level else 1f)
        turn.setRotate(if (live) SystemClock.uptimeMillis() % 6000 * 0.06f else 0f, c, c)
        aurora.shader?.setLocalMatrix(turn)
        canvas.drawCircle(c, c, r, aurora)
        canvas.drawCircle(c, c, r, frost)
        canvas.drawOval(c - r * 0.68f, c - r * 0.92f, c + r * 0.68f, c, gloss)
        canvas.drawCircle(c, c, r, rim)
        mic?.let {
            val half = (width * 0.24f).toInt()
            it.setBounds(c.toInt() - half, c.toInt() - half, c.toInt() + half, c.toInt() + half)
            it.draw(canvas)
        }
        if (live) postInvalidateOnAnimation()
    }
}
