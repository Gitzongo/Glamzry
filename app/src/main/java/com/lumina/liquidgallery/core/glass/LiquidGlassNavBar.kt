package com.lumina.liquidgallery.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.liquidgallery.core.common.GraphicsProfile
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GalleryTab(val label: String, val icon: ImageVector) {
    PHOTOS("Photos", Icons.Rounded.PhotoLibrary),
    ALBUMS("Albums", Icons.Rounded.Collections),
    FAVORITES("Favorites", Icons.Rounded.Favorite),
    SEARCH("Search", Icons.Rounded.Search)
}

/**
 * Floating pill-shaped True Liquid Glass bottom navigation bar with:
 * - Translucent Backdrop refraction & blur
 * - Spring-driven sliding lens indicator
 * - Velocity-aware horizontal stretch deformation during movement
 * - Luminous top rim highlight & faint rainbow dispersion edge
 */
@Composable
fun LiquidGlassNavBar(
    selectedTab: GalleryTab,
    onTabSelected: (GalleryTab) -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val profile = LocalGraphicsProfile.current
    val isDark = LocalGlassDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val tabs = GalleryTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, profile) {
        val spec = when (profile) {
            GraphicsProfile.HIGH_QUALITY -> spring<Float>(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
            GraphicsProfile.BALANCED -> spring<Float>(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMedium
            )
            GraphicsProfile.BATTERY_SAVER -> spring<Float>(
                dampingRatio = 1.0f,
                stiffness = Spring.StiffnessHigh
            )
        }
        animatedIndex.animateTo(selectedIndex.toFloat(), spec)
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tabCount = tabs.size
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val slotWidth = maxWidth / tabCount
            val slotWidthPx = totalWidthPx / tabCount

            val currentPos = animatedIndex.value
            val velocityFactor = (abs(animatedIndex.velocity) * 0.032f).coerceIn(0f, 0.22f)
            val lensShape = RoundedCornerShape(31.dp)

            val lensRimBrush = remember(isDark, profile) {
                Brush.linearGradient(
                    colors = if (profile == GraphicsProfile.HIGH_QUALITY) {
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.62f else 0.90f),
                            Color(0xFF81D4FA).copy(alpha = 0.35f),
                            Color(0xFFCE93D8).copy(alpha = 0.28f),
                            Color(0xFFFFE082).copy(alpha = 0.24f),
                            Color.White.copy(alpha = if (isDark) 0.42f else 0.72f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.42f else 0.76f),
                            Color.White.copy(alpha = if (isDark) 0.14f else 0.32f)
                        )
                    }
                )
            }

            // Sliding active lens capsule with subtle horizontal stretch during motion
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(x = (currentPos * slotWidthPx).roundToInt(), y = 0)
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        if (profile != GraphicsProfile.BATTERY_SAVER) {
                            scaleX = 1f + velocityFactor
                            scaleY = 1f - (velocityFactor * 0.22f)
                        }
                    }
                    .clip(lensShape)
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.10f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.82f),
                                    Color.White.copy(alpha = 0.50f)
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
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                        label = "tabScale"
                    )
                    val tint by animateColorAsState(
                        targetValue = when {
                            isSelected && isDark -> Color.White
                            isSelected && !isDark -> Color(0xFF0A0D14)
                            isDark -> Color.White.copy(alpha = 0.62f)
                            else -> Color(0xFF1F2430).copy(alpha = 0.58f)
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
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
