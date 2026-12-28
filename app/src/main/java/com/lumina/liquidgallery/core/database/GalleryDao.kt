package com.lumina.liquidgallery.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {
    @Query("SELECT media_id FROM favorites")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query("SELECT * FROM favorites ORDER BY added_at_ms DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE media_id = :mediaId)")
    suspend fun isFavorite(mediaId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE media_id = :mediaId")
    suspend fun deleteFavorite(mediaId: Long)

    @Query("DELETE FROM favorites WHERE media_id IN (:mediaIds)")
    suspend fun deleteFavorites(mediaIds: List<Long>)

    @Query("SELECT * FROM custom_albums ORDER BY created_at_ms DESC")
    fun observeCustomAlbums(): Flow<List<CustomAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createCustomAlbum(album: CustomAlbumEntity): Long

    @Query("DELETE FROM custom_albums WHERE id = :albumId")
    suspend fun deleteCustomAlbum(albumId: Long)

    @Query("DELETE FROM custom_album_items WHERE album_id = :albumId")
    suspend fun clearCustomAlbumItems(albumId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItemToCustomAlbum(item: CustomAlbumItemEntity)

    @Query("DELETE FROM custom_album_items WHERE album_id = :albumId AND media_id = :mediaId")
    suspend fun removeItemFromCustomAlbum(albumId: Long, mediaId: Long)

    @Query("SELECT * FROM custom_album_items WHERE album_id = :albumId ORDER BY added_at_ms DESC")
    fun observeCustomAlbumItems(albumId: Long): Flow<List<CustomAlbumItemEntity>>

    @Query("SELECT * FROM custom_album_items ORDER BY added_at_ms DESC")
    fun observeAllCustomAlbumItems(): Flow<List<CustomAlbumItemEntity>>

    @Query("SELECT * FROM vault_items ORDER BY added_at_ms DESC")
    fun observeVaultItems(): Flow<List<VaultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)
}
