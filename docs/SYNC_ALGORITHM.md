# Synchronization Algorithm Specification

## 1. Preconditions

Before an operation:

1. Confirm both URIs are persisted-read accessible and destination write accessible.
2. Confirm roots are valid document trees.
3. Reject equal, ancestor/descendant or otherwise unsafe pairs.
4. Obtain or validate an operation lock.
5. Create session status `SCANNING`.
6. Cancel if another sync for the same pair is running.

## 2. Scanning

1. Recursively traverse source using the SAF document provider.
2. Record regular files, directories and provider-reported metadata.
3. Never modify source.
4. Ignore provider entries with missing or unsafe names.
5. Detect cycles or inconsistent provider results and fail affected paths.
6. Represent relative paths with `/` separators independent of provider URI encoding.
7. Preserve symlink-like provider semantics; do not follow links unless the provider explicitly exposes a portable regular file or directory contract.

## 3. Comparison

For each source file:

1. Resolve destination path by exact relative path.
2. If missing, plan COPY.
3. If destination exists and is not a file, report conflict.
4. If both size and reliable identity/last-modified metadata match, unchanged may be SKIP.
5. Metadata alone shall not guarantee equality. SHA-256 is used when metadata indicates difference, provider/size conditions are uncertain, or strong verification is required.
6. If source and destination hashes match, SKIP.
7. If hashes differ or cannot be safely established, plan REPLACE and report provider-read failure if appropriate.

Metadata timestamps from SAF are provider-dependent and shall not be treated as authoritative.

## 4. Directory reconciliation

Update mode:

- Create missing destination directories.
- Do not delete unrelated destination directories or files.
- For source empty directories, create destination directories where provider support exists.

Mirror mode:

- Create missing destination directories.
- Delete eligible destination files/directories absent from source only after confirmation.
- Never delete outside the selected destination.
- Deletion shall be guarded against provider URI/identity changes and shall be limited to enumerated relative paths.

## 5. Copy

1. Create a provider-supported temporary destination name when the provider supports it.
2. Open source read stream and destination write stream.
3. Copy in a bounded buffer.
4. Flush/close streams.
5. Verify destination bytes/hash against source.
6. Commit/rename or, if provider lacks atomic rename, controlled fallback.
7. Record copied and bytes transferred only after success.

Providers that cannot atomically create/rename shall be handled by provider capability checks and per-file failures rather than assumed semantics.

## 6. Replacement

1. Plan replacement.
2. Create temporary sibling file or provider-supported replacement target.
3. Stream source to temporary file.
4. Flush and hash/verify temporary file.
5. Preserve existing destination as backup when supported.
6. Commit temporary file to destination using provider-supported semantics.
7. Verify final destination.
8. If commit or verification fails, restore backup if possible; otherwise preserve old file and report failure.
9. Remove temporary/backup files after success only according to provider support.

`openOutputStream(..., "wt")` and provider-specific delete/create patterns are not guaranteed atomic and shall be wrapped in provider capability/error handling.

## 7. Cancellation

Cancellation shall:

- Set cooperative cancellation.
- Stop before starting the next file/directory.
- Interrupt/close streams where possible.
- Not claim final success.
- Set session status `CANCELLED` or `COMPLETED_WITH_ERRORS` for partially completed work.
- Leave temporary artifacts identifiable and cleanup-safe.

## 8. Concurrency

Use an application/process lock keyed by normalized folder-pair identity. Repeated taps and WorkManager runs shall not start duplicate sync. Cross-process/boot restart behavior shall use WorkManager constraints or persisted operation state.

## 9. Final status

- `COMPLETED`: no required operations failed.
- `COMPLETED_WITH_ERRORS`: sync progressed but one or more operations failed.
- `FAILED`: precondition or unrecoverable session failure.
- `CANCELLED`: user or system stopped work.

