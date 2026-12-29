package com.lumina.liquidgallery

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumina.liquidgallery.core.common.AlbumItem
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.GraphicsMode
import com.lumina.liquidgallery.core.common.GroupMode
import com.lumina.liquidgallery.core.common.MediaFilter
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.common.PermissionState
import com.lumina.liquidgallery.core.common.SortBy
import com.lumina.liquidgallery.core.common.SortOrder
import com.lumina.liquidgallery.core.common.ThemeMode
import com.lumina.liquidgallery.core.common.TimelineEntry
import com.lumina.liquidgallery.core.common.UiStyle
import com.lumina.liquidgallery.core.common.UserSettings
import com.lumina.liquidgallery.core.common.VaultItem
import com.lumina.liquidgallery.core.media.MediaPermissions
import com.lumina.liquidgallery.feature.settings.LibraryStats
import com.lumina.liquidgallery.feature.vault.VaultManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LuminaGalleryApp
    private val repository = app.repository
    private val settingsStore = app.settingsDataStore
    val renderingEngine = app.renderingEngine

    val settings: StateFlow<UserSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _permissionState = MutableStateFlow(MediaPermissions.checkPermissionState(app))
    val permissionState: StateFlow<PermissionState> = _permissionState

    private val _allMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    val allMedia: StateFlow<List<MediaItem>> = _allMedia

    private val _favoriteIds = MutableStateFlow<Set<Long>>(emptySet())

    val albums: StateFlow<List<AlbumItem>> = repository.observeAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultItem>> = app.database.galleryDao().observeVaultItems()
        .map { list ->
            list.map {
                VaultItem(
                    id = it.id,
                    originalName = it.originalName,
                    mimeType = it.mimeType,
                    isVideo = it.isVideo,
                    filePath = it.filePath,
                    sizeBytes = it.sizeBytes,
                    addedAtMs = it.addedAtMs
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds

    // Search state
    val searchQuery = MutableStateFlow("")
    val searchFilter = MutableStateFlow(MediaFilter.ALL)
    val searchQuickTag = MutableStateFlow<String?>(null)

    val timelineEntries: StateFlow<List<TimelineEntry>> = combine(
        _allMedia,
        _favoriteIds,
        settings
    ) { media, favIds, cfg ->
        val enriched = media.map { it.copy(isFavorite = favIds.contains(it.id)) }
        buildTimelineEntries(enriched, cfg.sortBy, cfg.groupMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<MediaItem>> = combine(
        _allMedia,
        _favoriteIds
    ) { media, favIds ->
        media.filter { favIds.contains(it.id) }.map { it.copy(isFavorite = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchResults: StateFlow<List<MediaItem>> = combine(
        _allMedia,
        _favoriteIds,
        searchQuery,
        searchFilter,
        searchQuickTag
    ) { media, favIds, query, filter, quickTag ->
        val enriched = media.map { it.copy(isFavorite = favIds.contains(it.id)) }
        val q = query.trim().lowercase()

        enriched.filter { item ->
            val matchesFilter = when (filter) {
                MediaFilter.ALL -> true
                MediaFilter.PHOTOS -> !item.isVideo
                MediaFilter.VIDEOS -> item.isVideo
                MediaFilter.FAVORITES -> item.isFavorite
            }
            val matchesTag = when (quickTag) {
                "screenshots" -> item.bucketName.contains("screenshot", ignoreCase = true) ||
                    item.displayName.contains("screenshot", ignoreCase = true)
                "large" -> item.sizeBytes >= 10L * 1024L * 1024L
                else -> true
            }
            val matchesQuery = if (q.isEmpty()) true else {
                item.displayName.lowercase().contains(q) ||
                    item.bucketName.lowercase().contains(q) ||
                    Formatters.formatDateGroupHeader(item.effectiveTimestampMs).lowercase().contains(q) ||
                    Formatters.formatMonthYear(item.effectiveTimestampMs).lowercase().contains(q) ||
                    item.relativePath.lowercase().contains(q)
            }
            matchesFilter && matchesTag && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryStats: StateFlow<LibraryStats> = _allMedia.combine(_favoriteIds) { media, _ ->
        val duplicateGroups = media
            .groupBy { "${it.sizeBytes}_${it.displayName.lowercase()}" }
            .values
            .sumOf { if (it.size > 1) it.size - 1 else 0 }
        LibraryStats(
            totalPhotos = media.count { !it.isVideo },
            totalVideos = media.count { it.isVideo },
            totalBytes = media.sumOf { it.sizeBytes },
            potentialDuplicates = duplicateGroups
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryStats())

    init {
        viewModelScope.launch {
            repository.favoriteIds.collect { _favoriteIds.value = it }
        }
        viewModelScope.launch {
            settings.collect { cfg ->
                renderingEngine.resolveProfile(cfg.graphicsMode)
                if (_permissionState.value != PermissionState.DENIED) {
                    reloadMedia(cfg.sortBy, cfg.sortOrder)
                }
            }
        }
        viewModelScope.launch {
            repository.observeMediaStoreChanges().collect {
                if (_permissionState.value != PermissionState.DENIED) {
                    val cfg = settings.value
                    reloadMedia(cfg.sortBy, cfg.sortOrder)
                }
            }
        }
    }

    fun refreshPermissions() {
        val state = MediaPermissions.checkPermissionState(app)
        _permissionState.value = state
        if (state != PermissionState.DENIED) {
            val cfg = settings.value
            reloadMedia(cfg.sortBy, cfg.sortOrder)
        }
    }

    fun reloadMedia(
        sortBy: SortBy = settings.value.sortBy,
        sortOrder: SortOrder = settings.value.sortOrder
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = repository.queryAllMedia(sortBy = sortBy, sortOrder = sortOrder)
            _allMedia.value = list
            repository.notifyChanged()
        }
    }

    fun toggleSelection(mediaId: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (current.contains(mediaId)) current - mediaId else current + mediaId
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun selectedItems(): List<MediaItem> {
        val ids = _selectedIds.value
        return _allMedia.value.filter { ids.contains(it.id) }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { repository.toggleFavorite(item) }
    }

    fun favoriteSelected() {
        val items = selectedItems()
        viewModelScope.launch {
            repository.setFavorites(items, favorite = true)
            clearSelection()
        }
    }

    fun createCustomAlbum(name: String) {
        viewModelScope.launch { repository.createCustomAlbum(name) }
    }

    fun setSort(sortBy: SortBy, sortOrder: SortOrder) {
        viewModelScope.launch { settingsStore.setSort(sortBy, sortOrder) }
    }

    fun setGraphicsMode(mode: GraphicsMode) {
        viewModelScope.launch {
            renderingEngine.resetAutoDowngrade(mode)
            settingsStore.setGraphicsMode(mode)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setUiStyle(style: UiStyle) {
        viewModelScope.launch { settingsStore.setUiStyle(style) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch { settingsStore.setUserName(name) }
    }

    fun cycleGroupMode() {
        val next = when (settings.value.groupMode) {
            GroupMode.DAY -> GroupMode.MONTH
            GroupMode.MONTH -> GroupMode.YEAR
            GroupMode.YEAR -> GroupMode.DAY
        }
        viewModelScope.launch { settingsStore.setGroupMode(next) }
    }

    suspend fun copyToVault(item: MediaItem): Boolean =
        VaultManager.copyIntoVault(app, app.database.galleryDao(), item)

    fun restoreFromVault(item: VaultItem) {
        viewModelScope.launch {
            if (VaultManager.restoreFromVault(app, app.database.galleryDao(), item)) {
                reloadMedia()
            }
        }
    }

    fun deleteVaultItem(item: VaultItem) {
        viewModelScope.launch {
            VaultManager.deletePermanently(app.database.galleryDao(), item)
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { settingsStore.setFontScale(scale) }
    }

    fun setIconScale(scale: Float) {
        viewModelScope.launch { settingsStore.setIconScale(scale) }
    }

    fun setGlassTranslucency(value: Float) {
        viewModelScope.launch { settingsStore.setGlassTranslucency(value) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { settingsStore.setGridColumns(columns) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticsEnabled(enabled) }
    }

    fun setShowVideoDuration(show: Boolean) {
        viewModelScope.launch { settingsStore.setShowVideoDuration(show) }
    }

    fun buildEntriesForList(
        items: List<MediaItem>,
        sortBy: SortBy,
        groupMode: GroupMode = settings.value.groupMode
    ): List<TimelineEntry> = buildTimelineEntries(items, sortBy, groupMode)

    private fun buildTimelineEntries(
        items: List<MediaItem>,
        sortBy: SortBy,
        groupMode: GroupMode
    ): List<TimelineEntry> {
        if (items.isEmpty()) return emptyList()
        if (sortBy == SortBy.NAME) {
            return items.map { TimelineEntry.Item(it) }
        }
        val grouped = items.groupBy { item ->
            when (groupMode) {
                GroupMode.DAY -> Formatters.formatDateGroupHeader(item.effectiveTimestampMs)
                GroupMode.MONTH -> Formatters.formatMonthYear(item.effectiveTimestampMs)
                GroupMode.YEAR -> Formatters.formatYear(item.effectiveTimestampMs)
            }
        }
        val entries = mutableListOf<TimelineEntry>()
        grouped.forEach { (header, groupItems) ->
            entries += TimelineEntry.Header(
                title = header,
                subtitle = "${groupItems.size} items · ${groupMode.label}",
                stableKey = "header_${groupMode.name}_$header"
            )
            groupItems.forEach { entries += TimelineEntry.Item(it) }
        }
        return entries
    }
}
