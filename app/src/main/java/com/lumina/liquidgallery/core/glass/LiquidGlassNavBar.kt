package com.lumina.liquidgallery.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.liquidgallery.core.common.GraphicsProfile
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GalleryTab(val label: String, val icon: ImageVector) {
    PHOTOS("Photos", Icons.Rounded.PhotoLibrary),
    ALBUMS("Albums", Icons.Rounded.Collections),
    FAVORITES("Favorites", Icons.Rounded.Favorite),
    SEARCH("Search", Icons.Rounded.Search)
}

/**
 * Floating pill-shaped Liquid Glass bottom navigation bar with:
 * - Translucent Backdrop refraction & blur
 * - Tap OR hold-and-drag sliding lens indicator
 * - Bouncy spring settle + elastic horizontal stretch while sliding
 * - Haptic ticks when crossing tab boundaries
 * - Luminous top rim highlight & subtle prismatic dispersion edge
 */
@Composable
fun LiquidGlassNavBar(
    selectedTab: GalleryTab,
    onTabSelected: (GalleryTab) -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier,
    externalProgress: Float? = null
) {
    val profile = LocalGraphicsProfile.current
    val isDark = LocalGlassDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val tabs = GalleryTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticTab by remember { mutableIntStateOf(selectedIndex) }

    val bouncySpec = remember(profile) {
        when (profile) {
            GraphicsProfile.HIGH_QUALITY -> spring<Float>(
                dampingRatio = 0.56f,
                stiffness = Spring.StiffnessMediumLow
            )
            GraphicsProfile.BALANCED -> spring<Float>(
                dampingRatio = 0.62f,
                stiffness = Spring.StiffnessMedium
            )
            GraphicsProfile.BATTERY_SAVER -> spring<Float>(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMedium
            )
        }
    }

    LaunchedEffect(selectedIndex, isDragging, externalProgress) {
        if (!isDragging && externalProgress == null) {
            animatedIndex.animateTo(selectedIndex.toFloat(), bouncySpec)
        }
    }

    val pillShape = RoundedCornerShape(36.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(68.dp)
            .shadow(
                elevation = if (profile == GraphicsProfile.BATTERY_SAVER) 8.dp else 22.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .liquidGlassSurface(
                shape = pillShape,
                profile = profile,
                isDark = isDark,
                blurRadius = 26.dp,
                refractionHeight = 16.dp,
                refractionAmount = 26.dp,
                chromaticAberration = profile == GraphicsProfile.HIGH_QUALITY,
                cornerRadiusDp = 36.dp
            )
            .padding(5.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabs.size, hapticsEnabled) {
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val slotPx = widthPx / tabs.size
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val startIndex = ((startOffset.x / slotPx) - 0.5f)
                                .coerceIn(0f, (tabs.size - 1).toFloat())
                            lastHapticTab = startIndex.roundToInt().coerceIn(0, tabs.lastIndex)
                            scope.launch { animatedIndex.snapTo(startIndex) }
                        },
                        onDragEnd = {
                            val targetIdx = animatedIndex.value.roundToInt().coerceIn(0, tabs.lastIndex)
                            isDragging = false
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onTabSelected(tabs[targetIdx])
                            scope.launch {
                                animatedIndex.animateTo(targetIdx.toFloat(), bouncySpec)
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                animatedIndex.animateTo(selectedIndex.toFloat(), bouncySpec)
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (animatedIndex.value + (dragAmount / slotPx))
                                .coerceIn(0f, (tabs.size - 1).toFloat())
                            val hoverIdx = next.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (hoverIdx != lastHapticTab) {
                                lastHapticTab = hoverIdx
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            scope.launch { animatedIndex.snapTo(next) }
                        }
                    )
                }
        ) {
            val tabCount = tabs.size
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val slotWidth = maxWidth / tabCount
            val slotWidthPx = totalWidthPx / tabCount

            val currentPos = if (!isDragging && externalProgress != null) {
                externalProgress.coerceIn(0f, (tabs.size - 1).toFloat())
            } else {
                animatedIndex.value
            }
            val hoverIndex = currentPos.roundToInt().coerceIn(0, tabs.lastIndex)
            val velocityStretch = (abs(animatedIndex.velocity) * 0.036f).coerceIn(0f, 0.24f)
            val dragStretch = if (isDragging) 0.10f else 0f
            val totalStretch = (velocityStretch + dragStretch).coerceIn(0f, 0.26f)
            val lensShape = RoundedCornerShape(31.dp)

            val lensRimBrush = remember(isDark, profile) {
                Brush.linearGradient(
                    colors = if (profile == GraphicsProfile.HIGH_QUALITY) {
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.65f else 0.92f),
                            Color(0xFF81D4FA).copy(alpha = 0.38f),
                            Color(0xFFCE93D8).copy(alpha = 0.30f),
                            Color(0xFFFFE082).copy(alpha = 0.26f),
                            Color.White.copy(alpha = if (isDark) 0.45f else 0.74f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.45f else 0.78f),
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.34f)
                        )
                    }
                )
            }

            // Sliding bouncy active lens capsule
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(x = (currentPos * slotWidthPx).roundToInt(), y = 0)
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        if (profile != GraphicsProfile.BATTERY_SAVER) {
                            scaleX = 1f + totalStretch
                            scaleY = 1f + (if (isDragging) 0.06f else -velocityStretch * 0.20f)
                        }
                    }
                    .clip(lensShape)
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color.White.copy(alpha = if (isDragging) 0.30f else 0.24f),
                                    Color.White.copy(alpha = if (isDragging) 0.14f else 0.10f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.86f),
                                    Color.White.copy(alpha = 0.54f)
                                )
                            }
                        )
                    )
                    .border(width = 0.9.dp, brush = lensRimBrush, shape = lensShape)
            )

            // Tab items row
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val isHighlighted = if (isDragging) idx == hoverIndex else tab == selectedTab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isHighlighted) 1.12f else 0.95f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                        label = "tabScale"
                    )
                    val tint by animateColorAsState(
                        targetValue = when {
                            isHighlighted && isDark -> Color.White
                            isHighlighted && !isDark -> Color(0xFF0A0D14)
                            isDark -> Color.White.copy(alpha = 0.68f)
                            else -> Color(0xFF1F2430).copy(alpha = 0.62f)
                        },
                        label = "tabTint"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(lensShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onTabSelected(tab)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier
                                .size((22f * LocalIconScale.current).dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 10.5.sp,
                            fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
