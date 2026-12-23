<div align="center">

<img src="app/src/main/res/drawable/ic_offhours_mark.png" alt="OffHours Logo" width="96" height="96" />

# OffHours

**Protect your work hours. Reclaim the rest of your day.**

An editorial monochrome Android task & daily schedule planner built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Firestore**, **Google Sign-In**, and **Firebase AI Logic (Gemini)** — engineered around fixed **IST (Asia/Kolkata, UTC+05:30)** work hours.

![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024--37)-141518?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.4.21-141518?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-141518?style=flat-square&logo=jetpackcompose&logoColor=white)
![Backend](https://img.shields.io/badge/Firebase-Firestore%20%7C%20Auth%20%7C%20AI%20Logic-141518?style=flat-square&logo=firebase&logoColor=white)
![Timezone](https://img.shields.io/badge/Timezone-IST%20(UTC%2B05%3A30)-247A53?style=flat-square)
![Themes](https://img.shields.io/badge/Themes-System%20%7C%20Light%20%7C%20Dark-5D626E?style=flat-square)

<br />

[Quick Start](#-quick-start) · [UI Screens](#-ui-screens--wireframe-showcase) · [Architecture](#-architecture--flows) · [Usage Examples](#-interactive-usage-examples) · [Cloud Schema](#-multi-user-firestore-schema) · [Testing](#-build--test-commands)

</div>

---

## Table of Contents

- [Core Concept](#-core-concept)
- [Design System: Editorial Monochrome (Light & Dark)](#-design-system-editorial-monochrome-light--dark)
- [UI Screens & Wireframe Showcase](#-ui-screens--wireframe-showcase)
  - [1. Sign-In Gate (`AuthScreen`)](#1-sign-in-gate-authscreen)
  - [2. Today Timeline (`TodayScreen`)](#2-today-timeline-todayscreen)
  - [3. All Tasks (`TasksScreen`)](#3-all-tasks-tasksscreen)
  - [4. Gemini AI Assistant (`AssistantScreen`)](#4-gemini-ai-assistant-assistantscreen)
  - [5. Settings & Backup (`SettingsScreen`)](#5-settings--backup-settingsscreen)
  - [6. Task Editor Sheet (`TaskEditorSheet`)](#6-task-editor-sheet-taskeditorsheet)
  - [7. Voice Quick-Add Overlay (`VoiceActionActivity`)](#7-voice-quick-add-overlay-voiceactionactivity)
  - [8. Home Screen Widget (`Personal tasks`)](#8-home-screen-widget-personal-tasks)
- [Interactive Usage Examples](#-interactive-usage-examples)
- [Architecture & Flows](#-architecture--flows)
- [Scheduling Engine Rules](#-scheduling-engine-rules)
- [Gemini AI Assistant & Smart Voice Parsing](#-gemini-ai-assistant--smart-voice-parsing)
- [Hands-Free Entry Points & Deep Links](#-hands-free-entry-points--deep-links)
- [Multi-User Firestore Schema & Security Rules](#-multi-user-firestore-schema--security-rules)
- [Notifications & Background Automation](#-notifications--background-automation)
- [Permissions](#-permissions)
- [Project Structure](#-project-structure)
- [Quick Start](#-quick-start)
- [Build & Test Commands](#-build--test-commands)

---

## Core Concept

OffHours separates your workday from your personal life automatically so personal errands never collide with meetings and work tasks never spill into your evenings:

| Rule | Default Behavior | Configurable? |
| :--- | :--- | :--- |
| **Protected Work Hours** | Mon–Fri, **09:30 AM – 07:30 PM IST** (non-editable block) | Yes (start, end, weekdays) |
| **Personal Tasks** | Scheduled strictly **outside** work hours (anytime on weekends/off-days) | Yes |
| **Work Tasks** | Scheduled strictly **inside** work hours on working days | Yes |
| **Task Buffer** | **10 min** breathing room between consecutive tasks | Yes (`0–60 min`) |
| **Auto Carry-Over** | Overdue tasks are marked `MISSED`, increment `carryOverCount`, and roll forward | Automatic on open, refresh, change & **9:00 PM IST** daily alarm |
| **Reminder Lead Time** | Local alarm fires **5 min** before a task starts | Yes (`0–60 min`) |
| **Assistant Mode** | Shows confirmation cards before applying changes | Yes (`autoApplyAssistantActions` toggle) |
| **Theme** | Follows device setting (`System`) | Yes (`System` / `Light` / `Dark`) |

---

## Design System: Editorial Monochrome (Light & Dark)

OffHours pairs high-contrast obsidian and alabaster surfaces with subtle topographic wave artwork (`img_wave_dark.jpg` and `img_wave_light.jpg`), rounded capsule navigation, and crisp typography bundled locally in `res/font/`.

| Token | Light Theme | Dark Theme | Role |
| :--- | :---: | :---: | :--- |
| `background` | `#F7F7F8` | `#0C0D10` | Screen canvas |
| `surface` | `#FFFFFF` | `#14161B` | Cards, sheets, bottom bar |
| `primary` | `#121316` | `#F4F4F6` | Active pills, FAB `+`, primary CTAs |
| `heroSurface` | `#141518` | `#1B1E24` | Featured wave summary card, editor body |
| `inverseCard` | `#141518` | `#F3F3F1` | Next focal timeline task card |
| `workBlock` | `#ECEEF2` | `#161920` | Protected non-editable work hours block |
| `priorityHigh` | `#C9443A` | `#EF6B60` | P1 dot, `NOW` marker, delete swipe |
| `priorityMedium` | `#B87D14` | `#E6B34C` | P2 dot |
| `priorityLow` | `#667085` | `#98A2B3` | P3 dot |
| `doneGreen` | `#247A53` | `#57C28D` | Completed check, complete swipe |
| `warningAmber` | `#A16207` | `#FBBF24` | `Carried over (n)` badge |

**Typography:**
- **Display & UI:** `Plus Jakarta Sans` (`app/src/main/res/font/plus_jakarta_sans.ttf`)
- **Tabular Times, Dates & Badges:** `JetBrains Mono` (`app/src/main/res/font/jetbrains_mono.ttf`)

**Adaptive Layout:**
- **Compact (`< 600.dp`):** Docked `OffHoursBottomBar` with 4 destinations flanking an elevated circular `+` Quick Add button.
- **Medium / Expanded (`>= 600.dp`):** Automatically switches to `OffHoursNavRail` on the side for tablets and foldables.

---

## UI Screens & Wireframe Showcase

Click any expandable panel below to inspect every screen's layout, interactive elements, states, and visual textures.

> **Bundled visual assets:**
> <br/>
> <img src="app/src/main/res/drawable/img_wave_dark.jpg" alt="Dark Wave Card Texture" width="240" />
> <img src="app/src/main/res/drawable/img_wave_light.jpg" alt="Light Wave Card Texture" width="240" />

---

### 1. Sign-In Gate (`AuthScreen`)

> Required before reading or writing any user data in Firestore. Supports silent startup check (`GetGoogleIdOption`) plus an explicit **Sign in with Google** button (`GetSignInWithGoogleOption`).

```text
+------------------------------------------+
|          (● IST · UTC+05:30)             |
|                                          |
|              [ OffHours ]                |
|                OffHours                  |
|         Protect your work hours.         |
|       Reclaim the rest of your day.      |
|                                          |
|  ┌────────────────────────────────────┐  |
|  │ (lock) Work hours stay protected   │  |
|  │        Mon-Fri 9:30 AM-7:30 PM IST │  |
|  └────────────────────────────────────┘  |
|  ┌────────────────────────────────────┐  |
|  │ (clk)  Smart carry-over engine     │  |
|  │        Missed tasks shift forward  │  |
|  └────────────────────────────────────┘  |
|  ┌────────────────────────────────────┐  |
|  │ (ai)   Voice & AI scheduling       │  |
|  │        Speak or chat, confirm 1st  │  |
|  └────────────────────────────────────┘  |
|                                          |
|  [       Sign in with Google          ]  |
|   Synced privately per Google account.   |
+------------------------------------------+
```

<details>
<summary><b>Explore AuthScreen Details & Behavior</b></summary>

- **File:** `app/src/main/java/com/example/ui/screens/AuthScreen.kt`
- **Auth Engine:** `GoogleAuthHelper` using Jetpack `CredentialManager` (strictly one credential option per `GetCredentialRequest` for responsive API 36 bottom sheets).
- **Security:** Strictly per-user isolation — no anonymous or email/password fallbacks exist anywhere in the codebase.
- **Account Switching:** Root UI wraps ViewModels in `key(uid) { ... }` so signing out tears down Firestore listeners, cancels task alarms, and clears the widget cache cleanly.
- **TestTag:** `google_sign_in_button`

</details>

---

### 2. Today Timeline (`TodayScreen`)

> Chronological vertical timeline for the selected IST date with a 7-day capsule switcher, wave-textured metrics bento card, protected Work Hours block, inverted focal task card, live `NOW` marker, and free-gap indicators.

```text
+------------------------------------------+
| December 21, 2026 · IST     [↻]   ( M )  |
| Today                                    |
|                                          |
|  Mon  Tue  Wed  Thu  Fri  Sat  Sun       |
|  (21)  22   23   24   25   26   27       |
|   •                                      |
|                                          |
| ┌~~~~~~~~~~~~~~ Wave Card ~~~~~~~~~~~~~┐ |
| │     3      │     1      │   2h 40m   │ |
| │ Left today │ Completed  │ Free time  │ |
| └~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~┘ |
| ╭──────────────────────────────────────╮ |
| │  ●━━ (NOW · 11:45 AM) ────────────── │ |
| │  ▪  ┌──────────────────────────────┐ │ |
| │  │  │ [briefcase] Work Hours  [🔒] │ │ |
| │  │  │ Protected · 9:30 AM–7:30 PM  │ │ |
| │  │  └──────────────────────────────┘ │ |
| │  ●  ┌══ Inverted Focal Card ═══════┐ │ |
| │  │  │ ● 7:30 PM – 8:30 PM          │ │ |
| │  │  │ Visit my friend         ( )  │ │ |
| │  │  │ [1h] [Personal] [🔒]         │ │ |
| │  │  └══════════════════════════════┘ │ |
| │  ○  ┌──────────────────────────────┐ │ |
| │  │  │ ● 8:40 PM – 9:00 PM          │ │ |
| │  │  │ Buy bread               ( )  │ │ |
| │  │  │ 20m · Personal [Carried (1)] │ │ |
| │  │  └──────────────────────────────┘ │ |
| │  ·  2h 55m free · 9:00 PM–11:55 PM   │ |
| ╰──────────────────────────────────────╯ |
|  [Today]  [Tasks]  ( + )  [AI]  [Prefs]  |
+------------------------------------------+
```

<details>
<summary><b>Explore TodayScreen Details & Interactions</b></summary>

- **File:** `app/src/main/java/com/example/ui/screens/TodayScreen.kt`
- **Week Strip:** Tap any day pill (`Mon`–`Sun`) to preview past, present, or future schedules; the selected day elevates into a tall high-contrast capsule.
- **Summary Card:** Dynamically counts *Left today*, *Completed*, and *Free time* (sum of upcoming free gaps `>= 30 min`).
- **Focal Card:** The next upcoming incomplete task automatically renders in high-contrast inverted colors (`obsidian` on Light theme, `ivory` on Dark theme).
- **Protected Work Block:** Rendered only on active working days (`workDays`) and visually locked.
- **Actions:** Tap `↻` (`recalculate_schedule_button`) to rebuild schedule against Firestore; tap any task card to edit; tap the `48.dp` circular checkbox to complete/reopen; tap avatar (`today_avatar_button`) to jump to Settings.

</details>

---

### 3. All Tasks (`TasksScreen`)

> Searchable, filterable, sortable master list across all dates with haptic swipe-to-complete and swipe-to-delete gestures.

```text
+------------------------------------------+
| ┌~~~~~~~~~~~~ Dark Header ~~~~~~~~~~~~~┐ |
| │ 12 total tasks    [⇅ Sort: Deadline] │ |
| │ All Tasks                            │ |
| │ ┌──────────────────────────────────┐ │ |
| │ │ 🔍 Search tasks or notes…        │ │ |
| │ └──────────────────────────────────┘ │ |
| └~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~┘ |
|  (All) (Scheduled) (Pending) (Done) ...  |
|  (All) (Personal) (Work)                 |
|                                          |
| ┌──────────────────────────────────────┐ |
| │ ● Today · 7:30 PM [🔒]               │ |
| │ Visit my friend                 ( )  │ |
| │ [1h] [Personal]                      │ |
| └──────────────────────────────────────┘ |
|  ← Swipe left: Delete   Swipe right: ✓ → |
| ┌──────────────────────────────────────┐ |
| │ ● Tomorrow · 8:40 PM                 │ |
| │ Buy bread                       ( )  │ |
| │ [20m] [Personal] [Carried (1)]       │ |
| └──────────────────────────────────────┘ |
|  [Today]  [Tasks]  ( + )  [AI]  [Prefs]  |
+------------------------------------------+
```

<details>
<summary><b>Explore TasksScreen Details & Filters</b></summary>

- **File:** `app/src/main/java/com/example/ui/screens/TasksScreen.kt`
- **Search:** Instant case-insensitive filtering over task `title` and `notes`.
- **Status Filters:** `All` · `Scheduled` · `Pending` · `Done` · `Carried / Missed`.
- **Type Filters:** `All` · `Personal` · `Work`.
- **Sort Toggle:** Switches between **Deadline** (incomplete first, then earliest deadline/scheduled time) and **Priority** (`P1 High` → `P2 Medium` → `P3 Low`).
- **Swipe Gestures:** `SwipeToDismissBox` with haptic feedback (`LongPress`):
  - **Swipe Right →** toggles task completed/reopened (forest sage background).
  - **Swipe Left →** deletes task from Firestore and recalculates schedule (signal coral background).

</details>

---

### 4. Gemini AI Assistant (`AssistantScreen`)

> Conversational scheduling assistant powered by **Firebase AI Logic** (`gemini-4-hydrogen` primary, `gemini-3.5-flash-lite` automatic fallback) with voice dictation and interactive confirmation cards.

```text
+------------------------------------------+
| (✦) Assistant                            |
|     Asks before changing your schedule   |
|                                          |
| ┌──────────────────────────────────────┐ |
| │ I'm your OffHours planner. Tell me   │ |
| │ what you need to do, move, or clear. │ |
| └──────────────────────────────────────┘ |
|                                          |
|        ┌───────────────────────────────┐ |
|        │ After work visit my friend    │ |
|        │ from 7:30 to 8:30             │ |
|        └───────────────────────────────┘ |
| ┌──────────────────────────────────────┐ |
| │ Got it! I'll pin that personal visit │ |
| │ for 7:30 PM – 8:30 PM IST.           │ |
| └──────────────────────────────────────┘ |
| ┌──────────────────────────────────────┐ |
| │ Is this the task?                    │ |
| │ Visit my friend                      │ |
| │ Personal · 1h · P2 · 7:30 PM · Pinned│ |
| │ [  Dismiss  ]   [       Add       ]  │ |
| └──────────────────────────────────────┘ |
|                                          |
| (Today need to buy bread…) (Show sched…) |
| [(🎤)] [ Add, move, or ask…     ] [(➤)]  |
|  [Today]  [Tasks]  ( + )  [AI]  [Prefs]  |
+------------------------------------------+
```

<details>
<summary><b>Explore AssistantScreen Details & Tools</b></summary>

- **File:** `app/src/main/java/com/example/ui/screens/AssistantScreen.kt`
- **Voice Dictation:** Uses Android `SpeechRecognizer` with runtime `RECORD_AUDIO` permission handling (`assistant_mic_button`).
- **Quick Suggestions:** Shown automatically on a fresh chat to get started with one tap.
- **Confirmation Cards:** Every proposed mutation displays a card before executing (for `add_task`, explicitly asking **"Is this the task?"**). When **Auto-apply** is enabled in Settings, cards execute immediately and transition to green check status.
- **Error Transparency:** Real timeouts, quota limits, or network errors render inline in an error bubble — never silent mocks.

</details>

---

### 5. Settings & Backup (`SettingsScreen`)

> Grouped monochrome control center for account management, widget pinning, IST work hours, reminders, theming, AI behavior, JSON import/export, and tappable example phrases.

```text
+------------------------------------------+
| Preferences & Sync                       |
| Settings                                 |
|                                          |
| ┌─ Account & Cloud Sync ───────────────┐ |
| │ (M) Mardav                  [Sign Out]│ |
| │     user@example.com                 │ |
| └──────────────────────────────────────┘ |
| ┌─ Hands-Free & Home Widget ───────────┐ |
| │ Pin Personal tasks to home screen.   │ |
| │ [  + Add Widget to Home Screen    ]  │ |
| └──────────────────────────────────────┘ |
| ┌─ Work Hours (IST) ───────────────────┐ |
| │ [ Start: 9:30 AM ] [ End: 7:30 PM ]  │ |
| │ (M) (T) (W) (T) (F) (S) (S)          │ |
| │ Buffer between tasks: 10 min         │ |
| │ ──●─────────  [0m][5m][10m][15m][30m]│ |
| └──────────────────────────────────────┘ |
| ┌─ Notifications ──────────────────────┐ |
| │ 🔔 Reminders enabled         [Allow] │ |
| │ Lead time: 5 min [0m][5m][10m][15m]  │ |
| └──────────────────────────────────────┘ |
| ┌─ Appearance ─────────────────────────┐ |
| │ (  System  |   Light   |    Dark   ) │ |
| └──────────────────────────────────────┘ |
| ┌─ AI Assistant ───────────────────────┐ |
| │ Auto-apply assistant actions    [○─] │ |
| └──────────────────────────────────────┘ |
| ┌─ Backup & Data ──────────────────────┐ |
| │ [  ↓ Export  ]   [   ↑ Import    ]   │ |
| │ [     Clear completed tasks      ]   │ |
| └──────────────────────────────────────┘ |
| ┌─ How to use · Try a phrase ──────────┐ |
| │ ✦ "Today need to buy bread..."       │ |
| └──────────────────────────────────────┘ |
+------------------------------------------+
```

<details>
<summary><b>Explore SettingsScreen Sections</b></summary>

- **File:** `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- **Backup & Data:** Uses Android's zero-permission Storage Access Framework (`CreateDocument` / `OpenDocument`) to export/import `offhours-backup.json` containing both `settings` and `tasks`.
- **Widget Pinning:** Calls `AppWidgetManager.requestPinAppWidget(...)` on Android 8+ with a graceful manual fallback message on older devices/launchers.
- **Buffer Slider + Chips:** Both interactive slider snapping to 5-min increments and one-tap chips (`0m`, `5m`, `10m`, `15m`, `30m`).
- **Tappable Examples:** Tapping any phrase under *How to use* jumps straight to `AssistantScreen` and sends it to Gemini.

</details>

---

### 6. Task Editor Sheet (`TaskEditorSheet`)

> High-contrast modal bottom sheet with a dark rounded editorial container and segmented pill navigation (`Details | Timing | Notes`).

```text
+------------------------------------------+
| New Task                          [🗑][✕] |
| ┌──────────────────────────────────────┐ |
| │ ( Details  |   Timing   |   Notes  ) │ |
| │                                      │ |
| │ ┌─ Task title ─────────────────────┐ │ |
| │ │ Buy bread                        │ │ |
| │ └──────────────────────────────────┘ │ |
| │ Bucket                               │ |
| │ [Personal · Off-Hrs] [Work · 09:30…] │ |
| │ Priority                             │ |
| │ [● High]   [● Medium]   [● Low]      │ |
| │ Duration · 20m                       │ |
| │ [10m][15m][20m][30m][45m][60m][90m]  │ |
| └──────────────────────────────────────┘ |
| 🔔 Notify me (5m prior)     [ Add Task ] |
+------------------------------------------+
```

<details>
<summary><b>Explore TaskEditorSheet Tabs</b></summary>

- **File:** `app/src/main/java/com/example/ui/components/TaskEditorSheet.kt`
- **Details:** Title (`1–200` chars), bucket (`Personal` vs `Work`), priority (`High`, `Medium`, `Low`), scrollable duration presets (`10m` – `120m`).
- **Timing:** Native `DatePickerDialog` for target IST date, `TimePickerDialog` for preferred start time (with Clear button), optional deadline date picker, and **Pin / Lock slot** toggle.
- **Notes:** Multi-line notes input (`0–2000` chars).
- **Footer:** Live reminder preview based on `notificationLeadMinutes` and Save/Add button.

</details>

---

### 7. Voice Quick-Add Overlay (`VoiceActionActivity`)

> Lightweight translucent overlay launched from the home screen widget mic icon, long-press app shortcuts, Share menu (`text/plain`), Quick Settings tile, or Android App Actions.

```text
+------------------------------------------+
|       (dimmed background overlay)        |
|                                          |
| ┌──────────────────────────────────────┐ |
| │ Voice Quick Add                  [✕] │ |
| │ [(🎤)] [ Handle bank paperwork…    ] │ |
| │ ┌──────────────────────────────────┐ │ |
| │ │ Is this the task?                │ │ |
| │ │ Handle bank paperwork            │ │ |
| │ │ Personal                         │ │ |
| │ │ How long will this take?         │ │ |
| │ │ [15m][20m][30m][45m][60m][90m]   │ │ |
| │ └──────────────────────────────────┘ │ |
| │ [  Cancel  ]   [  Add (disabled) ]   │ |
| └──────────────────────────────────────┘ |
+------------------------------------------+
```

<details>
<summary><b>Explore VoiceActionActivity Behavior</b></summary>

- **File:** `app/src/main/java/com/example/voice/VoiceActionActivity.kt`
- **Smart Duration Guard:** When a spoken task lacks an explicit or recognizable duration (like *"Handle bank paperwork today"*), the overlay displays **"How long will this take?"** chips (`15m`–`120m`) and keeps **Add** disabled until you pick one.
- **Instant Parse:** Uses the pure-Kotlin `NaturalLanguageTaskParser` so voice confirmation works instantly even offline.

</details>

---

### 8. Home Screen Widget (`Personal tasks`)

> Scrollable dark obsidian widget showing **all incomplete Personal tasks** (never office Work tasks) across today, tomorrow, future dates, and unscheduled items.

```text
┌────────────────────────────────────┐
│ Personal tasks            [↻] [🎤] │
├────────────────────────────────────┤
│ ( )  Visit my friend               │
│      Today · 7:30 PM · 1h          │
├────────────────────────────────────┤
│ ( )  Buy bread                     │
│      Today · 8:40 PM · 20m         │
├────────────────────────────────────┤
│ ( )  Read book                     │
│      Unscheduled · 45m             │
└────────────────────────────────────┘
```

<details>
<summary><b>Explore Widget Architecture & Privacy</b></summary>

- **Files:** `OffHoursWidgetProvider.kt`, `OffHoursWidgetService.kt`, `WidgetCache.kt`
- **Filter (`WidgetTaskFilter`):** Includes only `type == PERSONAL && status != DONE`. Scheduled tasks appear chronologically first, followed by unscheduled personal tasks ordered by priority and duration.
- **Controls:**
  - **Checkbox** → optimistic immediate removal + syncs completion to Firestore.
  - **Row text / header** → opens `TodayScreen` (`offhours://today`).
  - **Refresh `↻`** → fetches latest tasks from Firestore & updates cache.
  - **Mic `🎤`** → opens `VoiceActionActivity`.
- **Cache Privacy:** Stored in `SharedPreferences("offhours_widget_cache")` under key `cached_personal_tasks_json_v2` and wiped synchronously on sign-out.

</details>

---

## Interactive Usage Examples

<details open>
<summary><b>Natural Language & Voice Parsing Examples</b></summary>

| Spoken / Typed Input | Clean Title | Type | Time Slot (IST) | Duration | Locked? |
| :--- | :--- | :---: | :---: | :---: | :---: |
| `"Today need to buy bread so add to task"` | `Buy bread` | Personal | Auto (outside work) | `20m` *(est.)* | No |
| `"After work I need to visit my friend from 7:30 to 8:30"` | `Visit my friend` | Personal | `19:30 – 20:30` | `60m` | **Yes** |
| `"I want to buy bananas today after work"` | `Buy bananas` | Personal | `19:30+` | `20m` *(est.)* | No |
| `"Urgent client slides for work 90 minutes"` | `Urgent client slides` | Work | Inside `09:30–19:30` | `90m` | No |
| `"Handle bank paperwork today"` | `Handle bank paperwork` | Personal | Auto | *Asks user (`15m–120m`)* | No |
| `"Mark buy bread as done"` | *CompleteTask("Buy bread")* | — | — | — | — |
| `"Move buy bread to tomorrow at 8:00 am"` | *MoveTask("Buy bread", +1d, 08:00)* | — | `08:00` | — | Yes |
| `"Clear all completed tasks"` | *ClearCompleted* | — | — | — | — |

</details>

<details>
<summary><b>Supported Assistant Tool Calls (Structured JSON)</b></summary>

`GeminiAssistantService` forces structured output via `Schema.obj(...)` so every model turn produces a clean `reply` plus zero or more typed tool proposals:

| Tool Name | Purpose | Key Parameters |
| :--- | :--- | :--- |
| `add_task` | Create a new task with optional pinning | `title`, `durationMinutes`, `priority`, `deadlineIso`, `preferredTime`, `type`, `notes`, `lockTime` |
| `update_task` | Edit fields on an existing task | `taskIdOrTitle`, mutable fields |
| `complete_task` | Mark a task as `done` | `taskIdOrTitle` |
| `delete_task` | Permanently delete a task | `taskIdOrTitle` |
| `move_task` | Shift a task to another IST date/time | `taskIdOrTitle`, `deadlineIso`, `preferredTime`, `lockTime` |
| `get_schedule` | Summarize tasks scheduled for a date | `deadlineIso` |
| `clear_completed` | Remove all finished tasks in a batch | *(none)* |
| `sync_schedule` | Recalculate schedule against Firestore | *(none)* |

</details>

---

## Architecture & Flows

Core scheduling, time math, and parsing live in `com.example.core.*` with **zero Android, Compose, or Firebase imports**, keeping them fast and portable across JVM tests and future platforms.

```mermaid
flowchart TB
    subgraph UI["Jetpack Compose UI (Material 3)"]
        AUTH["AuthScreen\n(Google Sign-In)"]
        TODAY["TodayScreen"]
        TASKS["TasksScreen"]
        AI_UI["AssistantScreen"]
        SETTINGS["SettingsScreen"]
        VOICE["VoiceActionActivity"]
        WIDGET["Personal tasks Widget"]
    end

    VM["MainViewModel\n(StateFlow per UID)"]

    subgraph CORE["Pure Kotlin Core (Zero Android Deps)"]
        IST["IstTime (UTC+05:30)"]
        ENGINE["SchedulingEngine"]
        PARSER["NaturalLanguageTaskParser"]
        MODELS["Models & WidgetTaskFilter"]
    end

    subgraph CLOUD["Firebase Cloud & AI"]
        FS[("Firestore\nNamed Database")]
        FBA["Firebase Auth\n(Credential Manager)"]
        GEMINI["Firebase AI Logic\ngemini-4-hydrogen ->\ngemini-3.5-flash-lite"]
    end

    subgraph BG["System Integration"]
        ALARM["TaskNotificationScheduler\n(Reminders + 9 PM IST)"]
        CACHE["WidgetCache\n(SharedPreferences)"]
    end

    AUTH --> FBA
    TODAY & TASKS & AI_UI & SETTINGS --> VM
    VM --> ENGINE & IST & GEMINI
    VM --> FS
    FS --> CACHE --> WIDGET
    FS --> ALARM
    VOICE --> PARSER --> FS
    WIDGET --> VOICE
    WIDGET --> CACHE
```

---

## Scheduling Engine Rules

`SchedulingEngine.buildSchedule(tasks, settings, nowMillis)` runs deterministically across a **14-day lookahead**:

1. **Daily Windows:** Builds protected `WORK` blocks (`workStart`–`workEnd`) on active `workDays`; `PERSONAL` windows occupy the rest of the day (or the entire day on non-working days).
2. **Preserve Fixed Items:** `DONE` tasks and unexpired `locked` tasks stay pinned at their exact timestamps.
3. **Detect Overdue Tasks:** Scheduled tasks whose end time passed without completion become `MISSED`, increment `carryOverCount`, and are rescheduled from `now` forward.
4. **Placement Priority Order:**
   1. Tasks with an explicit `preferredTime` claim their slot first so flexible tasks flow around them.
   2. Earliest `deadline` (tasks without deadlines last).
   3. Highest `priority` (`1` High before `3` Low).
   4. Longest `durationMinutes`.
5. **Slot Fitting & Buffers:** Fits `durationMinutes` with `bufferMinutes` separation from occupied intervals.
6. **Overflow Carry-Over:** Any task pushed beyond its `originalDate` automatically increments `carryOverCount`.

---

## Gemini AI Assistant & Smart Voice Parsing

- **Security:** Routed exclusively through **Firebase AI Logic (`Firebase.ai`)** with **Firebase App Check** (debug token wired via `configureAppCheck(this, intent)` in `MainActivity.onCreate()`, reCAPTCHA Enterprise in release builds). **No client-side API key is stored.**
- **Model Failover:**
  - **Primary:** `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` timeout)
  - **Fallback:** `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s` timeout)
  - Fails over **only** on transient timeouts, HTTP 429/503/504, or quota overload — never on HTTP 400/403 App Check errors or coroutine cancellation.
- **Offline Voice Fallback:** `NaturalLanguageTaskParser` handles filler stripping, smart PM inference (e.g., *"7:30 to 8:30 after work"* → `19:30–20:30`), activity duration heuristics (`10m`–`90m`), and command classification without requiring network access.

---

## Hands-Free Entry Points & Deep Links

| Entry Point | Target / Action | Notes |
| :--- | :--- | :--- |
| `offhours://today` | `MainActivity` → `TodayScreen` | Also mapped from `offhours://summary` |
| `offhours://tasks` | `MainActivity` → `TasksScreen` | Full searchable list |
| `offhours://assistant` | `MainActivity` → `AssistantScreen` | Gemini chat |
| `offhours://settings` | `MainActivity` → `SettingsScreen` | Preferences & backup |
| `offhours://voice` | `VoiceActionActivity` | Voice quick-add overlay |
| **Long-press Shortcuts** | *Voice add*, *Today*, *Assistant* | Defined in `res/xml/shortcuts.xml` |
| **Quick Settings Tile** | *OffHours Voice* | `VoiceQuickAddTileService` |
| **Share Sheet (`SEND`)** | `text/plain` → `VoiceActionActivity` | Share any text directly into a task |
| **App Actions** | `CREATE_TASK`, `CREATE_THING`, `GET_THING`, `OPEN_APP_FEATURE` | Declared in `res/xml/shortcuts.xml` |

> **Note:** Android routes *"Hey Google"* App Actions automatically only for Play Store installs or the **App Actions Test Tool** in Android Studio. On sideloaded debug builds, use the **widget mic button**, **long-press shortcut**, **Quick Settings tile**, or **Share menu**.

---

## Multi-User Firestore Schema & Security Rules

All data lives under per-user isolated paths inside the named database configured via `R.string.firestore_database_id`:

<details>
<summary><b>View <code>/users/{userId}/tasks/{taskId}</code> Schema</b></summary>

| Field | Type | Constraints |
| :--- | :--- | :--- |
| `userId` | `string` | Immutable, must match `request.auth.uid` |
| `title` | `string` | `1–200` chars |
| `notes` | `string` | `0–2000` chars |
| `durationMinutes` | `int` | `5–480` |
| `priority` | `int` | `1–3` (`1`=High, `2`=Medium, `3`=Low) |
| `deadline` | `int?` | Optional epoch ms (`>= 0`) |
| `preferredTime` | `string?` | Optional `HH:mm` (24-hour IST) |
| `type` | `string` | `personal` \| `work` |
| `status` | `string` | `pending` \| `scheduled` \| `done` \| `missed` |
| `scheduledStart` | `int?` | Optional epoch ms |
| `scheduledEnd` | `int?` | Optional epoch ms |
| `originalDate` | `string` | `YYYY-MM-DD` |
| `carryOverCount` | `int` | `0–1000` |
| `locked` | `bool` | Pin slot flag |
| `createdAt` | `timestamp` | `FieldValue.serverTimestamp()`, immutable on update |
| `updatedAt` | `timestamp` | `FieldValue.serverTimestamp()`, `<= request.time` |

</details>

<details>
<summary><b>View <code>/users/{userId}/settings/preferences</code> Schema</b></summary>

| Field | Type | Constraints |
| :--- | :--- | :--- |
| `userId` | `string` | Immutable, must match `request.auth.uid` |
| `workStart` / `workEnd` | `string` | `HH:mm` (24-hour IST) |
| `workDays` | `list<int>` | Up to 7 ISO weekdays (`1=Mon..7=Sun`) |
| `bufferMinutes` | `int` | `0–60` |
| `notificationLeadMinutes` | `int` | `0–60` |
| `autoApplyAssistantActions` | `bool` | Skip confirmation cards when `true` |
| `themeMode` | `string` | `system` \| `light` \| `dark` |
| `createdAt` / `updatedAt` | `timestamp` | `FieldValue.serverTimestamp()`, `createdAt` immutable |

</details>

- **Rules file:** `firestore.rules` (default-deny catch-all, strict ID validation, schema validation on both `create` and `update`, zero cross-user access).
- **Blueprint IR:** `firebase-blueprint.json`
- **Local rules tests:** `firestore.test.js` (paired with `firebase.json` single-database emulator config on port `8085`).

---

## Notifications & Background Automation

- **Per-task reminders:** Scheduled via `AlarmManager` (`setExactAndAllowWhileIdle` with graceful fallback to `setAndAllowWhileIdle` when exact alarms aren't permitted).
- **Daily refresh alarm:** Fires every night at **9:00 PM IST** (`DailyRescheduleReceiver`) to roll over missed tasks and rebuild the next day's plan.
- **Boot recovery:** `BootReceiver` restores reminders and the daily alarm on `BOOT_COMPLETED`.
- **Sign-out safety:** `TaskNotificationScheduler.cancelAllOnSignOut()` cancels every pending alarm on sign-out so previous users' reminders never fire on shared devices.

---

## Permissions

| Permission | Type | Why It's Used |
| :--- | :---: | :--- |
| `INTERNET` | Install-time | Firebase Auth, Firestore sync, and Gemini AI Logic |
| `SCHEDULE_EXACT_ALARM` | Special | Accurate task reminder timing |
| `RECEIVE_BOOT_COMPLETED` | Install-time | Re-register alarms after restart |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Task reminders and daily refresh notifications |
| `RECORD_AUDIO` | Runtime | Voice dictation in Assistant & `VoiceActionActivity` |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                         # App Check init, edge-to-edge, deep links, auth gate, adaptive nav
├── ai/
│   ├── AppCheckInit.kt                     # Debug token (sync commit) & release reCAPTCHA Enterprise
│   └── GeminiAssistantService.kt           # gemini-4-hydrogen + gemini-3.5-flash-lite structured JSON
├── core/                                   # Pure Kotlin (zero Android / Firebase deps)
│   ├── assistant/AssistantModels.kt        # Sealed tool calls, chat & action card models
│   ├── model/Models.kt                     # Task, ScheduleSettings, TimeWindow, WidgetTaskFilter
│   └── scheduling/
│       ├── IstTime.kt                      # Fixed UTC+05:30 calendar/time engine (API 24+)
│       ├── SchedulingEngine.kt             # Deterministic work-hour-protected scheduler
│       └── NaturalLanguageTaskParser.kt    # Offline filler stripper, AM/PM inference, duration estimator
├── data/cloud/
│   ├── FirestoreClientProvider.kt          # Singleton bound to R.string.firestore_database_id
│   ├── FirestoreErrorHandler.kt            # Structured JSON logging & friendly messages
│   ├── FirestoreModels.kt                  # @Keep / @IgnoreExtraProperties DTOs & mappers
│   ├── FirestoreSettingsRepository.kt      # Real-time user preferences sync
│   ├── FirestoreTaskRepository.kt          # Real-time tasks CRUD, batch recalc, JSON backup
│   └── GoogleAuthHelper.kt                 # Credential Manager Google Sign-In & NonCancellable sign-out
├── notifications/
│   ├── TaskNotificationScheduler.kt        # AlarmManager reminders & daily 9:00 PM IST refresh
│   └── Receivers.kt                        # Reminder, daily reschedule & boot receivers
├── widget/
│   ├── OffHoursWidgetProvider.kt           # AppWidgetProvider (refresh, check-off, mic launch)
│   ├── OffHoursWidgetService.kt            # RemoteViewsService for scrollable list
│   └── WidgetCache.kt                      # SharedPreferences v2 personal task cache
├── voice/
│   ├── VoiceActionActivity.kt              # Translucent voice quick-add overlay
│   └── VoiceQuickAddTileService.kt         # Quick Settings tile
└── ui/
    ├── theme/                              # Color.kt, Type.kt (bundled TTF), Theme.kt (Light/Dark)
    ├── viewmodel/MainViewModel.kt          # Per-UID StateFlow management & tool execution
    ├── components/                         # SharedComponents.kt, TaskEditorSheet.kt
    └── screens/                            # Auth, Today, Tasks, Assistant, Settings
```

---

## Quick Start

<details open>
<summary><b>Setup Checklist</b></summary>

- [x] Clone or open the project in Android Studio (`minSdk = 24`, `compileSdk = 37`, `applicationId = com.aistudio.offhours.nqvztm`).
- [x] Verify `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are provisioned for your Firebase project (with **Firestore**, **Google Sign-In**, **App Check**, and **Firebase AI Logic** enabled).
- [x] Confirm your debug keystore SHA-1 / SHA-256 fingerprints are registered in Firebase for Google Sign-In.
- [x] Deploy `firestore.rules` to the named Firestore database.
- [x] Build and run on a device or emulator — no client-side `GEMINI_API_KEY` is needed because Gemini is secured via Firebase AI Logic & App Check.

</details>

---

## Build & Test Commands

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run all OffHours unit tests
./gradlew :app:testDebugUnitTest \
  --tests com.example.SchedulingEngineTest \
  --tests com.example.NaturalLanguageTaskParserTest \
  --tests com.example.WidgetTaskFilterTest

# Run Firestore security rules tests (requires local Node.js & Firebase CLI)
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

---

<div align="center">

<sub>Built with Kotlin · Jetpack Compose · Material Design 3 · Firebase Firestore · Firebase AI Logic</sub>

</div>
