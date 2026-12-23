<div align="center">

<img src="docs/assets/hero-banner.svg" alt="OffHours — Protect your work hours, reclaim your off-hours" width="100%" />

<p>
  <a href="#ui-showcase"><img src="https://img.shields.io/badge/Platform-Android%20%28API%2024%E2%80%9337%29-121316?style=for-the-badge&logo=android&logoColor=57C28D" alt="Platform Android" /></a>
  <a href="#tech-stack"><img src="https://img.shields.io/badge/Kotlin-2.4.21-1B1E24?style=for-the-badge&logo=kotlin&logoColor=F4F4F6" alt="Kotlin" /></a>
  <a href="#ui-showcase"><img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-14161B?style=for-the-badge&logo=jetpackcompose&logoColor=93C5FD" alt="Jetpack Compose" /></a>
  <a href="#cloud-sync--architecture"><img src="https://img.shields.io/badge/Firebase-Firestore%20%2B%20AI%20Logic-1D2027?style=for-the-badge&logo=firebase&logoColor=FBBF24" alt="Firebase" /></a>
  <a href="#ist-scheduling-engine"><img src="https://img.shields.io/badge/Timezone-IST%20%28UTC%2B05%3A30%29-15211C?style=for-the-badge&logoColor=57C28D" alt="IST UTC+05:30" /></a>
</p>

<p>
  <strong>An editorial monochrome Android task planner built for Indian Standard Time (IST).</strong><br/>
  Separates protected work blocks from personal off-hours, auto-slots flexible tasks with 10-minute buffers,<br/>
  and pairs a Gemini AI assistant with an instant on-device natural-language parser.
</p>

<p>
  <a href="#features">Features</a> &bull;
  <a href="#design-system">Design System</a> &bull;
  <a href="#ui-showcase">UI Showcase</a> &bull;
  <a href="#ist-scheduling-engine">Scheduling Engine</a> &bull;
  <a href="#voice--ai-pipeline">Voice &amp; AI</a> &bull;
  <a href="#hands-free-entry-points">Deep Links</a> &bull;
  <a href="#getting-started">Getting Started</a>
</p>

</div>

---

## Features

| Capability | What OffHours Does |
| :--- | :--- |
| **Protected Work Hours** | Locks your configured work window (e.g., `09:30 AM – 07:30 PM IST`) strictly for `WORK` tasks while automatically routing `PERSONAL` tasks to morning/evening off-hours. |
| **Deterministic IST Engine** | Pure-Kotlin scheduler (`SchedulingEngine`) that pins fixed-time events first, inserts `+10m` breathing gaps between tasks, prioritizes overdue roll-forwards, and recalculates on every change. |
| **Dual-Path AI & Voice** | Speaks naturally to **Gemini** (`Firebase.ai` with structured JSON tool calls) and falls back seamlessly to an instant offline regex/time parser (`NaturalLanguageTaskParser`). |
| **Human-in-the-Loop Safety** | AI proposals always surface a tactile **Confirmation Card** (*"Is this the task?"*) so nothing touches your calendar until you approve or edit it. |
| **Editorial Light & Dark UI** | High-contrast monochrome Material 3 palette inspired by calm print typography, bundled with **Plus Jakarta Sans** and **JetBrains Mono** `.ttf` fonts. |
| **Live Cloud Sync & Auth** | Real-time Firestore snapshot sync across devices behind **Google Sign-In (Credential Manager)**, owner-scoped security rules, and **Firebase App Check**. |
| **Personal Home Widget** | Scrollable `Personal tasks` app widget backed by `SharedPreferences` cache so errands stay visible without leaking work noise onto your home screen. |
| **Hands-Free Android Surface** | Quick Settings tile, floating voice overlay (`VoiceActionActivity`), Share Sheet `text/plain` capture, dynamic App Shortcuts, App Actions, and `offhours://` deep links. |
| **Exact Alarms & Digest** | `AlarmManager` task reminders plus a daily **21:00 IST** reschedule/summary trigger restored automatically after reboot via `BootReceiver`. |

---

## Design System

<img src="docs/assets/theme-preview.svg" alt="OffHours Light and Dark Editorial Monochrome Theme Tokens and Typography" width="100%" />

<details>
<summary><strong>Explore exact color tokens &amp; bundled typography (Light &amp; Dark)</strong></summary>

<br/>

| Token | Light Mode | Dark Mode | Usage |
| :--- | :---: | :---: | :--- |
| `background` | `#F7F7F8` | `#0C0D10` | Primary screen canvas |
| `surface` | `#FFFFFF` | `#14161B` | Standard task cards & sheets |
| `surfaceVariant` | `#EEEEF1` | `#1D2027` | Pills, segmented controls & inputs |
| `primary` | `#121316` | `#F4F4F6` | Ink headlines, active tabs & CTAs |
| `heroSurface` | `#141518` | `#1B1E24` | Wave summary bento header card |
| `inverseCard` | `#121316` | `#F3F3F1` | Focal active task & confirmation card |
| `workBlock` / `border` | `#ECEEF2` / `#D5D9E1` | `#161920` / `#282D38` | Locked work hours timeline frame |
| `priorityHigh` | `#C9443A` | `#EF6B60` | Urgent indicator & live `NOW` line |
| `priorityMedium` | `#B87D14` | `#E6B34C` | Balanced priority badge |
| `priorityLow` | `#667085` | `#98A2B3` | Calm low-priority metadata |
| `doneGreen` | `#247A53` | `#57C28D` | Completion states & off-hours accent |
| `warningAmber` | `#A16207` | `#FBBF24` | Overdue `Carried (N)` roll-forward badge |

- **Display / Body:** `Plus Jakarta Sans` (`app/src/main/res/font/plus_jakarta_sans.ttf`)
- **Timestamps / Durations / Badges:** `JetBrains Mono` (`app/src/main/res/font/jetbrains_mono.ttf`)
- **Decorative Textures:** `img_wave_light.jpg` and `img_wave_dark.jpg` subtly layered inside bento cards.

</details>

---

## UI Showcase

### Core App Flow
<img src="docs/assets/screens-core.svg" alt="OffHours Core Screens — AuthScreen, TodayScreen, TasksScreen, AssistantScreen" width="100%" />

### Companion Surfaces
<img src="docs/assets/screens-companion.svg" alt="OffHours Companion Surfaces — TaskEditorSheet, SettingsScreen, VoiceActionActivity, Personal Tasks Widget" width="100%" />

<details>
<summary><strong>Interactive screen-by-screen walkthrough (all 8 surfaces)</strong></summary>

<br/>

1. **`AuthScreen` (`ui/screens/AuthScreen.kt`)**
   - Calm dark editorial welcome screen with Google Sign-In powered by Jetpack `CredentialManager` (`GetSignInWithGoogleOption`).
   - Zero anonymous auth — Firestore reads and writes are strictly gated behind an authenticated Google account.
2. **`TodayScreen` (`ui/screens/TodayScreen.kt`)**
   - Horizontal **capsule date strip** highlighting the active IST day.
   - Flowing **wave summary bento** showing work vs. personal balance and completion progress.
   - Vertical timeline featuring the **locked Work Hours block**, inverted high-contrast **focal task card**, blinking **`NOW`** indicator, **`Carried (N)`** amber badges for overdue tasks, and a centered **`+` FAB**.
3. **`TasksScreen` (`ui/screens/TasksScreen.kt`)**
   - Filterable master list (`All`, `Personal`, `Work`, `Done`, `Missed`) with search and category pills.
   - **Swipe gestures** to mark complete or delete/reschedule with Snackbar feedback and `48dp` minimum accessible touch targets.
4. **`AssistantScreen` (`ui/screens/AssistantScreen.kt`)**
   - Conversational planner with animated thinking indicator and direct microphone button (`RecognizerIntent`).
   - Renders Gemini's structured proposals as interactive **Confirmation Cards** (`Edit` / `Confirm`) before executing any mutation.
5. **`TaskEditorSheet` (`ui/components/TaskEditorSheet.kt`)**
   - Material 3 modal bottom sheet with segmented **Personal / Work** toggle, priority chips (`High`, `Medium`, `Low`), duration presets, optional IST date/time picker, **Pin Fixed Time** lock toggle, and notes.
6. **`SettingsScreen` (`ui/screens/SettingsScreen.kt`)**
   - Configures work-day start/end times in IST, working weekdays, theme mode (`System` / `Light` / `Dark`), notification & exact-alarm permissions, manual schedule re-sync, and account sign-out.
7. **`VoiceActionActivity` (`voice/VoiceActionActivity.kt`)**
   - Excluded-from-recents floating capture overlay triggered from the Quick Settings tile, launcher shortcut, App Actions, or Android Share Sheet (`text/plain`).
   - Shows live extracted smart chips (category, duration, pinned time, priority) before saving straight to Firestore.
8. **`Personal tasks` Home Widget (`widget/OffHoursWidgetProvider.kt`)**
   - Scrollable `RemoteViewsService` list reading from `SharedPreferences("offhours_widget_cache")` (`cached_personal_tasks_json_v2`).
   - Intentionally displays **only `PERSONAL` tasks** with quick-check completion and manual refresh button.

</details>

---

## IST Scheduling Engine

<img src="docs/assets/scheduling-flow.svg" alt="OffHours Animated Deterministic IST Scheduling Flow" width="100%" />

### Scheduling Rules (executed in strict order)

1. **Lock Protected Work Block** — Reserves your configured `workStart`–`workEnd` window on working days exclusively for `WORK` tasks. Non-working days open the entire `06:00 AM – 11:55 PM IST` canvas to all tasks.
2. **Pin Fixed-Time Events** — Tasks with `lockTime = true` (e.g., *"Visit my friend from 7:30 to 8:30"*) claim their exact IST interval first.
3. **Prioritize Carried-Over Tasks** — Unfinished past tasks marked `MISSED` roll forward into today's earliest compatible open window and increment their `carryOverCount` (`Carried (N)` badge).
4. **Sort Flexible Queue** — Remaining tasks order deterministically by `Priority` (`HIGH` → `MEDIUM` → `LOW`), deadline proximity, and creation order.
5. **Enforce `+10m` Breathing Buffer** — Every automatically placed task keeps a 10-minute buffer from neighboring blocks so the day stays realistic and calm.

### Task Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING : Captured (manual / voice / AI / share)
    PENDING --> SCHEDULED : SchedulingEngine slots inside IST window
    SCHEDULED --> SCHEDULED : Rescheduled (pin / edit / 21:00 IST refresh)
    SCHEDULED --> DONE : Checked off (app / swipe / widget / AI)
    PENDING --> DONE : Completed immediately
    SCHEDULED --> MISSED : Past IST end-time without completion
    MISSED --> SCHEDULED : Carried over to next day (carryOverCount + 1)
    MISSED --> DONE : Completed late
    DONE --> [*] : Cleared via ClearCompleted
```

---

## Voice & AI Pipeline

<img src="docs/assets/voice-ai-pipeline.svg" alt="OffHours Dual-Path Voice and AI Assistant Pipeline" width="100%" />

### Natural-Language Examples

| Spoken / Typed Input | Cleaned Title | Type | Time / Lock | Duration | Priority |
| :--- | :--- | :---: | :---: | :---: | :---: |
| *"Today need to buy bread so add to task"* | `Buy bread` | `PERSONAL` | Off-hours flexible | `20m` (est.) | `MEDIUM` |
| *"After work visit my friend from 7:30 to 8:30"* | `Visit my friend` | `PERSONAL` | `19:30–20:30` (**Pinned**) | `60m` | `MEDIUM` |
| *"Urgent finish quarterly report 1 hour"* | `Finish quarterly report` | `WORK` | Work-block flexible | `60m` | `HIGH` |
| *"Tomorrow morning 7am stretch for 20 mins"* | `Stretch` | `PERSONAL` | Tomorrow `07:00` (**Pinned**) | `20m` | `MEDIUM` |

<details>
<summary><strong>Gemini Structured JSON &amp; 8 Allowed Tool Actions</strong></summary>

<br/>

`GeminiAssistantService` configures `Firebase.ai.generativeModel(...)` with `responseMimeType = "application/json"` and a strict `Schema.obj(...)` contract:

- **Primary Model:** `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` timeout)
- **Fallback Model:** `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s` timeout)
- **Offline Fallback:** Automatically invokes `NaturalLanguageTaskParser` on timeout, quota exhaustion, transient HTTP `429/503/504`, or network loss.

| Tool Enum | Purpose | Key Parameters |
| :--- | :--- | :--- |
| `add_task` | Create a cleaned task proposal | `title`, `type`, `durationMinutes`, `priority`, `deadlineIso`, `preferredTime`, `lockTime`, `notes` |
| `update_task` | Edit fields on an existing task | `taskIdOrTitle`, plus any updated fields |
| `complete_task` | Mark a task `DONE` | `taskIdOrTitle` |
| `delete_task` | Remove a task | `taskIdOrTitle` |
| `move_task` | Move to another date or time slot | `taskIdOrTitle`, `deadlineIso`, `preferredTime`, `lockTime` |
| `get_schedule` | Summarize the plan for an IST date | `deadlineIso` |
| `clear_completed` | Remove all completed tasks | — |
| `sync_schedule` | Re-run `SchedulingEngine` & persist diffs | — |

</details>

---

## Cloud Sync & Architecture

```mermaid
sequenceDiagram
    autonumber
    participant U as User / Compose UI
    participant CM as Credential Manager
    participant Auth as Firebase Auth
    participant VM as MainViewModel
    participant DB as Firestore (Named DB)
    participant Eng as SchedulingEngine
    participant Sys as WidgetCache & AlarmManager

    U->>CM: Tap "Sign in with Google"
    CM-->>Auth: Google ID Token
    Auth-->>VM: Authenticated FirebaseUser (uid)
    VM->>DB: Subscribe snapshot listeners (/users/{uid}/tasks & settings)
    DB-->>VM: Real-time Task & ScheduleSettings stream
    U->>VM: Approve Confirmation Card / Add / Edit Task
    VM->>Eng: Recompute deterministic IST slots (+10m gap)
    Eng-->>VM: Updated task schedule
    VM->>DB: Batch write owner-scoped task documents
    VM->>Sys: Update personal-only WidgetCache + exact alarms (21:00 IST digest)
    Sys-->>U: Home Widget & Reminders refreshed
```

<details>
<summary><strong>Firestore schema &amp; security model</strong></summary>

<br/>

OffHours connects to the project's **named Firestore database** configured via `R.string.firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` (no database IDs or API keys are hardcoded in source).

```text
/users/{userId}/tasks/{taskId}
  ├── id: string
  ├── title: string
  ├── type: "PERSONAL" | "WORK"
  ├── status: "PENDING" | "SCHEDULED" | "DONE" | "MISSED"
  ├── priority: 1 (HIGH) | 2 (MEDIUM) | 3 (LOW)
  ├── durationMinutes: number (5..480)
  ├── deadlineIso: string? (YYYY-MM-DD in IST)
  ├── preferredTime: string? (HH:mm in IST)
  ├── scheduledStartMillis: number?
  ├── scheduledEndMillis: number?
  ├── lockTime: boolean
  ├── carryOverCount: number
  ├── notes: string?
  └── updatedAtMillis: number

/users/{userId}/settings/preferences
  ├── workStartMinutes: number (e.g. 570 -> 09:30)
  ├── workEndMinutes: number (e.g. 1170 -> 19:30)
  ├── workingDays: list<int> (ISO weekday numbers)
  ├── themeMode: "SYSTEM" | "LIGHT" | "DARK"
  └── notificationsEnabled: boolean
```

- **Zero-trust rules (`firestore.rules`):** Every read/write verifies `request.auth != null && request.auth.uid == userId`.
- **App Check (`AppCheckInit.kt`):** Uses Debug provider in debug builds and reCAPTCHA Enterprise in release builds.

</details>

---

## Hands-Free Entry Points

| Entry Point | Target / URI | Behavior |
| :--- | :--- | :--- |
| **Deep Link — Today / Digest** | `offhours://today` or `offhours://summary` | Opens `TodayScreen` timeline |
| **Deep Link — Tasks** | `offhours://tasks` | Opens master `TasksScreen` |
| **Deep Link — Assistant** | `offhours://assistant` | Opens Gemini `AssistantScreen` |
| **Deep Link — Settings** | `offhours://settings` | Opens `SettingsScreen` |
| **Deep Link — Voice Overlay** | `offhours://voice` | Launches floating `VoiceActionActivity` |
| **Launcher Shortcuts** | `voice_add`, `open_today`, `open_assistant` | Long-press app icon (`res/xml/shortcuts.xml`) |
| **Quick Settings Tile** | `VoiceQuickAddTileService` | Swipe down shade → tap **OffHours Voice** |
| **Android Share Sheet** | `ACTION_SEND` (`text/plain`) | Shares highlighted text into `VoiceActionActivity` |
| **App Actions** | `CREATE_TASK`, `CREATE_THING`, `GET_THING`, `OPEN_APP_FEATURE` | Voice assistant integration (`shortcuts.xml`) |

<details>
<summary><strong>Test deep links via ADB</strong></summary>

```bash
adb shell am start -a android.intent.action.VIEW -d "offhours://today" com.aistudio.offhours.nqvztm
adb shell am start -a android.intent.action.VIEW -d "offhours://voice" com.aistudio.offhours.nqvztm
adb shell am start -a android.intent.action.SEND -t "text/plain" \
  --es android.intent.extra.TEXT "Buy milk at 8pm" com.aistudio.offhours.nqvztm
```

</details>

---

## Permissions & Project Structure

<details>
<summary><strong>Declared Android permissions (least-privilege)</strong></summary>

| Permission | Type | Purpose |
| :--- | :---: | :--- |
| `INTERNET` | Install-time | Firebase Auth, Firestore sync & Firebase AI Logic |
| `RECEIVE_BOOT_COMPLETED` | Install-time | Restores exact reminders & `21:00 IST` digest after reboot |
| `SCHEDULE_EXACT_ALARM` | Special | Precision task reminder & daily refresh alarms |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Task alerts and daily evening summary notifications |
| `RECORD_AUDIO` | Runtime | Optional hands-free voice capture inside Assistant & Overlay |

</details>

<details>
<summary><strong>Repository &amp; package layout</strong></summary>

```text
OffHours/
├── docs/assets/                        # Animated README SVG diagrams & UI showcases
├── firebase-blueprint.json             # Firestore schema blueprint
├── firestore.rules                     # Owner-scoped security rules
├── firestore.test.js                   # Security rule unit tests
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml         # Activities, receivers, widget, QS tile, deep links
    │   ├── res/
    │   │   ├── font/                   # plus_jakarta_sans.ttf, jetbrains_mono.ttf
    │   │   ├── drawable/               # img_wave_dark.jpg, img_wave_light.jpg, widget XMLs
    │   │   └── xml/                    # shortcuts.xml, widget_offhours_info.xml
    │   └── java/com/example/
    │       ├── MainActivity.kt         # Edge-to-edge host & offhours:// deep-link router
    │       ├── ai/                     # AppCheckInit, GeminiAssistantService
    │       ├── core/
    │       │   ├── assistant/          # AssistantModels (tool calls & outcomes)
    │       │   ├── model/              # Task, TaskType, TaskStatus, ScheduleSettings
    │       │   └── scheduling/         # IstTime, SchedulingEngine, NaturalLanguageTaskParser
    │       ├── data/cloud/             # FirestoreClientProvider, Repositories, GoogleAuthHelper
    │       ├── notifications/          # TaskNotificationScheduler, Receivers (Reminder/Daily/Boot)
    │       ├── ui/
    │       │   ├── components/         # SharedComponents, TaskEditorSheet
    │       │   ├── screens/            # Auth, Today, Tasks, Assistant, Settings
    │       │   ├── theme/              # Color.kt, Type.kt, Theme.kt
    │       │   └── viewmodel/          # MainViewModel
    │       ├── voice/                  # VoiceActionActivity, VoiceQuickAddTileService
    │       └── widget/                 # OffHoursWidgetProvider, Service, WidgetCache
    └── test/java/com/example/
        ├── SchedulingEngineTest.kt     # Pure-Kotlin IST slotting & carry-over tests
        ├── NaturalLanguageTaskParserTest.kt
        └── WidgetTaskFilterTest.kt     # Personal-only widget filtering tests
```

</details>

---

## Tech Stack

- **Language & Build:** Kotlin `2.4.21`, AGP `9.1.1`, Gradle Kotlin DSL (`minSdk 24` / `targetSdk 37`)
- **UI & Design:** Jetpack Compose (BOM `2026.06.01`), Material 3, Edge-to-Edge `WindowInsets`, bundled Google Fonts
- **Backend & AI:** Firebase BOM `35.1.0` — Authentication, Cloud Firestore (named database), Firebase AI Logic (`Firebase.ai`), App Check
- **Identity:** Jetpack `CredentialManager` `1.5.0` + `GoogleId` `1.1.1`
- **Persistence:** Cloud Firestore as the single source of truth + lightweight `SharedPreferences` cache strictly for the `Personal tasks` home widget
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric (`SchedulingEngineTest`, `NaturalLanguageTaskParserTest`, `WidgetTaskFilterTest`)

---

## Getting Started

- [ ] Clone or open the project in Android Studio (JDK 17+).
- [ ] Ensure your Firebase config files (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) point to your Firebase project with **Firestore**, **Authentication (Google Sign-In)**, **App Check**, and **AI Logic** enabled.
- [ ] Register your debug keystore SHA-1 in Firebase Console so Credential Manager Google Sign-In succeeds.
- [ ] Deploy Firestore security rules from `/firestore.rules`.
- [ ] Build and run the unit test suite:

```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Run pure-Kotlin scheduler, NLP parser & widget filter tests
./gradlew :app:testDebugUnitTest \
  --tests com.example.SchedulingEngineTest \
  --tests com.example.NaturalLanguageTaskParserTest \
  --tests com.example.WidgetTaskFilterTest
```

---

<div align="center">
  <sub><strong>OffHours</strong> &middot; <code>com.aistudio.offhours.nqvztm</code> &middot; Built with calm contrast for IST days.</sub>
</div>
