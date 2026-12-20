# FolderSync Product Specification

## 1. Identity

- Name: FolderSync.
- Platform: native Android.
- Language: Kotlin.
- UI: Jetpack Compose and Material 3.
- Storage: Android Storage Access Framework.
- Background: WorkManager.
- History: Room.
- Internet: not required.
- Primary mode: one-way source-to-destination synchronization.

## 2. Purpose

FolderSync keeps a selected destination folder updated with a selected source folder. It removes the manual navigate, copy and paste workflow for repeatable local backups and folder copies.

## 3. Users

- Users maintaining duplicate document collections.
- Developers maintaining project copies/backups.
- Students managing assignment folders.
- Users without specialized technical knowledge who need a repeatable local copy workflow.

## 4. Core behavior

Update Destination is the default:

- copy missing source files;
- replace changed source files;
- skip unchanged files;
- preserve nested source directories;
- preserve unrelated destination files;
- never delete source files.

Mirror mode is explicit and destructive:

- make eligible destination contents match source;
- require warning and confirmation;
- never delete source files.

## 5. Core features

- select/change/restore source and destination;
- persist SAF permissions;
- prevent equal and overlapping selections;
- recursive scanning;
- content comparison and replacement;
- empty-folder support;
- streaming copies;
- progress and cancellation;
- session/history reporting;
- provider and permission error handling;
- scheduled synchronization;
- future multiple pairs, exclusions, backup, notifications and appearance settings.

## 6. Non-goals for initial release

- cloud sync;
- accounts/user profiles;
- online storage;
- subscriptions/advertising;
- two-way sync;
- unrestricted filesystem access.

## 7. Dashboard

The dashboard contains:

- FolderSync header and tagline;
- source folder card;
- destination folder card;
- Sync Now state;
- last synchronization state;
- bottom Folders, History and Settings navigation.

States include no folders, source only, ready, syncing, completed, completed with errors, cancelled and needs attention.

## 8. Screens

Planned screens:

1. Home dashboard.
2. Folder selection/picker.
3. Sync preview.
4. Sync progress.
5. Completion.
6. Synchronization history/detail.
7. Settings.
8. Advanced folder-pair management.

No control should be presented as active unless it performs its advertised function.

## 9. Architecture

- `MainActivity`: app entry point and initial Compose host.
- `ui`: screens, components, navigation and theme.
- `data`: Room entities/DAO and repositories.
- `sync`: scanner, comparator, copier/replacer, validator and engine.
- `storage`: picker, SAF permissions and storage/provider handling.
- `worker`: scheduled WorkManager execution.
- `util`: formatting and shared helpers.

The sync engine shall coordinate through suspension/coroutines or background work and shall not perform file I/O on the Compose/UI thread.

## 10. Safety and privacy

- access only user-selected folders;
- no file-content upload;
- no unrelated storage access;
- persist configuration locally;
- permission revocation handled safely;
- replacements verified;
- mirror deletion protected.

## 11. Development roadmap

1. Project foundation and dashboard.
2. Folder management and persisted permissions.
3. SAF synchronization engine.
4. Preview, progress and completion UI.
5. Room history and reports.
6. Update/mirror settings and advanced options.
7. WorkManager automation and notifications.
8. Functional, integrity, performance and release testing.

Engineering documents in this `docs/` directory define exact implementation behavior and supersede unspecified implementation choices.
