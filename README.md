# Gallery

A small, fast photo and video gallery for Android, written in Kotlin with Jetpack Compose.
It reads straight from the phone's MediaStore: no database, no cache files, nothing leaves the
device unless you share or upload it.

## Features

- **Photos** — every photo and video, newest first, grouped by month. Grid size 2–6 columns.
- **Albums** — one per device folder, with Camera pinned first.
- **Viewer** — swipe between items, pinch / double-tap zoom, video playback with seek bar,
  details panel (size, resolution, path, date), share, delete.
- **Multi-select** — long-press to start, tap to add, select a whole month from its header.
  Share, upload, or trash many items at once.
- **Favorites** — heart items in the viewer or in bulk; a Favorites album appears at the top of
  Albums. Uses Android's shared favorite flag, so other gallery apps see the same favorites.
  Optional: allow "Media management" (menu → Skip confirmation prompts) to stop Android asking
  before each favorite or trash change.
- **Trash** — see what you deleted and how many days are left (Android keeps it 30 days).
  Restore, delete forever, or empty the trash.
- **Google Photos, Google Drive, OneDrive**
  - *Upload*: hands items to that service's app ("Upload to Photos", "Save to Drive",
    "Upload to OneDrive"). Opens the Play Store if the app is missing.
  - *Import*: the system photo picker (includes Google Photos cloud items where set up) or
    the system file picker (Drive and OneDrive appear once their apps are signed in).
    Imported files go to the **Imported** album.
  - No API keys or account access in this app; each service's own app handles sign-in.
- **Android 14 partial access** — works with "Select photos and videos" and offers a Manage
  button to change the selection.

## Requirements

- Android 11 (API 30) or newer; targets API 37.
- To build: JDK 17+ and the Android SDK with platform 37.2 (`platforms;android-37.2`).

## Build

GitHub Actions builds the APK on every push (download it from the run's artifacts). Pushing a
tag like `v1.2` publishes a GitHub Release with the APK attached. See
`.github/workflows/build.yml` for the optional signing secrets that keep releases updatable.


```sh
./gradlew :app:assembleRelease      # minified release, signed with the debug key
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/<variant>/`. Install with:

```sh
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build is signed with the local debug key so it installs directly; set up a real
signing config before publishing anywhere.

## Code layout

```
app/src/main/kotlin/com/simplegallery/app/
  MainActivity.kt        navigation, permission flow, system dialogs (trash, restore, pickers)
  GalleryApp.kt          Coil image loader with fast MediaStore thumbnails
  data/
    MediaRepository.kt   MediaStore queries (library and trash), change observer, albums
    Importer.kt          copies picked cloud/local files into Pictures/Imported
    Thumbnails.kt        Coil fetcher using ContentResolver.loadThumbnail
  ui/
    HomeScreens.kt       Photos and Albums tabs, album detail
    MediaGrid.kt         month-grouped grid and tiles with selection
    Selection.kt         selection bar, share intents
    ViewerScreen.kt      pager, zoom, video player, details panel
    TrashScreen.kt       trash with restore / delete forever
    Cloud.kt             Google Photos / Drive / OneDrive upload hand-off
    Permissions.kt       media permission handling, incl. partial access
```
