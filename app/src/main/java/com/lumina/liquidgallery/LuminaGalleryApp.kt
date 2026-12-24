package com.lumina.liquidgallery

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.video.VideoFrameDecoder
import com.lumina.liquidgallery.core.database.GalleryDatabase
import com.lumina.liquidgallery.core.datastore.SettingsDataStore
import com.lumina.liquidgallery.core.media.MediaStoreRepository
import com.lumina.liquidgallery.core.performance.AdaptiveRenderingEngine

class LuminaGalleryApp : Application(), SingletonImageLoader.Factory {

    lateinit var database: GalleryDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var repository: MediaStoreRepository
        private set
    lateinit var renderingEngine: AdaptiveRenderingEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = GalleryDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = MediaStoreRepository(this, database.galleryDao())
        renderingEngine = AdaptiveRenderingEngine(this)
    }

    /**
     * Memory-conscious Coil 3 ImageLoader tuned for budget/mid-range MediaTek devices.
     */
    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("lumina_image_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
