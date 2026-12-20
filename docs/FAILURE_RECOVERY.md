# Failure Recovery Specification

## 1. State model

A sync session shall have persistent status and phase so interrupted work can be classified. A session is not resumed merely because it is present in the database.

Allowed terminal states: COMPLETED, COMPLETED_WITH_ERRORS, FAILED, CANCELLED.

## 2. Recovery principles

- Source is read-only.
- Destination partial state shall be visible and safe.
- Temporary replacement files shall be named distinctly and excluded from normal source plans.
- The app shall never claim success without required final verification.
- Provider operations must be retried only when retrying is known to be safe.

## 3. Failure matrix

| Failure | Required behavior |
|---|---|
| Permission revoked | Stop, mark permission required, request re-selection/re-grant without deleting files |
| Folder/provider unavailable | Stop affected operation and session; preserve partial progress |
| Storage full | Stop writes safely, report insufficient storage, keep old destination file |
| Input/output error | Record stable error code and per-file error; continue unrelated files |
| Replacement failure | Restore backup if possible; preserve old file; mark failure |
| App/process interrupted | Mark session incomplete/interrupted or infer a safe rerun state; clean temporary files when safe |
| Phone shutdown | Android process termination ends work; WorkManager or foreground status resumes according to policy, not blindly |
| Provider disallows delete/rename | Report unsupported operation and mirror-delete safety error |
| Destination conflict | Do not overwrite blindly; report conflict and require retry/manual review |
| Cancellation | Stop before next operation and persist cancelled/partially completed state |

## 4. Interruption/restart

At restart:

1. Detect sessions with non-terminal states.
2. Mark them INTERRUPTED/FAILED or schedule controlled retry if exactly safe.
3. Enumerate temporary files and backups.
4. Never delete backups automatically unless their identity and session are confirmed.
5. Offer cleanup or resume only after provider and permission validation.

An operation may be rerun safely only if provider IDs and relative paths still resolve to the same roots and source/destination state can be revalidated.

## 5. Temporary and backup cleanup

- Temporary names shall have an implementation prefix and session ID.
- Cleanup shall remove only app-owned temporary/backup names.
- Cleanup shall occur after commit or explicit user/session cleanup.
- If provider cleanup fails, report it and retain artifact identity.

## 6. Retry policy

Automatic retry only for transient failures whose retry cannot create duplicate or destructive effects. Examples:

- Retry safe: stream read/write failure if destination temp can be recreated and provider state is stable.
- No blind retry: mirror deletion, ambiguous replace commit, or provider operation where commit result is unknown.

Unknown commit outcomes require provider-state reinspection and verification, not repeated delete/write.

## 7. Foreground versus background

- Long foreground sync should use foreground service notification where Android policy requires.
- WorkManager shall not assume SAF access beyond persisted grants and provider availability.
- Background sync shall stop safely when constraints or storage are unavailable.

