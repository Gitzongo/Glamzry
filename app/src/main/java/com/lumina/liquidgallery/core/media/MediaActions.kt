package com.lumina.liquidgallery.core.media

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.lumina.liquidgallery.core.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaActions {
    fun shareMedia(context: Context, items: List<MediaItem>) {
        if (items.isEmpty()) return
        val uris = ArrayList(items.map { Uri.parse(it.contentUri) })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val hasVideo = items.any { it.isVideo }
            val hasImage = items.any { !it.isVideo }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = when {
                    hasVideo && hasImage -> "*/*"
                    hasVideo -> "video/*"
                    else -> "image/*"
                }
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, if (uris.size == 1) "Share media" else "Share ${uris.size} items").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Returns an [IntentSender] for Android 11+ system delete confirmation dialog,
     * or deletes directly on older versions and returns null.
     */
    suspend fun requestDelete(
        context: Context,
        items: List<MediaItem>
    ): IntentSender? = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext null
        val uris = items.map { Uri.parse(it.contentUri) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
        } else {
            uris.forEach { uri ->
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
            null
        }
    }

    fun isDeleteSuccess(resultCode: Int): Boolean = resultCode == Activity.RESULT_OK
}
