# Security and Data Integrity Specification

## 1. Threat boundaries

FolderSync operates on user-selected SAF document trees. Source and destination providers may be local, removable, cloud-backed or otherwise inconsistent. The app shall not infer filesystem permission or operation support beyond Android SAF contracts.

## 2. SAF permissions

- Request access through the system folder picker.
- Persist only grants intentionally required by the app.
- Verify read access for source and read/write access for destination before sync.
- Handle permission revocation at startup and operation time.
- If a grant is lost, stop and request re-selection/grant.
- Do not enumerate or access unrelated shared-storage areas.
- Release grants only when intentionally changing/removing a folder pair or account policy; current behavior should make grant release policy explicit.

## 3. Folder safety

- Reject exact source/destination equality.
- Reject ancestor/descendant relationships where document ID/provider metadata establishes overlap.
- Recheck overlap before a sync.
- Mirror mode shall operate only under selected destination root.
- Relative paths shall be normalized and shall not escape the root due to `../`, absolute paths or provider separators.
- Never delete source entries.

## 4. Integrity

- Stream files with bounded buffers.
- Compare file size and metadata only as hints.
- Use SHA-256 for strong difference verification where provider and performance constraints allow.
- Hash temporary and final destination files after write/replace.
- Report hash mismatch and do not mark copy/replace successful.
- Hash caching shall be invalidated whenever size, provider timestamp or document identity changes; provider timestamp is not sufficient by itself.

## 5. Safe replacement

- Prefer provider-supported atomic rename or move semantics.
- Otherwise use provider-specific controlled fallback with backup.
- Never claim replacement success before final hash/identity verification.
- Restore backup or preserve old file on failure.
- Temporary and backup artifacts shall be separate and cleanup-safe.

## 6. Destructive operations

- Update mode shall never delete unrelated destination files.
- Mirror mode is opt-in and must require explicit confirmation containing deletion consequences.
- Mirror deletion shall be previewable and limited to destination entries absent from source.
- Deletion should require a fresh provider identity check immediately before operation.

## 7. Privacy

- No account or file-content upload.
- Store configuration and history locally.
- Do not write file contents or full sensitive URIs to analytics.
- Provider and Android error text should be sanitized before persistent/logged reports where it can contain names or URIs.
- Backup and history cleanup shall follow user settings and Android backup policies.

## 8. Error handling

Stable codes should distinguish:

- permission unavailable;
- provider unavailable;
- unsupported operation;
- source read failure;
- destination write failure;
- insufficient storage;
- hash mismatch;
- replacement commit failure;
- mirror deletion conflict;
- cancellation.

User-facing text shall not expose provider internals unnecessarily, but history can include diagnostic detail suitable for support.

## 9. Testing obligations

- Equal and nested/overlapping source/destination pairs.
- Permission revoked at startup and during operation.
- Protected/provider-limited directories.
- Empty, nested and unusual-name files.
- Small and large binary/text files.
- Cancellation and process interruption.
- Insufficient storage.
- Replacement failure and rollback.
- Mirror preview/deletion and source preservation.
- SHA-256 verification across providers.

