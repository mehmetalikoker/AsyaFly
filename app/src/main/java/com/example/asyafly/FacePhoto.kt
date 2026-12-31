package com.example.asyafly

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Seçilebilen fotoğraflar: normal yüz, basket olunca kısa süre görünen yüz ve Rekorlar ekranındaki yüz. */
enum class FaceSlot(val fileName: String) { NORMAL("face.png"), SCORE("face_score.png"), RECORD("face_record.png") }

/** Kırpılmış yüz fotoğraflarını yalnızca bu cihazda, bulut yedeğinin dışında saklar. */
object FaceStore {
    private const val SIZE = 512
    private const val MAX_SOURCE = 2048

    private fun file(context: Context, slot: FaceSlot) = File(context.noBackupFilesDir, slot.fileName)

    fun load(context: Context, slot: FaceSlot): Bitmap? =
        file(context, slot).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun save(context: Context, slot: FaceSlot, face: Bitmap) {
        file(context, slot).outputStream().use { face.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun decode(context: Context, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_SOURCE) {
                    val ratio = MAX_SOURCE / longest.toFloat()
                    decoder.setTargetSize(
                        max(1, (info.size.width * ratio).toInt()),
                        max(1, (info.size.height * ratio).toInt())
                    )
                }
            }
        }
        @Suppress("DEPRECATION")
        val full = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        val longest = max(full.width, full.height)
        if (longest <= MAX_SOURCE) return full
        val ratio = MAX_SOURCE / longest.toFloat()
        return Bitmap.createScaledBitmap(
            full, max(1, (full.width * ratio).toInt()), max(1, (full.height * ratio).toInt()), true
        )
    }

    fun crop(source: Bitmap, zoom: Float, rotation: Float, offset: Offset): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(source, cropMatrix(source, SIZE.toFloat(), zoom, rotation, offset), photoPaint)
        return out
    }
}

private val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

/** [offset], kırpma karesinin kenarına oranlıdır; önizleme ve kayıt aynı sonucu verir. */
private fun cropMatrix(source: Bitmap, side: Float, zoom: Float, rotation: Float, offset: Offset) = Matrix().apply {
    postTranslate(-source.width / 2f, -source.height / 2f)
    val scale = side / min(source.width, source.height) * zoom
    postScale(scale, scale)
    postRotate(rotation)
    postTranslate(side * (0.5f + offset.x), side * (0.5f + offset.y))
}

@Composable
fun CropScreen(source: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    BackHandler(onBack = onCancel)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF22303C))
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.crop_title),
            color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black
        )
        Canvas(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(Color.White)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, gestureRotation ->
                        zoom = (zoom * gestureZoom).coerceIn(0.5f, 10f)
                        rotation += gestureRotation
                        offset = Offset(
                            (offset.x + pan.x / size.width).coerceIn(-5f, 5f),
                            (offset.y + pan.y / size.height).coerceIn(-5f, 5f)
                        )
                    }
                }
        ) {
            val matrix = cropMatrix(source, size.width, zoom, rotation, offset)
            drawIntoCanvas { it.nativeCanvas.drawBitmap(source, matrix, photoPaint) }
        }
        Text(
            stringResource(R.string.crop_hint),
            color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp, textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.cancel), color = Color.White, fontSize = 18.sp)
            }
            Button(onClick = { onDone(FaceStore.crop(source, zoom, rotation, offset)) }) {
                Text(stringResource(R.string.save), fontSize = 18.sp)
            }
        }
    }
}
