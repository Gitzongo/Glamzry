# Glamzry — True Liquid Glass

A modern, offline-first Android Gallery app crafted in **Kotlin** and **Jetpack Compose**, inspired by [GorillaGallery](https://github.com/RiderX9/GorillaGallery) and powered by [Kyant0's Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) (Apache-2.0) with custom AGSL RuntimeShaders.

## App Details
- **Application Name**: Glamzry
- **Package ID**: `com.lumina.liquidgallery`
- **Version**: `1.0.0` (versionCode `1`)
- **Min SDK**: `26` (Android 8.0)
- **Target / Compile SDK**: `36` (Android 16)

## Highlights & Features
- **True Liquid Glass UI**: Floating pill navigation bar with Backdrop blur/refraction, custom AGSL lens shader, RGB chromatic aberration, luminous rim highlights, soft inner shadow, and spring-physics sliding lens with stretch deformation.
- **Adaptive Rendering Engine**: Automatic capability detection (API level, RAM, SoC hints, frame-time jank downgrade) with three profiles: `High Quality`, `Balanced`, and `Battery Saver` (plus manual override).
- **Live Appearance Tuning**: Sliders for **Liquid Glass Translucency**, **Text / Font Size**, **Icon Size**, **Grid Columns (2–5)**, and **Themes** (`Obsidian Dark`, `Pure Black AMOLED`, `Crystal Light`).
- **Timeline Gallery**: Edge-to-edge `LazyVerticalGrid` with stable keys, date headers, Coil 3 sized thumbnails, video duration badges, multi-select, contextual glass action bar, sorting (Date/Name, Asc/Desc), and Android 14+ partial media access banner.
- **Photo Viewer**: `HorizontalPager` swipe, pinch-to-zoom, double-tap zoom, Palette API cinematic ambient gradient, auto-hiding Liquid Glass controls, Favorite, Share, Delete (with system consent), and Media Details dialog.
- **Video Player**: Media3 ExoPlayer with lifecycle safety, auto-hiding Liquid Glass seek bar, playback speed selector (`0.5x–2.0x`), mute/unmute, and current position/duration.
- **Albums & Favorites**: MediaStore folder aggregation + Room-backed custom collections and persistent favorites.
- **Search & Swiss Army Knife Tools**: Floating glass search bar with filters (`All`, `Photos`, `Videos`, `Favorites`, `Screenshots`, `Large >10MB`), Storage Analyzer (photo/video count & size), and duplicate file counter.

## Building Locally (Android Studio / CLI)
Requires JDK 17+ (JDK 21 recommended), Android SDK 36, and internet access to resolve Maven dependencies (`google()`, `mavenCentral()`).

```bash
# Using system Gradle (8.11+)
gradle assembleDebug
gradle assembleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

### Release Signing
To sign with your own production keystore, create `keystore.properties` in the project root (do not commit it):
```properties
storeFile=/path/to/your-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Or pass `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` as environment variables. If omitted, the release build falls back to the local debug signing config so it remains directly installable for testing.

## Building Automatically via GitHub Actions
Push this folder to a GitHub repository. The included `.github/workflows/build-apk.yml` workflow will compile and publish both `lumina-gallery-debug-apk` and `lumina-gallery-release-apk` as downloadable artifacts.

## Open-Source Attribution
- Visual inspiration: [RiderX9/GorillaGallery](https://github.com/RiderX9/GorillaGallery)
- Liquid Glass backdrop engine: [Kyant0/AndroidLiquidGlass (Backdrop)](https://github.com/Kyant0/AndroidLiquidGlass) — Apache License 2.0
