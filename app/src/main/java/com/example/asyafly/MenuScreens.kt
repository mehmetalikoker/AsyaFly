package com.example.asyafly

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Screen { GAME, OPTIONS, RECORDS }

/** Oyundaki iki fotoğrafın seçildiği ekran. */
@Composable
fun OptionsScreen(face: Bitmap?, scoreFace: Bitmap?, onPickPhoto: (FaceSlot) -> Unit, onBack: () -> Unit) {
    MenuPage(stringResource(R.string.options), onBack) {
        PhotoOption(R.string.photo_normal, R.string.photo_normal_hint, face) { onPickPhoto(FaceSlot.NORMAL) }
        PhotoOption(R.string.photo_score, R.string.photo_score_hint, scoreFace) { onPickPhoto(FaceSlot.SCORE) }
    }
}

/** Tek rekoru, yanında fotoğrafla gösterir. */
@Composable
fun RecordsScreen(best: Int, face: Bitmap?, onBack: () -> Unit) {
    MenuPage(stringResource(R.string.records), onBack) {
        Text(
            stringResource(R.string.best_score),
            color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(gold)
                    .border(6.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val digits = best.toString().length
                val fontSize = if (digits <= 2) 68 else if (digits == 3) 52 else 36
                Text("$best", color = ink, fontSize = fontSize.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
            FaceCircle(face, 150.dp)
        }
    }
}

@Composable
private fun MenuPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Weather.NIGHT.skyTop, Weather.NIGHT.skyBottom)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = Weather.NIGHT.accent, fontSize = 46.sp, fontWeight = FontWeight.Black)
        content()
        OutlinedButton(onClick = onBack, border = BorderStroke(2.dp, Color.White)) {
            Text(
                stringResource(R.string.back), color = Color.White,
                fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(6.dp)
            )
        }
    }
}

@Composable
private fun PhotoOption(label: Int, hint: Int, photo: Bitmap?, onPick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FaceCircle(photo, 130.dp)
        Text(stringResource(label), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(hint), color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
        Button(
            onClick = onPick,
            colors = ButtonDefaults.buttonColors(containerColor = pink, contentColor = Color.White)
        ) {
            Text(
                stringResource(if (photo == null) R.string.pick_photo else R.string.change_photo),
                fontSize = 18.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Fotoğraf yoksa oyundaki gülen yüzü gösterir. */
@Composable
private fun FaceCircle(photo: Bitmap?, size: Dp) {
    val modifier = Modifier
        .size(size)
        .clip(CircleShape)
        .border(6.dp, Color.White, CircleShape)
    if (photo != null) {
        Image(remember(photo) { photo.asImageBitmap() }, contentDescription = null, modifier = modifier)
    } else {
        Canvas(modifier) {
            val radius = Tuning.BALL_RADIUS
            translate(this.size.width / 2f, this.size.height / 2f) {
                scale(this.size.width / (2f * radius), Offset.Zero) { drawPlaceholderFace(radius) }
            }
        }
    }
}

internal val ink = Color(0xFF22303C)
internal val pink = Color(0xFFD92B69)
private val gold = Color(0xFFFFC94D)
