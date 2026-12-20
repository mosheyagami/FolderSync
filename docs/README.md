# FolderSync documentation

Documentation is organized in three levels:

1. **Product:** purpose, users, feature scope, UI intent and roadmap.
2. **Engineering:** exact requirements for behavior, data, synchronization, recovery, UI and security.
3. **Testing:** acceptance and quality evidence. The SRS is the testable requirement index; the testing plan in the master blueprint is expanded over time.

## Engineering documents

| Document | Purpose |
|---|---|
| [Product Specification](PRODUCT_SPECIFICATION.md) | Canonical product scope, users, UI intent and roadmap |
| [SRS](SRS.md) | Testable functional and non-functional requirements |
| [Database Schema](DATABASE_SCHEMA.md) | Room entities, relationships, indexes and migrations |
| [Synchronization Algorithm](SYNC_ALGORITHM.md) | Scan, compare, copy, replace and cancellation behavior |
| [Failure Recovery](FAILURE_RECOVERY.md) | Interrupted, denied, insufficient-storage and provider-failure behavior |
| [UI Components](UI_COMPONENTS.md) | Layout, dimensions, states, typography and navigation |
| [Security and Integrity](SECURITY_AND_INTEGRITY.md) | SAF permissions, verification and destructive-operation controls |
| [Testing Plan](TESTING_PLAN.md) | Test inventory, environments and release evidence |

## Requirement identifiers

Identifiers use prefixes such as `FR-FOLDER-001`, `NFR-PERF-001` and `AC-*`. Engineering documents may reference identifiers instead of repeating full requirements. Acceptance criteria in the SRS must pass or have an explicitly approved exception before a release.

