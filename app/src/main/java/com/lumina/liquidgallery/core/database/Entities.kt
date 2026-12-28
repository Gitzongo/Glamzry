package com.lumina.liquidgallery.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey
    @ColumnInfo(name = "media_id")
    val mediaId: Long,
    @ColumnInfo(name = "content_uri")
    val contentUri: String,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_albums")
data class CustomAlbumEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_album_items",
    primaryKeys = ["album_id", "media_id"]
)
data class CustomAlbumItemEntity(
    @ColumnInfo(name = "album_id")
    val albumId: Long,
    @ColumnInfo(name = "media_id")
    val mediaId: Long,
    @ColumnInfo(name = "content_uri")
    val contentUri: String,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "original_name")
    val originalName: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "is_video")
    val isVideo: Boolean,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long = System.currentTimeMillis()
)
