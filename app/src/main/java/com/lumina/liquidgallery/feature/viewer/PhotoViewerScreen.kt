package com.lumina.liquidgallery.feature.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import com.lumina.liquidgallery.core.media.ExifMetadata
import com.lumina.liquidgallery.core.media.ExifReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    onEditPhoto: (MediaItem) -> Unit,
    onLockToVault: (MediaItem) -> Unit,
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
    var showMoreMenu by remember { mutableStateOf(false) }
    var slideshowActive by remember { mutableStateOf(false) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    val context = LocalContext.current

    // Auto-advance slideshow every 3 seconds
    LaunchedEffect(slideshowActive, pagerState.currentPage, items.size) {
        if (slideshowActive && items.size > 1) {
            delay(3000L)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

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
                onTap = {
                    if (slideshowActive) slideshowActive = false
                    controlsVisible = !controlsVisible
                },
                onPlayVideo = { onPlayVideo(media) },
                onSwipeDownExit = onBack,
                onSwipeUpInfo = { showInfoDialog = true }
            )
        }

        // Top bar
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
                ViewerGlassButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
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
                        text = "${pagerState.currentPage + 1}/${items.size} · ${
                            Formatters.formatDateGroupHeader(currentItem.effectiveTimestampMs)
                        }",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Box {
                    ViewerGlassButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        onClick = { showMoreMenu = true }
                    )
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    if (slideshowActive) Icons.Rounded.Pause else Icons.Rounded.Slideshow,
                                    contentDescription = null
                                )
                            },
                            text = { Text(if (slideshowActive) "Stop Slideshow" else "Start Slideshow (3s)") },
                            onClick = {
                                showMoreMenu = false
                                slideshowActive = !slideshowActive
                                if (slideshowActive) controlsVisible = false
                            }
                        )
                        if (!currentItem.isVideo) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null) },
                                text = { Text("Set as Wallpaper / Use as...") },
                                onClick = {
                                    showMoreMenu = false
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
                                            setDataAndType(Uri.parse(currentItem.contentUri), currentItem.mimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Set as"))
                                    }.onFailure {
                                        Toast.makeText(context, "No compatible app found", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            text = { Text("Move to Private Vault") },
                            onClick = {
                                showMoreMenu = false
                                onLockToVault(currentItem)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            text = { Text("EXIF & File Details") },
                            onClick = {
                                showMoreMenu = false
                                showInfoDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Bottom floating action pill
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
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViewerGlassButton(
                    icon = if (currentItem.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    onClick = { onToggleFavorite(currentItem) },
                    tint = if (currentItem.isFavorite) Color(0xFFFF6B8B) else Color.White
                )
                if (!currentItem.isVideo) {
                    ViewerGlassButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "Edit photo",
                        onClick = { onEditPhoto(currentItem) }
                    )
                }
                ViewerGlassButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share",
                    onClick = { onShare(currentItem) }
                )
                ViewerGlassButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = "EXIF details",
                    onClick = { showInfoDialog = true }
                )
                ViewerGlassButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete",
                    onClick = { onDelete(currentItem) },
                    tint = Color(0xFFFF8A80)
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
    onPlayVideo: () -> Unit,
    onSwipeDownExit: () -> Unit,
    onSwipeUpInfo: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember(media.id) { mutableFloatStateOf(1f) }
    var offset by remember(media.id) { mutableStateOf(Offset.Zero) }
    var verticalDragY by remember(media.id) { mutableFloatStateOf(0f) }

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
                    var totalDx = 0f
                    var totalDy = 0f
                    var verticalMode = false
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val isZoomed = scale > 1.02f
                        if (pointerCount >= 2 || isZoomed) {
                            verticalDragY = 0f
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (pointerCount >= 2 || newScale > 1.02f || isZoomed) {
                                scale = newScale
                                offset = if (newScale > 1.02f) offset + panChange else Offset.Zero
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pointerCount == 1) {
                            val pan = event.calculatePan()
                            totalDx += pan.x
                            totalDy += pan.y
                            // Lock vertical gesture only when clearly vertical (lets HorizontalPager take horizontal swipes!)
                            if (!verticalMode && kotlin.math.abs(totalDy) > 22f && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx) * 1.35f) {
                                verticalMode = true
                            }
                            if (verticalMode) {
                                verticalDragY = (verticalDragY + pan.y).coerceIn(-240f, 520f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (verticalMode) {
                        when {
                            verticalDragY > 210f -> onSwipeDownExit()
                            verticalDragY < -130f -> onSwipeUpInfo()
                        }
                        verticalDragY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val dismissProgress = (verticalDragY / 600f).coerceIn(0f, 0.35f)
        AsyncImage(
            model = request,
            contentDescription = media.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale * (1f - dismissProgress)
                    scaleY = scale * (1f - dismissProgress)
                    translationX = offset.x
                    translationY = offset.y + verticalDragY
                    alpha = (1f - dismissProgress * 1.2f).coerceIn(0.45f, 1f)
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
private fun ViewerGlassButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .liquidGlassSurface(
                shape = CircleShape,
                isDark = true,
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
    val context = LocalContext.current
    var exif by remember(media.id) { mutableStateOf<ExifMetadata?>(null) }

    LaunchedEffect(media.contentUri) {
        exif = ExifReader.read(context, media)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("EXIF & Media Details", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

                exif?.let { meta ->
                    if (meta.hasCameraData || meta.flash != null || meta.orientation != null || meta.colorSpace != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider()
                        Text(
                            text = "Camera & EXIF",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        val camera = listOfNotNull(meta.cameraMake, meta.cameraModel).joinToString(" ")
                        if (camera.isNotBlank()) InfoRow("Camera", camera)
                        meta.aperture?.let { InfoRow("Aperture", it) }
                        meta.shutterSpeed?.let { InfoRow("Shutter Speed", it) }
                        meta.iso?.let { InfoRow("ISO", it) }
                        meta.focalLength?.let { InfoRow("Focal Length", it) }
                        meta.flash?.let { InfoRow("Flash", it) }
                        meta.orientation?.let { InfoRow("Orientation", it) }
                        meta.colorSpace?.let { InfoRow("Color Space", it) }
                        meta.gpsCoords?.let { coords ->
                            InfoRow("GPS Coordinates", coords)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    val text = buildString {
                        appendLine("File: ${media.displayName}")
                        appendLine("Path: ${media.relativePath}")
                        appendLine("Size: ${Formatters.formatFileSize(media.sizeBytes)}")
                        if (media.width > 0 && media.height > 0) {
                            appendLine("Resolution: ${media.width}x${media.height}")
                        }
                        exif?.gpsCoords?.let { appendLine("GPS: $it") }
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Glamzry Media Info", text))
                    Toast.makeText(context, "Details copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Copy Info")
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
