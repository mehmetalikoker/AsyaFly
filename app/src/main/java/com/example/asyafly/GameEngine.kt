package com.example.asyafly

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Ayarlanabilir oyun değerleri. Dünya yüksekliği 1000 birimdir, y aşağı doğru artar. */
object Tuning {
    /** Bir oyunun süresi ve bitişi haber veren son saniyeler. */
    const val GAME_SECONDS = 300
    const val COUNTDOWN_SECONDS = 5
    const val WORLD_HEIGHT = 1000f
    const val FLOOR_Y = 900f
    const val BALL_RADIUS = 40f
    const val SPEED = 210f
    const val GRAVITY = 1900f
    const val FLAP_VELOCITY = -620f
    const val MAX_FALL = 900f

    /** Yere değince topun yeniden zıplama hızı: oyun hiç bitmez. */
    const val FLOOR_BOUNCE = -430f
    const val HOOP_HALF_WIDTH = 78f
    const val RIM_RADIUS = 6f
    const val HOOP_SPACING = 340f
    const val HOOP_MIN_Y = 300f
    const val HOOP_MAX_Y = 680f
    const val HOOP_MAX_STEP = 200f

    /** Bu sıradan sonraki potalar eğik gelebilir. */
    const val TILT_FROM_INDEX = 8
    const val MAX_TILT = 0.35f
}

enum class HoopState { ACTIVE, SCORED, MISSED }

class Hoop(val index: Int, val x: Float, val y: Float, val angle: Float) {
    var state = HoopState.ACTIVE
    var touched = false

    /** Sayı olduktan veya kaçırıldıktan sonra geçen süre (saniye). */
    var age = 0f
}

sealed interface GameEvent {
    data class Scored(val points: Int, val combo: Int, val x: Float, val y: Float) : GameEvent
    data object Missed : GameEvent
    data object RimHit : GameEvent
    data object FloorBounce : GameEvent

    /** Son saniyelerde her saniye başı bir kez gelir. */
    data class Countdown(val secondsLeft: Int) : GameEvent
    data object TimeUp : GameEvent
}

class GameEngine(private val random: Random = Random.Default) {
    var x = 0f; private set
    var y = 450f; private set
    var vx = Tuning.SPEED; private set
    var vy = 0f; private set
    var score = 0; private set
    var combo = 0; private set
    val hoops = ArrayDeque<Hoop>()
    val events = ArrayDeque<GameEvent>()

    // Adım sayılır; saniyeyi toplayarak gitmek 5 dakikada kayma biriktirir.
    private var stepsLeft = Tuning.GAME_SECONDS * STEPS_PER_SECOND
    private var accumulator = 0f
    private var nextIndex = 0

    init {
        spawnHoops()
    }

    val nextHoop: Hoop? get() = hoops.firstOrNull { it.state == HoopState.ACTIVE }

    /** Yukarı yuvarlanmış kalan süre: 0 yalnızca oyun bitince görünür. */
    val secondsLeft: Int get() = (stepsLeft + STEPS_PER_SECOND - 1) / STEPS_PER_SECOND
    val finished: Boolean get() = stepsLeft == 0

    fun flap() {
        if (finished) return
        vy = Tuning.FLAP_VELOCITY
    }

    fun update(dt: Float) {
        accumulator += min(dt, 0.05f)
        while (accumulator >= STEP && !finished) {
            step()
            tickClock()
            accumulator -= STEP
        }
    }

    private fun tickClock() {
        stepsLeft--
        if (stepsLeft == 0) {
            events += GameEvent.TimeUp
        } else if (stepsLeft % STEPS_PER_SECOND == 0 && secondsLeft <= Tuning.COUNTDOWN_SECONDS) {
            events += GameEvent.Countdown(secondsLeft)
        }
    }

    private fun step() {
        val oldX = x
        val oldY = y
        vy = min(vy + Tuning.GRAVITY * STEP, Tuning.MAX_FALL)
        // Çemberden sekince değişen yatay hız yavaşça normale döner.
        vx += (Tuning.SPEED - vx) * min(1f, 4f * STEP)
        x += vx * STEP
        y += vy * STEP

        val r = Tuning.BALL_RADIUS
        if (y < r) {
            y = r
            vy = max(vy, 0f)
        }
        if (y > Tuning.FLOOR_Y - r) {
            y = Tuning.FLOOR_Y - r
            vy = Tuning.FLOOR_BOUNCE
            events += GameEvent.FloorBounce
        }

        for (hoop in hoops) {
            if (hoop.state == HoopState.ACTIVE) checkHoop(hoop, oldX, oldY) else hoop.age += STEP
        }
        while (hoops.isNotEmpty() && hoops.first().x < x - 1500f) hoops.removeFirst()
        spawnHoops()
    }

    private fun checkHoop(hoop: Hoop, oldX: Float, oldY: Float) {
        val ux = cos(hoop.angle)
        val uy = sin(hoop.angle)
        collideRim(hoop, hoop.x - ux * Tuning.HOOP_HALF_WIDTH, hoop.y - uy * Tuning.HOOP_HALF_WIDTH)
        collideRim(hoop, hoop.x + ux * Tuning.HOOP_HALF_WIDTH, hoop.y + uy * Tuning.HOOP_HALF_WIDTH)

        // Çember düzlemine göre konum: negatif üstte, pozitif altta.
        val before = -(oldX - hoop.x) * uy + (oldY - hoop.y) * ux
        val after = -(x - hoop.x) * uy + (y - hoop.y) * ux
        val along = (x - hoop.x) * ux + (y - hoop.y) * uy
        if (before < 0f && after >= 0f && abs(along) < Tuning.HOOP_HALF_WIDTH) {
            hoop.state = HoopState.SCORED
            combo = if (hoop.touched) 0 else combo + 1
            val points = 1 + combo
            score += points
            events += GameEvent.Scored(points, combo, hoop.x, hoop.y)
        } else if (x > hoop.x + Tuning.HOOP_HALF_WIDTH + Tuning.BALL_RADIUS + Tuning.RIM_RADIUS * 2) {
            // Kaçırılan pota oyunu bitirmez, sadece seriyi sıfırlar.
            hoop.state = HoopState.MISSED
            combo = 0
            events += GameEvent.Missed
        }
    }

    private fun collideRim(hoop: Hoop, rimX: Float, rimY: Float) {
        val dx = x - rimX
        val dy = y - rimY
        val dist = hypot(dx, dy)
        val minDist = Tuning.BALL_RADIUS + Tuning.RIM_RADIUS
        if (dist >= minDist || dist == 0f) return
        val nx = dx / dist
        val ny = dy / dist
        x = rimX + nx * minDist
        y = rimY + ny * minDist
        val approach = vx * nx + vy * ny
        if (approach < 0f) {
            vx -= 1.5f * approach * nx
            vy -= 1.5f * approach * ny
            if (approach < -60f) events += GameEvent.RimHit
        }
        hoop.touched = true
    }

    private fun spawnHoops() {
        while (hoops.isEmpty() || hoops.last().x < x + 2500f) {
            val last = hoops.lastOrNull()
            val hoopY = if (last == null) 520f else {
                val lo = max(Tuning.HOOP_MIN_Y, last.y - Tuning.HOOP_MAX_STEP)
                val hi = min(Tuning.HOOP_MAX_Y, last.y + Tuning.HOOP_MAX_STEP)
                lo + random.nextFloat() * (hi - lo)
            }
            val tilt = if (nextIndex < Tuning.TILT_FROM_INDEX) 0f
            else (random.nextFloat() * 2f - 1f) * Tuning.MAX_TILT
            hoops += Hoop(nextIndex++, (last?.x ?: (x + 160f)) + Tuning.HOOP_SPACING, hoopY, tilt)
        }
    }

    private companion object {
        const val STEPS_PER_SECOND = 240
        const val STEP = 1f / STEPS_PER_SECOND
    }
}

internal fun Float.toDegrees() = this * 180f / PI.toFloat()
