package com.ducmanh.ultra11x.display

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

class EnergyRingView(context: Context) : View(context) {

    private var levelPercent: Int = 0

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = 0xFFE2E8F0.toInt()
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        color = 0xFF059669.toInt()
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0F172A.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 24f
    }

    private val rect = RectF()

    fun setLevel(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        if (levelPercent == clamped) return
        levelPercent = clamped
        arcPaint.color = when {
            clamped >= 50 -> 0xFF059669.toInt()
            clamped >= 20 -> 0xFF0284C7.toInt()
            else -> 0xFFEA580C.toInt()
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        if (size <= 0f) return
        val pad = trackPaint.strokeWidth / 2f + 4f
        val left = (width - size) / 2f + pad
        val top = (height - size) / 2f + pad
        rect.set(left, top, left + size - pad * 2f, top + size - pad * 2f)

        canvas.drawOval(rect, trackPaint)
        val sweep = (levelPercent / 100f) * 360f
        if (sweep > 0f) {
            canvas.drawArc(rect, -90f, sweep, false, arcPaint)
        }

        textPaint.textSize = (size * 0.28f).coerceAtLeast(16f)
        val fm = textPaint.fontMetrics
        val textY = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText("$levelPercent%", width / 2f, textY, textPaint)
    }
}
