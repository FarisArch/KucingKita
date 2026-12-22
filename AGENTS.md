# AGENTS.md — working agreements

Guidance for anyone (human or AI agent) picking this repo up. Read `README.md` first for architecture and the database schema; this file is about *how* to work on it without breaking things.

---

## Ground rules

1. **The app's own copy is casual Bahasa Melayu** (Threads-style, friendly, not formal). That covers UI strings, dialogs, notifications and code comments. **Replies to the user in chat are English.** Don't mix the two: no English sentences in the UI, no Malay in the changelog.
2. **Don't add features the user didn't ask for.** A version bump means the agreed scope, nothing extra. If something looks broken, report it or fix it narrowly — don't redesign around it.
3. **Never invent history.** Commit messages, changelog entries and dates describe what actually happened. No placeholder releases, no "v0.3 — improved performance" unless a commit really did that.
4. **Don't push anywhere.** `origin` points at the owner's GitHub repository; pushing, adding remotes or changing tags is the owner's decision.
5. **Don't commit**: `local.properties`, `build/`, `.gradle/`, `.kotlin/`, logs, APKs, keystores or anything containing a credential. `.gitignore` covers these; if you add a new kind of generated file, extend it.
6. **Private data stays local.** No analytics, no tracking, no third-party SDKs, no uploads. Cat locations never leave the device. Map tiles are the single external request and must stay swappable via `MapTileProvider`.

---

## Build and verify

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=<path-to-android-sdk-with-platform-34>
cd "$(git rev-parse --show-toplevel)"
./gradlew assembleDebug testDebugUnitTest lintDebug --no-daemon
python3 -B -m unittest discover -s tests -v
```

- Use the repository’s Gradle wrapper. `./gradlew --version` should report 8.9.
- `gradle.properties` is tuned for a low-memory machine (`-Xmx1400m`, `workers.max=2`, in-process Kotlin). Raise it only on a machine that has the RAM; a default-heap build gets OOM-killed. The current 8 GiB machine builds cleanly with this tuning.
- A full `clean assembleDebug` takes roughly 2 minutes on the current 8 GiB machine. Anything longer, run with `start_process` rather than blocking a shell.
- The development environment has no available Android emulator or connected Android device. Get the owner's approval before attempting to install or configure an emulator.
- Run all available unit tests, static analysis, compilation checks and database tests that can run without Android. Record failed or blocked checks and their reasons. Building an instrumentation test APK does not run its tests.
- Generate a debug APK whenever a feature or release is ready for manual testing. Provide the APK path, a downloadable link in chat when available, and a concise checklist with expected results. Focus the checklist on affected workflows. Reserve broader regression testing for changes that warrant it.
- Prepare APKs for in-place updates. Preserve existing user data, keep the application ID and signing certificate compatible with the installed build, and verify signing compatibility before handing off an update. Use data-preserving database migrations.
- The owner performs Android device testing and supplies screenshots, screen recordings or bug reports as needed.
- In every release report, distinguish automated results from pending manual device verification. Only report device or emulator tests as passed if they were performed and passed.

---

## Commit discipline

Repo-local git identity is currently `agent <agent@local>` (matches the existing history). The owner should set their own with `git config user.name "…"` / `git config user.email "…"` before making commits they want attributed to them.

- One commit per coherent change, each expected to compile. Commit *after* the change builds, not before.
- Message style: short imperative subject, optional body explaining the *why*. Prefixes used so far: `feat:`, `fix:`, `docs:`, `chore:`. Existing tags use `vX.Y.Z`.
- Increment `versionCode` and update `versionName` for a release. If the database schema changes, commit the new Room-generated schema export. Never hand-edit or delete a schema file.
- Wait for the owner’s approval before merging a release branch into `main` or creating a release tag. Use annotated `vX.Y.Z` tags and record the release version and date in `CHANGELOG.md`.

---

## Database changes — the part that bites

Room is at **version 6** with exported schemas for every version. Changing an entity means all of the following:

1. Bump `@Database(version = …)` in `data/Db.kt` and add a migration; keep every older migration intact.
2. Build once so the new `schemas/<n>.json` is generated, then commit it.
3. **Verify the migration off-device** (there is no device to try it on):
   - Build a database of the *old* version by executing each entity's `createSql` from `schemas/<old>.json` (plus its `indices[].createSql`).
   - Insert representative rows.
   - Apply the migration SQL extracted from the new `MIGRATION_x_y` block in `Db.kt`.
   - Diff `PRAGMA table_info`, `PRAGMA foreign_key_list` and `PRAGMA index_list` for every table against a database created from `schemas/<new>.json`. Target: **zero differences**. Check the data survived too.
   This caught a missing foreign key and a missing index in 4→5 that would have crashed on first upgrade.
4. Remember SQLite cannot add a foreign key to an existing table — rebuild the table (create new, `INSERT … SELECT`, drop, rename, recreate indices). `sightings` in 4→5 is the worked example.
5. Prefer add-column-with-default for simple fields; keep destructive changes (dropping tables) only after migrating data, inside the same migration.

Queries live in `data/Dao.kt`, and every write goes through `CatRepository` in `data/Db.kt`. Keep the UI out of SQL; multi-table writes belong in `db.withTransaction { }`.

---

## Domain rules that must not drift

- **Feeding truth** = `feed_events` + `feed_participants`. `eating = 0` means the cat was present but did not eat; statistics must never count those as fed. There is no second feeding table — do not reintroduce `stray_feedings`.
- **TNR truth** = `strays.tnrStatus` (0 Tak pasti, 1 Belum neuter, 2 Dijadual, 3 Sedang proses, 4 Dah neuter). `neutered`/`neuterDateMillis` are legacy mirrors kept in sync for old screens. "Tak pasti" must stay distinct from "Belum neuter" — that distinction is the point.
- **Last seen** = newest `sightings.timeMillis` for that stray, derived on read. Editing an older sighting must never overwrite a newer last-seen.
- **Spot deletion keeps history**: `feed_events.spotId` and `sightings.spotId` are `ON DELETE SET NULL`; logs and schedules cascade. Offer archive first.
- **Reminders**: vet = `WorkManager` daily periodic; feeding = `AlarmManager.setAndAllowWhileIdle` (deliberately not exact, so no special permission). Notification id ranges: owned-cat `1_000_000 + scheduleId`, spot `2_000_000 + scheduleId`. `BootReceiver` must restore every enabled schedule.
- **Location is foreground-only and one-shot.** Don't add background location, movement trails or periodic tracking.
- **Offline-first**: every record must save with no network. Only the map may degrade, and it must fall back to a saved-coordinate list rather than an error.

---

## Known traps

- MapLibre 13.8 Android uses Vulkan (manifest `uses-feature` requires Vulkan 1.0). `MapView` needs `onCreate`/`onStart`/`onResume`/`onPause`/`onStop`/`onDestroy` driven from Compose `DisposableEffect` (see `KkMap.kt`) or the view leaks; call `MapLibre.getInstance` before creating the view, and use `textureMode(true)` so Compose overlays (crosshair, zoom, attribution, fallback) draw above the map. Markers are `GeoJsonSource` + `SymbolLayer`, each feature with an explicit unique top-level `id`, sent through the typed `FeatureCollection` overload with async updates (not a raw JSON string plus `withSynchronousUpdate(true)`, which is fragile for symbol layers: upstream #4035/#4580); taps use `addOnMapClickListener` + `queryRenderedFeatures` and pick the candidate whose projected anchor is nearest the tap (`nearestMarkerKey`, not first feature); never take the first feature when multiple pins share the ±24dp hit rect. MapLibre 13 requires Kotlin 2.2.10 and Room 2.7.2 (Room 2.6.1 cannot read Kotlin 2.2 metadata).
- Photos are copied into `filesDir/photos` and referenced by path; deleting the app's data orphans nothing else, but never store raw content URIs — they expire.
- Strings and copy are inline in composables by design (no `strings.xml` migration yet); if you touch user-visible text, keep the tone consistent.
- `pickedToLocal()` exists because Material date pickers return UTC-midnight millis; use it instead of raw `DatePicker` values.
- The stray profile's four tabs are state, not routes — deep links into a tab mean refactoring navigation, not just adding a route.
- Anything touching "today" should use a single `todayStart()` boundary; the dashboard's "fed today" figures do not refresh at midnight on their own.

---

## Where to look first

| Need | File |
| --- | --- |
| Add a field / table | `data/Entities.kt` → `Dao.kt` → `Db.kt` (migration + repository) |
| New screen | `ui/…Screens.kt` + a route in `ui/Screens.kt` |
| New dialog | the matching `…Dialogs.kt` in `ui/` |
| State / actions | `ui/AppViewModel.kt` |
| Reminders | `reminder/Reminders.kt` |
| Map provider / GPS | `map/MapConfig.kt`, `location/Loc.kt` |
| What shipped when | `CHANGELOG.md` (and `git tag`) |
| What's planned | `ROADMAP.md` |

Current release: **v0.5.2** (`versionCode 7`). Default branch `main`.
