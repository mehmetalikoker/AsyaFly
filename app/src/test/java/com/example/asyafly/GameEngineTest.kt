package com.example.asyafly

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    private fun GameEngine.run(seconds: Int, beforeFrame: GameEngine.() -> Unit = {}) =
        repeat(seconds * 60) {
            beforeFrame()
            update(1f / 60f)
            assertTrue(y in Tuning.BALL_RADIUS..(Tuning.FLOOR_Y - Tuning.BALL_RADIUS))
        }

    @Test
    fun `falling to the floor never ends the game`() {
        val engine = GameEngine(Random(1))
        engine.run(120)
        assertTrue(engine.events.contains(GameEvent.FloorBounce))
        assertTrue(engine.x > 120 * Tuning.SPEED * 0.95f)
        assertEquals(0, engine.score)
    }

    @Test
    fun `ball never gets stuck when flapping randomly`() {
        repeat(30) { seed ->
            val random = Random(seed)
            val engine = GameEngine(Random(seed))
            engine.run(120) { if (random.nextInt(24) == 0) flap() }
            assertTrue("seed $seed x=${engine.x}", engine.x > 120 * Tuning.SPEED * 0.6f)
        }
    }

    @Test
    fun `simple player can score most hoops`() {
        repeat(10) { seed ->
            val engine = GameEngine(Random(seed))
            var scored = 0
            engine.run(120) {
                val hoop = nextHoop!!
                // Dokunmazsa topun pota hizasına nerede ineceğini kestirir.
                val height = hoop.y - y
                val fall = if (height < 0f) 0f
                else (-vy + sqrt(vy * vy + 2f * Tuning.GRAVITY * height)) / Tuning.GRAVITY
                val onTarget = height > 0f && abs(x + vx * fall - hoop.x) < 45f
                if (!onTarget && height < 95f && vy > 0f) flap()
                scored += events.count { it is GameEvent.Scored }
                events.clear()
            }
            val passed = engine.nextHoop!!.index
            println("seed $seed: $scored / $passed")
            assertTrue("seed $seed: $scored / $passed", scored > passed / 2)
        }
    }
}
