package com.example.parallaxwallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class ParallaxWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = ParallaxEngine()

    private data class Particle(
        var x: Float,
        var y: Float,
        val size: Float,
        val speed: Float,
        val sway: Float,
        val phase: Float,
        val rotation: Float
    )

    private inner class ParallaxEngine : Engine(), SensorEventListener {
        private val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        private val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        private val rotationMatrix = FloatArray(9)
        private val orientation = FloatArray(3)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val frameHandler = Handler(mainLooper)
        private val nextFrame = Runnable { drawFrame() }
        private var background: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.background)
        private var glow: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.glow)
        private var foreground: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.foreground)
        private var loadedAssetsVersion = -1L
        private var screenWidth = 1
        private var screenHeight = 1
        private var visible = false
        private var depthStrength = 1f
        private var filteredPitch = 0f
        private var filteredRoll = 0f
        private var targetPitch = 0f
        private var targetRoll = 0f
        private var animationStart = System.nanoTime()
        private var lastFrameNano = System.nanoTime()
        private var lastProgressSaveNano = System.nanoTime()
        private var frameScheduled = false
        private var effect = SettingsActivity.EFFECT_NONE
        private var worldMode = SettingsActivity.MODE_OPEN_WORLD
        private var warEnabled = true
        private val warEngine = StickmanWarEngine(GameArt(this@ParallaxWallpaperService.resources))
        private val threeDScene = ThreeDSceneRenderer()
        private val particles = ArrayList<Particle>()
        private val lowPassAlpha = 0.08f
        private var downX = 0f
        private var downY = 0f
        private var isDragging = false

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (!warEnabled) {
                super.onTouchEvent(event)
                return
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    isDragging = false
                    warEngine.onDragStart(event.x, event.y)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(event.x - downX, event.y - downY) > 20f) {
                        isDragging = true
                    }
                    if (isDragging) {
                        warEngine.onDragMove(event.x, event.y, screenWidth.toFloat(), screenHeight.toFloat())
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        warEngine.onTap(event.x, event.y, screenWidth.toFloat(), screenHeight.toFloat())
                    }
                    warEngine.onDragEnd()
                    isDragging = false
                }
            }
            super.onTouchEvent(event)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                val now = System.nanoTime()
                animationStart = now
                lastFrameNano = now
                reloadSettingsAndAssets(force = true)
                registerSensor()
                drawFrame()
            } else {
                unregisterSensor()
                warEngine.saveProgress(getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE))
                frameHandler.removeCallbacks(nextFrame)
                frameScheduled = false
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            screenWidth = width
            screenHeight = height
            warEngine.reset(width.toFloat(), height.toFloat())
            warEngine.restoreProgress(getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE))
            if (visible) drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            unregisterSensor()
            warEngine.saveProgress(getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE))
            frameHandler.removeCallbacks(nextFrame)
            visible = false
            frameScheduled = false
        }

        private fun registerSensor() {
            rotationSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }

        private fun unregisterSensor() = sensorManager.unregisterListener(this)

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientation)
            targetRoll = orientation[2].coerceIn(-1.1f, 1.1f)
            targetPitch = orientation[1].coerceIn(-1.1f, 1.1f)
            filteredRoll += lowPassAlpha * (targetRoll - filteredRoll)
            filteredPitch += lowPassAlpha * (targetPitch - filteredPitch)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        private fun reloadSettingsAndAssets(force: Boolean = false) {
            val preferences = getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE)
            val version = preferences.getLong(SettingsActivity.ASSETS_VERSION, 0L)
            val newEffect = preferences.getString(SettingsActivity.EFFECT, SettingsActivity.EFFECT_NONE)
                ?: SettingsActivity.EFFECT_NONE
            val newWorldMode = when (preferences.getString(SettingsActivity.WORLD_MODE, SettingsActivity.MODE_OPEN_WORLD)) {
                SettingsActivity.MODE_DUNGEON -> SettingsActivity.MODE_DUNGEON
                SettingsActivity.MODE_INFINITE_TOWER -> SettingsActivity.MODE_INFINITE_TOWER
                else -> SettingsActivity.MODE_OPEN_WORLD
            }
            depthStrength = preferences.getFloat(SettingsActivity.DEPTH_STRENGTH, 1f)
            warEnabled = preferences.getBoolean(SettingsActivity.WAR_ENABLED, true)
            if (!force && version == loadedAssetsVersion && newEffect == effect && newWorldMode == worldMode) return
            if (version != loadedAssetsVersion || force || newWorldMode != worldMode) {
                val sceneResource = when (newWorldMode) {
                    SettingsActivity.MODE_DUNGEON -> R.drawable.background_dungeon
                    SettingsActivity.MODE_INFINITE_TOWER -> R.drawable.background_tower
                    else -> R.drawable.background
                }
                background = loadBitmap(preferences.getString("${SettingsActivity.LAYER_BACKGROUND}_path", null), sceneResource)
                glow = loadBitmap(preferences.getString("${SettingsActivity.LAYER_GLOW}_path", null), R.drawable.glow)
                foreground = loadBitmap(preferences.getString("${SettingsActivity.LAYER_FOREGROUND}_path", null), R.drawable.foreground)
                loadedAssetsVersion = version
            }
            worldMode = newWorldMode
            warEngine.setWorldMode(worldMode)
            if (force || newEffect != effect) {
                effect = newEffect
                resetParticles()
            }
        }

        private fun loadBitmap(path: String?, fallbackResId: Int): Bitmap {
            if (!path.isNullOrBlank()) {
                BitmapFactory.decodeFile(path)?.let { return it }
            }
            return BitmapFactory.decodeResource(resources, fallbackResId)
        }

        private fun resetParticles() {
            particles.clear()
            val count = when (effect) {
                SettingsActivity.EFFECT_SNOW -> 110
                SettingsActivity.EFFECT_CHERRY -> 48
                else -> 0
            }
            repeat(count) {
                particles += Particle(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    size = if (effect == SettingsActivity.EFFECT_SNOW) Random.nextFloat() * 5f + 2f else Random.nextFloat() * 9f + 7f,
                    speed = if (effect == SettingsActivity.EFFECT_SNOW) Random.nextFloat() * 0.00020f + 0.00008f else Random.nextFloat() * 0.00013f + 0.000055f,
                    sway = Random.nextFloat() * 0.035f + 0.012f,
                    phase = Random.nextFloat() * (PI.toFloat() * 2f),
                    rotation = Random.nextFloat() * (PI.toFloat() * 2f)
                )
            }
        }

        private fun drawFrame() {
            if (!visible || frameScheduled) return
            frameScheduled = true
            reloadSettingsAndAssets()
            val now = System.nanoTime()
            val dt = (now - lastFrameNano) / 1_000_000_000f
            lastFrameNano = now
            val elapsed = (now - animationStart) / 1_000_000_000f
            val pulsePhase = elapsed * (2f * PI.toFloat() / 4f)
            val glowAlpha = 0.70f + 0.30f * ((sin(pulsePhase) + 1f) / 2f)
            val canvas = try { surfaceHolder.lockCanvas() } catch (_: Exception) { null }
            if (canvas != null) {
                try {
                    canvas.drawColor(0xFF080A10.toInt())
                    drawLayer(canvas, background, 0.05f, 1f, false)
                    threeDScene.draw(
                        canvas = canvas,
                        width = screenWidth.toFloat(),
                        height = screenHeight.toFloat(),
                        elapsed = elapsed,
                        roll = filteredRoll,
                        pitch = filteredPitch,
                        depthStrength = depthStrength
                    )
                    drawLayer(canvas, glow, 0.12f, glowAlpha, false)
                    drawParticles(canvas, elapsed)
                    drawForegroundWithShadow(canvas)
                    if (warEnabled) {
                        warEngine.updateAndDraw(canvas, screenWidth.toFloat(), screenHeight.toFloat(), dt, filteredRoll)
                        if (now - lastProgressSaveNano >= 5_000_000_000L) {
                            warEngine.saveProgress(getSharedPreferences(SettingsActivity.PREFERENCES, MODE_PRIVATE))
                            lastProgressSaveNano = now
                        }
                    }
                } finally {
                    surfaceHolder.unlockCanvasAndPost(canvas)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                surfaceHolder.surface.setFrameRate(30f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
            }
            frameScheduled = false
            if (visible) frameHandler.postDelayed(nextFrame, 33L)
        }

        private fun drawParticles(canvas: Canvas, elapsed: Float) {
            if (particles.isEmpty()) return
            particlePaint.style = Paint.Style.FILL
            particles.forEach { particle ->
                particle.y += particle.speed * 16f
                if (particle.y > 1.08f) {
                    particle.y = -0.08f
                    particle.x = Random.nextFloat()
                }
                val x = particle.x * screenWidth + sin(elapsed * 0.8f + particle.phase) * particle.sway * screenWidth
                val y = particle.y * screenHeight
                if (effect == SettingsActivity.EFFECT_SNOW) {
                    particlePaint.color = 0xDDF5FBFF.toInt()
                    canvas.drawCircle(x, y, particle.size, particlePaint)
                    canvas.drawCircle(x - particle.size * 0.8f, y - particle.size * 0.4f, particle.size * 0.35f, particlePaint)
                } else {
                    drawCherryPetal(canvas, x, y, particle, elapsed)
                }
            }
        }

        private fun drawCherryPetal(canvas: Canvas, x: Float, y: Float, particle: Particle, elapsed: Float) {
            canvas.save()
            canvas.rotate((particle.rotation + elapsed * 35f) % 360f, x, y)
            particlePaint.color = if (particle.phase > PI.toFloat()) 0xFFE88FA8.toInt() else 0xFFF6B3C4.toInt()
            particlePaint.style = Paint.Style.FILL
            canvas.drawOval(x - particle.size * 0.55f, y - particle.size, x + particle.size * 0.55f, y + particle.size, particlePaint)
            particlePaint.color = 0x66FFFFFF
            canvas.drawCircle(x - particle.size * 0.18f, y - particle.size * 0.38f, particle.size * 0.16f, particlePaint)
            canvas.restore()
        }

        private fun drawLayer(canvas: Canvas, bitmap: Bitmap, amount: Float, alpha: Float, opposite: Boolean) {
            val direction = if (opposite) -1f else 1f
            val offsetX = filteredRoll * screenWidth * amount * depthStrength * direction
            val offsetY = filteredPitch * screenHeight * amount * depthStrength
            drawCoverBitmap(canvas, bitmap, offsetX, offsetY, alpha, paint)
        }

        private fun drawForegroundWithShadow(canvas: Canvas) {
            val offsetX = -filteredRoll * screenWidth * 0.25f * depthStrength
            val offsetY = filteredPitch * screenHeight * 0.25f * depthStrength
            val shadowX = offsetX - filteredRoll * screenWidth * 0.08f * depthStrength + 8f
            val shadowY = offsetY + filteredPitch * screenHeight * 0.08f * depthStrength + 14f
            paint.color = 0xFF000000.toInt()
            drawCoverBitmap(canvas, foreground, shadowX, shadowY, 0.22f, paint)
            paint.color = android.graphics.Color.WHITE
            drawCoverBitmap(canvas, foreground, offsetX, offsetY, 1f, paint)
        }

        private fun drawCoverBitmap(canvas: Canvas, bitmap: Bitmap, dx: Float, dy: Float, alpha: Float, targetPaint: Paint) {
            val scale = maxOf(screenWidth.toFloat() / bitmap.width, screenHeight.toFloat() / bitmap.height)
            val scaledWidth = bitmap.width * scale
            val scaledHeight = bitmap.height * scale
            val left = (screenWidth - scaledWidth) / 2f + dx
            val top = (screenHeight - scaledHeight) / 2f + dy
            targetPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + scaledWidth, top + scaledHeight), targetPaint)
        }
    }
}
