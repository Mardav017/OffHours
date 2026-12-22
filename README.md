# OffHours — App Guide & Functionality Documentation

OffHours is a native Android personal task and daily-schedule app built with **Kotlin** and **Jetpack Compose** (Material Design 3). It automatically organizes your day around fixed **IST (Asia/Kolkata, UTC+05:30)** work hours, reschedules missed or overflowing tasks, syncs everything per user in **Firebase Firestore**, and includes a **Gemini AI assistant**, **hands-free voice overlay**, and an interactive **Personal tasks home screen widget**.

---

## 1. Core Concept

- **Work hours protection:** By default, Monday–Friday from **09:30 AM to 07:30 PM IST** are protected as non-editable **Work** blocks.
- **Task separation:**
  - **Personal tasks** are scheduled only *outside* work hours (and anywhere on non-working days).
  - **Work tasks** are scheduled only *inside* work hours on working days.
- **Automatic rescheduling:** Whenever tasks change, the app opens, you tap refresh, or the daily **9:00 PM IST** alarm fires, the schedule recalculates automatically. Any overdue uncompleted task is marked as missed, increments its carry-over count, and shifts forward into the next valid window.
- **Configurable defaults:** Work start (`09:30`), work end (`19:30`), working days (`Mon–Fri`), buffer between tasks (`10 min`), reminder lead time (`5 min`), assistant auto-apply (`off`), and theme (`System` / `Light` / `Dark`).

---

## 2. Project Metadata & Stack

| Item | Value |
| --- | --- |
| App name | **OffHours** |
| Application ID | `com.aistudio.offhours.kqmzrv` |
| Namespace | `com.example` |
| Min / Target / Compile SDK | `24` / `37` / `37` |
| UI Framework | Jetpack Compose + Material Design 3 |
| Cloud Database & Auth | Firebase Firestore (named database) + Firebase Auth (Google Sign-In via Jetpack Credential Manager) |
| AI Assistant | Firebase AI Logic (`gemini-4-hydrogen` primary, `gemini-3.5-flash-lite` fallback) with App Check |
| Notifications | `AlarmManager` + `NotificationCompat` |
| Timezone Engine | Pure Kotlin fixed UTC+05:30 (`IstTime`) — no `java.time` required on API 24+ |

---

## 3. Architecture & Folder Structure

Core scheduling, domain models, and assistant contracts are isolated in `com.example.core.*` with **zero Android, Compose, or Firebase imports**, making them easy to unit test and reuse in future platforms.

- **`com.example.core.model`** (`Models.kt`)
  - `Task`, `TaskType` (`PERSONAL`, `WORK`), `TaskStatus` (`PENDING`, `SCHEDULED`, `DONE`, `MISSED`), `ScheduleSettings`, `AppThemeMode` (`SYSTEM`, `LIGHT`, `DARK`), `TimeWindow`, `ScheduleResult`.
- **`com.example.core.scheduling`**
  - `IstTime.kt` — Pure Kotlin IST date/time conversion, formatting, ISO weekday math, and relative day labels (`Today`, `Tomorrow`, `Yesterday`, or `Mon, 21 Dec`).
  - `SchedulingEngine.kt` — Deterministic schedule builder (`buildSchedule`).
  - `NaturalLanguageTaskParser.kt` — Offline spoken/typed command parser, short-title cleaner, time-range extractor, and smart duration estimator.
- **`com.example.core.assistant`** (`AssistantModels.kt`)
  - Sealed `AssistantToolCall` definitions, `ProposedAction`, `ChatMessage`, `ActionCardStatus`, and `ToolExecutionOutcome`.
- **`com.example.data.cloud`**
  - `FirestoreClientProvider.kt` — Singleton bound to the provisioned named Firestore database (`R.string.firestore_database_id`).
  - `FirestoreModels.kt` — Rule-aligned Firestore DTOs with server timestamps.
  - `FirestoreTaskRepository.kt` — Real-time task sync, CRUD, recalculation, JSON import/export, notification rescheduling, and home widget cache updates.
  - `FirestoreSettingsRepository.kt` — Real-time settings sync per user.
  - `GoogleAuthHelper.kt` — Google Sign-In via `CredentialManager` and clean sign-out (cancels reminders and clears cached widget data).
  - `FirestoreErrorHandler.kt` — Maps Firestore errors to user-friendly messages.
- **`com.example.data.local`**
  - Legacy Room database retained solely for safe, one-time migration of pre-existing local tasks on first sign-in.
- **`com.example.ai`**
  - `GeminiAssistantService.kt` — Sends context-rich prompts and executes structured function calling through Firebase AI Logic with automatic model failover.
- **`com.example.notifications`**
  - `TaskNotificationScheduler.kt` — Schedules per-task reminder alarms and the daily **21:00 IST** reschedule alarm; cancels all reminders on sign-out.
  - `Receivers.kt` — Broadcast receivers for reminder notifications, daily reschedule, and boot recovery.
- **`com.example.widget`**
  - `OffHoursWidgetProvider.kt` — AppWidget provider handling updates, background refresh, direct task completion, and cache management.
  - `OffHoursWidgetService.kt` — `RemoteViewsService` powering the scrollable widget task list.
- **`com.example.voice`**
  - `VoiceActionActivity.kt` — Lightweight voice/overlay confirmation flow launched from the widget mic button, shortcuts, share intents, Quick Settings tile, or App Actions.
  - `VoiceQuickAddTileService.kt` — Quick Settings tile for instant voice capture.
- **`com.example.ui`**
  - `screens/` — `AuthScreen`, `TodayScreen`, `TasksScreen`, `AssistantScreen`, `SettingsScreen`.
  - `components/` — `SharedComponents.kt`, `TaskEditorSheet.kt`.
  - `viewmodel/` — `MainViewModel.kt`.

---

## 4. Screens & User Flows

### Sign-In (`AuthScreen`)
- Required gate before reading or writing user data in Firebase Firestore.
- Uses **Google Sign-In** via Jetpack `CredentialManager`.
- Each signed-in Google account gets completely isolated tasks, settings, notifications, and widget cache.

### 1. Today (`TodayScreen`)
- Header showing the current IST date and a **Recalculate schedule** button.
- Summary card displaying:
  - **Tasks left today**
  - **Completed today**
  - **Free time remaining**
- Chronological vertical timeline containing:
  - Shaded, non-editable **Work** block on working days.
  - Scheduled **Task cards** showing priority indicator, duration, time slot, completion checkbox, and a **Carried over (n)** badge when rescheduled.
  - **Free gap** indicators for upcoming free windows of 30 minutes or more.
  - Live **Now** marker.
- Floating **+** button to quickly add or edit tasks via `TaskEditorSheet`.

### 2. Tasks (`TasksScreen`)
- Full searchable list of all tasks across every day.
- **Status filter chips:** `All`, `Scheduled`, `Pending`, `Done`, `Carried / Missed`.
- **Type filter chips:** `All`, `Personal`, `Work`.
- **Sort toggle:** `Sort by Deadline` or `Sort by Priority`.
- **Swipe actions:**
  - **Swipe right** → toggle task complete (with haptic feedback).
  - **Swipe left** → delete task (with haptic feedback).
- Tap any task card to open the editor sheet and modify title, notes, duration, priority, type, deadline, preferred time, or lock status.

### 3. Assistant (`AssistantScreen`)
- Conversational chat interface with Gemini, supporting text input and voice dictation.
- Shows each proposed action as a **confirmation card** before running it (unless **Auto-apply** is enabled in Settings).
- For `add_task` proposals, the card asks **"Is this the task?"** with an **Add** confirmation button.
- Handles network failures, timeouts, and quota errors gracefully with clear messages.

### 4. Settings (`SettingsScreen`)
Grouped into clear sections:
1. **Account & Cloud Sync** — Signed-in name/email and **Sign Out** (clears local reminders and widget cache).
2. **Hands-Free & Voice Assistant** — Tips plus an **Add Widget to Home Screen** pin button (`requestPinAppWidget`).
3. **Work Hours** — Start time, end time, active weekdays (`Mon–Fri` default), and buffer minutes between consecutive tasks (`0–60`).
4. **Notifications** — Reminder lead time (`0–60` min) and notification permission controls.
5. **Appearance** — Theme switcher (`System`, `Light`, `Dark`).
6. **Gemini Assistant** — Firebase AI Logic status and **Auto-apply assistant actions** toggle.
7. **Backup & Data** — **Export data as JSON**, **Import JSON backup**, and **Clear completed tasks**.
8. **How to use** — Tappable example phrases that launch directly into the Assistant.

---

## 5. Scheduling Engine Rules (`SchedulingEngine.buildSchedule`)

1. **Compute daily windows:**
   - On working days, creates the **Work** block (`workStart` to `workEnd`).
   - Free **Personal** windows are the rest of the day outside the Work block; on non-working days the entire day is open.
2. **Preserve fixed items:** Already-completed (`DONE`) tasks and **locked** tasks (`isLocked = true`) stay pinned at their assigned start/end times.
3. **Handle missed tasks:** Scheduled tasks whose end time has already passed without completion are marked `MISSED`, increment `carryOverCount`, and are rescheduled from `now` forward.
4. **Sort order for placement:**
   - Tasks with an explicit `preferredTime` are placed first so pinned/time-specific commitments claim their slot and surrounding flexible tasks shift around them.
   - Then sorted by: earliest `deadline` (tasks without deadlines last), highest `priority` (`1` before `3`), and longest `durationMinutes`.
5. **Slot fitting:** Places each task in the earliest allowed window that fits `durationMinutes + bufferMinutes` (or `durationMinutes` at the end of a window). Honors `preferredTime` when that slot is available.
6. **Overflow & lookahead:** Looks up to **14 days** ahead. Any task that cannot fit today moves to the next day and increments `carryOverCount`.

---

## 6. Gemini AI Assistant & Smart Voice Parsing

### Gemini Configuration
- Powered by **Firebase AI Logic** with App Check (no API key stored in source code or on device).
- Primary model: `gemini-4-hydrogen` (`25s` timeout, `LOW` thinking level).
- Automatic fallback model: `gemini-3.5-flash-lite` (`35s` timeout, `MINIMAL` thinking level) on transient rate-limit, timeout, or server errors.
- Each turn includes today's IST date/time, configured work hours, and a compact JSON list of existing tasks in the system prompt.

### Supported Tool / Function Calls
| Tool | Purpose |
| --- | --- |
| `add_task` | Creates a task with `title`, `durationMinutes`, `priority`, `deadlineIso`, `preferredTime`, `type`, `notes`, and optional `lockTime` (pins the slot so other tasks shift around it). |
| `update_task` | Updates fields on an existing task. |
| `complete_task` | Marks a task as completed. |
| `delete_task` | Deletes a task. |
| `move_task` | Reschedules a task to a new IST date/time. |
| `get_schedule` | Returns the schedule for a requested date. |
| `clear_completed` | Removes all completed tasks. |
| `sync_schedule` | Refreshes and recalculates the schedule against Firebase Firestore. |

### Offline Parser & Smart Voice Handling (`NaturalLanguageTaskParser` + `VoiceActionActivity`)
If Gemini times out or is unavailable, `VoiceActionActivity` automatically falls back to the pure-Kotlin parser. Both Gemini and the offline parser enforce these rules:

- **Short, clean titles:** Strips spoken filler words and command phrasing.
  - *"Today need to buy bread so add to task"* → **`Buy bread`**
- **Time-range locking & smart AM/PM inference:**
  - *"After work I need to visit my friend from 7:30 to 8:30"* → **`Visit my friend`**, `19:30–20:30` (`60m`), `PERSONAL`, **locked/pinned** so flexible tasks adjust around it.
- **Relative anchoring:**
  - *"I want to buy bananas today after work"* → **`Buy bananas`**, anchored after `workEnd` (`19:30`), `20m`, `PERSONAL`.
- **Command classification:** Recognizes **add**, **delete**, **complete**, **reschedule/move**, **clear completed**, and **sync** commands.
- **Smart duration estimation (no blind 30-min default):**
  - Recognizes common activities automatically (e.g., quick text/stretch/medicine → `10m`, call/email/bill → `15m`, grocery/bread/bananas → `20m`, jog/cook/shower → `45m`, gym/visit/clean/study → `60m`, report/slides/research → `90m`).
  - When a task lacks an explicit or estimable duration (e.g., *"Handle bank paperwork today"*), the voice overlay asks **"How long will this take?"** with one-tap duration chips (`15`, `20`, `30`, `45`, `60`, `90`, `120` min) and keeps **Add** disabled until you select an estimate.

---

## 7. Home Screen Widget (`Personal tasks`)

- **What it displays:** A scrollable list of **all incomplete personal tasks** (`type == PERSONAL` and `status != DONE`).
  - **No 1–2 hour limit:** Shows tasks across today, tomorrow, future dates, and unscheduled personal tasks.
  - **Excludes office work tasks:** `type == WORK` tasks never appear on the widget.
- **Sort order:** Scheduled tasks chronologically first (with `Now`, `Earlier`, `Today`, or relative day/time labels), followed by unscheduled personal tasks ordered by priority and duration.
- **Controls:**
  - **Checkbox** on each row → checks the task off immediately (optimistic UI update) and syncs completion to Firebase Firestore.
  - **Row text tap** → opens the **Today** screen.
  - **Header tap** → opens the **Today** screen.
  - **Refresh icon** → syncs latest tasks from Firestore and refreshes the widget.
  - **Mic button (top corner)** → opens `VoiceActionActivity` to speak a task/command with confirmation.
- **Privacy & caching:**
  - Uses `SharedPreferences("offhours_widget_cache")` under key `cached_personal_tasks_json_v2` so the widget renders instantaneously without network lag and automatically drops older snapshots.
  - Clears completely when the user signs out.

---

## 8. Hands-Free Entry Points & Deep Links

- **Deep links (`offhours://`):** `today`, `tasks`, `assistant`, `settings`, `voice`, `summary`.
- **Long-press app icon shortcuts (`shortcuts.xml`):**
  - *Voice add* → opens `VoiceActionActivity`.
  - *Today* → opens today's timeline.
  - *Assistant* → opens the Gemini chat screen.
- **Quick Settings Tile:** `VoiceQuickAddTileService` (*OffHours Voice*).
- **Android App Actions declared in `shortcuts.xml`:**
  - `actions.intent.CREATE_TASK`
  - `actions.intent.CREATE_THING`
  - `actions.intent.GET_THING`
  - `actions.intent.OPEN_APP_FEATURE`
- **Note on "Hey Google" / Gemini system assistant:** Android only routes custom voice App Actions automatically for apps installed from Google Play or tested through the **App Actions Test Tool** in Android Studio. For sideloaded debug APKs, use the home screen widget mic button, long-press shortcut, Quick Settings tile, or Share menu.

---

## 9. Multi-User Cloud Data Model (Firebase Firestore)

Designed so both the Android app and a future website share the exact same schema.

- **Tasks collection:** `/users/{userId}/tasks/{taskId}`
  - Fields: `userId`, `title`, `notes`, `durationMinutes` (`5–480`), `priority` (`1–3`), `deadline` (optional epoch ms), `preferredTime` (optional `HH:mm`), `type` (`personal` | `work`), `status` (`pending` | `scheduled` | `done` | `missed`), `scheduledStart` (optional), `scheduledEnd` (optional), `originalDate` (`YYYY-MM-DD`), `carryOverCount`, `locked`, `createdAt`, `updatedAt`.
- **Settings document:** `/users/{userId}/settings/preferences`
  - Fields: `userId`, `workStart`, `workEnd`, `workDays` (`1=Mon..7=Sun`), `bufferMinutes` (`0–60`), `notificationLeadMinutes` (`0–60`), `autoApplyAssistantActions`, `themeMode` (`system` | `light` | `dark`), `createdAt`, `updatedAt`.
- **Security Rules:** Strict per-user isolation (`request.auth.uid == userId`). No cross-user reads or writes are permitted.

---

## 10. Notifications & Background Automation

- Schedules exact/local reminders `notificationLeadMinutes` before each scheduled task starts.
- Schedules a recurring daily **21:00 IST** alarm to automatically roll over missed tasks and rebuild the next day's plan.
- Re-registers alarms automatically on device boot (`RECEIVE_BOOT_COMPLETED`).
- Cancels all task reminder alarms on sign-out so a previous user's reminders never fire for another user.

---

## 11. Android Permissions

| Permission | Reason |
| --- | --- |
| `INTERNET` | Firebase Auth, Firestore sync, and Gemini via Firebase AI Logic. |
| `POST_NOTIFICATIONS` | Task reminder alerts and daily schedule updates (runtime permission on Android 13+). |
| `SCHEDULE_EXACT_ALARM` | Accurate reminder timing before tasks begin. |
| `RECEIVE_BOOT_COMPLETED` | Restores scheduled alarms after device restart. |
| `RECORD_AUDIO` | Voice capture for the Assistant and voice quick-add overlay (runtime permission). |

---

## 12. Build & Test Commands

Run unit tests (scheduling engine, natural-language parser, widget filter):

```bash
./gradlew :app:testDebugUnitTest
```

Run a specific test class:

```bash
./gradlew :app:testDebugUnitTest --tests com.example.SchedulingEngineTest
./gradlew :app:testDebugUnitTest --tests com.example.NaturalLanguageTaskParserTest
./gradlew :app:testDebugUnitTest --tests com.example.WidgetTaskFilterTest
```

Build a debug APK:

```bash
./gradlew :app:assembleDebug
```
