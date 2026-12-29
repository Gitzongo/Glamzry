package com.lumina.liquidgallery.core.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.lumina.liquidgallery.core.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ShareTarget(
    val label: String,
    val packageName: String,
    val className: String,
    val icon: Drawable
)

object ShareTargets {
    private val preferredPackages = listOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.instagram.android",
        "org.telegram.messenger",
        "com.google.android.apps.messaging",
        "com.google.android.gm",
        "com.google.android.apps.docs",
        "com.snapchat.android",
        "com.twitter.android",
        "com.discord",
        "com.google.android.keep"
    )

    suspend fun loadTargets(
        context: Context,
        items: List<MediaItem>,
        maxCount: Int = 24
    ): List<ShareTarget> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext emptyList()
        val pm = context.packageManager
        val hasVideo = items.any { it.isVideo }
        val hasImage = items.any { !it.isVideo }
        val mime = when {
            items.size == 1 -> items.first().mimeType.ifBlank { if (hasVideo) "video/*" else "image/*" }
            hasVideo && hasImage -> "*/*"
            hasVideo -> "video/*"
            else -> "image/*"
        }
        val intent = Intent(if (items.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
            type = mime
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val seenPackages = mutableSetOf<String>()
        resolved
            .filter { info ->
                val pkg = info.activityInfo.packageName
                pkg != context.packageName && seenPackages.add(pkg)
            }
            .sortedBy { info ->
                val idx = preferredPackages.indexOf(info.activityInfo.packageName)
                if (idx >= 0) idx else preferredPackages.size + 1
            }
            .take(maxCount)
            .map { info ->
                ShareTarget(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    className = info.activityInfo.name,
                    icon = info.loadIcon(pm)
                )
            }
    }

    fun shareItemsToTarget(context: Context, items: List<MediaItem>, target: ShareTarget) {
        if (items.isEmpty()) return
        val hasVideo = items.any { it.isVideo }
        val hasImage = items.any { !it.isVideo }
        val intent = if (items.size == 1) {
            val media = items.first()
            Intent(Intent.ACTION_SEND).apply {
                type = media.mimeType.ifBlank { if (media.isVideo) "video/*" else "image/*" }
                putExtra(Intent.EXTRA_STREAM, Uri.parse(media.contentUri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component = ComponentName(target.packageName, target.className)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = when {
                    hasVideo && hasImage -> "*/*"
                    hasVideo -> "video/*"
                    else -> "image/*"
                }
                putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    ArrayList(items.map { Uri.parse(it.contentUri) })
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component = ComponentName(target.packageName, target.className)
            }
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            MediaActions.shareMedia(context, items)
        }
    }
}
