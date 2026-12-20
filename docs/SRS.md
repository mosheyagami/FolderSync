# Software Requirements Specification

## 1. Scope

FolderSync is an Android local folder synchronization application. It selects a source and destination document tree, validates access, synchronizes source contents according to the selected mode, reports results and records history.

## 2. System constraints

- Android API 26+.
- Kotlin and Jetpack Compose.
- Storage Access Framework document URIs.
- No unrestricted filesystem assumption.
- No internet synchronization or account service.
- Synchronization must not run in the UI thread.

## 3. Actors

- **User:** selects folders and starts or cancels synchronization.
- **Android system/provider:** grants and revokes SAF access and implements document operations.
- **WorkManager:** executes scheduled synchronization, where supported.

## 4. Functional requirements

### Folder management

| ID | Requirement |
|---|---|
| FR-FOLDER-001 | The user shall select one source and one destination document tree using `OpenDocumentTree`. |
| FR-FOLDER-002 | Selected URIs and only their persisted SAF permissions shall be stored locally. |
| FR-FOLDER-003 | The app shall restore selected folders after restart when persisted access remains valid. |
| FR-FOLDER-004 | The app shall reject equal folders and shall reject an ancestor/descendant relationship when it can be established. |
| FR-FOLDER-005 | A revoked or unavailable folder shall have a permission-required or unavailable state. |
| FR-FOLDER-006 | The app shall allow either folder to be changed independently. |
| FR-FOLDER-007 | Folder display names shall be provider-readable labels, not provider-specific IDs, where metadata is available. |

### Synchronization

| ID | Requirement |
|---|---|
| FR-SYNC-001 | The default mode shall copy missing files and replace changed files while preserving unrelated destination files. |
| FR-SYNC-002 | Mirror mode shall make eligible destination contents match source and shall require explicit confirmation. |
| FR-SYNC-003 | Source folders shall never be deleted or modified. |
| FR-SYNC-004 | Nested directories and empty directories shall be represented in the destination. |
| FR-SYNC-005 | Files shall be copied in streams using bounded buffers. |
| FR-SYNC-005A | A sync operation shall not expose partial replacement as a successful result. |
| FR-SYNC-006 | Repeated Sync Now requests shall not start duplicate operations for the same pair. |
| FR-SYNC-007 | The user shall be able to cancel active work safely. |
| FR-SYNC-008 | Per-file failures shall not necessarily abort all unrelated files; final status shall indicate completed with errors. |
| FR-SYNC-009 | Sync Now shall be disabled until both folders are usable and safe. |

### Results and history

| ID | Requirement |
|---|---|
| FR-HISTORY-001 | Completed, failed and cancelled sessions shall be recorded with start/end time and status. |
| FR-HISTORY-002 | A session shall record source URI, destination URI, counts and bytes where available. |
| FR-HISTORY-003 | Per-file operations shall record relative path, operation, status and error details. |
| FR-HISTORY-004 | History shall be inspectable and sensitive URIs shall not be logged to third-party systems. |

### UI and navigation

| ID | Requirement |
|---|---|
| FR-UI-001 | Dashboard states shall include no folders, source only, ready, syncing, completed and needs attention. |
| FR-UI-002 | Every navigation control shall perform its advertised function or be hidden/disabled until implemented. |
| FR-UI-003 | Sync progress shall show current file and operation counts where available. |
| FR-UI-004 | Errors shall be concise and actionable. |
| FR-UI-005 | Controls shall have accessible labels and minimum touch targets. |

### Automation

| ID | Requirement |
|---|---|
| FR-AUTO-001 | Scheduled synchronization shall use WorkManager. |
| FR-AUTO-002 | Scheduling shall respect Android battery, network and storage constraints. |
| FR-AUTO-003 | Background work shall use persisted permissions and shall stop safely if access is unavailable. |

## 5. Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-PERF-001 | UI remains responsive during synchronization. |
| NFR-PERF-002 | Copying shall not read an entire file into memory. |
| NFR-PERF-003 | Hashing and provider operations shall be cancellable or bounded appropriately. |
| NFR-REL-001 | Provider-unsupported operations shall produce explicit failures, not silent success. |
| NFR-REL-002 | Replacements shall use a provider-compatible temporary/backup strategy. |
| NFR-SEC-001 | User-selected folder access only; no unrelated storage access. |
| NFR-SEC-002 | No file content is uploaded. |
| NFR-ACC-001 | Text and controls shall support accessible contrast and screen readers. |
| NFR-COMPAT-001 | Behavior shall be designed for providers with differing SAF support. |

## 6. Acceptance criteria

- AC-001: Both folders can be selected and restored after restart with permissions.
- AC-002: Equal or overlapping selections are rejected.
- AC-003: Missing and nested files are copied; unchanged files are skipped.
- AC-004: Changed destination files are replaced and verified.
- AC-005: Empty source folders are represented where the provider supports directory creation.
- AC-006: Cancellation stops new operations and reports cancelled/incomplete status.
- AC-007: Permission revocation presents recoverable folder/permission state.
- AC-008: Provider failure creates per-file or session error records.
- AC-009: Mirror deletion requires explicit warning and confirmation.
- AC-010: Source files remain unchanged after update and mirror operations.

