# UI Component Specification

## 1. Platform and theme

- Jetpack Compose and Material 3.
- Dark and light theme support is targeted; the current implementation's dark design is the initial reference.
- `Scaffold` provides system-bar and edge-to-edge padding.
- No fixed-size layouts should clip shorter or larger displays.

## 2. Palette

| Role | Dark reference |
|---|---|
| Main background | `#101714` |
| Card | `#1C2922` |
| Primary green | `#65D99A` |
| Secondary text | `#A5B5AA` |
| Main text | `#FFFFFF` |
| Divider | `#26352D` |
| Success | `#36C982` |
| Warning | `#F2B84B` |
| Error | `#EF6464` |

Light theme values require exact review and shall meet WCAG contrast targets.

## 3. Dashboard

### Header

- Refresh icon; title FolderSync; subtitle "Your files. Always up to date."
- Icon and title row remains 16 dp from start and 20 dp or theme equivalent from top.

### FolderCard

- Full width, 16 dp corner radius, 18 dp internal horizontal/vertical padding.
- Folder icon 32 dp.
- Title 16 dp Material title style.
- Description 12 dp.
- Long provider labels ellipsize or wrap according to available width.
- Whole card is a button with accessible label "Select source/destination folder".

### SyncButton

- Full width; 58 dp high; 16 dp corner radius.
- Enabled only when two valid, non-overlapping folders are available and no sync is running.
- States:
  - idle: SYNC NOW;
  - running: SYNCHRONIZING plus indeterminate or determinate progress;
  - disabled: concise reason when relevant.

### StatusCard

- 16 dp corner radius.
- Shows status title and concise supporting text.
- Running sync shows current file/counts.

### Bottom navigation

- Folders, History and Settings.
- Items not yet implemented shall not appear as active controls. Implemented items navigate to their screens; inactive items shall be disabled/hidden.

## 4. Screen states

| State | Required display |
|---|---|
| No folders | Select source/destination |
| Source only | Choose destination |
| Ready | Ready to synchronize |
| Syncing | Synchronizing and current operation |
| Completed | Success counts |
| Completed with errors | Counts plus actionable errors |
| Needs attention | Permission/folder/provider state |
| Cancelled | Cancellation and partial progress |

## 5. Additional screens

### Sync preview

- Source/destination labels.
- planned copy/replace/skip/delete counts.
- selected mode.
- destructive warning for mirror.
- confirm and cancel actions.

### Sync progress

- phase, percentage where reliable, current relative path and counts.
- cancellation action.

### Completion

- status, counts, failures and history access.

### History

- newest sessions first.
- status/date/summary.
- session detail shows errors and operations.

### Settings

- synchronization, automation, notifications, appearance and storage sections.
- unavailable features not presented as active controls.

## 6. Responsive/adaptive behavior

- Dashboard shall scroll on constrained height.
- Navigation adapts to wide screens.
- Long names shall truncate/wrap rather than resize controls unpredictably.
- Text scaling shall not overlap or lose controls.

## 7. Accessibility

- Touch targets at least 48 dp.
- Meaningful content descriptions.
- State changes announced where appropriate.
- No status conveyed only by color.

