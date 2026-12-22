package com.majyd.casa.ui.trips

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.LruCache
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class TripCoverImageDraft(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

internal suspend fun decodeTripCover(context: Context, uri: Uri, maxDecodeSide: Int = MAX_SOURCE_SIDE): Bitmap = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsInput = context.contentResolver.openInputStream(uri)
        ?: error("No se pudo abrir la fotografía seleccionada.")
    boundsInput.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= 80_000_000L) {
        "La fotografía está dañada o tiene dimensiones demasiado grandes."
    }
    var sample = 1
    val decodeSide = maxDecodeSide.coerceIn(128, MAX_SOURCE_SIDE)
    while (bounds.outWidth / sample > decodeSide || bounds.outHeight / sample > decodeSide) sample *= 2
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
    sessionKey: String,
    bitmap: Bitmap,
    initialScale: Float,
    initialOffsetX: Float,
    initialOffsetY: Float,
    onAccept: suspend (TripCoverImageDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember(sessionKey) { mutableStateOf(false) }
    var error by rememberSaveable(sessionKey) { mutableStateOf<String?>(null) }
    var scale by rememberSaveable(sessionKey) { mutableFloatStateOf(initialScale.coerceIn(1f, 4f)) }
    var offsetX by rememberSaveable(sessionKey) { mutableFloatStateOf(initialOffsetX.coerceIn(-1f, 1f)) }
    var offsetY by rememberSaveable(sessionKey) { mutableFloatStateOf(initialOffsetY.coerceIn(-1f, 1f)) }
    DisposableEffect(bitmap) { onDispose { if (!bitmap.isRecycled) bitmap.recycle() } }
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    IconButton(onClick = { scale = (scale / 1.2f).coerceAtLeast(1f) }) { DomesticIcon(DomesticIcons.Remove, "Alejar fotografía") }
                    IconButton(onClick = { scale = (scale * 1.2f).coerceAtMost(4f) }) { DomesticIcon(DomesticIcons.Add, "Acercar fotografía") }
                    IconButton(onClick = { offsetX = 0f; offsetY = 0f; scale = 1f }) { DomesticIcon(DomesticIcons.Restore, "Restablecer encuadre") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    IconButton(onClick = { offsetX = (offsetX - .08f).coerceAtLeast(-1f) }) { DomesticIcon(DomesticIcons.ChevronLeft, "Mover fotografía a la izquierda") }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        IconButton(onClick = { offsetY = (offsetY - .08f).coerceAtLeast(-1f) }) { DomesticIcon(DomesticIcons.Collapse, "Mover fotografía arriba") }
                        IconButton(onClick = { offsetY = (offsetY + .08f).coerceAtMost(1f) }) { DomesticIcon(DomesticIcons.Expand, "Mover fotografía abajo") }
                    }
                    IconButton(onClick = { offsetX = (offsetX + .08f).coerceAtMost(1f) }) { DomesticIcon(DomesticIcons.ChevronRight, "Mover fotografía a la derecha") }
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
    return TripCoverImageDraft(scale, offsetX, offsetY)
}

internal suspend fun encodeTripCoverSource(bitmap: Bitmap): ByteArray = withContext(Dispatchers.Default) {
    val maxSideScale = minOf(1f, MAX_SOURCE_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height))
    val targetWidth = (bitmap.width * maxSideScale).toInt().coerceAtLeast(1)
    val targetHeight = (bitmap.height * maxSideScale).toInt().coerceAtLeast(1)
    val optimized = if (targetWidth == bitmap.width && targetHeight == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    try {
        val output = ByteArrayOutputStream()
        check(optimized.compress(Bitmap.CompressFormat.JPEG, 88, output)) { "No se pudo preparar la fotografía." }
        output.toByteArray().also { check(it.size <= MAX_COVER_BYTES) { "La fotografía optimizada supera el tamaño permitido." } }
    } finally {
        if (optimized !== bitmap) optimized.recycle()
    }
}

internal object TripCoverBitmapCache {
    const val MAX_RENDER_SIDE = 2048
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    internal fun render(source: Bitmap, scale: Float, offsetX: Float, offsetY: Float, outputWidth: Int): Bitmap =
        source.toPanorama(scale, offsetX, offsetY, outputWidth.coerceIn(128, MAX_SOURCE_SIDE))

    suspend fun load(context: Context, uri: Uri, id: String, scale: Float, offsetX: Float, offsetY: Float, outputWidth: Int): Bitmap = withContext(Dispatchers.IO) {
        val width = outputWidth.coerceIn(128, MAX_SOURCE_SIDE)
        val key = "$id:${scale.toBits()}:${offsetX.toBits()}:${offsetY.toBits()}:$width"
        synchronized(cache) { cache.get(key) }?.let { return@withContext it }
        val requiredSide = ceil(width * scale.coerceIn(1f, 4f)).toInt().coerceAtMost(MAX_SOURCE_SIDE)
        val source = decodeTripCover(context, uri, requiredSide)
        val panorama = try {
            source.toPanorama(scale, offsetX, offsetY, width).let { rendered ->
                if (rendered === source) rendered.copy(Bitmap.Config.ARGB_8888, false) else rendered
            }
        }
        finally { source.recycle() }
        synchronized(cache) {
            cache.get(key)?.also { panorama.recycle() } ?: panorama.also { cache.put(key, it) }
        }
    }

    private fun Bitmap.toPanorama(scale: Float, offsetX: Float, offsetY: Float, outputWidth: Int): Bitmap {
        val outputHeight = (outputWidth / 3f).roundToInt().coerceAtLeast(1)
        val boundedScale = scale.coerceIn(1f, 4f)
        val base = maxOf(outputWidth.toFloat() / width, outputHeight.toFloat() / height)
        val drawWidth = width * base * boundedScale
        val drawHeight = height * base * boundedScale
        val left = ((outputWidth - drawWidth) / 2f + offsetX.coerceIn(-1f, 1f) * outputWidth).coerceIn(outputWidth - drawWidth, 0f)
        val top = ((outputHeight - drawHeight) / 2f + offsetY.coerceIn(-1f, 1f) * outputHeight).coerceIn(outputHeight - drawHeight, 0f)
        val sourceScale = base * boundedScale
        val x = (-left / sourceScale).roundToInt().coerceIn(0, width - 1)
        val y = (-top / sourceScale).roundToInt().coerceIn(0, height - 1)
        val cropWidth = (outputWidth / sourceScale).roundToInt().coerceIn(1, width - x)
        val cropHeight = (outputHeight / sourceScale).roundToInt().coerceIn(1, height - y)
        val crop = Bitmap.createBitmap(this, x, y, cropWidth, cropHeight)
        return if (crop.width == outputWidth && crop.height == outputHeight) crop else Bitmap.createScaledBitmap(crop, outputWidth, outputHeight, true).also {
            if (it !== crop) crop.recycle()
        }
    }

    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024
}

private const val MAX_SOURCE_SIDE = 2048
private const val MAX_COVER_BYTES = 8 * 1024 * 1024
