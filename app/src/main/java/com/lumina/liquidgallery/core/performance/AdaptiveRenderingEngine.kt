package com.lumina.liquidgallery.core.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.lumina.liquidgallery.core.common.GraphicsMode
import com.lumina.liquidgallery.core.common.GraphicsProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class DeviceGraphicsCapabilities(
    val apiLevel: Int,
    val totalRamMb: Long,
    val isLowRamDevice: Boolean,
    val socHardware: String,
    val supportsRenderEffectBlur: Boolean,
    val supportsRuntimeShader: Boolean,
    val recommendedProfile: GraphicsProfile
)

/**
 * Adaptive rendering engine designed to keep scrolling silky on MediaTek Helio,
 * Dimensity, Snapdragon, Exynos, and Tensor devices alike.
 *
 * Uses capability detection (API level, RAM, low-RAM flag, optional SoC hints)
 * plus a runtime frame-time downgrade safeguard.
 */
class AdaptiveRenderingEngine(context: Context) {
    val capabilities: DeviceGraphicsCapabilities = detectCapabilities(context)

    private val _activeProfile = MutableStateFlow(capabilities.recommendedProfile)
    val activeProfile: StateFlow<GraphicsProfile> = _activeProfile.asStateFlow()

    private var consecutiveSlowFrames = 0
    private var autoDowngraded = false

    fun resolveProfile(mode: GraphicsMode): GraphicsProfile {
        val resolved = when (mode) {
            GraphicsMode.AUTO -> {
                if (autoDowngraded && capabilities.recommendedProfile == GraphicsProfile.HIGH_QUALITY) {
                    GraphicsProfile.BALANCED
                } else {
                    capabilities.recommendedProfile
                }
            }
            GraphicsMode.HIGH_QUALITY -> {
                if (capabilities.supportsRenderEffectBlur) GraphicsProfile.HIGH_QUALITY
                else GraphicsProfile.BALANCED
            }
            GraphicsMode.BALANCED -> GraphicsProfile.BALANCED
            GraphicsMode.BATTERY_SAVER -> GraphicsProfile.BATTERY_SAVER
        }
        _activeProfile.value = resolved
        return resolved
    }

    /**
     * Feeds observed frame duration (ms) when running in AUTO mode.
     * Sustained jank gracefully steps HIGH_QUALITY down to BALANCED without crashing.
     */
    fun reportFrameDurationMs(frameMs: Float, mode: GraphicsMode) {
        if (mode != GraphicsMode.AUTO || autoDowngraded) return
        if (frameMs > 28f) {
            consecutiveSlowFrames++
            if (consecutiveSlowFrames >= 24) {
                autoDowngraded = true
                resolveProfile(GraphicsMode.AUTO)
            }
        } else {
            consecutiveSlowFrames = (consecutiveSlowFrames - 1).coerceAtLeast(0)
        }
    }

    fun resetAutoDowngrade(mode: GraphicsMode) {
        autoDowngraded = false
        consecutiveSlowFrames = 0
        resolveProfile(mode)
    }

    private fun detectCapabilities(context: Context): DeviceGraphicsCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val isLowRam = am?.isLowRamDevice == true
        val api = Build.VERSION.SDK_INT
        val hardware = listOfNotNull(
            Build.HARDWARE,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else null
        ).joinToString(" ").trim()

        val hwLower = hardware.lowercase(Locale.US)
        val isBudgetHelio = hwLower.contains("mt67") || hwLower.contains("helio")
        val supportsBlur = api >= Build.VERSION_CODES.S
        val supportsShader = api >= Build.VERSION_CODES.TIRAMISU

        val recommended = when {
            isLowRam || totalRamMb < 4200L || !supportsBlur -> GraphicsProfile.BATTERY_SAVER
            !supportsShader || isBudgetHelio || totalRamMb < 6500L -> GraphicsProfile.BALANCED
            else -> GraphicsProfile.HIGH_QUALITY
        }

        return DeviceGraphicsCapabilities(
            apiLevel = api,
            totalRamMb = totalRamMb,
            isLowRamDevice = isLowRam,
            socHardware = hardware.ifBlank { "Android Compatible" },
            supportsRenderEffectBlur = supportsBlur,
            supportsRuntimeShader = supportsShader,
            recommendedProfile = recommended
        )
    }
}
