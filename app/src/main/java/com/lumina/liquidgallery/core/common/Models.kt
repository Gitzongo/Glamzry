package com.lumina.liquidgallery.core.common

import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val id: Long,
    val contentUri: String,
    val displayName: String,
    val bucketId: String,
    val bucketName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val dateTakenMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val relativePath: String,
    val isFavorite: Boolean = false
) {
    val effectiveTimestampMs: Long
        get() = when {
            dateTakenMs > 0L -> dateTakenMs
            dateModifiedSec > 0L -> dateModifiedSec * 1000L
            else -> dateAddedSec * 1000L
        }
}

@Immutable
data class AlbumItem(
    val id: String,
    val name: String,
    val coverUri: String?,
    val count: Int,
    val latestTimestampMs: Long,
    val isCustom: Boolean = false
)

enum class SortBy(val label: String) {
    DATE("Date"),
    NAME("Name")
}

enum class SortOrder(val label: String) {
    DESCENDING("Newest / Z-A"),
    ASCENDING("Oldest / A-Z")
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    FAVORITES("Favorites")
}

enum class PermissionState {
    GRANTED_FULL,
    GRANTED_PARTIAL,
    DENIED
}

enum class GraphicsProfile(val label: String, val description: String) {
    HIGH_QUALITY(
        "High Quality",
        "Full AGSL lens refraction, chromatic aberration, saturation boost, and spring physics"
    ),
    BALANCED(
        "Balanced",
        "RenderEffect blur with lightweight edge refraction and optimized animations"
    ),
    BATTERY_SAVER(
        "Battery Saver",
        "Translucent scrim surfaces with reduced blur radius and minimal GPU overhead"
    )
}

enum class GraphicsMode(val label: String) {
    AUTO("Automatic"),
    HIGH_QUALITY("High Quality"),
    BALANCED("Balanced"),
    BATTERY_SAVER("Battery Saver")
}

enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    AMOLED("Pure Black"),
    LIGHT("Crystal Light")
}

enum class UiStyle(val label: String) {
    LIQUID_GLASS("Liquid Glass"),
    MATERIAL_EXPRESSIVE("Material Expressive"),
    MINIMALISTIC("Minimalistic")
}

enum class GroupMode(val label: String) {
    DAY("Day"),
    MONTH("Month"),
    YEAR("Year")
}

@Immutable
data class VaultItem(
    val id: Long,
    val originalName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val filePath: String,
    val sizeBytes: Long,
    val addedAtMs: Long
)

@Immutable
data class UserSettings(
    val graphicsMode: GraphicsMode = GraphicsMode.AUTO,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    val groupMode: GroupMode = GroupMode.DAY,
    val sortBy: SortBy = SortBy.DATE,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val gridColumns: Int = 3,
    val hapticsEnabled: Boolean = true,
    val showVideoDuration: Boolean = true,
    val fontScale: Float = 1.0f,
    val iconScale: Float = 1.0f,
    val glassTranslucency: Float = 0.55f,
    val userName: String = ""
)

sealed interface TimelineEntry {
    val stableKey: String

    @Immutable
    data class Header(
        val title: String,
        val subtitle: String,
        override val stableKey: String
    ) : TimelineEntry

    @Immutable
    data class Item(
        val media: MediaItem,
        override val stableKey: String = "${if (media.isVideo) "vid" else "img"}_${media.id}"
    ) : TimelineEntry
}
