package com.lumina.liquidgallery.feature.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import com.lumina.liquidgallery.core.ui.components.GlassIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EditorFilter(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    BW("B&W"),
    NOIR("Noir"),
    FADE("Fade")
}

private enum class CropAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    THREE_FOUR("3:4", 3f / 4f)
}

@Composable
fun PhotoEditorScreen(
    media: MediaItem,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0f) } // -0.5..0.5
    var contrast by remember { mutableFloatStateOf(1f) }   // 0.5..1.8
    var saturation by remember { mutableFloatStateOf(1f) } // 0..2
    var filter by remember { mutableStateOf(EditorFilter.ORIGINAL) }
    var aspect by remember { mutableStateOf(CropAspect.ORIGINAL) }

    LaunchedEffect(media.contentUri) {
        sourceBitmap = withContext(Dispatchers.IO) {
            loadSampledBitmap(context, Uri.parse(media.contentUri), maxDim = 1800)
        }
    }

    LaunchedEffect(sourceBitmap, rotationDeg, flipH, brightness, contrast, saturation, filter, aspect) {
        val src = sourceBitmap ?: return@LaunchedEffect
        previewBitmap = withContext(Dispatchers.Default) {
            renderEditedBitmap(
                src = src,
                rotationDeg = rotationDeg,
                flipH = flipH,
                brightness = brightness,
                contrast = contrast,
                saturation = saturation,
                filter = filter,
                aspect = aspect
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07090D))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Cancel",
                onClick = onBack,
                tint = Color.White
            )
            Text(
                text = "Edit Photo",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset",
                    onClick = {
                        rotationDeg = 0
                        flipH = false
                        brightness = 0f
                        contrast = 1f
                        saturation = 1f
                        filter = EditorFilter.ORIGINAL
                        aspect = CropAspect.ORIGINAL
                    },
                    tint = Color.White
                )
                Button(
                    enabled = previewBitmap != null && !isSaving,
                    shape = RoundedCornerShape(24.dp),
                    onClick = {
                        val toSave = previewBitmap ?: return@Button
                        isSaving = true
                        scope.launch {
                            val ok = saveBitmapToGallery(context, toSave, media.displayName)
                            isSaving = false
                            if (ok) {
                                Toast.makeText(context, "Saved copy to Pictures/Glamzry", Toast.LENGTH_SHORT).show()
                                onSaved()
                            } else {
                                Toast.makeText(context, "Could not save edited copy", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Save")
                    }
                }
            }
        }

        // Preview canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Edited preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(color = Color(0xFF7CD4FD))
            }
        }

        // Controls panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    isDark = true,
                    cornerRadiusDp = 26.dp
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Rotate & Flip + Crop aspect chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.RotateLeft,
                    contentDescription = "Rotate left",
                    onClick = { rotationDeg = (rotationDeg - 90) % 360 },
                    size = 38.dp,
                    tint = Color.White
                )
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.RotateRight,
                    contentDescription = "Rotate right",
                    onClick = { rotationDeg = (rotationDeg + 90) % 360 },
                    size = 38.dp,
                    tint = Color.White
                )
                GlassIconButton(
                    icon = Icons.Rounded.Flip,
                    contentDescription = "Flip horizontal",
                    onClick = { flipH = !flipH },
                    size = 38.dp,
                    tint = if (flipH) Color(0xFF7CD4FD) else Color.White
                )
                CropAspect.entries.forEach { preset ->
                    FilterChip(
                        selected = aspect == preset,
                        onClick = { aspect = preset },
                        label = { Text(preset.label, color = Color.White) }
                    )
                }
            }

            // Filter presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, color = Color.White) }
                    )
                }
            }

            // Sliders
            EditorSliderRow("Brightness", brightness, -0.5f..0.5f, "${(brightness * 100).toInt()}") {
                brightness = it
            }
            EditorSliderRow("Contrast", contrast, 0.5f..1.8f, String.format("%.2fx", contrast)) {
                contrast = it
            }
            EditorSliderRow("Saturation", saturation, 0f..2f, String.format("%.2fx", saturation)) {
                saturation = it
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
            Text(readout, color = Color(0xFF7CD4FD), style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(28.dp)
        )
    }
}

private fun loadSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()

private fun renderEditedBitmap(
    src: Bitmap,
    rotationDeg: Int,
    flipH: Boolean,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    filter: EditorFilter,
    aspect: CropAspect
): Bitmap {
    val matrix = Matrix().apply {
        if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
        if (flipH) postScale(-1f, 1f)
    }
    val transformed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)

    val cropped = aspect.ratio?.let { targetRatio ->
        val curRatio = transformed.width.toFloat() / transformed.height.coerceAtLeast(1)
        val (cw, ch) = if (curRatio > targetRatio) {
            (transformed.height * targetRatio).toInt() to transformed.height
        } else {
            transformed.width to (transformed.width / targetRatio).toInt()
        }
        val x = ((transformed.width - cw) / 2).coerceAtLeast(0)
        val y = ((transformed.height - ch) / 2).coerceAtLeast(0)
        Bitmap.createBitmap(transformed, x, y, cw.coerceAtLeast(1), ch.coerceAtLeast(1))
    } ?: transformed

    val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)

    val cm = ColorMatrix()
    val satMult = when (filter) {
        EditorFilter.BW, EditorFilter.NOIR -> 0f
        EditorFilter.VIVID -> saturation * 1.45f
        EditorFilter.FADE -> saturation * 0.72f
        else -> saturation
    }
    cm.setSaturation(satMult)

    val conMult = when (filter) {
        EditorFilter.NOIR -> contrast * 1.38f
        EditorFilter.FADE -> contrast * 0.86f
        else -> contrast
    }
    val brightShift = (brightness * 255f) + when (filter) {
        EditorFilter.FADE -> 18f
        else -> 0f
    }
    val rGain = if (filter == EditorFilter.WARM) 1.12f else if (filter == EditorFilter.COOL) 0.90f else 1f
    val bGain = if (filter == EditorFilter.COOL) 1.14f else if (filter == EditorFilter.WARM) 0.88f else 1f

    val translate = (1f - conMult) * 127.5f + brightShift
    val adjust = ColorMatrix(
        floatArrayOf(
            conMult * rGain, 0f, 0f, 0f, translate,
            0f, conMult, 0f, 0f, translate,
            0f, 0f, conMult * bGain, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    cm.postConcat(adjust)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(cm)
    }
    canvas.drawBitmap(cropped, 0f, 0f, paint)
    return out
}

private suspend fun saveBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    originalName: String
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val base = originalName.substringBeforeLast(".").ifBlank { "glamzry_edit" }
        val fileName = "${base}_edit_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Glamzry")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        } ?: return@withContext false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}
