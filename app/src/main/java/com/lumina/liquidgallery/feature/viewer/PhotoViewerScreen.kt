package com.lumina.liquidgallery.feature.viewer

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import com.lumina.liquidgallery.core.ui.components.GlassIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PhotoViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onPlayVideo: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        onBack()
        return
    }

    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    var controlsVisible by remember { mutableStateOf(true) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    val context = LocalContext.current

    // Palette API cinematic ambient background
    var targetAmbientColor by remember { mutableStateOf(Color(0xFF111622)) }
    val ambientColor by animateColorAsState(
        targetValue = targetAmbientColor,
        animationSpec = tween(durationMillis = 520),
        label = "viewerAmbient"
    )

    LaunchedEffect(currentItem.contentUri) {
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(currentItem.contentUri)
                    .size(Size(96, 96))
                    .allowHardware(false)
                    .build()
                val res = context.imageLoader.execute(req)
                val bitmap = res.image?.toBitmap()
                if (bitmap != null) {
                    val palette = Palette.from(bitmap).maximumColorCount(12).generate()
                    val rgb = palette.getDarkVibrantColor(
                        palette.getMutedColor(
                            palette.getDominantColor(0xFF111622.toInt())
                        )
                    )
                    Color(rgb)
                } else {
                    Color(0xFF111622)
                }
            }.getOrDefault(Color(0xFF111622))
        }
        targetAmbientColor = extracted
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ambientColor.copy(alpha = 0.65f),
                        Color(0xFF050608),
                        ambientColor.copy(alpha = 0.45f)
                    )
                )
            )
    ) {
        HorizontalPager(
            state = pagerState,
            key = { index ->
                val item = items[index]
                "${if (item.isVideo) "v" else "i"}_${item.id}"
            },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val media = items[page]
            ZoomableMediaPage(
                media = media,
                onTap = { controlsVisible = !controlsVisible },
                onPlayVideo = { onPlayVideo(media) }
            )
        }

        // Floating Liquid Glass top bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    isDarkOverride = true
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = currentItem.displayName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatDateGroupHeader(currentItem.effectiveTimestampMs),
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                GlassIconButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = "Details",
                    onClick = { showInfoDialog = true },
                    isDarkOverride = true
                )
            }
        }

        // Floating Liquid Glass bottom action pill
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(34.dp),
                        isDark = true,
                        blurRadius = 24.dp,
                        cornerRadiusDp = 34.dp
                    )
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = if (currentItem.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    onClick = { onToggleFavorite(currentItem) },
                    tint = if (currentItem.isFavorite) Color(0xFFFF6B8B) else Color.White,
                    isDarkOverride = true
                )
                GlassIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share",
                    onClick = { onShare(currentItem) },
                    isDarkOverride = true
                )
                GlassIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete",
                    onClick = { onDelete(currentItem) },
                    tint = Color(0xFFFF8A80),
                    isDarkOverride = true
                )
            }
        }
    }

    if (showInfoDialog) {
        MediaInfoDialog(
            media = currentItem,
            onDismiss = { showInfoDialog = false }
        )
    }
}

@Composable
private fun ZoomableMediaPage(
    media: MediaItem,
    onTap: () -> Unit,
    onPlayVideo: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember(media.id) { mutableFloatStateOf(1f) }
    var offset by remember(media.id) { mutableStateOf(Offset.Zero) }

    val request = remember(media.contentUri) {
        ImageRequest.Builder(context)
            .data(media.contentUri)
            .size(Size.ORIGINAL)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(media.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f
                        }
                    }
                )
            }
            .pointerInput(media.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val isZoomed = scale > 1.02f
                        // Let single-finger drags pass through to HorizontalPager when not zoomed
                        if (pointerCount >= 2 || isZoomed) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (pointerCount >= 2 || newScale > 1.02f || isZoomed) {
                                scale = newScale
                                offset = if (newScale > 1.02f) offset + panChange else Offset.Zero
                                if (pointerCount >= 2 || isZoomed) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = media.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )

        if (media.isVideo) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .liquidGlassSurface(
                        shape = CircleShape,
                        isDark = true,
                        blurRadius = 20.dp,
                        cornerRadiusDp = 36.dp
                    )
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onPlayVideo
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isDarkOverride: Boolean,
    tint: Color = Color.White
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .liquidGlassSurface(
                shape = CircleShape,
                isDark = isDarkOverride,
                blurRadius = 18.dp,
                cornerRadiusDp = 22.dp
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun MediaInfoDialog(
    media: MediaItem,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Media Details", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Name", media.displayName)
                InfoRow("Date", Formatters.formatFullDate(media.effectiveTimestampMs))
                InfoRow("Album", media.bucketName)
                if (media.width > 0 && media.height > 0) {
                    InfoRow("Resolution", "${media.width} × ${media.height}")
                }
                InfoRow("Size", Formatters.formatFileSize(media.sizeBytes))
                InfoRow("Type", media.mimeType)
                if (media.isVideo && media.durationMs > 0) {
                    InfoRow("Duration", Formatters.formatDuration(media.durationMs))
                }
                if (media.relativePath.isNotBlank()) {
                    InfoRow("Path", media.relativePath)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
