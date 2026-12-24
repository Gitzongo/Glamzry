package com.lumina.liquidgallery.core.media

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.lumina.liquidgallery.core.common.PermissionState

object MediaPermissions {
    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )

        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    fun checkPermissionState(context: Context): PermissionState {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val hasImages = context.isGranted(Manifest.permission.READ_MEDIA_IMAGES)
                val hasVideo = context.isGranted(Manifest.permission.READ_MEDIA_VIDEO)
                val hasPartial = context.isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                when {
                    hasImages && hasVideo -> PermissionState.GRANTED_FULL
                    hasImages || hasVideo || hasPartial -> PermissionState.GRANTED_PARTIAL
                    else -> PermissionState.DENIED
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasImages = context.isGranted(Manifest.permission.READ_MEDIA_IMAGES)
                val hasVideo = context.isGranted(Manifest.permission.READ_MEDIA_VIDEO)
                when {
                    hasImages && hasVideo -> PermissionState.GRANTED_FULL
                    hasImages || hasVideo -> PermissionState.GRANTED_PARTIAL
                    else -> PermissionState.DENIED
                }
            }

            else -> {
                if (context.isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    PermissionState.GRANTED_FULL
                } else {
                    PermissionState.DENIED
                }
            }
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun Context.isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}
