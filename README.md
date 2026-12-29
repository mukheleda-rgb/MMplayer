# MMplayer (MIRA)

Arabic-first native Android music, Quran and video player (Kotlin, Jetpack Compose, AndroidX Media3). Legacy package: `com.mmplayer.music`; permanent side-by-side package: `com.mmplayer.music.stable` (MIRA). Android 8.0+ (API 26).

## Implemented
- Local MediaStore music/video library, folder filtering, instant title/artist search, list/grid views, persistent manual Quran/music category corrections.
- Media3 lifecycle-independent MediaLibraryService with system media controls, Android Auto browsing, repeat/shuffle, last position, local playlists, favorites, play counts, timestamp bookmarks and widget.
- Video library with resume, series grouping and playback gestures; local video and audio editing features.
- Device equalizer when supported; themes, backgrounds and user-controlled appearance, reorderable tabs; local backup of supported settings and library lists.
- Built-in wallpapers and color filters; user backgrounds are retained.
- Local MIRA TV receiver and Google Cast sender with a themed icon-control screen, native Cast picker, per-session status and media-load retry; physical Cast compatibility depends on the receiver codec and network.
- Quran classification is a heuristic based on metadata and explicitly named folders, with manual override. Duration is deliberately not a classifier and source media is not moved or altered by classification.

## Build and verify
- JDK 17, Gradle 8.9, Android SDK 35.
- `gradle :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug :app:assembleRelease`
- **Android APK** GitHub Actions runs optimized standard/preview/migration QA, Android 35 emulator smoke tests and a side-by-side local backup migration test. CI-only artifacts use ephemeral signing and are not user updates.
- The permanent MIRA package uses one owner-controlled signing key. Only a verified APK signed by the pinned private key is delivered as `MMplayer-stable-apk`; when no key is configured the owner receives a non-installable unsigned artifact for local signing instead. Subsequent verified stable builds exercise direct update from an available earlier verified stable APK.
- Existing debug-signed APKs cannot be updated using a different certificate. Keep the existing app installed; export its local backup to Downloads, install the permanent MIRA package alongside it, and import the backup. See [stable signing and migration](docs/STABLE_SIGNING.md).

## Data and known limits
Media permissions are requested through Android; denied audio access leaves an empty library with a clear message. Playlist and correction data are local. Cloud sync is not required. Physical device testing remains important for Bluetooth, audio effects, and OEM background restrictions. Sleep timer, synchronized lyrics, and dedicated phone car interface are future candidates, not verified features.

## Changes
See [CHANGELOG.md](CHANGELOG.md). Existing settings keys and app data remain unchanged.
