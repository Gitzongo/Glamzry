package com.lumina.liquidgallery.core.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.lumina.liquidgallery.core.common.AlbumItem
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.MediaFilter
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.common.SortBy
import com.lumina.liquidgallery.core.common.SortOrder
import com.lumina.liquidgallery.core.database.CustomAlbumEntity
import com.lumina.liquidgallery.core.database.CustomAlbumItemEntity
import com.lumina.liquidgallery.core.database.FavoriteEntity
import com.lumina.liquidgallery.core.database.GalleryDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class MediaStoreRepository(
    private val context: Context,
    private val dao: GalleryDao
) {
    private val contentResolver: ContentResolver = context.contentResolver
    private val _mediaRefreshTrigger = MutableStateFlow(0L)
    val mediaRefreshTrigger = _mediaRefreshTrigger.asStateFlow()

    val favoriteIds: Flow<Set<Long>> = dao.observeFavoriteIds()
        .combine(_mediaRefreshTrigger) { ids, _ -> ids.toSet() }

    fun observeMediaStoreChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                _mediaRefreshTrigger.value = System.currentTimeMillis()
                trySend(Unit)
            }
        }
        val imagesUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val videoUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        contentResolver.registerContentObserver(imagesUri, true, observer)
        contentResolver.registerContentObserver(videoUri, true, observer)
        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }.debounce(350L)

    fun notifyChanged() {
        _mediaRefreshTrigger.value = System.currentTimeMillis()
    }

    fun pagedMedia(
        sortBy: SortBy,
        sortOrder: SortOrder,
        bucketId: String? = null,
        filter: MediaFilter = MediaFilter.ALL
    ): Flow<PagingData<MediaItem>> {
        return Pager(
            config = PagingConfig(
                pageSize = 60,
                prefetchDistance = 30,
                enablePlaceholders = false,
                initialLoadSize = 90
            ),
            pagingSourceFactory = {
                MediaStorePagingSource(
                    repository = this,
                    sortBy = sortBy,
                    sortOrder = sortOrder,
                    bucketId = bucketId,
                    filter = filter
                )
            }
        ).flow
    }

    suspend fun loadMediaPage(
        offset: Int,
        limit: Int,
        sortBy: SortBy,
        sortOrder: SortOrder,
        bucketId: String? = null,
        filter: MediaFilter = MediaFilter.ALL
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val all = queryAllMedia(sortBy, sortOrder, bucketId, filter)
        if (offset >= all.size) emptyList()
        else all.subList(offset, (offset + limit).coerceAtMost(all.size))
    }

    suspend fun queryAllMedia(
        sortBy: SortBy = SortBy.DATE,
        sortOrder: SortOrder = SortOrder.DESCENDING,
        bucketId: String? = null,
        filter: MediaFilter = MediaFilter.ALL,
        favoriteIdSet: Set<Long>? = null
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        if (filter == MediaFilter.ALL || filter == MediaFilter.PHOTOS || filter == MediaFilter.FAVORITES) {
            items += queryCollection(
                collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                },
                isVideo = false,
                bucketId = bucketId
            )
        }
        if (filter == MediaFilter.ALL || filter == MediaFilter.VIDEOS || filter == MediaFilter.FAVORITES) {
            items += queryCollection(
                collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                },
                isVideo = true,
                bucketId = bucketId
            )
        }

        val mapped = if (favoriteIdSet != null) {
            items.map { it.copy(isFavorite = favoriteIdSet.contains(it.id)) }
        } else {
            items
        }

        val filtered = if (filter == MediaFilter.FAVORITES && favoriteIdSet != null) {
            mapped.filter { favoriteIdSet.contains(it.id) }
        } else {
            mapped
        }

        sortMedia(filtered, sortBy, sortOrder)
    }

    private fun queryCollection(
        collection: Uri,
        isVideo: Boolean,
        bucketId: String?
    ): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.DATE_TAKEN)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.BUCKET_ID)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
            if (isVideo) {
                add(MediaStore.Video.VideoColumns.DURATION)
            }
        }.toTypedArray()

        val selection = if (bucketId != null) {
            "${MediaStore.MediaColumns.BUCKET_ID} = ?"
        } else {
            null
        }
        val selectionArgs = if (bucketId != null) arrayOf(bucketId) else null
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val queryArgs = Bundle().apply {
                if (selection != null) {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                }
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(MediaStore.MediaColumns.DATE_ADDED)
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }
            runCatching { contentResolver.query(collection, projection, queryArgs, null) }.getOrNull()
        } else {
            runCatching {
                contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
            }.getOrNull()
        }

        cursor?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            val addedIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val modIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val takenIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val widthIdx = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightIdx = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val bucketIdIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            } else -1
            val durIdx = if (isVideo) c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                if (size <= 0L) continue
                val contentUri = ContentUris.withAppendedId(collection, id).toString()
                val mime = if (mimeIdx >= 0) c.getString(mimeIdx).orEmpty() else ""
                val displayName = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else "Media $id"
                val bId = if (bucketIdIdx >= 0) c.getString(bucketIdIdx).orEmpty() else "unknown"
                val bName = if (bucketNameIdx >= 0) c.getString(bucketNameIdx).orEmpty() else "Other"

                result += MediaItem(
                    id = id,
                    contentUri = contentUri,
                    displayName = displayName,
                    bucketId = bId,
                    bucketName = bName.ifBlank { "Other" },
                    mimeType = mime.ifBlank { if (isVideo) "video/*" else "image/*" },
                    isVideo = isVideo,
                    dateAddedSec = if (addedIdx >= 0) c.getLong(addedIdx) else 0L,
                    dateModifiedSec = if (modIdx >= 0) c.getLong(modIdx) else 0L,
                    dateTakenMs = if (takenIdx >= 0) c.getLong(takenIdx) else 0L,
                    sizeBytes = size,
                    width = if (widthIdx >= 0) c.getInt(widthIdx) else 0,
                    height = if (heightIdx >= 0) c.getInt(heightIdx) else 0,
                    durationMs = if (durIdx >= 0) c.getLong(durIdx) else 0L,
                    relativePath = if (relPathIdx >= 0) c.getString(relPathIdx).orEmpty() else ""
                )
            }
        }
        return result
    }

    fun observeAlbums(): Flow<List<AlbumItem>> {
        return combine(
            _mediaRefreshTrigger,
            dao.observeCustomAlbums(),
            dao.observeAllCustomAlbumItems()
        ) { _, customAlbums, customItems ->
            val media = queryAllMedia(SortBy.DATE, SortOrder.DESCENDING)
            val systemAlbums = media
                .groupBy { it.bucketId }
                .map { (bucketId, items) ->
                    val latest = items.maxByOrNull { it.effectiveTimestampMs }
                    AlbumItem(
                        id = bucketId,
                        name = latest?.bucketName ?: "Other",
                        coverUri = latest?.contentUri,
                        count = items.size,
                        latestTimestampMs = latest?.effectiveTimestampMs ?: 0L,
                        isCustom = false
                    )
                }
                .sortedByDescending { it.latestTimestampMs }

            val itemsByAlbum = customItems.groupBy { it.albumId }
            val userAlbums = customAlbums.map { album ->
                val entries = itemsByAlbum[album.id].orEmpty()
                AlbumItem(
                    id = "custom_${album.id}",
                    name = album.name,
                    coverUri = entries.firstOrNull()?.contentUri,
                    count = entries.size,
                    latestTimestampMs = album.createdAtMs,
                    isCustom = true
                )
            }
            userAlbums + systemAlbums
        }.flowOn(Dispatchers.IO)
    }

    fun observeMediaForCustomAlbum(albumId: Long): Flow<List<MediaItem>> {
        return combine(
            dao.observeCustomAlbumItems(albumId),
            dao.observeFavoriteIds(),
            _mediaRefreshTrigger
        ) { customEntries, favIds, _ ->
            val entryIds = customEntries.map { it.mediaId }.toSet()
            val favSet = favIds.toSet()
            queryAllMedia(favoriteIdSet = favSet).filter { entryIds.contains(it.id) }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun searchMedia(
        query: String,
        filter: MediaFilter
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val favIds = mutableSetOf<Long>()
        val trimmed = query.trim().lowercase()
        val all = queryAllMedia(
            sortBy = SortBy.DATE,
            sortOrder = SortOrder.DESCENDING,
            filter = filter,
            favoriteIdSet = favIds
        )
        if (trimmed.isBlank()) return@withContext all
        all.filter { item ->
            val dateHeader = Formatters.formatDateGroupHeader(item.effectiveTimestampMs).lowercase()
            val monthYear = Formatters.formatMonthYear(item.effectiveTimestampMs).lowercase()
            item.displayName.lowercase().contains(trimmed) ||
                item.bucketName.lowercase().contains(trimmed) ||
                dateHeader.contains(trimmed) ||
                monthYear.contains(trimmed) ||
                item.relativePath.lowercase().contains(trimmed) ||
                (trimmed == "video" && item.isVideo) ||
                ((trimmed == "photo" || trimmed == "image") && !item.isVideo)
        }
    }

    suspend fun toggleFavorite(media: MediaItem) = withContext(Dispatchers.IO) {
        if (dao.isFavorite(media.id)) {
            dao.deleteFavorite(media.id)
        } else {
            dao.insertFavorite(
                FavoriteEntity(
                    mediaId = media.id,
                    contentUri = media.contentUri
                )
            )
        }
    }

    suspend fun setFavorites(items: List<MediaItem>, favorite: Boolean) = withContext(Dispatchers.IO) {
        if (favorite) {
            items.forEach {
                dao.insertFavorite(FavoriteEntity(mediaId = it.id, contentUri = it.contentUri))
            }
        } else {
            dao.deleteFavorites(items.map { it.id })
        }
    }

    suspend fun createCustomAlbum(name: String): Long = withContext(Dispatchers.IO) {
        dao.createCustomAlbum(CustomAlbumEntity(name = name.trim()))
    }

    suspend fun addItemsToCustomAlbum(albumId: Long, items: List<MediaItem>) = withContext(Dispatchers.IO) {
        items.forEach {
            dao.addItemToCustomAlbum(
                CustomAlbumItemEntity(
                    albumId = albumId,
                    mediaId = it.id,
                    contentUri = it.contentUri
                )
            )
        }
    }

    suspend fun deleteCustomAlbum(albumId: Long) = withContext(Dispatchers.IO) {
        dao.clearCustomAlbumItems(albumId)
        dao.deleteCustomAlbum(albumId)
    }

    fun observeFavoritesWithMedia(): Flow<List<MediaItem>> {
        return combine(
            dao.observeFavorites(),
            _mediaRefreshTrigger
        ) { favorites, _ ->
            val favIds = favorites.map { it.mediaId }.toSet()
            if (favIds.isEmpty()) emptyList()
            else queryAllMedia(
                sortBy = SortBy.DATE,
                sortOrder = SortOrder.DESCENDING,
                filter = MediaFilter.FAVORITES,
                favoriteIdSet = favIds
            )
        }.flowOn(Dispatchers.IO)
    }

    private fun sortMedia(
        items: List<MediaItem>,
        sortBy: SortBy,
        sortOrder: SortOrder
    ): List<MediaItem> {
        return when (sortBy) {
            SortBy.DATE -> if (sortOrder == SortOrder.DESCENDING) {
                items.sortedByDescending { it.effectiveTimestampMs }
            } else {
                items.sortedBy { it.effectiveTimestampMs }
            }

            SortBy.NAME -> if (sortOrder == SortOrder.DESCENDING) {
                items.sortedByDescending { it.displayName.lowercase() }
            } else {
                items.sortedBy { it.displayName.lowercase() }
            }
        }
    }
}

private class MediaStorePagingSource(
    private val repository: MediaStoreRepository,
    private val sortBy: SortBy,
    private val sortOrder: SortOrder,
    private val bucketId: String?,
    private val filter: MediaFilter
) : PagingSource<Int, MediaItem>() {
    override fun getRefreshKey(state: PagingState<Int, MediaItem>): Int? {
        return state.anchorPosition?.let { anchor ->
            val page = state.closestPageToPosition(anchor)
            page?.prevKey?.plus(state.config.pageSize) ?: page?.nextKey?.minus(state.config.pageSize)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaItem> {
        return try {
            val offset = params.key ?: 0
            val data = repository.loadMediaPage(
                offset = offset,
                limit = params.loadSize,
                sortBy = sortBy,
                sortOrder = sortOrder,
                bucketId = bucketId,
                filter = filter
            )
            LoadResult.Page(
                data = data,
                prevKey = if (offset == 0) null else (offset - params.loadSize).coerceAtLeast(0),
                nextKey = if (data.size < params.loadSize) null else offset + data.size
            )
        } catch (t: Throwable) {
            LoadResult.Error(t)
        }
    }
}
