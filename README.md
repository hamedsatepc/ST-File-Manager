# ST File Manager

A modern, dark-purple Android file manager built with Kotlin and Jetpack Compose.

## Features

- Browse a folder selected by the user through Android's Storage Access Framework (SAF).
- Navigate folders and search by file name.
- Filter images, videos, audio, documents, and archives.
- Sort by name, size, or modified date.
- Create folders, rename and delete items.
- Copy or move individual files between folders using the in-app paste action.
- Extract ZIP archives into the current folder.
- Open files with apps installed on the device.

## Requirements

- Android 8.0 (API 26) or newer.
- JDK 17 for building.
- Android Studio or Gradle 8.9.

The app does not request broad storage permissions. Choose a folder with the system folder picker to grant access.

## Build

```bash
gradle assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

A GitHub Actions workflow builds the debug APK on pushes and pull requests.
