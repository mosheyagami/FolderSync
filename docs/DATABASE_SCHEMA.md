# Database Schema

## 1. Scope

Room stores sync history and settings metadata. SAF URIs and secrets are application data; URIs may be sensitive and must not be included in analytics or external logs.

The implementation shall use Room migration rather than destructive fallback migration for release data.

## 2. Proposed entities

### `folder_pairs`

| Column | Type | Constraints | Purpose |
|---|---|---|---|
| `id` | INTEGER PK | auto-generated | Folder-pair identity |
| `name` | TEXT | NOT NULL | User label |
| `source_uri` | TEXT | NOT NULL | SAF document-tree URI |
| `destination_uri` | TEXT | NOT NULL | SAF document-tree URI |
| `mode` | TEXT | NOT NULL | `UPDATE` or `MIRROR` |
| `enabled` | INTEGER | NOT NULL default 1 | Pair participates in automation |
| `created_at` | INTEGER | NOT NULL | Epoch milliseconds |
| `updated_at` | INTEGER | NOT NULL | Epoch milliseconds |

Indexes: unique (`source_uri`, `destination_uri`, `mode`) if duplicate pairs are not allowed; index (`enabled`).

### `sync_sessions`

| Column | Type | Constraints | Purpose |
|---|---|---|---|
| `id` | INTEGER PK | auto-generated | Session identity |
| `folder_pair_id` | INTEGER FK nullable | references folder pair | Pair may be deleted |
| `source_uri` | TEXT | NOT NULL | Snapshot for history |
| `destination_uri` | TEXT | NOT NULL | Snapshot for history |
| `mode` | TEXT | NOT NULL | Snapshot |
| `status` | TEXT | NOT NULL | READY, SCANNING, COMPARING, COPYING, REPLACING, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, CANCELLED |
| `started_at` | INTEGER | NOT NULL | Epoch milliseconds |
| `completed_at` | INTEGER nullable | | Epoch milliseconds |
| `files_scanned` | INTEGER | NOT NULL default 0 | |
| `files_copied` | INTEGER | NOT NULL default 0 | |
| `files_replaced` | INTEGER | NOT NULL default 0 | |
| `files_skipped` | INTEGER | NOT NULL default 0 | |
| `files_deleted` | INTEGER | NOT NULL default 0 | Mirror only |
| `failed_operations` | INTEGER | NOT NULL default 0 | |
| `bytes_transferred` | INTEGER | NOT NULL default 0 | Best provider-supported estimate |
| `error_summary` | TEXT nullable | | Brief session error |

Indexes: (`folder_pair_id`, `started_at DESC`), (`status`, `started_at DESC`).

Foreign-key policy for deleted pairs should retain or detach history intentionally; a SET NULL policy and null `folder_pair_id` preserves sessions.

### `file_operations`

| Column | Type | Constraints | Purpose |
|---|---|---|---|
| `id` | INTEGER PK | auto-generated | |
| `session_id` | INTEGER FK | NOT NULL cascade delete | Parent session |
| `relative_path` | TEXT | NOT NULL | Root-relative POSIX-like path |
| `operation_type` | TEXT | NOT NULL | COPY, REPLACE, SKIP, DELETE, DIRECTORY, VERIFY |
| `status` | TEXT | NOT NULL | SUCCEEDED, FAILED, SKIPPED, CANCELLED |
| `file_size` | INTEGER nullable | | Provider-reported size |
| `started_at` | INTEGER nullable | | |
| `completed_at` | INTEGER nullable | | |
| `error_code` | TEXT nullable | | Stable code |
| `error_message` | TEXT nullable | | Localized or provider-safe detail |

Index: (`session_id`, `relative_path`).

### `sync_checkpoints` (optional crash recovery)

| Column | Type | Constraints | Purpose |
|---|---|---|---|
| `session_id` | INTEGER PK/FK | NOT NULL | Session |
| `phase` | TEXT | NOT NULL | `SCANNING`, `COMPARING`, `COPYING`, `REPLACING`, `FINALIZING` |
| `cursor` | TEXT nullable | | Provider or relative-path cursor |
| `updated_at` | INTEGER | NOT NULL | Epoch milliseconds |

Only persisted data required for exact resume or safe rerun should be stored.

## 3. Settings

SharedPreferences or DataStore may store current selected URIs and transient UI settings. SharedPreferences is appropriate for the present MVP only if values are migrated consistently; DataStore is preferable for structured/expanded settings.

Folder-pair data shall not live solely in SharedPreferences once multiple pairs are supported.

## 4. Migrations

For every schema release:

1. Add/modify columns with an explicit Room migration.
2. Test upgrade from every supported database version.
3. Backfill NOT NULL columns.
4. Preserve sync history.
5. Never use destructive fallback migrations in production.

