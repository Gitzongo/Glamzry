# Keep Room entities & DAOs
-keep class com.lumina.liquidgallery.core.database.** { *; }

# Keep Media3 / ExoPlayer classes
-keep class androidx.media3.** { *; }

# Keep Kyant Backdrop shader internals
-keep class com.kyant.backdrop.** { *; }

# Keep Android Palette
-keep class androidx.palette.** { *; }

# Strip debug logs in release
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
