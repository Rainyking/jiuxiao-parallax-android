package com.example.parallaxwallpaper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
    private data class Rock(val x: Float, val y: Float, val z: Float, val scale: Float, val color: Int)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val rocks = listOf(
        Rock(-3.2f, 1.0f, 7.8f, 1.2f, 0xFF344F5B.toInt()),
        Rock(2.8f, 0.9f, 8.6f, 1.5f, 0xFF3D5962.toInt()),
        Rock(-1.9f, 0.2f, 5.2f, .55f, 0xFF58747A.toInt()),
        Rock(1.35f, .35f, 4.6f, .72f, 0xFF6B596D.toInt()),
        Rock(4.1f, 1.2f, 11.5f, 1.8f, 0xFF263F4D.toInt())
    )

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
        drawPerspectiveGround(canvas, width, height, cx, horizon, scale, cameraRoll, cameraPitch)

        // Far-to-near ordering is explicit so the projected faces read as 3D.
        rocks.sortedByDescending { it.z }.forEach { drawRock(canvas, it, cx, horizon, scale, cameraRoll, cameraPitch) }
        drawFloatingIsland(canvas, cx, horizon - height * .055f, scale, cameraRoll, cameraPitch)
        drawCrystalRing(canvas, cx + width * .22f, horizon - height * .04f, scale, cameraRoll, cameraPitch)
        drawCrystalRing(canvas, cx - width * .24f, horizon + height * .06f, scale, cameraRoll, cameraPitch)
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

    private fun drawPerspectiveGround(canvas: Canvas, width: Float, height: Float, cx: Float, horizon: Float, scale: Float, roll: Float, pitch: Float) {
        val groundTop = horizon + height * .015f
        val groundBottom = height * .82f
        fill.color = 0x4011222C
        canvas.drawRect(0f, groundTop, width, groundBottom, fill)
        stroke.color = 0x6645A99E
        stroke.strokeWidth = 1.2f * scale
        for (x in -6..6) {
            val near = project(V3(x * .85f, -1.0f, 1.0f), cx, horizon, scale, roll, pitch)
            val far = project(V3(x * 1.6f, -.05f, 14f), cx, horizon, scale, roll, pitch)
            canvas.drawLine(near.x, near.y, far.x, far.y, stroke)
        }
        for (i in 0..7) {
            val z = 1.3f + i * 1.65f
            val left = project(V3(-6.8f, -.94f, z), cx, horizon, scale, roll, pitch)
            val right = project(V3(6.8f, -.94f, z), cx, horizon, scale, roll, pitch)
            canvas.drawLine(left.x, left.y, right.x, right.y, stroke)
        }
    }

    private fun drawRock(canvas: Canvas, rock: Rock, cx: Float, horizon: Float, scale: Float, roll: Float, pitch: Float) {
        val s = rock.scale
        val base = V3(rock.x, rock.y, rock.z)
        val top = project(V3(rock.x, rock.y + s * .72f, rock.z), cx, horizon, scale, roll, pitch)
        val p1 = project(V3(rock.x - s * .7f, rock.y, rock.z - s * .22f), cx, horizon, scale, roll, pitch)
        val p2 = project(V3(rock.x + s * .72f, rock.y, rock.z - s * .18f), cx, horizon, scale, roll, pitch)
        val p3 = project(V3(rock.x + s * .5f, rock.y, rock.z + s * .32f), cx, horizon, scale, roll, pitch)
        val p4 = project(V3(rock.x - s * .55f, rock.y, rock.z + s * .3f), cx, horizon, scale, roll, pitch)
        val bottom = project(V3(rock.x, rock.y - s * .46f, rock.z), cx, horizon, scale, roll, pitch)
        fill.color = rock.color
        path(canvas, top, p2, bottom, p1)
        fill.color = darken(rock.color, .70f)
        path(canvas, p1, bottom, p4)
        fill.color = lighten(rock.color, 1.18f)
        path(canvas, top, p1, p4, p3, p2)
        stroke.color = 0x8874D9C8.toInt()
        stroke.strokeWidth = .8f * scale
        canvas.drawLine(top.x, top.y, bottom.x, bottom.y, stroke)
        @Suppress("UNUSED_VARIABLE") val ignored = base
    }

    private fun drawFloatingIsland(canvas: Canvas, cx: Float, y: Float, scale: Float, roll: Float, pitch: Float) {
        val z = 5.7f
        val top = project(V3(0f, .78f, z), cx, y, scale, roll, pitch)
        val l = project(V3(-2.1f, .6f, z), cx, y, scale, roll, pitch)
        val r = project(V3(2.1f, .6f, z), cx, y, scale, roll, pitch)
        val point = project(V3(0f, -.2f, z + .25f), cx, y, scale, roll, pitch)
        fill.color = 0xCC294A50.toInt(); path(canvas, top, r, point, l)
        fill.color = 0xAA142C38.toInt(); path(canvas, l, point, top)
        stroke.color = 0xAA70E3C5.toInt(); stroke.strokeWidth = 1.4f * scale
        canvas.drawLine(l.x, l.y, r.x, r.y, stroke)
    }

    private fun drawCrystalRing(canvas: Canvas, x: Float, y: Float, scale: Float, roll: Float, pitch: Float) {
        val pulse = 1f + sin(time * 1.4f + x) * .08f
        stroke.color = 0x996DE7D2.toInt(); stroke.strokeWidth = 1.6f * scale
        canvas.drawOval(RectF(x - 32f * scale * pulse, y - 10f * scale, x + 32f * scale * pulse, y + 10f * scale), stroke)
        canvas.drawOval(RectF(x - 22f * scale, y - 30f * scale * pulse, x + 22f * scale, y + 30f * scale * pulse), stroke)
        fill.color = 0xCC7FFFE0.toInt()
        canvas.drawCircle(x + roll * 18f, y + pitch * 13f, 3.5f * scale, fill)
    }

    private fun path(canvas: Canvas, vararg points: P2) {
        if (points.isEmpty()) return
        val p = Path(); p.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) p.lineTo(points[i].x, points[i].y)
        p.close(); canvas.drawPath(p, fill)
    }

    private fun darken(color: Int, factor: Float): Int = shade(color, factor)
    private fun lighten(color: Int, factor: Float): Int = shade(color, factor)
    private fun shade(color: Int, factor: Float): Int {
        val r = (((color shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((color shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (color and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
    }
}
