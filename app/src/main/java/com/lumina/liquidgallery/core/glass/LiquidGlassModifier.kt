package com.lumina.liquidgallery.core.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.lumina.liquidgallery.core.common.GraphicsProfile
import com.lumina.liquidgallery.core.common.UiStyle

val LocalGraphicsProfile = compositionLocalOf { GraphicsProfile.BALANCED }
val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }
val LocalGlassDarkTheme = compositionLocalOf { true }
val LocalGlassTranslucency = compositionLocalOf { 0.55f }
val LocalIconScale = compositionLocalOf { 1.0f }
val LocalUiStyle = compositionLocalOf { UiStyle.LIQUID_GLASS }

/**
 * Adaptive surface modifier supporting three distinct visual styles:
 * - [UiStyle.LIQUID_GLASS]: live Backdrop refraction/blur, specular rim highlights, inner shadow
 * - [UiStyle.MATERIAL_EXPRESSIVE]: bold tonal containers with subtle accent border
 * - [UiStyle.MINIMALISTIC]: clean flat surface with crisp hairline border and zero blur
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(32.dp),
    profile: GraphicsProfile? = null,
    isDark: Boolean? = null,
    blurRadius: Dp = 20.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    chromaticAberration: Boolean = true,
    tintColor: Color? = null,
    cornerRadiusDp: Dp = 32.dp
): Modifier = composed {
    val activeProfile = profile ?: LocalGraphicsProfile.current
    val dark = isDark ?: LocalGlassDarkTheme.current
    val translucency = LocalGlassTranslucency.current
    val uiStyle = LocalUiStyle.current
    val backdrop = LocalBackdrop.current
    val density = LocalDensity.current

    // Minimalistic: clean flat matte surface with crisp hairline border
    if (uiStyle == UiStyle.MINIMALISTIC) {
        val flatBg = tintColor ?: if (dark) Color(0xFF121419) else Color(0xFFFFFFFF)
        val hairline = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        return@composed this
            .clip(shape)
            .background(flatBg, shape)
            .border(width = 0.75.dp, color = hairline, shape = shape)
    }

    // Material Expressive: rich tonal surface with crisp accent-tinted border
    if (uiStyle == UiStyle.MATERIAL_EXPRESSIVE) {
        val tonalBg = tintColor ?: if (dark) Color(0xFF1C2333) else Color(0xFFE7EFFA)
        val accentStroke = if (dark) {
            Color(0xFF7CD4FD).copy(alpha = 0.28f)
        } else {
            Color(0xFF0284C7).copy(alpha = 0.24f)
        }
        return@composed this
            .clip(shape)
            .background(tonalBg, shape)
            .border(width = 1.2.dp, color = accentStroke, shape = shape)
    }

    // Liquid Glass: full optical Backdrop blur/refraction + specular rim highlights
    val opacityScale = (1.15f - translucency).coerceIn(0.18f, 0.92f)
    val effectiveTint = tintColor ?: if (dark) {
        Color(0xFF141720).copy(alpha = (when (activeProfile) {
            GraphicsProfile.HIGH_QUALITY -> 0.58f
            GraphicsProfile.BALANCED -> 0.72f
            GraphicsProfile.BATTERY_SAVER -> 0.90f
        } * opacityScale).coerceIn(0.12f, 0.92f))
    } else {
        Color(0xFFF6F8FC).copy(alpha = (when (activeProfile) {
            GraphicsProfile.HIGH_QUALITY -> 0.62f
            GraphicsProfile.BALANCED -> 0.76f
            GraphicsProfile.BATTERY_SAVER -> 0.92f
        } * opacityScale).coerceIn(0.15f, 0.94f))
    }

    val useBackdrop = backdrop != null &&
        activeProfile != GraphicsProfile.BATTERY_SAVER &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseModifier = if (useBackdrop && shape is CornerBasedShape) {
        val blurPx = with(density) { blurRadius.toPx() }.coerceIn(0f, 80f)
        val refHeightPx = with(density) { refractionHeight.toPx() }.coerceAtLeast(1f)
        val refAmountPx = with(density) { refractionAmount.toPx() }.coerceAtLeast(0f)
        Modifier
            .drawBackdrop(
                backdrop = backdrop!!,
                shape = { shape },
                effects = {
                    if (activeProfile == GraphicsProfile.HIGH_QUALITY) {
                        vibrancy()
                        colorControls(brightness = if (dark) -0.02f else 0.04f, contrast = 1.06f, saturation = 1.45f)
                        if (blurPx > 0.5f) blur(blurPx)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refAmountPx > 0.5f) {
                            lens(
                                refractionHeight = refHeightPx,
                                refractionAmount = refAmountPx,
                                chromaticAberration = chromaticAberration
                            )
                        }
                    } else {
                        colorControls(saturation = 1.25f)
                        if (blurPx > 0.5f) blur(blurPx * 0.75f)
                    }
                }
            )
            .clip(shape)
            .background(effectiveTint, shape)
    } else {
        Modifier
            .clip(shape)
            .background(effectiveTint, shape)
    }

    val rimBrush = remember(dark, activeProfile) {
        if (activeProfile == GraphicsProfile.HIGH_QUALITY) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (dark) 0.48f else 0.82f),
                    Color(0xFFB3E5FC).copy(alpha = if (dark) 0.24f else 0.45f),
                    Color(0xFFE1BEE7).copy(alpha = if (dark) 0.16f else 0.30f),
                    Color.White.copy(alpha = if (dark) 0.10f else 0.28f),
                    Color(0xFFFFECB3).copy(alpha = if (dark) 0.18f else 0.32f),
                    Color.White.copy(alpha = if (dark) 0.36f else 0.65f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (dark) 0.32f else 0.70f),
                    Color.White.copy(alpha = if (dark) 0.08f else 0.24f),
                    Color.White.copy(alpha = if (dark) 0.22f else 0.50f)
                )
            )
        }
    }

    val cornerPx = with(density) { cornerRadiusDp.toPx() }
    this
        .then(baseModifier)
        .border(width = 0.85.dp, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            // Subtle inner top specular reflection & soft bottom inner shadow
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (dark) 0.14f else 0.35f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (dark) 0.20f else 0.06f)
                    )
                ),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
}

/**
 * Lightweight AGSL glass lens overlay for isolated viewer controls or the sliding tab pill.
 * Safe no-op on API < 33 or BATTERY_SAVER mode.
 */
fun Modifier.optionalAgslLensOverlay(
    profile: GraphicsProfile,
    cornerRadiusDp: Dp = 28.dp,
    refractionStrength: Float = 9f,
    chromaticAberration: Float = 2.2f
): Modifier = composed {
    if (profile != GraphicsProfile.HIGH_QUALITY || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadiusDp.toPx() }

    val renderEffect = remember(size, radiusPx, refractionStrength, chromaticAberration) {
        if (size.width <= 0 || size.height <= 0) null
        else LiquidGlassShaders.createLiquidLensEffect(
            widthPx = size.width.toFloat(),
            heightPx = size.height.toFloat(),
            cornerRadiusPx = radiusPx,
            refractionStrength = refractionStrength,
            chromaticAberration = chromaticAberration
        )?.asComposeRenderEffect()
    }

    this
        .onSizeChanged { size = it }
        .graphicsLayer {
            this.renderEffect = renderEffect
            clip = true
        }
}

/**
 * Simple Platform RenderEffect blur helper for API 31+ standalone overlays.
 */
fun createSafeBlurRenderEffect(radiusPx: Float): PlatformRenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radiusPx <= 0f) return null
    return runCatching {
        PlatformRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    }.getOrNull()
}
