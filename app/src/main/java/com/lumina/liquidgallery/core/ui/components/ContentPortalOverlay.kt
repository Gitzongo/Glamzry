package com.lumina.liquidgallery.core.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.media.MediaActions
import com.lumina.liquidgallery.core.media.ShareTarget
import com.lumina.liquidgallery.core.media.ShareTargets
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Radial Liquid Glass Content Portal:
 * - Triggered by holding any media tile for 1.0s
 * - Supports SINGLE or MULTIPLE selected media as a stacked draggable deck
 * - Slide/roll vertically anywhere on the arc to cycle through ALL installed share apps
 * - Drag the stacked deck onto any app icon and release (or simply tap an app) to share
 */
@Composable
fun ContentPortalOverlay(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    var targets by remember(items) { mutableStateOf<List<ShareTarget>>(emptyList()) }
    var scrollOffsetDeg by remember { mutableFloatStateOf(0f) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredIndex by remember { mutableStateOf<Int?>(null) }

    val openProgress = remember { Animatable(0f) }

    LaunchedEffect(items) {
        targets = ShareTargets.loadTargets(context, items, maxCount = 24)
    }
    LaunchedEffect(Unit) {
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.62f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val p = openProgress.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f * p.coerceIn(0f, 1f)))
            .pointerInput(targets.size) {
                // Roll/slide vertically on the portal to rotate through more share apps
                detectVerticalDragGestures { _, dragAmount ->
                    if (targets.size > 5) {
                        val maxScroll = (targets.size - 5) * 32f
                        scrollOffsetDeg = (scrollOffsetDeg - dragAmount * 0.28f).coerceIn(0f, maxScroll)
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val center = Offset(x = wPx * 0.96f, y = hPx * 0.45f)
            val baseRadius = (minOf(wPx, hPx) * 0.58f).coerceAtLeast(200f)
            val arcRadius = baseRadius * p

            // Translucent glowing radial arc
            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color(0xFF8CCFFF).copy(alpha = 0.16f),
                            Color(0xFF1A2232).copy(alpha = 0.64f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = (arcRadius * 1.15f).coerceAtLeast(1f)
                    ),
                    radius = arcRadius,
                    center = center
                )
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.58f),
                            Color(0xFF7CD4FD).copy(alpha = 0.38f),
                            Color(0xFFD8B4FE).copy(alpha = 0.32f),
                            Color.White.copy(alpha = 0.58f)
                        ),
                        center = center
                    ),
                    radius = arcRadius,
                    center = center,
                    style = Stroke(width = 2.4f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = arcRadius * 0.60f,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }

            // Compute positions for all targets along scrollable arc.
            // App 0 starts at top (248°); sliding UP (dragAmount < 0) increases angleDeg
            // so apps move UP along the arc and lower apps scroll into view naturally.
            val nodeSpacingDeg = 32.0
            val startBaseDeg = 248.0
            val nodeRadiusPx = arcRadius * 0.87f
            val nodeSize = 60.dp
            val nodeHalfPx = with(density) { (nodeSize / 2).toPx() }
            val nodeCenters = remember(targets.size, scrollOffsetDeg, arcRadius, center) {
                targets.mapIndexed { idx, _ ->
                    val angleDeg = startBaseDeg - idx * nodeSpacingDeg + scrollOffsetDeg
                    val rad = Math.toRadians(angleDeg)
                    val cx = center.x + (cos(rad) * nodeRadiusPx).toFloat()
                    val cy = center.y + (sin(rad) * nodeRadiusPx).toFloat()
                    Triple(Offset(cx, cy), angleDeg, idx)
                }
            }

            val moreAngleDeg = startBaseDeg - targets.size * nodeSpacingDeg + scrollOffsetDeg
            val moreRad = Math.toRadians(moreAngleDeg.coerceIn(112.0, 248.0))
            val moreCenter = Offset(
                x = center.x + (cos(moreRad) * nodeRadiusPx).toFloat(),
                y = center.y + (sin(moreRad) * nodeRadiusPx).toFloat()
            )

            // App icons along the scrollable arc
            nodeCenters.forEach { (pt, angleDeg, idx) ->
                if (angleDeg in 95.0..265.0) {
                    val target = targets[idx]
                    val isHovered = hoveredIndex == idx
                    val edgeFade = when {
                        angleDeg < 115.0 -> ((angleDeg - 95.0) / 20.0).toFloat()
                        angleDeg > 245.0 -> ((265.0 - angleDeg) / 20.0).toFloat()
                        else -> 1f
                    }.coerceIn(0f, 1f)

                    Column(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (pt.x - nodeHalfPx).roundToInt(),
                                    (pt.y - nodeHalfPx).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                val s = (0.35f + 0.65f * p) * if (isHovered) 1.24f else 1f
                                scaleX = s
                                scaleY = s
                                alpha = p.coerceIn(0f, 1f) * edgeFade
                            }
                            .clickable {
                                ShareTargets.shareItemsToTarget(context, items, target)
                                onDismiss()
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val bmp = remember(target.packageName) { target.icon.toSafeBitmap(128) }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (isHovered) Color(0xFF7CD4FD).copy(alpha = 0.40f)
                                    else Color.White.copy(alpha = 0.16f)
                                )
                                .border(
                                    width = if (isHovered) 2.dp else 1.dp,
                                    color = if (isHovered) Color(0xFF7CD4FD) else Color.White.copy(alpha = 0.46f),
                                    shape = RoundedCornerShape(15.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = target.label,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = target.label,
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = if (isHovered) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // "More" system Sharesheet button
            Column(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (moreCenter.x - nodeHalfPx).roundToInt(),
                            (moreCenter.y - nodeHalfPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        val s = (0.35f + 0.65f * p) * if (hoveredIndex == -1) 1.2f else 1f
                        scaleX = s
                        scaleY = s
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .clickable {
                        MediaActions.shareMedia(context, items)
                        onDismiss()
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF7CD4FD).copy(alpha = 0.30f))
                        .border(1.2.dp, Color.White.copy(alpha = 0.68f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "More apps",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(text = "More", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
            }

            // Draggable stacked thumbnail deck (drag onto any app icon & release to share!)
            val deckSize = 86.dp
            val deckHalfPx = with(density) { (deckSize / 2).toPx() }
            val deckBase = Offset(
                x = center.x - arcRadius * 0.42f,
                y = center.y
            )
            val deckCenter = deckBase + dragOffset

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (deckCenter.x - deckHalfPx).roundToInt(),
                            (deckCenter.y - deckHalfPx).roundToInt()
                        )
                    }
                    .size(deckSize)
                    .graphicsLayer {
                        scaleX = 0.6f + 0.4f * p
                        scaleY = 0.6f + 0.4f * p
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .pointerInput(nodeCenters, moreCenter, items) {
                        detectDragGestures(
                            onDragEnd = {
                                val hit = hoveredIndex
                                when {
                                    hit != null && hit >= 0 && hit < targets.size -> {
                                        ShareTargets.shareItemsToTarget(context, items, targets[hit])
                                        onDismiss()
                                    }
                                    hit == -1 -> {
                                        MediaActions.shareMedia(context, items)
                                        onDismiss()
                                    }
                                    else -> {
                                        dragOffset = Offset.Zero
                                        hoveredIndex = null
                                    }
                                }
                            },
                            onDragCancel = {
                                dragOffset = Offset.Zero
                                hoveredIndex = null
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount
                                val currentDeckPos = deckBase + dragOffset
                                val hitApp = nodeCenters.firstOrNull { (pt, angleDeg, _) ->
                                    angleDeg in 95.0..265.0 &&
                                        hypot(currentDeckPos.x - pt.x, currentDeckPos.y - pt.y) < 120f
                                }?.third
                                hoveredIndex = when {
                                    hitApp != null -> hitApp
                                    hypot(currentDeckPos.x - moreCenter.x, currentDeckPos.y - moreCenter.y) < 120f -> -1
                                    else -> null
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val previewItems = items.take(3).reversed()
                previewItems.forEachIndexed { idx, media ->
                    val stackIdx = previewItems.lastIndex - idx
                    val req = remember(media.contentUri) {
                        ImageRequest.Builder(context)
                            .data(media.contentUri)
                            .size(Size(260, 260))
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .graphicsLayer {
                                translationX = stackIdx * 8f
                                translationY = -stackIdx * 6f
                                rotationZ = when (stackIdx) {
                                    1 -> -7f
                                    2 -> 8f
                                    else -> 0f
                                }
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, Color.White.copy(alpha = 0.80f), RoundedCornerShape(16.dp))
                    ) {
                        AsyncImage(
                            model = req,
                            contentDescription = media.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                if (items.size > 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0284C7))
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${items.size}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Helpful subtle hint at bottom center
            Text(
                text = if (targets.size > 5) "Drag stack to app · Slide vertically for more apps"
                else "Drag stack to app or tap an icon to share",
                color = Color.White.copy(alpha = 0.78f * p.coerceIn(0f, 1f)),
                fontSize = 11.5.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}

private fun Drawable.toSafeBitmap(sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bmp
}
