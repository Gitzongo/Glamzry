package com.lumina.liquidgallery

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.lumina.liquidgallery.core.common.AlbumItem
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.common.PermissionState
import com.lumina.liquidgallery.core.common.ThemeMode
import com.lumina.liquidgallery.core.glass.GalleryTab
import com.lumina.liquidgallery.core.glass.LiquidGlassNavBar
import com.lumina.liquidgallery.core.glass.LocalBackdrop
import com.lumina.liquidgallery.core.glass.LocalGlassDarkTheme
import com.lumina.liquidgallery.core.glass.LocalGlassTranslucency
import com.lumina.liquidgallery.core.glass.LocalGraphicsProfile
import com.lumina.liquidgallery.core.glass.LocalIconScale
import com.lumina.liquidgallery.core.glass.LocalUiStyle
import com.lumina.liquidgallery.core.media.MediaActions
import com.lumina.liquidgallery.core.media.MediaPermissions
import com.lumina.liquidgallery.core.ui.components.ContentPortalOverlay
import com.lumina.liquidgallery.core.ui.components.PermissionGateScreen
import com.lumina.liquidgallery.core.ui.theme.LuminaTheme
import com.lumina.liquidgallery.feature.albums.AlbumsScreen
import com.lumina.liquidgallery.feature.editor.PhotoEditorScreen
import com.lumina.liquidgallery.feature.favorites.FavoritesScreen
import com.lumina.liquidgallery.feature.gallery.GalleryScreen
import com.lumina.liquidgallery.feature.search.SearchScreen
import com.lumina.liquidgallery.feature.settings.SettingsScreen
import com.lumina.liquidgallery.feature.vault.VaultScreen
import com.lumina.liquidgallery.feature.video.VideoPlayerScreen
import com.lumina.liquidgallery.feature.viewer.PhotoViewerScreen
import kotlinx.coroutines.launch

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class AlbumDetail(val album: AlbumItem) : OverlayRoute
    data class Viewer(val items: List<MediaItem>, val initialIndex: Int) : OverlayRoute
    data class VideoPlayer(val media: MediaItem) : OverlayRoute
    data class PhotoEditor(val media: MediaItem) : OverlayRoute
    data object Vault : OverlayRoute
    data object Settings : OverlayRoute
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminaGalleryRoot()
        }
    }
}

@Composable
private fun LuminaGalleryRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsState()
    val permissionState by viewModel.permissionState.collectAsState()
    val activeProfile by viewModel.renderingEngine.activeProfile.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val entries by viewModel.timelineEntries.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchFilter by viewModel.searchFilter.collectAsState()
    val searchQuickTag by viewModel.searchQuickTag.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val stats by viewModel.libraryStats.collectAsState()
    val vaultItems by viewModel.vaultItems.collectAsState()

    val tabs = GalleryTab.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    var selectedTab by remember { mutableStateOf(GalleryTab.PHOTOS) }
    var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var lastViewerRoute by remember { mutableStateOf<OverlayRoute.Viewer?>(null) }
    var portalItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    LaunchedEffect(overlayRoute) {
        if (overlayRoute is OverlayRoute.Viewer) {
            lastViewerRoute = overlayRoute as OverlayRoute.Viewer
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        val nextTab = tabs[pagerState.currentPage.coerceIn(0, tabs.lastIndex)]
        if (nextTab != selectedTab) {
            viewModel.clearSelection()
            selectedTab = nextTab
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (MediaActions.isDeleteSuccess(result.resultCode)) {
            viewModel.clearSelection()
            viewModel.reloadMedia()
            if (overlayRoute is OverlayRoute.Viewer) {
                overlayRoute = OverlayRoute.None
            }
        }
    }

    fun requestDeleteItems(items: List<MediaItem>) {
        scope.launch {
            val sender = MediaActions.requestDelete(context, items)
            if (sender != null) {
                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } else {
                viewModel.clearSelection()
                viewModel.reloadMedia()
                if (overlayRoute is OverlayRoute.Viewer) {
                    overlayRoute = OverlayRoute.None
                }
            }
        }
    }

    // Predictive back handling across portal, overlays & multi-select
    BackHandler(enabled = portalItems.isNotEmpty() || overlayRoute != OverlayRoute.None || selectedIds.isNotEmpty()) {
        when {
            portalItems.isNotEmpty() -> portalItems = emptyList()
            selectedIds.isNotEmpty() -> viewModel.clearSelection()
            overlayRoute is OverlayRoute.VideoPlayer -> overlayRoute = OverlayRoute.None
            else -> overlayRoute = OverlayRoute.None
        }
    }

    val isDark = settings.themeMode != ThemeMode.LIGHT
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, settings.fontScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScale
        )
    }
    val backdrop = rememberLayerBackdrop()

    LuminaTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalGraphicsProfile provides activeProfile,
            LocalGlassDarkTheme provides isDark,
            LocalGlassTranslucency provides settings.glassTranslucency,
            LocalIconScale provides settings.iconScale,
            LocalUiStyle provides settings.uiStyle,
            // Default to null inside normal content so no child can recursively sample its ancestor LayerBackdrop
            LocalBackdrop provides null
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (permissionState == PermissionState.DENIED) {
                    PermissionGateScreen(
                        onRequestPermission = {
                            permissionLauncher.launch(MediaPermissions.requiredPermissions())
                        },
                        onOpenSettings = {
                            MediaPermissions.openAppSettings(context)
                        }
                    )
                } else {
                    // Background content layer sampled by floating Liquid Glass chrome OUTSIDE this Box
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(backdrop)
                    ) {
                        when (val route = overlayRoute) {
                            is OverlayRoute.AlbumDetail -> {
                                val albumMedia = remember(allMedia, route.album.id) {
                                    allMedia.filter { it.bucketId == route.album.id }
                                }
                                val albumEntries = remember(albumMedia, settings.sortBy, settings.groupMode) {
                                    viewModel.buildEntriesForList(albumMedia, settings.sortBy, settings.groupMode)
                                }
                                GalleryScreen(
                                    title = route.album.name,
                                    entries = albumEntries,
                                    totalCount = albumMedia.size,
                                    gridColumns = settings.gridColumns,
                                    showVideoDuration = settings.showVideoDuration,
                                    sortBy = settings.sortBy,
                                    sortOrder = settings.sortOrder,
                                    permissionState = permissionState,
                                    selectedIds = selectedIds,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onMediaClick = { item ->
                                        val idx = albumMedia.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        overlayRoute = OverlayRoute.Viewer(albumMedia, idx)
                                    },
                                    onToggleSelect = viewModel::toggleSelection,
                                    onClearSelection = viewModel::clearSelection,
                                    onShareSelected = { MediaActions.shareMedia(context, viewModel.selectedItems()) },
                                    onFavoriteSelected = viewModel::favoriteSelected,
                                    onDeleteSelected = { requestDeleteItems(viewModel.selectedItems()) },
                                    onSortChange = viewModel::setSort,
                                    onManagePermissions = {
                                        permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                    },
                                    onOpenSettings = { overlayRoute = OverlayRoute.Settings },
                                    userName = settings.userName,
                                    groupMode = settings.groupMode,
                                    onCycleGroupMode = viewModel::cycleGroupMode,
                                    onOpenContentPortal = { media ->
                                        portalItems = if (selectedIds.contains(media.id) && selectedIds.size > 1) {
                                            viewModel.selectedItems()
                                        } else {
                                            listOf(media)
                                        }
                                    },
                                    onGridColumnsChange = viewModel::setGridColumns,
                                    onBackClick = { overlayRoute = OverlayRoute.None }
                                )
                            }

                            else -> {
                                HorizontalPager(
                                    state = pagerState,
                                    key = { tabs[it].name },
                                    modifier = Modifier.fillMaxSize()
                                ) { pageIndex ->
                                    when (tabs[pageIndex]) {
                                        GalleryTab.PHOTOS -> GalleryScreen(
                                            title = "Photos",
                                            entries = entries,
                                            totalCount = allMedia.size,
                                            gridColumns = settings.gridColumns,
                                            showVideoDuration = settings.showVideoDuration,
                                            sortBy = settings.sortBy,
                                            sortOrder = settings.sortOrder,
                                            permissionState = permissionState,
                                            selectedIds = selectedIds,
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onMediaClick = { item ->
                                                val idx = allMedia.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                overlayRoute = OverlayRoute.Viewer(allMedia, idx)
                                            },
                                            onToggleSelect = viewModel::toggleSelection,
                                            onClearSelection = viewModel::clearSelection,
                                            onShareSelected = {
                                                MediaActions.shareMedia(context, viewModel.selectedItems())
                                            },
                                            onFavoriteSelected = viewModel::favoriteSelected,
                                            onDeleteSelected = { requestDeleteItems(viewModel.selectedItems()) },
                                            onSortChange = viewModel::setSort,
                                            onManagePermissions = {
                                                permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                            },
                                            onOpenSettings = { overlayRoute = OverlayRoute.Settings },
                                            userName = settings.userName,
                                            groupMode = settings.groupMode,
                                            onCycleGroupMode = viewModel::cycleGroupMode,
                                            onOpenContentPortal = { media ->
                                                portalItems = if (selectedIds.contains(media.id) && selectedIds.size > 1) {
                                                    viewModel.selectedItems()
                                                } else {
                                                    listOf(media)
                                                }
                                            },
                                            onGridColumnsChange = viewModel::setGridColumns
                                        )

                                        GalleryTab.ALBUMS -> AlbumsScreen(
                                            albums = albums,
                                            onAlbumClick = { album ->
                                                overlayRoute = OverlayRoute.AlbumDetail(album)
                                            },
                                            onCreateCustomAlbum = viewModel::createCustomAlbum
                                        )

                                        GalleryTab.FAVORITES -> FavoritesScreen(
                                            favorites = favorites,
                                            gridColumns = settings.gridColumns,
                                            onMediaClick = { item ->
                                                val idx = favorites.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                overlayRoute = OverlayRoute.Viewer(favorites, idx)
                                            }
                                        )

                                        GalleryTab.SEARCH -> SearchScreen(
                                            query = searchQuery,
                                            activeFilter = searchFilter,
                                            quickTag = searchQuickTag,
                                            results = searchResults,
                                            onQueryChange = { viewModel.searchQuery.value = it },
                                            onFilterChange = { viewModel.searchFilter.value = it },
                                            onQuickTagChange = { viewModel.searchQuickTag.value = it },
                                            onMediaClick = { item ->
                                                val idx = searchResults.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                overlayRoute = OverlayRoute.Viewer(searchResults, idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating True Liquid Glass Bottom Navigation Bar (synced with HorizontalPager swipe)
                    if (overlayRoute == OverlayRoute.None || overlayRoute is OverlayRoute.AlbumDetail) {
                        CompositionLocalProvider(LocalBackdrop provides backdrop) {
                            LiquidGlassNavBar(
                                selectedTab = selectedTab,
                                externalProgress = if (overlayRoute == OverlayRoute.None) {
                                    pagerState.currentPage + pagerState.currentPageOffsetFraction
                                } else null,
                                onTabSelected = { tab ->
                                    viewModel.clearSelection()
                                    overlayRoute = OverlayRoute.None
                                    selectedTab = tab
                                    scope.launch {
                                        pagerState.animateScrollToPage(tab.ordinal)
                                    }
                                },
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 14.dp)
                            )
                        }
                    }

                    // Full-screen overlays
                    // Bouncy tactile open/close animation for PhotoViewer
                    AnimatedVisibility(
                        visible = overlayRoute is OverlayRoute.Viewer,
                        enter = scaleIn(
                            initialScale = 0.84f,
                            animationSpec = spring(
                                dampingRatio = 0.66f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + fadeIn(animationSpec = tween(180)),
                        exit = scaleOut(
                            targetScale = 0.86f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeOut(animationSpec = tween(150))
                    ) {
                        val route = (overlayRoute as? OverlayRoute.Viewer) ?: lastViewerRoute
                        if (route != null) {
                            PhotoViewerScreen(
                                items = route.items,
                                initialIndex = route.initialIndex,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onShare = { MediaActions.shareMedia(context, listOf(it)) },
                                onDelete = { requestDeleteItems(listOf(it)) },
                                onPlayVideo = { overlayRoute = OverlayRoute.VideoPlayer(it) },
                                onEditPhoto = { overlayRoute = OverlayRoute.PhotoEditor(it) },
                                onLockToVault = { media ->
                                    scope.launch {
                                        val copied = viewModel.copyToVault(media)
                                        if (copied) {
                                            Toast.makeText(
                                                context,
                                                "Copied to Private Vault — confirm removal from Gallery",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            requestDeleteItems(listOf(media))
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Could not move item to Vault",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                    }

                    when (val route = overlayRoute) {
                        is OverlayRoute.VideoPlayer -> {
                            VideoPlayerScreen(
                                media = route.media,
                                onBack = { overlayRoute = OverlayRoute.None }
                            )
                        }

                        is OverlayRoute.PhotoEditor -> {
                            PhotoEditorScreen(
                                media = route.media,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onSaved = {
                                    viewModel.reloadMedia()
                                    overlayRoute = OverlayRoute.None
                                }
                            )
                        }

                        OverlayRoute.Vault -> {
                            VaultScreen(
                                items = vaultItems,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onRestore = viewModel::restoreFromVault,
                                onDeletePermanently = viewModel::deleteVaultItem
                            )
                        }

                        OverlayRoute.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                activeProfile = activeProfile,
                                capabilities = viewModel.renderingEngine.capabilities,
                                stats = stats,
                                vaultCount = vaultItems.size,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onGraphicsModeChange = viewModel::setGraphicsMode,
                                onThemeModeChange = viewModel::setThemeMode,
                                onUiStyleChange = viewModel::setUiStyle,
                                onUserNameChange = viewModel::setUserName,
                                onFontScaleChange = viewModel::setFontScale,
                                onIconScaleChange = viewModel::setIconScale,
                                onGlassTranslucencyChange = viewModel::setGlassTranslucency,
                                onGridColumnsChange = viewModel::setGridColumns,
                                onHapticsToggle = viewModel::setHapticsEnabled,
                                onVideoDurationToggle = viewModel::setShowVideoDuration,
                                onOpenLargeFiles = {
                                    viewModel.searchQuickTag.value = "large"
                                    selectedTab = GalleryTab.SEARCH
                                    overlayRoute = OverlayRoute.None
                                },
                                onOpenVault = { overlayRoute = OverlayRoute.Vault },
                                modifier = Modifier.background(MaterialTheme.colorScheme.background)
                            )
                        }

                        else -> Unit
                    }

                    // 1.0s hold Radial Glass Content Portal overlay (single or stacked multi-select)
                    if (portalItems.isNotEmpty()) {
                        ContentPortalOverlay(
                            items = portalItems,
                            onDismiss = { portalItems = emptyList() }
                        )
                    }
                }
            }
        }
    }
}
