# KucingKita 🐾

A native Android app for looking after cats — your own cats at home, and the stray cats in your neighbourhood. Built with Kotlin and Jetpack Compose, offline-first, no accounts and no backend.

Current release: **v0.5.2** (`versionCode 7`). Its version appears under **Profil**.

- Package: `com.kucingkita.app`
- Min Android: 8.0 (API 26) · Target/compile: API 34
- App language: casual Bahasa Melayu (UI copy and notifications)
- Storage: Room + internal app storage (cat records, locations and photos). Android Auto Backup may copy app data to your own Google Drive when device backup is enabled. No app accounts or backend.

---

## What it does

The app has two modes, switched with a pill at the top of Home. The choice is remembered across launches.

### Mode "Kucing Sendiri" (owned cats)

| Area | What you can do |
| --- | --- |
| Profiles | Name, breed, gender, birth date, notes, photo (copied into app storage, resized to max 1200 px, EXIF rotation fixed) |
| Feeding | Log meals with time, food and amount; optional per-cat daily schedules with reminders |
| Weight | Weight log per cat (kg) |
| Vet | Records with date, next due date, notes, done flag; daily check notifies 2 days ahead |
| Birthdays & calendar | Month calendar with vet due dates, feeding times, weight entries and birthday dots |
| Reminders | Per-cat feeding schedule toggles, all alerts listed in one place |

### Mode "Stray" (community cats)

| Area | What you can do |
| --- | --- |
| Dashboard | Real counts only: registered strays, cats fed today, TNR progress, spots needing attention, cats not seen recently, upcoming spot reminders |
| Stray profiles | Photo, name, sex, markings, estimated age, description; four tabs — Ringkasan / Lokasi / Aktiviti / Nota. Last-seen is derived from the newest sighting |
| Spots | Named feeding locations with optional GPS pin, photo, area, notes; list with search and Semua/Aktif/Tidak aktif filters; archive instead of delete when possible |
| Spot detail | Map pin + copy coordinates + open in your maps app, which cats are linked, feeding schedules, feeding history, water/cleaning history, sightings at that spot |
| Group feeding log | One entry per session: food type, quantity + unit, how many unidentified cats, water given, area cleaned, photo, note, and per-cat **Hadir / Tak hadir / Makan** so a cat that merely showed up is not counted as fed |
| Sighting log | Timestamp, GPS or map pin or plain text, optional spot, photo, appetite, behaviour, health; older sightings can be corrected without overwriting a newer last-seen |
| TNR tracker | Five states (Tak pasti / Belum neuter / Dijadual / Sedang proses / Dah neuter), date, clinic, cost, photo, notes, follow-up date; progress from real records; filter by status and spot |
| Health & care team | Health notes and dedicated vet records (title, date, notes, done) per stray, care team members with roles |
| Reminders | Per-spot feeding schedules (separate from owned-cat schedules) |
| Map | Spots and sightings on an OpenStreetMap-data base map (MapLibre Native + OpenFreeMap); tap a marker for details and quick actions |

### Privacy by design

- No analytics, no tracking SDKs, no accounts, no server of our own. Records are written locally and work with no network.
- The app never sends cat locations to a server. Android Auto Backup can copy app data (records, locations and photos) to your own Google Drive when device backup is enabled. The manual Backup & pulih zip goes only to the location you choose.
- Map data is rendered by MapLibre Native from OpenFreeMap vector tiles (OpenStreetMap data), so when a map is on screen the tile requests reveal an approximate area to OpenFreeMap and its CDN. With no connectivity the map falls back to a list of saved coordinates and every record still works.
- GPS is requested only when you tap a button, one fix at a time, foreground only. Nothing tracks in the background.

---

## Architecture

Single Gradle module (`:app`), Compose UI, no dependency-injection framework and no navigation graph codegen — deliberately small so it stays readable.

```
MainActivity
   └── KucingKitaApp (NavHost, 15 routes)
         └── AppViewModel  — one state holder for both modes
               ├── CatRepository (data/Db.kt) — every read/write, incl. transactions
               │     ├── Room: AppDb v8  → 16 tables
               │     └── exported schemas: app/schemas/com.kucingkita.app.data.AppDb/1..8.json
               ├── reminder/Reminders.kt — WorkManager (vet) + AlarmManager (feeding)
               ├── location/Loc.kt      — one-shot LocationManager fix
               └── map/MapConfig.kt     — MapTileProvider interface (MapLibre Native + OpenFreeMap behind it)
```

Data flows one way: Room `Flow` → `AppViewModel` (`StateFlow` via `stateIn`) → Composables read `collectAsStateWithLifecycle()`, and every mutation goes back through `CatRepository`.

### Source map

| File | Responsibility |
| --- | --- |
| `MainActivity.kt` | Single activity, theme, nav host |
| `ui/Screens.kt` | Routes, Home (owned), Cats, Cat detail, Feeding, Weight, Vet, Profile |
| `ui/AppViewModel.kt` | Mode switch, selected cat/stray/spot, not-seen threshold, all CRUD entry points, `currentFix()`, `storePhoto()` |
| `ui/Theme.kt` | Orange/cream/teal/dark-brown palette |
| `ui/Components.kt`, `Format.kt`, `CalendarUi.kt` | Shared cards, chips, stats, date/number formatting, month calendar |
| `ui/Dialogs.kt` | Owned-cat dialogs (feeding, weight, vet, cat) |
| `ui/StrayScreens.kt` | Stray dashboard, stray list, 4-tab stray detail, sightings list, stray reminders |
| `ui/StrayDialogs.kt`, `StrayCommon.kt` | Add/edit stray, care member, health note and vet record; shared stray composables |
| `ui/SpotScreens.kt`, `FeedDialogs.kt` | Spot list/detail, link cats, spot edit; group feeding log + water/clean log |
| `ui/SightingDialogs.kt`, `LocationUi.kt` | Sighting log with correction; location field + map picker |
| `ui/MapScreens.kt`, `ui/TnrScreen.kt` | Map browser (spots/sightings), TNR board and record dialog |
| `ui/Photos.kt` | Copy picked photo into `filesDir/photos`, downscale, fix EXIF rotation |
| `data/Entities.kt` | 16 `@Entity` classes + `Tnr` status object |
| `data/Dao.kt` | Queries and flows |
| `data/Db.kt` | `AppDb` (v8), migrations 1→2 … 7→8, `CatRepository` |
| `reminder/Reminders.kt` | VetReminderWorker, FeedReceiver (+ spot type), BootReceiver, schedule/cancel/rescheduleAll |
| `location/Loc.kt` | `Fix`, permission/enabled checks, 15 s one-shot fix with last-known fallback (≤10 min old) |
| `map/MapConfig.kt`, `map/KkMap.kt` | Tile provider abstraction, Compose map view, offline fallback, open-in-Maps, copy coords |

### Design system

Cream background `#FFF8EE`, orange primary `#E8761E`, peach containers `#FCE8D0`, teal accent `#2E9E8F`, dark brown text `#4A1F0A`. Teal marks stray/spot/health information, orange marks primary actions. Layout follows the original mockup; the mockup's community, education and health-status cards were intentionally dropped. No `uiMode`/dark theme variant yet.

### Reminders

- **Vet**: `WorkManager` unique daily periodic work (`vet_reminders`), notifies for records due within 2 days, channel `vet_due`.
- **Feeding**: `AlarmManager.setAndAllowWhileIdle` (RTC_WAKEUP) so no exact-alarm permission is needed — a reminder can slip a little under aggressive battery savers. Owned-cat schedules notify on `1_000_000 + scheduleId`, spot schedules on `2_000_000 + scheduleId`, channel `feed_time`; the receiver reschedules itself for the next day.
- `BootReceiver` restores every enabled schedule after reboot. Channel creation and `POST_NOTIFICATIONS` are both checked before notifying.

---

## Database schema (v8)

Room database `kucingkita.db`, 16 tables, 8 exported schema versions. DDL is generated into `app/schemas/com.kucingkita.app.data.AppDb/*.json`; the canonical migration code is in `data/Db.kt`.

| Table | Purpose | Notable columns |
| --- | --- | --- |
| `cats` | Owned cats | `id`, `name`, `breed`, `birthDateMillis`, `notes`, `gender` (0/1), `photoPath` |
| `feeding_logs` | Owned-cat meals | `catId`→cats CASCADE, `timeMillis`, `food`, `amountGrams` |
| `feeding_schedules` | Owned-cat reminders | `catId`→cats CASCADE, `hour`, `minute`, `label`, `grams`, `enabled` |
| `weight_logs` | Weigh-ins | `catId`→cats CASCADE, `timeMillis`, `kg` |
| `vet_records` | Vet visits / due dates | `catId`→cats CASCADE, `title`, `dateMillis`, `nextDueMillis`, `notes`, `done` |
| `strays` | Community cats | `name`, `photoPath`, `description`, `spotId` (legacy primary spot), `neutered`/`neuterDateMillis`/`procedure`/`clinic` (kept in sync), `markings`, `estimatedAge`, `sex`, `tnrStatus` (0–4), `tnrDateMillis`, `tnrCostRm`, `tnrPhotoPath`, `tnrNotes`, `tnrFollowUpMillis` |
| `spots` | Feeding locations | `name`, `area`, `photoPath`, `lat`, `accuracy`, `locationSource`, `lon`, `notes`, `archived` |
| `cat_spots` | Cat ↔ spot, many-to-many | PK(`strayId`,`spotId`), both CASCADE |
| `sightings` | Geotagged sightings | `strayId`→strays CASCADE, `spotId`→spots SET NULL, `timeMillis`, `place`, `lat`, `lon`, `accuracy`, `locationSource`, `photoPath`, `appetite`, `behaviour`, `health`, `note` |
| `feed_events` | One feeding session | `spotId`→spots SET NULL, `timeMillis`, `foodType`, `quantity`, `unit`, `unknownCats`, `water`, `cleaned`, `photoPath`, `note` |
| `feed_participants` | Who was at a session | `feedId`→feed_events CASCADE, `strayId`→strays CASCADE, `eating` (1 = ate, 0 = present only) |
| `spot_logs` | Water / cleaning log | `spotId`→spots CASCADE, `timeMillis`, `type` (`water` \| `clean`), `note` |
| `spot_schedules` | Per-spot reminders | `spotId`→spots CASCADE, `hour`, `minute`, `label`, `enabled` |
| `health_notes` | Stray health notes | `strayId`→strays CASCADE, `timeMillis`, `note` |
| `stray_vet_records` | Dedicated stray vet records | `strayId`→strays CASCADE, `title`, `dateMillis`, `notes`, `done` |
| `care_members` | Care team per stray | `strayId`→strays CASCADE, `name`, `role` |

Design rules worth keeping:

- `feed_events` + `feed_participants` is the **single source of truth** for feeding. The v0.4 `stray_feedings` table was migrated into it and dropped, so group logging can never double-count a cat.
- `tnrStatus` is the source of truth for neutering; `neutered`/`neuterDateMillis` are legacy columns kept in sync for older screens.
- "Last seen" is `MAX(sightings.timeMillis)` per stray, recomputed from records — never stored separately, so corrections are always consistent.
- Deleting a spot keeps history: `feed_events.spotId` and `sightings.spotId` go `SET NULL`; per-spot logs and schedules cascade. Archiving is offered as the safer action.
- Migration from v4 maps `neutered = 1` → `Dah neuter (4)` and `neutered = 0` → `Belum neuter (1)`, i.e. it preserves what v0.4 was showing. Anyone who never touched the toggle should re-check those cats and mark genuinely unknown ones "Tak pasti".
- `sightings` was rebuilt (not `ALTER`ed) in 4→5 because SQLite cannot add a foreign key in place — worth remembering before adding FKs to existing tables.
- Migration 7→8 moves legacy stray `[Vet]`-prefixed health notes into `stray_vet_records` in the same transaction and removes the old rows. Backups from v7 are accepted and migrated on a staged copy before touching live data. The app never auto-downgrades; the manual SQL in `tests/sql/downgrade_8_to_7.sql` restores the v7 shape, while the user rollback path is reinstalling the v7 app and restoring a v7 backup.

---

## Building

Requirements: JDK 17 and Android SDK with platform 34 and build-tools 34.0.0. The Gradle wrapper downloads and verifies Gradle 8.9.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-<abi>-debug.apk` for each ABI (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; debug-signed only, no universal debug APK — release signing is not configured yet).

Memory: the project is tuned for a small machine in `gradle.properties` (`-Xmx1400m`, 2 workers, in-process Kotlin compilation). On a bigger machine you can raise those for faster builds; on less memory the build gets killed.

### Verification status

- SQLite regression tests replay the supported migrations through schema v8 and check columns, defaults, foreign keys, indices and representative records, including legacy meals with missing spots, stray vet-note migration and rollback/downgrade SQL.
- JVM regression tests cover feeding totals, local-day boundaries, legacy vet-title parsing and backup version acceptance. The Android test APK contains a Room transaction rollback test.
- Follow the [device checklist](TESTING.md) for GPS, maps, offline saves, notification delivery, layouts and in-place upgrades.

---

## Repository conventions

- Default branch `main`; release tags are annotated `vX.Y.Z` and match `versionName`.
- Commits are small and describe one change; each is expected to compile.
- App version lives in `app/build.gradle.kts` (`versionCode` increments every release, `versionName` is the tag without the `v`).
- Room generates the committed schema JSON files when the database version changes. Keep the older exports for migration verification.
- `local.properties`, build output, logs and signing material are git-ignored.

See `CHANGELOG.md` for what shipped, `ROADMAP.md` for what is planned, and `AGENTS.md` for working agreements (useful if an AI agent picks the project up).

## Licence

No licence has been chosen yet. Until one is added, all rights are reserved — pick one (for example MIT for the code) before publishing, and check the OpenFreeMap and OpenStreetMap attribution/usage terms or self-host first.
