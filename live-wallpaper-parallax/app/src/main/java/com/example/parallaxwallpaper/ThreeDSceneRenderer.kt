package com.example.parallaxwallpaper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Wallpaper-first 3D renderer.
 *
 * The scene uses real x/y/z coordinates and perspective projection, but renders
 * with Canvas instead of a continuously active GL context. This keeps the
 * service compatible with API 23 launchers and lets the existing combat engine
 * remain in front of the scene.
 */
class ThreeDSceneRenderer {
    private data class V3(val x: Float, val y: Float, val z: Float)
    private data class P2(val x: Float, val y: Float, val depth: Float)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    private var time = 0f

    fun draw(canvas: Canvas, width: Float, height: Float, elapsed: Float, roll: Float, pitch: Float, depthStrength: Float) {
        time = elapsed
        val cx = width * .5f
        val horizon = height * .43f
        val scale = (width / 1080f).coerceIn(.62f, 1.15f)
        val cameraRoll = roll.coerceIn(-1.1f, 1.1f) * depthStrength
        val cameraPitch = pitch.coerceIn(-1.1f, 1.1f) * depthStrength

        drawAtmosphere(canvas, width, height, cx, horizon, scale)
        drawStars(canvas, width, height, cx, horizon, scale, cameraRoll, cameraPitch)
        drawDepthBands(canvas, width, height, cx, horizon, scale, cameraRoll, cameraPitch)
    }

    private fun project(v: V3, cx: Float, horizon: Float, scale: Float, roll: Float, pitch: Float): P2 {
        val z = (v.z + 1.2f).coerceAtLeast(.7f)
        val perspective = 6.6f / z
        val shiftedX = v.x + roll * z * .25f
        val shiftedY = v.y + pitch * z * .18f
        return P2(cx + shiftedX * perspective * 92f * scale, horizon - shiftedY * perspective * 92f * scale, z)
    }

    private fun drawAtmosphere(canvas: Canvas, width: Float, height: Float, cx: Float, horizon: Float, scale: Float) {
        fill.color = 0x26152E42
        canvas.drawRect(0f, 0f, width, horizon + height * .14f, fill)
        fill.color = 0x344B6C76
        canvas.drawCircle(cx, height * .22f, width * .12f, fill)
        fill.color = 0x224CD5C0
        canvas.drawCircle(cx - width * .18f, height * .31f, width * .17f, fill)
        fill.color = 0x183C75A3
        canvas.drawCircle(cx + width * .22f, height * .36f, width * .20f, fill)
    }

    private fun drawStars(canvas: Canvas, width: Float, height: Float, cx: Float, horizon: Float, scale: Float, roll: Float, pitch: Float) {
        fill.style = Paint.Style.FILL
        for (i in 0 until 34) {
            val phase = i * 1.731f
            val x = (sin(phase * 2.7f) * .5f + .5f) * width + roll * width * .025f
            val y = (sin(phase * 1.17f) * .5f + .5f) * horizon * .86f + pitch * height * .02f
            val r = (1.0f + ((sin(time * .8f + phase) + 1f) * .55f)) * scale
            fill.color = if (i % 5 == 0) 0xD8FFE9B0.toInt() else 0x9AB7E6E5.toInt()
            canvas.drawCircle(x, y, r, fill)
        }
    }

    private fun drawDepthBands(canvas: Canvas, width: Float, height: Float, cx: Float, horizon: Float, scale: Float, roll: Float, pitch: Float) {
        // Subtle depth cues only: no artificial rocks or hard grid lines.
        for (i in 0..3) {
            val z = 2.5f + i * 3.6f
            val center = project(V3(roll * .35f, -.25f + pitch * .12f, z), cx, horizon, scale, roll, pitch)
            val rx = width * (.26f + i * .09f)
            val ry = height * (.035f + i * .009f)
            stroke.color = ((0x20 - i * 3) shl 24) or 0x003D9E98
            stroke.strokeWidth = (1.2f - i * .12f).coerceAtLeast(.5f) * scale
            canvas.drawOval(RectF(center.x - rx, center.y - ry, center.x + rx, center.y + ry), stroke)
        }
        fill.color = 0x122A7A78
        canvas.drawOval(RectF(0f, horizon + height * .08f, width, height * .86f), fill)
    }

}
