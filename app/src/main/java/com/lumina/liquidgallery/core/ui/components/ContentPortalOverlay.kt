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
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Animated radial glass "Content Portal" overlay triggered by holding a media tile for 1.5s.
 * Blooms from the right-center edge displaying real installed share-target apps along a luminous arc.
 */
@Composable
fun ContentPortalOverlay(
    media: MediaItem,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var targets by remember(media.id) { mutableStateOf<List<ShareTarget>>(emptyList()) }

    val openProgress = remember { Animatable(0f) }

    LaunchedEffect(media.id) {
        targets = ShareTargets.loadTargets(context, media, maxCount = 5)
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
            .background(Color.Black.copy(alpha = 0.54f * p.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val center = Offset(x = wPx * 0.96f, y = hPx * 0.44f)
            val baseRadius = (minOf(wPx, hPx) * 0.56f).coerceAtLeast(180f)
            val arcRadius = baseRadius * p

            // Giant translucent glowing radial glass arc
            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color(0xFF8CCFFF).copy(alpha = 0.16f),
                            Color(0xFF1A2232).copy(alpha = 0.62f),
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
                            Color.White.copy(alpha = 0.55f),
                            Color(0xFF7CD4FD).copy(alpha = 0.35f),
                            Color(0xFFD8B4FE).copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.55f)
                        ),
                        center = center
                    ),
                    radius = arcRadius,
                    center = center,
                    style = Stroke(width = 2.2f)
                )
                // Inner soft halo ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = arcRadius * 0.62f,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }

            // Floating media thumbnail card near portal entrance
            val thumbSize = 84.dp
            val thumbSizePx = with(density) { thumbSize.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (center.x - arcRadius * 0.52f - thumbSizePx * 0.5f).roundToInt(),
                            y = (center.y - thumbSizePx * 0.5f).roundToInt()
                        )
                    }
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = 0.6f + 0.4f * p
                        scaleY = 0.6f + 0.4f * p
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
            ) {
                val req = remember(media.contentUri) {
                    ImageRequest.Builder(context)
                        .data(media.contentUri)
                        .size(Size(260, 260))
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = media.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Radial share target icons (real installed apps + More Sharesheet)
            val totalNodes = targets.size + 1
            val startAngleDeg = 112.0
            val endAngleDeg = 248.0
            val nodeRadiusPx = arcRadius * 0.88f
            val nodeSize = 62.dp
            val nodeHalfPx = with(density) { (nodeSize / 2).toPx() }

            targets.forEachIndexed { idx, target ->
                val frac = if (totalNodes <= 1) 0.5 else idx.toDouble() / (totalNodes - 1)
                val angleRad = Math.toRadians(startAngleDeg + (endAngleDeg - startAngleDeg) * frac)
                val x = center.x + (cos(angleRad) * nodeRadiusPx).toFloat() - nodeHalfPx
                val y = center.y + (sin(angleRad) * nodeRadiusPx).toFloat() - nodeHalfPx

                Column(
                    modifier = Modifier
                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .graphicsLayer {
                            scaleX = 0.35f + 0.65f * p
                            scaleY = 0.35f + 0.65f * p
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .clickable {
                            ShareTargets.shareToTarget(context, media, target)
                            onDismiss()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val bmp = remember(target.packageName) { target.icon.toSafeBitmap(128) }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = target.label,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = target.label,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // "More" system Sharesheet node at bottom end of arc
            run {
                val frac = 1.0
                val angleRad = Math.toRadians(startAngleDeg + (endAngleDeg - startAngleDeg) * frac)
                val x = center.x + (cos(angleRad) * nodeRadiusPx).toFloat() - nodeHalfPx
                val y = center.y + (sin(angleRad) * nodeRadiusPx).toFloat() - nodeHalfPx

                Column(
                    modifier = Modifier
                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .graphicsLayer {
                            scaleX = 0.35f + 0.65f * p
                            scaleY = 0.35f + 0.65f * p
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .clickable {
                            MediaActions.shareMedia(context, listOf(media))
                            onDismiss()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7CD4FD).copy(alpha = 0.28f))
                            .border(1.dp, Color.White.copy(alpha = 0.62f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "More apps",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "More",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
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
