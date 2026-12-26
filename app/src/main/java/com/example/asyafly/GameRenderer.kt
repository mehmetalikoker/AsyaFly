package com.example.asyafly

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

class Confetti(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Color) {
    var life = 1f
}

private val confettiColors =
    listOf(Color(0xFFFF5D8F), Color(0xFFFFC233), Color(0xFF3DCB7F), Color(0xFF7A6BFF), Color.White)

/** Motorun dışında kalan, yalnızca görsel olan durum. */
class Effects {
    val confetti = ArrayList<Confetti>()
    var time = 0f
    var sinceFlap = 10f
    private var sinceScore = SCORE_FACE_SECONDS

    /** Basketten sonra ikinci fotoğrafın gösterildiği süre. */
    val showScoreFace get() = sinceScore < SCORE_FACE_SECONDS

    fun onScore() {
        sinceScore = 0f
    }

    fun reset() {
        sinceScore = SCORE_FACE_SECONDS
        confetti.clear()
    }

    fun burst(x: Float, y: Float, count: Int) = repeat(count) {
        confetti += Confetti(
            x, y, Random.nextFloat() * 700f - 350f, -Random.nextFloat() * 520f - 60f, confettiColors.random()
        )
    }

    fun update(dt: Float) {
        time += dt
        sinceFlap += dt
        sinceScore += dt
        for (c in confetti) {
            c.vy += 1100f * dt
            c.x += c.vx * dt
            c.y += c.vy * dt
            c.life -= dt * 1.1f
        }
        confetti.removeAll { it.life <= 0f }
    }

    private companion object {
        const val SCORE_FACE_SECONDS = 0.4f
    }
}

private val rimColor = Color(0xFFFF5A36)
private val waitingColor = Color(0xFF9FB4C2)

fun DrawScope.drawGame(
    engine: GameEngine, effects: Effects, face: ImageBitmap?, weather: Weather, playing: Boolean
) {
    val unit = size.height / Tuning.WORLD_HEIGHT
    val width = size.width / unit
    drawRect(Brush.verticalGradient(listOf(weather.skyTop, weather.skyBottom)))
    scale(unit, unit, pivot = Offset.Zero) {
        val camera = engine.x - width * 0.3f
        drawSkyDetails(weather, effects.time, width)
        drawTornado(weather, effects.time, width)
        drawClouds(camera, width, weather.cloud)
        drawSnowmen(weather, camera, width)
        drawGround(camera, width, weather)
        val ballY = if (playing) engine.y else engine.y + sin(effects.time * 3f) * 14f
        translate(left = -camera) {
            val visible = if (playing) engine.hoops.filter {
                it.x > camera - 150f && it.x < camera + width + 150f
            } else emptyList()
            val next = engine.nextHoop
            visible.forEach { drawHoop(it, it === next, front = false) }
            drawBall(engine.x, ballY, if (playing) engine.vy else 0f, effects, face, playing)
            visible.forEach { drawHoop(it, it === next, front = true) }
            for (c in effects.confetti) {
                rotate(c.life * 720f, Offset(c.x, c.y)) {
                    drawRect(
                        c.color.copy(alpha = c.life.coerceIn(0f, 1f)),
                        Offset(c.x - 5f, c.y - 4f), Size(10f, 8f)
                    )
                }
            }
        }
        drawRain(weather, effects.time, width)
        drawSnow(weather, effects.time, width)
    }
}

private fun DrawScope.drawClouds(camera: Float, width: Float, color: Color) {
    val spacing = 310f
    val scroll = camera * 0.25f
    for (i in floor((scroll - 200f) / spacing).toInt()..ceil((scroll + width + 200f) / spacing).toInt()) {
        val x = i * spacing - scroll
        val y = 110f + Math.floorMod(i * 137, 420)
        drawCircle(color, 30f, Offset(x - 38f, y))
        drawCircle(color, 42f, Offset(x, y - 14f))
        drawCircle(color, 28f, Offset(x + 42f, y + 2f))
        drawRoundRect(color, Offset(x - 66f, y), Size(136f, 30f), CornerRadius(15f))
    }
}

private fun DrawScope.drawGround(camera: Float, width: Float, weather: Weather) {
    val top = Tuning.FLOOR_Y
    drawRect(weather.grass, Offset(0f, top), Size(width, Tuning.WORLD_HEIGHT - top))
    val stripe = 60f
    for (i in floor(camera / stripe).toInt()..ceil((camera + width) / stripe).toInt()) {
        if (i % 2 == 0) drawRect(weather.grassLight, Offset(i * stripe - camera, top), Size(stripe, 26f))
    }
    drawRect(weather.grassDark, Offset(0f, top + 26f), Size(width, 6f))
}

private fun DrawScope.drawHoop(hoop: Hoop, isNext: Boolean, front: Boolean) {
    val alpha = if (hoop.state == HoopState.SCORED) 1f - hoop.age / 0.45f else 1f
    if (alpha <= 0f) return
    val w = Tuning.HOOP_HALF_WIDTH
    val h = 20f
    val color = (if (isNext || hoop.state == HoopState.SCORED) rimColor else waitingColor).copy(alpha = alpha)
    val net = (if (front) Color.White else Color(0xFFDDEAF2)).copy(alpha = alpha * 0.95f)
    val drop = if (hoop.state == HoopState.SCORED) hoop.age * 140f else 0f
    translate(hoop.x, hoop.y + drop) {
        rotate(hoop.angle.toDegrees(), Offset.Zero) {
            val sag = if (front) h else -h
            val depth = 88f
            val bottom = w * 0.58f
            // Çemberin ön/arka yayı üzerindeki nokta
            fun rim(t: Float) = Offset(t * w, sag * kotlin.math.sqrt(1f - t * t))
            fun low(t: Float) = Offset(t * bottom, depth + sag * 0.5f * kotlin.math.sqrt(1f - t * t))
            val n = 6
            for (i in 0 until n) {
                val a = -1f + 2f * i / n
                val b = -1f + 2f * (i + 1) / n
                drawLine(net, rim(a), low(b), 3f, StrokeCap.Round)
                drawLine(net, rim(b), low(a), 3f, StrokeCap.Round)
            }
            drawArc(
                color, if (front) 0f else 180f, 180f, false,
                Offset(-w, -h), Size(2 * w, 2 * h), style = Stroke(12f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawBall(
    x: Float, y: Float, vy: Float, effects: Effects, face: ImageBitmap?, playing: Boolean
) {
    val r = Tuning.BALL_RADIUS
    // Dokununca kanatlar hızla aşağı iner, sonra toparlanır.
    val wing = when {
        !playing -> sin(effects.time * 9f) * 28f
        effects.sinceFlap < 0.3f -> -35f + 75f * sin(effects.sinceFlap / 0.3f * Math.PI.toFloat())
        else -> -35f
    }
    translate(x, y) {
        rotate((vy * 0.02f).coerceIn(-14f, 14f), Offset.Zero) {
            drawWing(-1f, wing)
            drawWing(1f, wing)
            if (face != null) {
                clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, r)) }) {
                    // Bu alan ölçeklenmiş dünya birimindedir; 80 birimlik kareye çizilir.
                    drawImage(
                        face, srcSize = IntSize(face.width, face.height),
                        dstOffset = IntOffset(-r.toInt(), -r.toInt()),
                        dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
                        filterQuality = FilterQuality.Medium
                    )
                }
            } else {
                drawPlaceholderFace(r)
            }
            drawCircle(Color.White, r - 1.5f, Offset.Zero, style = Stroke(4f))
        }
    }
}

private fun DrawScope.drawWing(side: Float, angle: Float) {
    scale(side, 1f, Offset.Zero) {
        translate(Tuning.BALL_RADIUS - 8f, -6f) {
            rotate(angle, Offset.Zero) {
                val path = Path().apply {
                    moveTo(0f, 10f)
                    cubicTo(8f, -22f, 38f, -30f, 54f, -20f)
                    cubicTo(56f, -10f, 50f, -6f, 46f, -4f)
                    cubicTo(48f, 4f, 40f, 8f, 34f, 8f)
                    cubicTo(32f, 16f, 14f, 20f, 0f, 10f)
                    close()
                }
                drawPath(path, Color.White)
                drawPath(path, Color(0xFF8FB6CC), style = Stroke(2.5f))
            }
        }
    }
}

/** Fotoğraf seçilene kadar gösterilen gülen yüz. */
internal fun DrawScope.drawPlaceholderFace(r: Float) {
    drawCircle(Color(0xFFFFD28A), r, Offset.Zero)
    val dark = Color(0xFF4A3426)
    drawCircle(dark, 5f, Offset(-13f, -6f))
    drawCircle(dark, 5f, Offset(13f, -6f))
    drawCircle(Color(0xFFFF9C9C), 6f, Offset(-23f, 7f))
    drawCircle(Color(0xFFFF9C9C), 6f, Offset(23f, 7f))
    drawArc(dark, 20f, 140f, false, Offset(-14f, -8f), Size(28f, 28f), style = Stroke(4f, cap = StrokeCap.Round))
}
