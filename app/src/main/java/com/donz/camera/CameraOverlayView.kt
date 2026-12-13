package com.donz.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min

class CameraOverlayView(
    context: Context,
    private val listener: Listener
) : View(context) {

    interface Listener {
        fun onCapture()
        fun onSwitchCamera()
        fun onZoom(ratio: Float)
        fun onTorchChanged(enabled: Boolean)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val modes = listOf(
        "SELANG WAKTU", "GERAK LAMBAT", "SINEMATIK",
        "VIDEO", "FOTO", "POTRET", "PANO"
    )
    private var selectedMode = 4
    private var zoomIndex = 0
    private val zoomValues = listOf(1f, 2f, 3f)
    private var flashEnabled = false
    private var liveEnabled = false
    private var formatHeif = true
    private var downX = 0f
    private var downY = 0f
    private var scaleFactor = 1f
    private var horizontalOffset = 0f
    private var logicalHeight = 876f

    private val white = 0xFFFFFFFF.toInt()
    private val muted = 0xBFFFFFFF.toInt()
    private val yellow = 0xFFFFD05A.toInt()
    private val darkGlass = 0xCC303030.toInt()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        // The Figma reference is 402 x 876. Scale it proportionally,
        // keeping additional height available for the camera preview.
        scaleFactor = min(width / 402f, height / 876f)
        if (scaleFactor <= 0f) return
        val logicalWidth = width / scaleFactor
        logicalHeight = height / scaleFactor
        horizontalOffset = (logicalWidth - 402f) / 2f

        val save = canvas.save()
        canvas.scale(scaleFactor, scaleFactor)
        canvas.translate(horizontalOffset, 0f)

        // Black top inset visible in the supplied Figma reference.
        paint.color = android.graphics.Color.BLACK
        canvas.drawRect(0f, 0f, 402f, 85f, paint)

        // Top-left format badge and top-right flash / Live controls.
        pill(canvas, 15f, 95f, 65f, 125f, darkGlass, 16f)
        text(canvas, if (formatHeif) "HEIF·24" else "JPEG", 40f, 114f, 12f, white, true)

        pill(canvas, 290f, 95f, 390f, 125f, darkGlass, 18f)
        drawFlash(canvas, 309f, 110f, flashEnabled)
        drawLive(canvas, 350f, 110f, liveEnabled)

        // Zoom selector, centered above the shutter.
        val zoomY = logicalHeight - 217.5f
        val zoomCenters = listOf(201f, 242f, 273f)
        zoomCenters.forEachIndexed { index, center ->
            if (index == zoomIndex) {
                circle(canvas, center, zoomY, 16f, 0x88909090.toInt())
                text(canvas, "1x", center, zoomY + 5f, 14f, yellow, true)
            } else {
                text(canvas, zoomValues[index].toInt().toString(), center, zoomY + 5f, 14f, white, true)
            }
        }

        // Main shutter and the six-dot control.
        val shutterY = logicalHeight - 145f
        circle(canvas, 202f, shutterY, 42f, 0xFF77716E.toInt())
        circle(canvas, 202f, shutterY, 37f, 0xFFFF0808.toInt())

        circle(canvas, 337f, shutterY, 25f, 0x88777777.toInt())
        drawSixDots(canvas, 337f, shutterY)

        // Gallery, mode selector, and camera switch occupy the bottom row.
        val bottomY = logicalHeight - 52f
        circle(canvas, 65f, bottomY, 25f, 0xFF39FF00.toInt())

        pill(canvas, 94f, bottomY - 23f, 308f, bottomY + 24f, 0xCC171717.toInt(), 25f)
        val activeLabel = modes[selectedMode]
        paint.textSize = 16f
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
        val activeWidth = (paint.measureText(activeLabel) + 34f).coerceIn(72f, 150f)
        pill(canvas, 202f - activeWidth / 2f, bottomY - 23f,
            202f + activeWidth / 2f, bottomY + 24f, 0xFF292929.toInt(), 25f)

        val leftIndex = (selectedMode - 1 + modes.size) % modes.size
        val rightIndex = (selectedMode + 1) % modes.size
        text(canvas, modes[leftIndex], 123f, bottomY + 6f, 13f, muted, true)
        text(canvas, activeLabel, 202f, bottomY + 6f, 16f, yellow, true)
        text(canvas, modes[rightIndex], 281f, bottomY + 6f, 13f, muted, true)

        circle(canvas, 337f, bottomY, 25f, 0xCC333333.toInt())
        drawFlip(canvas, 337f, bottomY)

        canvas.restoreToCount(save)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (width == 0 || height == 0 || scaleFactor <= 0f) return false
        val x = event.x / scaleFactor - horizontalOffset
        val y = event.y / scaleFactor
        val zoomY = logicalHeight - 217.5f
        val shutterY = logicalHeight - 145f
        val bottomY = logicalHeight - 52f

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = x - downX
                if (abs(dx) > 30f && downY >= bottomY - 25f) {
                    selectedMode = (selectedMode + if (dx < 0) 1 else modes.size - 1) % modes.size
                    invalidate()
                    return true
                }
                when {
                    y in 90f..132f && x < 75f -> {
                        formatHeif = !formatHeif
                        invalidate()
                    }
                    y in 90f..132f && x in 290f..330f -> {
                        flashEnabled = !flashEnabled
                        listener.onTorchChanged(flashEnabled)
                        invalidate()
                    }
                    y in 90f..132f && x >= 330f -> {
                        liveEnabled = !liveEnabled
                        invalidate()
                    }
                    abs(y - zoomY) <= 28f && x in 180f..290f -> {
                        zoomIndex = when {
                            x < 221f -> 0
                            x < 258f -> 1
                            else -> 2
                        }
                        listener.onZoom(zoomValues[zoomIndex])
                        invalidate()
                    }
                    abs(y - shutterY) <= 46f && x in 155f..250f -> listener.onCapture()
                    abs(y - shutterY) <= 32f && x in 305f..370f -> invalidate()
                    abs(y - bottomY) <= 30f && x in 310f..365f -> listener.onSwitchCamera()
                    abs(y - bottomY) <= 30f && x in 90f..310f -> {
                        selectedMode = when {
                            x < 160f -> 3
                            x < 245f -> 4
                            else -> 5
                        }
                        invalidate()
                    }
                }
                return true
            }
        }
        return true
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        paint.color = color
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = if (bold) android.graphics.Typeface.create("sans-serif-medium", 0)
                         else android.graphics.Typeface.create("sans-serif", 0)
        c.drawText(value, x, y, paint)
    }

    private fun pill(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, radius: Float) {
        paint.color = color
        c.drawRoundRect(RectF(l, t, r, b), radius, radius, paint)
    }

    private fun circle(c: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        paint.color = color
        c.drawCircle(x, y, radius, paint)
    }

    private fun drawFlash(c: Canvas, x: Float, y: Float, enabled: Boolean) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawLine(x - 5, y - 10, x + 2, y - 1, paint)
        c.drawLine(x + 2, y - 1, x - 2, y - 1, paint)
        c.drawLine(x - 2, y - 1, x + 4, y + 10, paint)
        if (!enabled) c.drawLine(x - 10, y - 12, x + 10, y + 12, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawLive(c: Canvas, x: Float, y: Float, enabled: Boolean) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f
        c.drawCircle(x, y, 7f, paint)
        c.drawCircle(x, y, 3f, paint)
        for (i in 0..7) {
            val angle = Math.toRadians(i * 45.0)
            val sx = x + kotlin.math.cos(angle).toFloat() * 10f
            val sy = y + kotlin.math.sin(angle).toFloat() * 10f
            c.drawLine(sx, sy, x + kotlin.math.cos(angle).toFloat() * 12f, y + kotlin.math.sin(angle).toFloat() * 12f, paint)
        }
        if (!enabled) c.drawLine(x - 11f, y - 12f, x + 11f, y + 12f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSixDots(c: Canvas, x: Float, y: Float) {
        paint.color = white
        for (row in -1..1) for (col in -1..1) {
            if (row == 0 && col == 0) continue
            c.drawCircle(x + col * 7f, y + row * 7f, 2.8f, paint)
        }
        c.drawCircle(x, y, 2.8f, paint)
    }

    private fun drawFlip(c: Canvas, x: Float, y: Float) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawArc(x - 11, y - 9, x + 11, y + 9, 205f, 140f, false, paint)
        c.drawArc(x - 11, y - 9, x + 11, y + 9, 25f, 140f, false, paint)
        paint.style = Paint.Style.FILL
    }
}
