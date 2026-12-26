package com.example.asyafly

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/** Menüde seçilen hava. Yalnızca görünümü değiştirir, oyunun zorluğunu etkilemez. */
enum class Weather(
    val label: Int,
    val icon: String,
    val skyTop: Color,
    val skyBottom: Color,
    val cloud: Color,
    val grass: Color,
    val grassLight: Color,
    val grassDark: Color,
    val text: Color,
    val accent: Color,
    val lightSky: Boolean
) {
    SUNNY(
        R.string.weather_sunny, "☀️", Color(0xFF7FD3F7), Color(0xFFE6F8FF), Color.White.copy(alpha = 0.75f),
        Color(0xFF6CCB5F), Color(0xFF7ED971), Color(0xFF4FA848), Color(0xFF22303C), Color(0xFFD92B69), true
    ),
    NIGHT(
        R.string.weather_night, "🌙", Color(0xFF0B1238), Color(0xFF3B3F7D), Color(0xFF8C95C9).copy(alpha = 0.3f),
        Color(0xFF2C6B4A), Color(0xFF357A56), Color(0xFF1F5038), Color.White, Color(0xFFFF8FB6), false
    ),
    STORM(
        R.string.weather_storm, "🌪️", Color(0xFF4B5B69), Color(0xFF9FB0BA), Color(0xFF3A4650).copy(alpha = 0.55f),
        Color(0xFF5A9A57), Color(0xFF68A964), Color(0xFF43793F), Color.White, Color(0xFFFFC1D6), false
    ),
    SNOW(
        R.string.weather_snow, "⛄", Color(0xFF86AFD2), Color(0xFFC3D8E9), Color.White.copy(alpha = 0.6f),
        Color(0xFFF1F7FC), Color.White, Color(0xFFBFD3E4), Color(0xFF22303C), Color(0xFFB3124C), true
    )
}

/** 0..1 arası, sıraya göre sabit dağılım. */
private fun scatter(i: Int, salt: Int): Float {
    var h = i * 374761393 + salt * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
}

/** Bulutların arkasında kalan gökyüzü öğeleri. */
fun DrawScope.drawSkyDetails(weather: Weather, time: Float, width: Float) {
    if (weather != Weather.NIGHT) return
    for (i in 0 until 60) {
        val twinkle = 0.6f + 0.4f * sin(time * (0.8f + scatter(i, 3)) + i)
        drawCircle(
            Color.White.copy(alpha = twinkle), 1.2f + 2f * scatter(i, 4),
            Offset(scatter(i, 1) * width, scatter(i, 2) * 720f)
        )
    }
    val moon = Offset(width * 0.8f, 270f)
    drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.15f), 72f, moon)
    drawCircle(Color(0xFFFFF3C4), 48f, moon)
    val crater = Color(0xFFE8D79A)
    drawCircle(crater, 10f, moon + Offset(-16f, -12f))
    drawCircle(crater, 7f, moon + Offset(18f, 4f))
    drawCircle(crater, 8f, moon + Offset(-4f, 22f))
}

/** Uzakta, yavaşça gezinen kasırga. */
fun DrawScope.drawTornado(weather: Weather, time: Float, width: Float) {
    if (weather != Weather.STORM) return
    val centerX = width * (0.68f + 0.14f * sin(time * 0.25f))
    val top = 330f
    val layers = 22
    for (i in 0 until layers) {
        val t = i / (layers - 1f) // 0 üst, 1 yer
        val half = 14f + 120f * (1f - t) * (1f - t * 0.4f)
        val x = centerX + sin(time * 2.2f + t * 5f) * (6f + 16f * t)
        val shade = if (i % 2 == 0) Color(0xFF5C6A75) else Color(0xFF74838E)
        drawOval(
            shade.copy(alpha = 0.8f),
            Offset(x - half, top + t * (Tuning.FLOOR_Y - top) - 18f), Size(half * 2f, 36f)
        )
    }
    // Kasırganın çevresinde dönen yapraklar
    for (i in 0 until 14) {
        val phase = time * (2f + scatter(i, 6)) + i * 1.7f
        val t = 0.45f + 0.5f * scatter(i, 7)
        val x = centerX + sin(phase) * (45f + 60f * (1f - t))
        val y = top + t * (Tuning.FLOOR_Y - top) + sin(phase * 1.3f) * 14f
        drawRoundRect(Color(0xFF3F5B3C), Offset(x, y), Size(9f, 5f), CornerRadius(3f))
    }
}

/** Her şeyin önünden geçen, potaları kapatmayacak kadar saydam yağmur. */
fun DrawScope.drawRain(weather: Weather, time: Float, width: Float) {
    if (weather != Weather.STORM) return
    val slant = 0.3f
    val span = width + 400f
    for (i in 0 until 110) {
        val fall = (scatter(i, 8) + time * (0.9f + 0.5f * scatter(i, 9))) % 1f
        val y = fall * (Tuning.FLOOR_Y + 60f) - 40f
        val x = scatter(i, 10) * span - y * slant
        val length = 22f + 16f * scatter(i, 11)
        drawLine(
            Color(0xFFDCEBF5).copy(alpha = 0.45f),
            Offset(x, y), Offset(x - length * slant, y + length), 2f, StrokeCap.Round
        )
    }
}

private val scarfColors = listOf(Color(0xFFE23D4E), Color(0xFF2F9E6E), Color(0xFF7A5CE0), Color(0xFFF08A24))

/** Arka planda, potalardan daha yavaş kayan kardan adamlar. */
fun DrawScope.drawSnowmen(weather: Weather, camera: Float, width: Float) {
    if (weather != Weather.SNOW) return
    val spacing = 300f
    val scroll = camera * 0.5f
    for (i in floor((scroll - 100f) / spacing).toInt()..ceil((scroll + width + 100f) / spacing).toInt()) {
        val x = i * spacing + 190f + scatter(i, 20) * 90f - scroll
        translate(x, Tuning.FLOOR_Y + 6f) {
            scale(0.8f + 0.4f * scatter(i, 21), Offset.Zero) {
                drawSnowman(scarfColors[Math.floorMod(i, scarfColors.size)])
            }
        }
    }
}

/** Tabanı (0, 0) noktasında duran, yaklaşık 185 birim boyunda kardan adam. */
private fun DrawScope.drawSnowman(scarf: Color) {
    val dark = Color(0xFF39434D)
    val branch = Color(0xFF7A5638)
    fun ball(y: Float, r: Float) {
        drawCircle(Color(0xFFF7FBFE), r, Offset(0f, y))
        drawCircle(Color(0xFF9DB9CF), r, Offset(0f, y), style = Stroke(2.5f))
    }
    for (side in listOf(-1f, 1f)) {
        drawLine(branch, Offset(side * 26f, -90f), Offset(side * 64f, -112f), 5f, StrokeCap.Round)
        drawLine(branch, Offset(side * 52f, -105f), Offset(side * 56f, -120f), 4f, StrokeCap.Round)
    }
    ball(-36f, 42f)
    ball(-88f, 32f)
    ball(-131f, 24f)
    for (y in listOf(-98f, -84f, -70f)) drawCircle(dark, 3.5f, Offset(0f, y))
    // Yüz
    drawCircle(dark, 3f, Offset(-8f, -137f))
    drawCircle(dark, 3f, Offset(8f, -137f))
    drawPath(
        Path().apply {
            moveTo(0f, -134f)
            lineTo(20f, -128f)
            lineTo(0f, -126f)
            close()
        },
        Color(0xFFF07C22)
    )
    drawArc(
        dark, 30f, 120f, false, Offset(-9f, -132f), Size(18f, 14f),
        style = Stroke(2.5f, cap = StrokeCap.Round)
    )
    // Atkı
    drawRoundRect(scarf, Offset(-23f, -115f), Size(46f, 11f), CornerRadius(5f))
    drawRoundRect(scarf, Offset(8f, -110f), Size(11f, 30f), CornerRadius(4f))
    // Şapka
    drawRoundRect(dark, Offset(-27f, -154f), Size(54f, 7f), CornerRadius(3f))
    drawRoundRect(dark, Offset(-17f, -185f), Size(34f, 34f), CornerRadius(3f))
    drawRect(scarf, Offset(-17f, -161f), Size(34f, 7f))
}

/** Salınarak yağan kar taneleri. */
fun DrawScope.drawSnow(weather: Weather, time: Float, width: Float) {
    if (weather != Weather.SNOW) return
    for (i in 0 until 90) {
        val fall = (scatter(i, 12) + time * (0.07f + 0.08f * scatter(i, 13))) % 1f
        val y = fall * (Tuning.FLOOR_Y + 60f) - 20f
        val x = scatter(i, 14) * (width + 40f) - 20f + sin(time * (0.7f + scatter(i, 15)) + i) * 14f
        drawCircle(Color.White.copy(alpha = 0.9f), 2.5f + 3.5f * scatter(i, 16), Offset(x, y))
    }
}
