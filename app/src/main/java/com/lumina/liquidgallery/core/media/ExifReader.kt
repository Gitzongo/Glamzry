package com.lumina.liquidgallery.core.media

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.lumina.liquidgallery.core.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExifMetadata(
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val flash: String? = null,
    val dateTaken: String? = null,
    val orientation: String? = null,
    val gpsCoords: String? = null,
    val colorSpace: String? = null
) {
    val hasCameraData: Boolean
        get() = listOf(cameraMake, cameraModel, aperture, shutterSpeed, iso, focalLength, gpsCoords)
            .any { !it.isNullOrBlank() }
}

object ExifReader {
    suspend fun read(context: Context, media: MediaItem): ExifMetadata = withContext(Dispatchers.IO) {
        if (media.isVideo) return@withContext ExifMetadata()
        runCatching {
            context.contentResolver.openInputStream(Uri.parse(media.contentUri))?.use { stream ->
                val exif = ExifInterface(stream)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotBlank() }
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotBlank() }
                val fNum = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.toDoubleOrNull()
                    ?.let { "f/${if (it % 1.0 == 0.0) it.toInt() else String.format("%.1f", it)}" }
                val exp = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                    if (sec > 0 && sec < 1.0) "1/${Math.round(1.0 / sec)}s"
                    else String.format("%.1fs", sec)
                }
                val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    ?.takeIf { it.isNotBlank() }?.let { "ISO $it" }
                val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                    ?.split("/")?.let { parts ->
                        if (parts.size == 2) {
                            val num = parts[0].toDoubleOrNull() ?: return@let null
                            val den = parts[1].toDoubleOrNull() ?: return@let null
                            if (den != 0.0) "${Math.round(num / den)} mm" else null
                        } else null
                    }
                val flashVal = exif.getAttributeInt(ExifInterface.TAG_FLASH, -1)
                val flash = when {
                    flashVal < 0 -> null
                    (flashVal and 1) == 1 -> "Fired"
                    else -> "Did not fire"
                }
                val dateOrig = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?.takeIf { it.isNotBlank() }
                val orient = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)) {
                    ExifInterface.ORIENTATION_NORMAL -> "Normal (0°)"
                    ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90°"
                    ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
                    ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270°"
                    else -> null
                }
                val latLong = exif.latLong
                val gps = latLong?.let {
                    String.format("%.5f, %.5f", it[0], it[1])
                }
                val cs = when (exif.getAttributeInt(ExifInterface.TAG_COLOR_SPACE, -1)) {
                    ExifInterface.COLOR_SPACE_S_RGB -> "sRGB"
                    ExifInterface.COLOR_SPACE_UNCALIBRATED -> "Wide / Uncalibrated"
                    else -> null
                }
                ExifMetadata(
                    cameraMake = make,
                    cameraModel = model,
                    aperture = fNum,
                    shutterSpeed = exp,
                    iso = iso,
                    focalLength = focal,
                    flash = flash,
                    dateTaken = dateOrig,
                    orientation = orient,
                    gpsCoords = gps,
                    colorSpace = cs
                )
            } ?: ExifMetadata()
        }.getOrDefault(ExifMetadata())
    }
}
