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
    private var zoomIndex = 1
    private val zoomValues = listOf(0.5f, 1f, 2f, 3f)
    private var flashEnabled = false
    private var liveEnabled = true
    private var formatHeif = true
    private var downX = 0f
    private var downY = 0f
    private var scaleFactor = 1f
    private var horizontalOffset = 0f
    private var logicalHeight = 876f

    private val white = 0xFFFFFFFF.toInt()
    private val muted = 0xBFFFFFFF.toInt()
    private val yellow = 0xFFFFD54A.toInt()
    private val darkGlass = 0x99303030.toInt()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        // Keep the Figma design proportions. Extra screen space is absorbed
        // by the camera preview instead of stretching the controls.
        scaleFactor = min(width / 402f, height / 876f)
        if (scaleFactor <= 0f) return
        val logicalWidth = width / scaleFactor
        logicalHeight = height / scaleFactor
        horizontalOffset = (logicalWidth - 402f) / 2f

        val save = canvas.save()
        canvas.scale(scaleFactor, scaleFactor)
        canvas.translate(horizontalOffset, 0f)

        // Top controls stay inset from the physical screen edges.
        pill(canvas, 14f, 42f, 72f, 70f, darkGlass, 14f)
        text(canvas, if (formatHeif) "HEIF·24" else "JPEG", 43f, 60f, 11f, white, true)

        pill(canvas, 258f, 42f, 388f, 72f, darkGlass, 16f)
        drawFlash(canvas, 280f, 57f)
        text(canvas, if (flashEnabled) "ON" else "AUTO", 300f, 61f, 10f, white, false)
        drawLive(canvas, 349f, 57f)
        text(canvas, if (liveEnabled) "LIVE" else "OFF", 371f, 61f, 10f, white, false)

        // Bottom controls are anchored to the available screen height.
        val zoomY = logicalHeight - 232f
        val zoomTextY = zoomY + 4f
        val zoomCenters = listOf(135f, 179f, 223f, 267f)
        zoomCenters.forEachIndexed { index, center ->
            if (index == zoomIndex) circle(canvas, center, zoomY, 19f, 0xAAFFFFFF.toInt())
            else circle(canvas, center, zoomY, 17f, 0x66303030.toInt())
            text(canvas, zoomValues[index].toString() + "x", center, zoomTextY, 12f,
                if (index == zoomIndex) 0xFF171717.toInt() else white, index == zoomIndex)
        }

        val shutterY = logicalHeight - 148f
        circle(canvas, 201f, shutterY, 42f, white)
        circle(canvas, 201f, shutterY, 35f, 0xFFFF3038.toInt())

        circle(canvas, 105f, shutterY, 26f, 0xFF9BFF00.toInt())
        text(canvas, "▣", 105f, shutterY + 7f, 21f, 0xFF202020.toInt(), true)

        circle(canvas, 297f, shutterY, 26f, 0x99303030.toInt())
        drawFlip(canvas, 297f, shutterY)

        val railTop = logicalHeight - 86f
        val railBottom = logicalHeight - 24f
        pill(canvas, 24f, railTop, 378f, railBottom, 0xB51B1B1B.toInt(), 31f)

        val visible = listOf(selectedMode - 1, selectedMode, selectedMode + 1)
        val centers = listOf(122f, 201f, 280f)
        visible.forEachIndexed { index, modeIndex ->
            if (modeIndex in modes.indices) {
                val active = modeIndex == selectedMode
                text(
                    canvas, modes[modeIndex], centers[index], railTop + 36f,
                    if (active) 13f else 11f,
                    if (active) yellow else muted, active
                )
            }
        }

        canvas.restoreToCount(save)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (width == 0 || height == 0 || scaleFactor <= 0f) return false
        val x = event.x / scaleFactor - horizontalOffset
        val y = event.y / scaleFactor
        val zoomY = logicalHeight - 232f
        val shutterY = logicalHeight - 148f
        val railTop = logicalHeight - 86f

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = x - downX
                if (abs(dx) > 35f && downY >= railTop - 10f) {
                    selectedMode = (selectedMode + if (dx < 0) 1 else modes.size - 1) % modes.size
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
                    abs(y - zoomY) <= 35f && x in 105f..295f -> {
                        zoomIndex = when {
                            x < 157f -> 0
                            x < 201f -> 1
                            x < 245f -> 2
                            else -> 3
                        }
                        listener.onZoom(zoomValues[zoomIndex])
                        invalidate()
                    }
                    abs(y - shutterY) <= 48f && x in 150f..252f -> listener.onCapture()
                    abs(y - shutterY) <= 48f && x > 265f -> listener.onSwitchCamera()
                    y >= railTop && x in 70f..330f -> {
                        selectedMode = when {
                            x < 160f -> (selectedMode - 1 + modes.size) % modes.size
                            x > 242f -> (selectedMode + 1) % modes.size
                            else -> selectedMode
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

    private fun drawFlip(c: Canvas, x: Float, y: Float) {
        paint.color = white
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawArc(x - 10, y - 9, x + 10, y + 9, 205f, 140f, false, paint)
        c.drawArc(x - 10, y - 9, x + 10, y + 9, 25f, 140f, false, paint)
        paint.style = Paint.Style.FILL
    }
}
