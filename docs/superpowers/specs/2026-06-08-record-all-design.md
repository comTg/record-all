# Record All Design Spec

## 1. Summary

Record All is a local-first Android app for tracking when the user last did recurring life activities, such as getting a haircut or playing tennis. The app stores every occurrence as an event, then derives last-done status, calendar views, timelines, statistics, reminders, and linked notes from that event history.

The first version uses Kotlin, Jetpack Compose, Room, DataStore, Hilt, WorkManager, Coroutines, Flow, Navigation Compose, and a modular Gradle structure. It does not implement accounts or real cloud sync, but it keeps stable IDs, sync metadata, repository boundaries, and a no-op sync module so cloud sync can be added later.

## 2. Confirmed Product Decisions

- Home structure: records-first.
- Data strategy: local-first, with cloud sync reserved for later.
- Record model: event-based, with last occurrence derived automatically.
- Notes: independent notes plus optional links to items or events.
- Tech stack: native Android, Kotlin, Jetpack Compose.
- Statistics: basic stats plus visualizations.
- Reminders: item-level “notify me if not recorded for N days.”
- Architecture: feature modularization with shared core modules.

## 3. In Scope

- Trackable item management.
- Event record creation, editing, deletion, and backdating.
- Records-first home screen.
- Global and per-item timelines.
- Calendar month view and date detail list.
- Statistics: count, latest occurrence, average interval, longest interval, trends, heatmap, weekly/monthly frequency.
- Lightweight notes with optional item/event linking.
- Simple item-level reminders.
- Settings for theme, notification permission, export, and about.
- JSON and CSV export path.

## 4. Out of Scope

- Account login.
- Real cloud sync.
- iOS or Web clients.
- Collaboration.
- Heavy habit tracking, streaks, goals, and completion rates.
- Rich text, backlinks, tags, and knowledge-base features.
- Attachments.
- AI features.

## 5. User Experience

The app opens to the records screen. Each item shows its name, last occurrence, days since last occurrence, and quick record action. Users can add a new event for today quickly, or open an editor to backdate and add notes.

Bottom navigation contains:

- Records.
- Calendar.
- Stats.
- Notes.
- Settings.

Calendar and statistics are alternate views over the same event data. Notes can live independently or attach to an item/event when context matters.

## 6. Data Model

Core entities:

- `TrackableItem`: long-lived thing to track.
- `EventRecord`: one occurrence of a tracked item.
- `Note`: lightweight note, optionally linked to an item or event.
- `AppSetting`: local app settings.

All core entities use client-generated UUIDs and include `createdAt`, `updatedAt`, `deletedAt`, `version`, and `syncState` where relevant.

Derived read models:

- `ItemOverview` for the home screen.
- `TimelineEntry` for global and item timelines.
- `CalendarDaySummary` for month views.
- `ItemStats`, `FrequencySeries`, and `HeatmapEntry` for statistics.

## 7. Architecture

Recommended Gradle modules:

```text
:app

:core:common
:core:model
:core:database
:core:data
:core:domain
:core:ui
:core:sync
:core:notifications

:feature:records
:feature:calendar
:feature:stats
:feature:notes
:feature:settings
```

Layer flow:

```text
Compose Screen
  -> ViewModel
  -> UseCase / Repository
  -> LocalDataSource / RemoteDataSource
  -> Room / Future API
```

The UI never reads DAO objects directly. Feature modules depend on domain/data abstractions and shared UI components. Sync remains behind repository and remote data source interfaces.

## 8. Reminder Design

Each item can enable a reminder threshold in days. WorkManager runs a periodic check. If the latest event for an item is older than the configured threshold, and notifications are allowed, the app sends a notification. Archived and deleted items are ignored.

Adding a new event resets the reminder condition automatically because the latest occurrence changes.

## 9. Statistics Design

Statistics are computed from `EventRecord` history. The logic should be pure and testable:

- total count;
- latest occurrence;
- average interval;
- longest interval;
- trend series;
- calendar heatmap;
- weekly/monthly frequency.

Single-event and empty-event cases must be explicitly handled.

## 10. Error Handling

- Empty states are first-class UI states.
- Validation errors are shown near inputs.
- Database failures surface as user-readable errors and logs.
- Notification permission denial leaves reminders configured but inactive, with a settings prompt.
- Future sync failures should not block local writes.

## 11. Testing Strategy

Priority tests:

- statistics calculations;
- reminder threshold calculations;
- date grouping and timezone conversion;
- DAO queries;
- repository mapping and local-first behavior;
- ViewModel state transitions;
- critical Compose flows for item/event creation.

## 12. Implementation Order

1. Create Android project and module skeleton.
2. Build core model/database/data layers.
3. Implement records home, item detail, and event editor.
4. Implement timeline and calendar.
5. Implement stats.
6. Implement notes.
7. Implement reminders and settings.
8. Implement export and sync placeholders.
9. Polish, test, and prepare for device trial.

## 13. Open Decisions Deferred To Implementation

- Exact visual theme, icons, and color palette.
- Exact charting library or custom chart implementation.
- Final package name, recommended as `com.vetoer.recordall`.
- Exact dependency versions, pinned to stable versions at project creation time.

