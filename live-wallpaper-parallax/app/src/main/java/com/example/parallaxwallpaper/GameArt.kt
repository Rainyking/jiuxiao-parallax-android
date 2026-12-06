package com.example.parallaxwallpaper

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/**
 * Small lazy sprite cache shared by the wallpaper simulation. Assets are decoded only
 * when first drawn and remain cached for the lifetime of the wallpaper engine.
 */
class GameArt(private val resources: Resources) {
    private val bitmaps = HashMap<Int, Bitmap>()
    private val destination = RectF()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun bitmap(resourceId: Int): Bitmap? = bitmaps[resourceId] ?: BitmapFactory
        .decodeResource(resources, resourceId)?.also { bitmaps[resourceId] = it }

    fun draw(
        canvas: Canvas,
        resourceId: Int,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        alpha: Int = 255,
        rotationDegrees: Float = 0f,
        flipX: Boolean = false
    ) {
        val bitmap = bitmap(resourceId) ?: return
        destination.set(left, top, right, bottom)
        bitmapPaint.alpha = alpha.coerceIn(0, 255)
        val cx = destination.centerX()
        val cy = destination.centerY()
        if (rotationDegrees != 0f || flipX) {
            canvas.save()
            if (rotationDegrees != 0f) canvas.rotate(rotationDegrees, cx, cy)
            if (flipX) canvas.scale(-1f, 1f, cx, cy)
            canvas.drawBitmap(bitmap, null, destination, bitmapPaint)
            canvas.restore()
        } else {
            canvas.drawBitmap(bitmap, null, destination, bitmapPaint)
        }
        bitmapPaint.alpha = 255
    }

    /** Draw a sprite centered in the requested bounds without distorting its aspect ratio. */
    fun drawFit(
        canvas: Canvas,
        resourceId: Int,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        maxHeight: Float,
        alpha: Int = 255,
        rotationDegrees: Float = 0f,
        flipX: Boolean = false
    ) {
        val sprite = bitmap(resourceId) ?: return
        val ratio = sprite.width.toFloat() / sprite.height.toFloat()
        var width = maxWidth.coerceAtLeast(1f)
        var height = width / ratio
        if (height > maxHeight) {
            height = maxHeight.coerceAtLeast(1f)
            width = height * ratio
        }
        draw(canvas, resourceId, centerX - width * 0.5f, centerY - height * 0.5f,
            centerX + width * 0.5f, centerY + height * 0.5f, alpha, rotationDegrees, flipX)
    }
}
