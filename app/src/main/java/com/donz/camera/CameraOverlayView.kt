package com.donz.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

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
    private var zoomIndex = 1
    private val zoomValues = listOf(0.5f, 1f, 2f, 3f)
    private var flashEnabled = false
    private var liveEnabled = true
    private var formatHeif = true
    private var downX = 0f
    private var downY = 0f

    private val white = 0xFFFFFFFF.toInt()
    private val muted = 0xBFFFFFFF.toInt()
    private val yellow = 0xFFFFD54A.toInt()
    private val darkGlass = 0x99303030.toInt()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val save = canvas.save()
        canvas.scale(width / 402f, height / 876f)

        // Format and top controls
        pill(canvas, 14f, 42f, 58f, 70f, darkGlass, 14f)
        text(canvas, if (formatHeif) "HEIF·24" else "JPEG", 43f, 60f, 11f, white, true)

        pill(canvas, 258f, 42f, 388f, 72f, darkGlass, 16f)
        drawFlash(canvas, 280f, 57f)
        text(canvas, if (flashEnabled) "ON" else "AUTO", 300f, 61f, 10f, white, false)
        drawLive(canvas, 349f, 57f)
        text(canvas, if (liveEnabled) "LIVE" else "OFF", 371f, 61f, 10f, white, false)

        // Zoom selector
        circle(canvas, 201f, 644f, 22f, 0x99303030.toInt())
        text(canvas, zoomValues[zoomIndex].toString() + "x", 201f, 648f, 13f, white, true)

        // Main shutter
        circle(canvas, 201f, 728f, 42f, white)
        circle(canvas, 201f, 728f, 35f, 0xFFFF3038.toInt())

        // Quick controls
        circle(canvas, 334f, 728f, 27f, 0x99303030.toInt())
        drawGrid(canvas, 334f, 728f)

        // Bottom glass mode rail
        pill(canvas, 24f, 790f, 378f, 852f, 0xB51B1B1B.toInt(), 31f)
        circle(canvas, 36f, 821f, 22f, 0xFF9BFF00.toInt())
        text(canvas, "▣", 36f, 827f, 19f, 0xFF202020.toInt(), true)

        val visible = listOf(selectedMode - 1, selectedMode, selectedMode + 1)
        val centers = listOf(122f, 201f, 280f)
        visible.forEachIndexed { index, modeIndex ->
            if (modeIndex in modes.indices) {
                val active = modeIndex == selectedMode
                text(
                    canvas, modes[modeIndex], centers[index], 826f,
                    if (active) 13f else 11f,
                    if (active) yellow else muted, active
                )
            }
        }
        circle(canvas, 366f, 821f, 21f, 0x66303030)
        drawFlip(canvas, 366f, 821f)

        canvas.restoreToCount(save)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x * 402f / width
        val y = event.y * 876f / height
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = x - downX
                if (kotlin.math.abs(dx) > 35f && downY > 760f) {
                    selectedMode = (selectedMode + if (dx < 0) 1 else -1 + modes.size) % modes.size
                    selectedMode = (selectedMode + modes.size) % modes.size
                    invalidate()
                    return true
                }
                when {
                    y in 35f..85f && x < 90f -> {
                        formatHeif = !formatHeif
                        invalidate()
                    }
                    y in 35f..85f && x in 250f..320f -> {
                        flashEnabled = !flashEnabled
                        listener.onTorchChanged(flashEnabled)
                        invalidate()
                    }
                    y in 35f..85f && x >= 320f -> {
                        liveEnabled = !liveEnabled
                        invalidate()
                    }
                    y in 610f..680f && x in 155f..247f -> {
                        zoomIndex = (zoomIndex + 1) % zoomValues.size
                        listener.onZoom(zoomValues[zoomIndex])
                        invalidate()
                    }
                    y in 680f..775f && x in 145f..257f -> listener.onCapture()
                    y in 680f..775f && x > 295f -> listener.onSwitchCamera()
                    y >= 780f && x in 70f..330f -> {
                        val newIndex = when {
                            x < 160f -> (selectedMode - 1 + modes.size) % modes.size
                            x > 242f -> (selectedMode + 1) % modes.size
                            else -> selectedMode
                        }
                        selectedMode = newIndex
                        invalidate()
                    }
                    y >= 780f && x > 330f -> listener.onSwitchCamera()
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

    private fun drawFlash(c: Canvas, x: Float, y: Float) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawLine(x - 5, y - 10, x + 2, y - 1, paint)
        c.drawLine(x + 2, y - 1, x - 2, y - 1, paint)
        c.drawLine(x - 2, y - 1, x + 4, y + 10, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawLive(c: Canvas, x: Float, y: Float) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f
        c.drawCircle(x, y, 7f, paint)
        c.drawCircle(x, y, 3f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawGrid(c: Canvas, x: Float, y: Float) {
        paint.color = white
        for (row in -1..1) for (col in -1..1) {
            c.drawCircle(x + col * 7f, y + row * 7f, 2f, paint)
        }
    }

    private fun drawFlip(c: Canvas, x: Float, y: Float) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawArc(x - 10, y - 9, x + 10, y + 9, 205f, 140f, false, paint)
        c.drawArc(x - 10, y - 9, x + 10, y + 9, 25f, 140f, false, paint)
        paint.style = Paint.Style.FILL
    }
}
