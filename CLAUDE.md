# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Alarmzy is a standalone Android alarm app whose differentiating feature is **alarm grouping**: users create named groups (Work, Gym, etc.) and a master toggle on each group enables/disables all member alarms at once — cascading the schedule/cancel down to every alarm in the group. Google Clock lacks this; Samsung's clock has it but is device-locked.

One module, `:app` (package `dev.redfox.alarmzy`, min SDK 31 / target/compile SDK 36). The design system is Bedrock (`dev.redfox:bedrock`, github.com/Redfox-OSS/bedrock), from its Maven repository at `https://redfox-oss.github.io/bedrock/maven`. Alarmzy was rebuilt on Bedrock from an earlier Obsidian version (2.x). From 3.0.0 this app uses that version's id (`dev.redfox.alarmzy`) and upload key, so it updates existing Play installs in place: keep the Room schema, DataStore keys and saved enum names readable (`AccentColor.fromName` / `DarkVariant.fromName` map the 2.x names).

Alarmzy is free and open source (GPL-3.0): every feature is available to everyone. There is no billing, Pro tier or paywall — don't add feature gates.

## Commands

```bash
./gradlew assembleDebug          # build debug APK
./gradlew installDebug           # build + install on connected device/emulator
./gradlew test                   # JVM unit tests (src/test)
./gradlew connectedAndroidTest   # instrumented tests (needs a device/emulator)
./gradlew lint                   # Android lint
./gradlew testDebugUnitTest --tests "dev.redfox.alarmzy.ExampleUnitTest.addition_isCorrect"  # single test
```

Requires JDK 17+. Dependencies are managed via the version catalog in `gradle/libs.versions.toml` — add libraries there, not with hardcoded versions in `app/build.gradle.kts`. KSP (not kapt) powers Room and Hilt code generation.

Release signing: when the gitignored `keystore.properties` (project root) exists, `release` is signed with the Play **upload key** (`~/Documents/Alarmzy Signing/alarmzy-upload.jks`); without it, it falls back to the debug key so sideload APKs still build. Release builds run **R8** (`isMinifyEnabled` + `isShrinkResources`; APK ~51 MB → ~4 MB) — add keep rules to `app/proguard-rules.pro` if a release-only crash appears (reflection/`valueOf` on renamed classes). `./gradlew assembleRelease -PdebugSigned` builds the shrunk release signed with the debug key so it installs over a debug build for testing. Play uploads use `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`.

## Architecture

Clean-architecture-ish layering under `app/src/main/java/dev/redfox/alarmzy/`:

- **`domain/`** — pure Kotlin models (`Alarm`, `AlarmGroup`, `RepeatMode`, `ThemeMode`, `AccentColor`) and repository interfaces. No Android/Room imports.
- **`data/`** — Room `local/` (entities, DAOs, `AlarmzyDatabase`, `Converters`, `GroupWithAlarms` relation) and `repository/` implementations that map entities ↔ domain models.
- **`presentation/`** — one package per screen (`alarms`, `groups`, `alarmedit`, `groupedit`, `settings`, `ringtone`) plus `navigation/`.
- **`alarm/`** — the scheduling/playback engine (see below).
- **`di/`** — Hilt modules (`DatabaseModule`, `RepositoryModule`, `AlarmModule`, `DataStoreModule`), all `@InstallIn(SingletonComponent)`.

### Presentation pattern (hybrid MVVM + MVI — follow this consistently)

Every screen has four files: `XUiState` (immutable data class), `XIntent` (sealed interface of user actions), `XViewModel`, `XScreen`.

- ViewModel exposes a single `val uiState: StateFlow<XUiState>` and a `fun onIntent(intent: XIntent)` that `when`-dispatches. There is no per-action public method.
- State is built by `combine`-ing repository `Flow`s (and any local `MutableStateFlow` such as selection state) inside an `init` block and collecting into `_uiState`. See `AlarmsViewModel` for the canonical example (selection mode is a private `MutableStateFlow` merged into UI state).
- Screens are stateless: they take `uiState` + `onIntent` and render. Navigation is done by the caller in `AlarmzyNavHost`, not the ViewModel.
- **Side effects** (navigate-back after save/delete, return a picked ringtone) use a separate `Channel`/`Flow` `sideEffect` on the ViewModel, collected in the NavHost via `LaunchedEffect` (`AlarmEditSideEffect`, `GroupEditSideEffect`, `RingtonePickerSideEffect`). Cross-screen results (ringtone picker → caller) are passed via `savedStateHandle` on the back-stack entry.

Navigation lives entirely in `presentation/navigation/AlarmzyNavHost.kt` + `Screen.kt` (routes). `MainActivity` hosts the `NavHost` in a `Box` with a floating frosted-glass pill nav (`BottomNavBar`) overlaid at the bottom, shown only on the five `BottomNavScreen` tabs (Alarms, Timer, Stopwatch, Groups, Settings). Tab screens pad their scrolling content by `floatingNavClearance()`. Theme (accent + dark variant) is driven reactively from `SettingsViewModel` at the `MainActivity` level.

### Design system (Bedrock)

The look comes from **Bedrock**, a separate open-source Compose library (github.com/Redfox-OSS/bedrock). It comes from the Maven repository at `https://redfox-oss.github.io/bedrock/maven` (version in `gradle/libs.versions.toml`); a new Bedrock release means bumping `bedrock` there. To change Bedrock and this app together, clone Bedrock next to this repository (`../Bedrock`) and build with `-PlocalBedrock`: `settings.gradle.kts` then uses the local source in place of `dev.redfox:bedrock`. Change Bedrock in its own repository, not here. Its `docs/GUIDE.md` is the full spec and its catalog app shows every token, component and motion. `docs/BEDROCK_MIGRATION.md` here maps every Obsidian API this app used to its Bedrock replacement.

- **Always dark.** `ui/theme/Theme.kt`'s `AlarmzyTheme(accentColor, darkVariant)` maps the persisted `AccentColor` (Ember, Tide, Moss, Rose, Iris, Sand) / `DarkVariant` (Basalt, Slate, Pitch) onto `BedrockTheme(BedrockAccent, BedrockNeutrals)`; a new option needs an entry in both.
- Read tokens via `BedrockTheme.colors` / `BedrockTheme.typography`, **not** `MaterialTheme`. Numbers use the tabular `numeral` / `figureLarge` / `figure`. Shapes and spacing: `BrShapes` (nested corners via `BrShapes.concentric`), `BrSpacing` (`Gutter` 20 at every page edge, `Section` 40 between sections).
- **No glows**: colour lives inside surfaces (accent containers, at most one `AuraCard` / `Modifier.aura` hero per screen). The only shadow is `floatShadow`, for floating things.
- **Nothing overshoots**: springs are `BrMotion.quick/settle/glide` (all critically damped); timed motion uses `BrMotion.Calm` and `BrDurations`. Never add a bouncy spec.
- **Sentence case** for all UI text; no uppercase labels.
- Prefer Bedrock components (`BrCard`, `ListGroup`/`ListRow`, `BrSwitch`, `BrCheckbox`, `BrChip`, `BrDayChip`, `SegmentedControl`, `BrButton`, `BrIconButton`, `BrFab`, `BrMenu`, `BrDialog`, `BrSheet`, `BrTextField`, `BrSlider`…) over stock M3. `BrDialog`/`BrSheet` open in their own window; keep them composed and drive `visible` so exits play.
- **Pages**: a `BrLargeTitle` as the first item of the scrolling content, padded by `topBarClearance()`, with a `BrTopBar` overlay (back, actions) whose glass fades in via `rememberTopBarCollapse(listState | scrollState)`.
- **Glass**: one `HazeState` via `LocalHazeState`; scrolling content gets `Modifier.glassSource()`; bars and floating controls use `Modifier.glass(shape)` as *siblings*. Glass inside scrolling content goes on a `GlassBackdrop`.
- Tactile clicks use `Modifier.pressable { }` (no ripple).
- **Motion**: `revealOnEnter(index)` / `RevealColumn`, `RollingNumber` / `SwapText`, `BrTransitions.expandIn/collapseOut/revealStart/concealStart/swap`, and `BrTransitions.push/pop/tab` for navigation (`AlarmzyNavHost`). Every nav destination is wrapped in a `RevealScope` by the `screen(...)` helper; entrances replay on arrival but not when popping back (`RevealPolicy`). Keep per-frame work in `graphicsLayer`/layout lambdas.
- `BottomNavBar` wraps Bedrock's `BrNavBar`: icons only (labels are for screen readers), a pill selection you can hold and scrub across, and a compact form it eases into while content scrolls (`rememberCompactNavState` + `nestedScroll` in `MainActivity`). Pad tab content by `brNavClearance()`.
- Icons are vector drawables `res/drawable/ic_*.xml` (Material Symbols Rounded), tinted at use; a few glyphs use `Icons.Rounded.*`.

### Alarm scheduling & playback engine (`alarm/`)

This is the most subtle part of the app. Flow of a firing alarm:

1. **`AlarmSchedulerImpl`** (`AlarmScheduler` interface, DI-bound) wraps `AlarmManager.setAlarmClock()` — exact, user-visible alarms. The alarm's `id.toInt()` is the `PendingIntent` request code, so scheduling the same id replaces its pending intent. `schedule()` is a no-op if the alarm is disabled or has no valid trigger time.
2. At trigger time **`AlarmReceiver`** (BroadcastReceiver) fires and starts **`AlarmService`** as a foreground service (`mediaPlayback` type).
3. **`AlarmService`** builds a high-importance, DND-bypassing, full-screen notification, launches **`AlarmRingingActivity`** (shown over the lock screen), and plays audio via **`AlarmPlayer`** (MediaPlayer + optional vibration + optional gradual volume). Snooze/Dismiss actions route back into the same service via `ACTION_SNOOZE` / `ACTION_DISMISS`. An auto-dismiss fires after `AUTO_DISMISS_MILLIS` (5 min).
   The ringing notification must always be reachable: it is ongoing + `FLAG_NO_CLEAR`, promoted as an Android 16 Live Update (indeterminate `ProgressStyle`), taps reopen the ringer, and its `deleteIntent` (`ACTION_REPOST`) re-posts it if the user swipes it away (Android 14+ allows swiping ongoing notifications). `RingingAlarmTracker` (`@Singleton` `StateFlow<RingingAlarm?>`, owned by `AlarmService`) is the single source of truth: `AlarmRingingActivity` finishes when it no longer matches its alarm, and the Alarms tab shows a "Ringing now" card with Snooze/Dismiss (routed back to the service via `RingingAlarmTracker.send`).
   Ringtone, vibration, gradual volume and snooze length are read from **Settings at ring time** (`AlarmService.currentSettings()`), not from the alarm row: the editor has no per-alarm controls, and the `ringtoneUri`/`vibrationEnabled`/… columns are only creation-time snapshots (using them made older alarms ignore a later Settings change).
4. **Dismiss** reschedules the alarm to its next occurrence for repeating alarms, or disables it for one-time alarms. **Snooze** re-arms via `AlarmScheduler.snooze()`.
5. **`BootReceiver`** re-computes next trigger times and re-schedules all enabled alarms after device reboot (schedules are lost on reboot).

`AlarmService` and `BootReceiver` are `@AndroidEntryPoint` and inject `AlarmDao` + `AlarmScheduler` directly (no repository) — they intentionally call the static helpers `AlarmRepositoryImpl.parseDays(...)` and `AlarmRepositoryImpl.calculateNextTriggerTime(...)` for the day-parsing / next-trigger logic. **Keep that trigger-time math in those companion functions** so every entry point (repository, service, boot) stays consistent.

### Stopwatch & Timer engine (`clock/`)

- `StopwatchEngine` and `TimerEngine` are `@Singleton`s that own the state (`StopwatchState` / `TimerState` in `domain/model`) and persist it to the settings DataStore, so they survive tab switches and process death. ViewModels just forward intents and mirror the engine's `StateFlow`. Engines store only timestamps; screens derive the live reading per frame with `rememberTicker()` (`presentation/common/ClockFormat.kt`).
- Both store wall-clock instants (`System.currentTimeMillis()`), so they survive process death and reboot (`BootReceiver` calls `timerEngine.rearmAfterBoot()` + `stopwatchEngine.refresh()` — re-arm **and** re-show). The timer's finish uses `setAlarmClock` (Doze-exempt; it will show as the system "next alarm"); a stale fire is ignored by `TimerEngine.finish`'s due-check.
- **Live Updates (Android 16 promoted notifications)**: see `clock/LiveUpdates.kt`. Promotion fails *silently* unless the notification is ongoing, titled, on the HIGH `clock_live` channel, never `setColorized`, and has both `setRequestPromotedOngoing(true)` and a `ProgressStyle` with `setStyledByProgress(true)`. Verify with `adb shell dumpsys notification --noredact | grep PROMOTED_ONGOING`. Never set `setShortCriticalText` while running: it overrides the ticking chronometer in the status chip / OnePlus Live Alerts pill. Running = chronometer only (count-up for the stopwatch, `setChronometerCountDown` for the timer); paused = `LiveUpdates.frozenChipText`. The bar only moves when the notification is re-posted: the stopwatch re-posts on a 60s TICK; the timer ticks on `TimerTicks`' grid (~1% steps, 5 s–60 s, counted back from the end so the bar matches the chronometer) with plain `setExact` (allow-while-idle is capped at 72/hour). The Settings action is `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`. Notification action buttons use the padded 24dp `ic_notif_*` icons — the Figma in-app glyphs are cropped to their bounds and get clipped on OxygenOS Live Alerts.
- Engine mutations with `reapplySideEffects = true` (refresh/boot/permission change) must never skip on "nothing changed". `ClockLiveAlerts.restoreAll()` re-posts both after permission changes. The permission UI (one-time home prompt on the Alarms tab, Settings → Live Alerts) lives in `presentation/livealerts/` and `clock/LiveAlertPermissions.kt`; BBK phones (OnePlus/Oppo/Vivo/Realme/iQOO) also need the unreadable "Show Live Updates on Live Alerts" toggle, shown as a "Check" step.
- All timer side effects (exact alarm, ongoing countdown notification, stopping the ring service) happen in `TimerEngine.applySideEffects` on each state transition — don't schedule/notify from elsewhere. `TimerReceiver` handles the fire + notification actions; `TimerRingService` rings (default ringtone/vibration from Settings) and reuses `AlarmRingingActivity` with `EXTRA_IS_TIMER` (single Stop button).
- The stopwatch has an ongoing notification too (`StopwatchNotifications`, actions via `StopwatchReceiver`), shown/cancelled by `StopwatchEngine` on each transition — same rule: don't post it from elsewhere.
- Notifications deep-link to a tab via `TimerNotifications.EXTRA_OPEN_TAB` (handled in `MainActivity.onCreate`/`onNewIntent`).

### Home-screen clock widget (`widget/`)

`OCT27 / 00:02 / 20° ☁` in Be Vietnam Pro (bundled, OFL; license in `assets/licenses/`). **Every part is a bitmap** drawn by `ClockWidgetRenderer`: launchers inflate widgets in a restricted context where TextView silently drops bundled fonts (and Glance can't use them either), so TextClock/TextView would fall back to Roboto. Consequently nothing ticks on its own: `ClockWidgetTicker` arms a non-wakeup exact RTC alarm at each minute boundary (held while the screen is off, delivered on wake), re-armed from `BootReceiver` and `MainActivity.onCreate` (a force-stop cancels it and the tap intents). Two layouts share the same view ids — `widget_clock.xml` (one line with capsule dividers) and `widget_clock_vertical.xml` (stacked, with short flat dashes that follow the horizontal alignment) — picked by `ClockWidgetRenderer.layoutFor`; only touch divider ids in the horizontal one. `ClockWidgetStore` owns the DataStore keys; every `update` re-renders placed widgets — don't push widget updates from elsewhere. The customization page (`presentation/settings/widget/`) applies the real RemoteViews in-app as its live preview. Tap targets resolve via `WidgetApps` (default: calendar / Alarmzy / a weather app), using the `<queries>` manifest block rather than QUERY_ALL_PACKAGES.

Weather is opt-in (off by default) and is the app's only network use: a `WeatherSource` geocodes a city the user types and fetches current conditions for its coordinates — no location permission. Providers (`WeatherSources`): `OpenMeteoClient` (default, no key) or `OpenWeatherClient` with the user's own API key, which lives in `WeatherKeyStore` (a file in `noBackupFilesDir`, so it never reaches cloud backups — don't move it into the settings DataStore). Each provider has its own table into `WeatherCondition` (`fromOpenMeteo` for WMO codes, `fromOpenWeather` for OpenWeather ids, which adds mist/haze/dust/squalls/tornado); the cache stores the provider + its raw code + wind speed, so mappings can change without a refetch; a failed refresh only records a `WeatherError` and keeps the last reading on screen. Refreshes piggyback on the minute tick, throttled to the user's `WeatherInterval` (30 min–4 h; 5 min after a failure); "Update now" forces a fetch. Glyphs are Tabler outline icons (MIT, `ic_weather_*`).

### Data model & the grouping invariant

- `AlarmEntity` has a nullable `groupId` FK to `GroupEntity` with `onDelete = SET_NULL` — **deleting a group keeps its alarms** (they become ungrouped). An alarm belongs to at most one group.
- `repeatDays` is stored as a comma-separated string of `DayOfWeek.value` ints; `RepeatMode` (sealed interface: `OneTime`/`Daily`/`Weekdays`/`Weekends`/`Custom`) is the domain representation. Convert with `RepeatMode.fromDays()` / `toDays()`.
- `nextTriggerTimeMillis` is denormalized onto the alarm row and recomputed on every save/toggle so `getNextEnabledAlarm()` (home-screen "next alarm" indicator) is a cheap `ORDER BY … LIMIT 1` query.
- **Cascade toggle lives in `GroupRepositoryImpl.toggleGroup()`**: it flips the group flag, flips every member alarm's `isEnabled`, recomputes trigger times, and schedules/cancels each alarm through the `AlarmScheduler`. Preserve this behavior — it's the app's headline feature.
- Groups have an optional category `icon` (`GroupIcon` enum; the persisted `key` must never be renamed) and `color` hex string.
- Room schema version is 5 with explicit migrations: `1_2` (group `color`), `2_3` (group `icon`), `3_4` (group ringtone), `4_5` (alarm `date`). `exportSchema = true` writes JSON to `app/schemas/` — bump the version and add a `Migration` (never rely on destructive migration) when changing entities.
- **Dated alarms**: `RepeatMode.OnDate` is stored as an ISO string in `AlarmEntity.date`. Always get trigger times from `AlarmEntity.nextTrigger()` and check `isExpired()`: a dated alarm must never ring on another day (boot and group toggles switch expired ones off; turning one back on by hand clears the date).

**Boot and foreground services**: Android 15+ crashes an app that starts a media-playback service from `BOOT_COMPLETED`, and Google Play flags code that merely could. Only `AlarmReceiver` and `TimerReceiver` may start the ring services (their exact alarms allow it); nothing reachable from `BootReceiver`, including `TimerEngine`, may refer to them.

**System bars**: both activities call `enableEdgeToEdge`. Release builds strip `Window.setStatusBarColor`/`setNavigationBarColor` (deprecated, flagged by Play; see `proguard-rules.pro`), so on Android 12–14 the transparent bars come from `values/themes.xml`. Check a **release** build there when touching either.

**In-app updates** (`presentation/update/InAppUpdater`, created in `MainActivity.onCreate`): Play Core app-update. Releases with in-app update priority ≥ 4 (set via the Play Developer API, not the Console UI) force an IMMEDIATE update; anything else offers a FLEXIBLE update at most once a day and shows `UpdateReadyBanner` ("Update ready · Restart") when downloaded. Only works for Play-installed builds (internal testing counts); sideloaded builds silently get no update info.

Settings are stored in **DataStore Preferences** (not Room), read/written directly by `SettingsViewModel` via typed keys in its companion object.

## Permissions & platform notes

Declared in `AndroidManifest.xml`: `USE_FULL_SCREEN_INTENT` (Android 14+: without it the ringing alarm silently degrades to a banner — this was why OnePlus never showed the full-screen alarm; status via `LiveAlertPermissions.canUseFullScreen`, surfaced in the home prompt, Settings → Live Alerts, and a persistent Alarms-tab warning), `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` (≤ SDK 32), `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, foreground-service (media playback), `VIBRATE`, `INTERNET` (only for the widget's opt-in weather — Open-Meteo or OpenWeather; never location). `MainActivity` requests POST_NOTIFICATIONS at startup and routes the user to system settings for the overlay (`SYSTEM_ALERT_WINDOW`) permission — the overlay permission is what lets the ringing activity launch reliably while the screen is on (not just from the lock-screen full-screen intent).
