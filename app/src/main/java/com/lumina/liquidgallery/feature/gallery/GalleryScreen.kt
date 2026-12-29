package com.lumina.liquidgallery.feature.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import com.lumina.liquidgallery.R
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.GroupMode
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.common.PermissionState
import com.lumina.liquidgallery.core.common.SortBy
import com.lumina.liquidgallery.core.common.SortOrder
import com.lumina.liquidgallery.core.common.TimelineEntry
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import com.lumina.liquidgallery.core.ui.components.EmptyStateView
import com.lumina.liquidgallery.core.ui.components.GlassIconButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    title: String,
    entries: List<TimelineEntry>,
    totalCount: Int,
    gridColumns: Int,
    showVideoDuration: Boolean,
    sortBy: SortBy,
    sortOrder: SortOrder,
    permissionState: PermissionState,
    selectedIds: Set<Long>,
    hapticsEnabled: Boolean,
    onMediaClick: (MediaItem) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: () -> Unit,
    onFavoriteSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onSortChange: (SortBy, SortOrder) -> Unit,
    onManagePermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    userName: String = "",
    groupMode: GroupMode = GroupMode.DAY,
    onCycleGroupMode: () -> Unit = {},
    onOpenContentPortal: (MediaItem) -> Unit = {},
    onGridColumnsChange: (Int) -> Unit = {},
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isSelectionMode = selectedIds.isNotEmpty()
    var showSortMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(gridColumns, hapticsEnabled) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var accumZoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2) {
                            val zoom = event.calculateZoom()
                            accumZoom *= zoom
                            when {
                                accumZoom > 1.24f && gridColumns > 3 -> {
                                    accumZoom = 1f
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onGridColumnsChange((gridColumns - 1).coerceIn(3, 5))
                                }
                                accumZoom < 0.78f && gridColumns < 5 -> {
                                    accumZoom = 1f
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onGridColumnsChange((gridColumns + 1).coerceIn(3, 5))
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        if (entries.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.PhotoLibrary,
                title = "No media yet",
                subtitle = "Photos and videos on your device will appear here automatically."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns.coerceIn(2, 5)),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = 96.dp,
                    bottom = 112.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (permissionState == PermissionState.GRANTED_PARTIAL) {
                    item(
                        key = "partial_banner",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        PartialAccessBanner(
                            onManage = onManagePermissions,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                items(
                    items = entries,
                    key = { it.stableKey },
                    span = { entry ->
                        when (entry) {
                            is TimelineEntry.Header -> GridItemSpan(maxLineSpan)
                            is TimelineEntry.Item -> GridItemSpan(1)
                        }
                    },
                    contentType = { entry ->
                        when (entry) {
                            is TimelineEntry.Header -> "header"
                            is TimelineEntry.Item -> if (entry.media.isVideo) "video" else "image"
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is TimelineEntry.Header -> {
                            DateGroupHeader(
                                title = entry.title,
                                subtitle = entry.subtitle,
                                groupMode = groupMode,
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onCycleGroupMode()
                                }
                            )
                        }

                        is TimelineEntry.Item -> {
                            MediaGridTile(
                                media = entry.media,
                                isSelected = selectedIds.contains(entry.media.id),
                                isSelectionMode = isSelectionMode,
                                showVideoDuration = showVideoDuration,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleSelect(entry.media.id)
                                    } else {
                                        onMediaClick(entry.media)
                                    }
                                },
                                onLongClick = {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onToggleSelect(entry.media.id)
                                },
                                onPortalHold = {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onOpenContentPortal(entry.media)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Top floating header bar (normal vs selection mode)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (!isSelectionMode) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (userName.isNotBlank() && onBackClick == null) {
                        Text(
                            text = "Hi $userName",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(50),
                                    cornerRadiusDp = 18.dp
                                )
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (totalCount > 0) {
                                Text(
                                    text = "$totalCount items",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box {
                            GlassIconButton(
                                icon = Icons.Rounded.Sort,
                                contentDescription = "Sort media",
                                onClick = { showSortMenu = true }
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Date · Newest first") },
                                    onClick = {
                                        onSortChange(SortBy.DATE, SortOrder.DESCENDING)
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Date · Oldest first") },
                                    onClick = {
                                        onSortChange(SortBy.DATE, SortOrder.ASCENDING)
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Name · A to Z") },
                                    onClick = {
                                        onSortChange(SortBy.NAME, SortOrder.ASCENDING)
                                        showSortMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Name · Z to A") },
                                    onClick = {
                                        onSortChange(SortBy.NAME, SortOrder.DESCENDING)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }

                        if (onBackClick == null) {
                            GlassIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                onClick = onOpenSettings
                            )
                        } else {
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close album",
                                onClick = onBackClick
                            )
                        }
                    }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Cancel selection",
                            onClick = onClearSelection
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Contextual multi-select glass action bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 104.dp)
        ) {
            Row(
                modifier = Modifier
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(32.dp),
                        ambientColor = Color(0xFF7CD4FD).copy(alpha = 0.45f),
                        spotColor = Color(0xFF7CD4FD).copy(alpha = 0.65f)
                    )
                    .liquidGlassSurface(shape = RoundedCornerShape(32.dp), cornerRadiusDp = 32.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF7CD4FD).copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.55f),
                                Color(0xFFD8B4FE).copy(alpha = 0.55f)
                            )
                        ),
                        shape = RoundedCornerShape(32.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.Favorite,
                    contentDescription = "Favorite selected",
                    onClick = onFavoriteSelected,
                    tint = Color(0xFFFF6B8B)
                )
                GlassIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share selected",
                    onClick = onShareSelected
                )
                GlassIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete selected",
                    onClick = onDeleteSelected,
                    tint = Color(0xFFFF8A80)
                )
            }
        }
    }
}

@Composable
private fun DateGroupHeader(
    title: String,
    subtitle: String,
    groupMode: GroupMode,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${groupMode.label} ▾",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF7CD4FD),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF7CD4FD).copy(alpha = 0.14f))
                    .border(
                        width = 0.8.dp,
                        color = Color(0xFF7CD4FD).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridTile(
    media: MediaItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    showVideoDuration: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPortalHold: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(6.dp)
    var isHolding by remember { mutableStateOf(false) }

    val tileScale by animateFloatAsState(
        targetValue = when {
            isHolding -> 0.92f
            isSelected -> 0.96f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tileScale"
    )

    val glowActive = isSelected || isHolding

    // Sized thumbnail request to keep RAM and GPU bandwidth low
    val request = remember(media.contentUri) {
        ImageRequest.Builder(context)
            .data(media.contentUri)
            .size(Size(360, 360))
            .crossfade(160)
            .build()
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            }
            .then(
                if (glowActive) {
                    Modifier.shadow(
                        elevation = if (isHolding) 14.dp else 8.dp,
                        shape = shape,
                        ambientColor = Color(0xFF7CD4FD).copy(alpha = 0.55f),
                        spotColor = Color(0xFF7CD4FD).copy(alpha = 0.85f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                when {
                    isHolding -> Modifier.border(
                        width = 2.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF7CD4FD), Color.White, Color(0xFFD8B4FE))
                        ),
                        shape = shape
                    )
                    isSelected -> Modifier.border(
                        width = 2.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF7CD4FD), MaterialTheme.colorScheme.primary)
                        ),
                        shape = shape
                    )
                    else -> Modifier
                }
            )
            .pointerInput(media.id, isSelectionMode) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isHolding = true
                    var moved = false
                    var portalTriggered = false
                    var selectTriggered = false
                    val startMs = System.currentTimeMillis()
                    val portalJob: Job = scope.launch {
                        delay(1000L)
                        if (!moved) {
                            portalTriggered = true
                            isHolding = false
                            onPortalHold()
                        }
                    }
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val pan = event.calculatePan()
                            if (kotlin.math.abs(pan.x) > 16f || kotlin.math.abs(pan.y) > 16f) {
                                moved = true
                                isHolding = false
                                portalJob.cancel()
                            }
                            if (!moved && !selectTriggered && !portalTriggered &&
                                System.currentTimeMillis() - startMs >= 500L && isSelectionMode
                            ) {
                                selectTriggered = true
                            }
                        } while (event.changes.any { it.pressed } && !portalTriggered)
                    } finally {
                        isHolding = false
                        portalJob.cancel()
                    }
                    if (!moved && !portalTriggered) {
                        val heldMs = System.currentTimeMillis() - startMs
                        if (heldMs >= 450L) {
                            onLongClick()
                        } else {
                            onClick()
                        }
                    }
                }
            }
    ) {
        AsyncImage(
            model = request,
            contentDescription = media.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isSelected) 3.dp else 0.dp)
                .clip(if (isSelected) RoundedCornerShape(4.dp) else shape)
        )

        if (media.isVideo && showVideoDuration) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = Formatters.formatDuration(media.durationMs),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (media.isFavorite && !isSelectionMode) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Favorite",
                tint = Color(0xFFFF6B8B),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .size(15.dp)
            )
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.45f)
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PartialAccessBanner(
    onManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(18.dp), cornerRadiusDp = 18.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.permission_partial_banner),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(onClick = onManage) {
            Text(text = stringResource(R.string.permission_manage))
        }
    }
}
