package com.lumina.liquidgallery.core.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * Custom AGSL shaders for Lumina Gallery's True Liquid Glass rendering.
 *
 * Used strictly on small floating chrome (navigation bar, sliding lens, viewer controls,
 * floating action pills, search sheet edge) — NEVER on the full scrolling gallery grid.
 */
object LiquidGlassShaders {

    /**
     * Optical pill lens shader with:
     * - Rounded-rect SDF edge curvature
     * - Barrel / meniscus lens refraction near the perimeter
     * - Subtle RGB chromatic aberration along curved rims
     * - Saturation boost & gentle contrast enhancement
     * - Top-left specular highlight + faint prismatic rim tint
     */
    const val LIQUID_LENS_AGSL = """
        uniform shader content;
        uniform float2 size;
        uniform float cornerRadius;
        uniform float refractionStrength;
        uniform float chromaticAberration;
        uniform float saturation;
        uniform float contrast;
        uniform float tintAlpha;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
        }

        half3 adjustSaturation(half3 color, float sat) {
            float luma = dot(float3(color), float3(0.2126, 0.7152, 0.0722));
            return half3(mix(float3(luma), float3(color), sat));
        }

        half4 main(float2 coord) {
            float2 center = size * 0.5;
            float2 p = coord - center;
            float r = min(cornerRadius, min(center.x, center.y));
            float d = sdRoundedBox(p, center, r);

            // Soft normal from SDF gradient
            float2 eps = float2(1.0, 0.0);
            float dx = sdRoundedBox(p + eps.xy, center, r) - sdRoundedBox(p - eps.xy, center, r);
            float dy = sdRoundedBox(p + eps.yx, center, r) - sdRoundedBox(p - eps.yx, center, r);
            float2 normal = normalize(float2(dx, dy) + float2(0.0001));

            // Rim band where optical bending is strongest
            float rimWidth = max(14.0, r * 0.65);
            float edgeFactor = clamp(1.0 + d / rimWidth, 0.0, 1.0);
            float meniscus = pow(edgeFactor, 2.6);

            // Refracted sampling coordinates
            float2 disp = normal * meniscus * refractionStrength;
            float2 ca = normal * meniscus * chromaticAberration;

            half4 redS = content.eval(clamp(coord - disp - ca, float2(0.0), size));
            half4 greenS = content.eval(clamp(coord - disp, float2(0.0), size));
            half4 blueS = content.eval(clamp(coord - disp + ca, float2(0.0), size));

            half3 color = half3(redS.r, greenS.g, blueS.b);
            color = adjustSaturation(color, saturation);
            color = (color - 0.5) * contrast + 0.5;

            // Directional specular rim highlight (top-left light source)
            float spec = pow(clamp(dot(-normal, normalize(float2(-0.65, -0.76))), 0.0, 1.0), 3.0);
            float rimLine = smoothstep(-2.4, -0.4, d) * smoothstep(0.6, -0.4, d);

            // Subtle prismatic rainbow edge dispersion
            half3 rainbow = half3(
                0.55 + 0.45 * sin(p.x * 0.035 + 0.0),
                0.55 + 0.45 * sin(p.x * 0.035 + 2.09),
                0.55 + 0.45 * sin(p.x * 0.035 + 4.18)
            );

            color += half3(0.95, 0.98, 1.0) * (spec * meniscus * 0.14);
            color += mix(half3(1.0), rainbow, 0.35) * (rimLine * 0.28);

            // Translucent frosted glass tint
            color = mix(color, half3(0.92, 0.96, 1.0), tintAlpha);

            return half4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createLiquidLensEffect(
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        refractionStrength: Float,
        chromaticAberration: Float,
        saturation: Float = 1.38f,
        contrast: Float = 1.06f,
        tintAlpha: Float = 0.08f
    ): RenderEffect? = runCatching {
        val shader = RuntimeShader(LIQUID_LENS_AGSL).apply {
            setFloatUniform("size", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
            setFloatUniform("cornerRadius", cornerRadiusPx)
            setFloatUniform("refractionStrength", refractionStrength)
            setFloatUniform("chromaticAberration", chromaticAberration)
            setFloatUniform("saturation", saturation)
            setFloatUniform("contrast", contrast)
            setFloatUniform("tintAlpha", tintAlpha)
        }
        RenderEffect.createRuntimeShaderEffect(shader, "content")
    }.getOrNull()
}
