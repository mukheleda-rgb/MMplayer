# MMplayer (MIRA)

Arabic-first native Android music, Quran and video player (Kotlin, Jetpack Compose, AndroidX Media3). Standard package: `com.mmplayer.music`; Android 8.0+ (API 26).

## Implemented
- Local MediaStore music/video library, folder filtering, instant title/artist search, list/grid views, persistent manual Quran/music category corrections.
- Media3 lifecycle-independent MediaLibraryService with system media controls, Android Auto browsing, repeat/shuffle, last position, local playlists, favorites, play counts, timestamp bookmarks and widget.
- Video library with resume, series grouping and playback gestures; local video and audio editing features.
- Device equalizer when supported; themes, backgrounds and user-controlled appearance, reorderable tabs; local backup of supported settings and library lists.
- Built-in wallpapers and color filters; user backgrounds are retained.
- Quran classification is a heuristic based on metadata and explicitly named folders, with manual override. Duration is deliberately not a classifier and source media is not moved or altered by classification.

## Build and verify
- JDK 17, Gradle 8.9, Android SDK 35.
- `gradle :app:testDebugUnitTest :app:testReleaseUnitTest :app:assembleDebug :app:assembleRelease`
- **Android APK** GitHub Actions builds and uploads standard optimized release, debug, and separate preview artifacts and runs Android 35 emulator smoke checks. Do not install the preview expecting standard settings migration.
- Optimized release currently uses debug signing for sideload/QA. CI certificates may vary; do not uninstall an existing app to resolve a certificate conflict if local settings or playlists matter. A stable production key is a separate release-configuration task.

## Data and known limits
Media permissions are requested through Android; denied audio access leaves an empty library with a clear message. Playlist and correction data are local. Cloud sync is not required. Physical device testing remains important for Bluetooth, audio effects, and OEM background restrictions. Sleep timer, synchronized lyrics, and dedicated phone car interface are future candidates, not verified features.

## Changes
See [CHANGELOG.md](CHANGELOG.md). Existing settings keys and app data remain unchanged.
