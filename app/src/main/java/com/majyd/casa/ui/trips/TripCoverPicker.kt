package com.majyd.casa.ui.trips

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class TripCoverImageDraft(
    val bitmap: Bitmap,
    val bytes: ByteArray,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

internal suspend fun decodeTripCover(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: error("No se pudo leer la fotografía seleccionada.")
    require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= 80_000_000L) {
        "La fotografía está dañada o tiene dimensiones demasiado grandes."
    }
    var sample = 1
    while (bounds.outWidth / sample > MAX_SOURCE_SIDE || bounds.outHeight / sample > MAX_SOURCE_SIDE) sample *= 2
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("No se pudo interpretar la fotografía seleccionada.")
    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    val transform = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }
    if (orientation == ExifInterface.ORIENTATION_NORMAL) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, transform, true).also { if (it !== decoded) decoded.recycle() }
}

@Composable
internal fun TripCoverCropDialog(
    bitmap: Bitmap,
    initialScale: Float,
    initialOffsetX: Float,
    initialOffsetY: Float,
    onAccept: (TripCoverImageDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember(bitmap) { mutableStateOf(false) }
    var error by remember(bitmap) { mutableStateOf<String?>(null) }
    var scale by remember(bitmap) { mutableFloatStateOf(initialScale.coerceIn(1f, 4f)) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(initialOffsetX.coerceIn(-1f, 1f)) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(initialOffsetY.coerceIn(-1f, 1f)) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Ajustar carátula", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text("Arrastra la imagen y usa dos dedos para acercar o alejar.", style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(16.dp))) {
                    Canvas(Modifier.fillMaxWidth().aspectRatio(3f).pointerInput(bitmap) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            offsetX = (offsetX + pan.x / size.width).coerceIn(-1f, 1f)
                            offsetY = (offsetY + pan.y / size.height).coerceIn(-1f, 1f)
                        }
                    }) {
                        val base = maxOf(size.width / bitmap.width, size.height / bitmap.height)
                        val drawWidth = bitmap.width * base * scale
                        val drawHeight = bitmap.height * base * scale
                        val left = ((size.width - drawWidth) / 2f + offsetX * size.width).coerceIn(size.width - drawWidth, 0f)
                        val top = ((size.height - drawHeight) / 2f + offsetY * size.height).coerceIn(size.height - drawHeight, 0f)
                        drawContext.canvas.nativeCanvas.drawBitmap(bitmap, null, RectF(left, top, left + drawWidth, top + drawHeight), Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                    Button(onClick = {
                        if (!saving) scope.launch {
                            saving = true
                            error = null
                            try { onAccept(withContext(Dispatchers.Default) { bitmap.toDraft(scale, offsetX, offsetY) }) }
                            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (failure: Exception) { error = failure.message ?: "No se pudo preparar la fotografía." }
                            finally { saving = false }
                        }
                    }, enabled = !saving, modifier = Modifier.weight(1f)) {
                        if (saving) androidx.compose.material3.CircularProgressIndicator(Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                        Text("Usar foto")
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private fun Bitmap.toDraft(
    scale: Float,
    offsetX: Float,
    offsetY: Float,
): TripCoverImageDraft {
    val maxSideScale = minOf(1f, MAX_SOURCE_SIDE.toFloat() / maxOf(width, height))
    val targetWidth = (width * maxSideScale).toInt().coerceAtLeast(1)
    val targetHeight = (height * maxSideScale).toInt().coerceAtLeast(1)
    val optimized = if (targetWidth == width && targetHeight == height) this else Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
    val output = ByteArrayOutputStream()
    check(optimized.compress(Bitmap.CompressFormat.JPEG, 88, output)) { "No se pudo preparar la fotografía." }
    val bytes = output.toByteArray()
    check(bytes.size <= MAX_COVER_BYTES) { "La fotografía optimizada supera el tamaño permitido." }
    if (optimized !== this) optimized.recycle()
    return TripCoverImageDraft(this, bytes, scale, offsetX, offsetY)
}

private const val MAX_SOURCE_SIDE = 2048
private const val MAX_COVER_BYTES = 8 * 1024 * 1024
