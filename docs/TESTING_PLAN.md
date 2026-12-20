# Testing Plan

## 1. Test levels

- Unit tests: comparison decisions, path normalization, URI safety, state transitions and model mapping.
- Integration tests: Room migrations/entities and SAF provider operations.
- Instrumentation/UI tests: Compose states, folder picker flows and permission behavior.
- Device tests: provider variants, physical storage, interruption and foreground/background behavior.

## 2. Functional cases

| ID | Test | Expected result |
|---|---|---|
| TEST-FOLDER-001 | Select source | URI is saved and read access is verified |
| TEST-FOLDER-002 | Select destination | URI is saved and write access is verified |
| TEST-FOLDER-003 | Restart app | Valid folders and usable permissions are restored |
| TEST-FOLDER-004 | Revoke permission | Permission-required state is shown |
| TEST-FOLDER-005 | Select equal or nested folders | Selection is rejected |
| TEST-SYNC-001 | Copy missing file | Destination contains verified copy |
| TEST-SYNC-002 | Replace changed file | Destination contains verified source content |
| TEST-SYNC-003 | Skip unchanged file | No write/replacement and skip is recorded |
| TEST-SYNC-004 | Nested directories | Relative structure is preserved |
| TEST-SYNC-005 | Empty directories | Supported destination directories are created |
| TEST-SYNC-006 | Cancel during copy | No success claim; cancelled/partial state recorded |
| TEST-SYNC-007 | Repeat Sync Now | One operation runs |
| TEST-SYNC-008 | Mirror mode | Preview and confirmation precede deletion |
| TEST-SYNC-009 | Source/destination provider failure | Actionable per-file/session error |

## 3. Data integrity cases

Test text, image, PDF, ZIP/APK, large video and unusual-name files. After copy or replacement, compare source and destination SHA-256 hashes and provider-reported sizes. Test inaccurate provider timestamps and timestamp preservation.

## 4. Recovery cases

- Process/app death during copy.
- Process/app death during replace.
- Phone shutdown.
- Insufficient storage.
- Permission revoke during operation.
- Destination conflict.
- Provider rename/delete unsupported.
- Unknown provider commit result.
- Temporary/backup cleanup.

## 5. Device/provider matrix

Run minimum:

- Emulator.
- At least one physical phone.
- Android 26 and one supported newer API.
- Internal shared storage.
- Removeable/SD provider if available.
- A provider with SAF operation support differing from common assumptions.

Protected locations and providers that disallow an operation are not app failures if the app clearly reports unavailable/unsupported access.

## 6. Performance and reliability

- Monitor UI responsiveness during large-file copy.
- Test memory during large-folder synchronization.
- Verify bounded buffer/stream behavior.
- Test cancellation latency and cleanup.
- Measure correctness and error reporting, not speed alone.

## 7. Release evidence

Before release:

- SRS acceptance criteria pass or have approved documented exceptions.
- Database upgrade tests pass from supported versions.
- Mirror deletion is confirmed in test sessions.
- Source hashes remain unchanged.
- Unrelated destination content remains intact in Update mode.
- Permission revoke/reselect flows pass.
- APK install and launch pass on the final physical-device target.
