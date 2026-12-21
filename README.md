# FolderSync

FolderSync is a native Android, local-first folder synchronization utility built with Kotlin and Jetpack Compose. It uses Android's Storage Access Framework (SAF) so users grant access only to folders they select.

## Documentation

- [Documentation index](docs/README.md)
- [Product Specification](docs/PRODUCT_SPECIFICATION.md)
- [Software Requirements Specification](docs/SRS.md)
- [Database Schema](docs/DATABASE_SCHEMA.md)
- [Synchronization Algorithm Specification](docs/SYNC_ALGORITHM.md)
- [Failure Recovery Specification](docs/FAILURE_RECOVERY.md)
- [UI Component Specification](docs/UI_COMPONENTS.md)
- [Security and Data Integrity Specification](docs/SECURITY_AND_INTEGRITY.md)
- [Testing Plan](docs/TESTING_PLAN.md)

The master product blueprint is the canonical Level 1 product source. Engineering documents in `docs/` are normative for implementation; if they conflict, resolve the conflict explicitly rather than choosing behavior implicitly.

## Intended behavior

- Synchronization is one-way from a selected source to a selected destination.
- Update Destination is the default mode.
- Mirror mode is opt-in and destructive.
- Source files are never deleted.
- Folder structure is preserved.
- Large files are streamed rather than loaded wholly into memory.
- Files are compared by size before SHA-256 hashes are read.
- A SHA-256 mismatch or size mismatch is replaced and verified after copying.
- Mirror deletions are moved into a destination-root `.foldersync_trash/` quarantine instead of being permanently deleted immediately.
- Scheduled sync is managed by WorkManager and is not restricted to an active network connection.
- Mirror mode is currently disabled while overlap and Undo safety are verified.

## Build

Open the repository in Android Studio with an Android SDK providing API 26 or newer, or run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat :app:assembleDebug
```

The app module is at `app/`. Runtime SAF behavior should be validated on an emulator and physical devices because document providers differ.

