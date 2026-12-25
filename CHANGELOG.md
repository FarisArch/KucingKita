# Changelog

All notable changes to KucingKita. Format loosely follows [Keep a Changelog](https://keepachangelog.com/); versions follow [SemVer](https://semver.org/).

Dates are release dates in Malaysia time (UTC+8). Version numbers match `versionName` in `app/build.gradle.kts` and the git tag of the same name.

---

## [Unreleased]

### Added

- **Feeding reminder action**: owned-cat and active-spot feeding notifications now include a "Dah bagi makan" action that logs the feed record directly from the notification without opening the app. The action validates the current enabled, unchanged schedule and owner at tap time, records the matching schedule label/grams for owned cats, adds a spot feed session labelled "Jenis makanan tak dicatat" with an empty amount and unit and no inferred attendees, counts or care details, and dismisses only that notification after a successful save. Each occurrence uses its own immutable action token; stale, disabled, archived, changed or duplicate taps are rejected.
- **Spot attention reasons**: the stray dashboard and spot detail now explain why an active spot needs attention: no cat has eaten there today (Hadir-only still does not count), water has never been recorded or is stale by the configured number of days, or an enabled feeding schedule has passed today while the spot is still unfed. Profil's stray settings add a water-stale threshold choice of 1, 3, 5 or 7 days (default 3), and archived spots are never flagged.
- **Backup wording**: privacy cards, stray location/note dialogs, Backup & pulih helper text and README now state that the app sends nothing to a server, while Android Auto Backup may copy app data (records, locations and photos) to your own Google Drive when device backup is enabled. The manual Backup & pulih zip still goes only to the chosen location; `allowBackup="true"` is unchanged.
- **Auto sightings from Log Bagi Makan**: saving a spot or individual feeding log now adds one no-GPS sighting for each marked cat (both Hadir and Makan) at the logged feed time, linked to the spot when present with its name as the place, and labelled "Dari log bagi makan". No location, photo, appetite, behaviour or health is inferred; Tak hadir and unidentified-cat counts get no sighting, and deleting a feed log later leaves its auto sightings in history.

### Changed

- **Unslop P0 fixes**: the Log Sighting sheet now scrolls behind its fixed Batal/Simpan bar with a bottom inset equal to the bar height, so the Tingkah laku pills are fully visible and tappable at open; the per-cat calendar now gives each event its own shape (Vet filled orange circle, Makan filled teal square, Berat hollow brown ring, Hari jadi brown diamond), keeps marker shape and colour on the selected day behind a white halo (filled shapes gain a thin brown outline on the selected cell so they still read as filled), and uses the same shapes in the legend.
- **Unslop P1 UI pass**: the stray Home dashboard now leads with the attention card, drops the hero slogan, states "{neutered} daripada {known} yang dirancang dah neuter", pairs seen/fed counts in one line, shrinks quick-action tiles, and demotes Log Sighting to cream/teal. Both modes share the same five bottom tabs, the duplicate Profil mode switch is removed, and clear reminder sections collapse into one "Tiada peringatan lain." line. Owned lists gain search and match the stray row pattern; add-cat moves to the app bar "+". Detail headers use a visible Edit pencil plus "⋮" overflow, the stray activity tab drops the duplicate count and Nota chip, spot detail leads with a 2x2 action grid and the whole-row paw checklist, feed history omits empty units, the water threshold label asks a question, and the map uses an orange paw pin with inset attribution and labelled add/zoom controls. Log Sighting's place field is one line that grows, its GPS button is tonal, and its Save button is orange; Bagi Makan adds a "Semua makan" shortcut when a spot has more than three cats and keeps the attendance summary above the buttons. Icon controls and calendar markers now carry spoken Malay labels that name marker shape.
- **Dark palette**: the app now follows Android system dark mode with a designed warm espresso/cream palette: espresso surfaces, cream text, apricot-orange primary actions, mint-teal selection, lifted calendar markers with a dark halo and outline, dark unfed paw markers, and a dark map pin and map chrome over the unchanged light OpenFreeMap tiles. Light theme colours and all behaviour/data stay the same; every dark text, icon, status and marker pair meets WCAG AA/3:1 and calendar marker shapes stay distinct in grayscale on dark.
- **Home tab label**: the bottom navigation Home tab is labelled "Home" again instead of "Beranda"; all other Bahasa Melayu copy is unchanged.
- **Unslop P2 polish**: owned-cat feed history now uses the same amount formatting as stray and spot history (food only with no dangling unit when amount is empty, food + amount + unit when present). The Profil backup paragraph is trimmed and its Android Auto Backup distinction sits behind "Ketahui lagi"; the spot checklist count uses tabular figures.
- **Maps navigation chooser**: "Navigasi" and "Buka peta" now check for an installed `geo:` handler and, when one exists, open Android's generic app chooser with an untargeted location intent so any installed maps app can handle it, instead of targeting specific maps apps. With no handler, they open an OpenStreetMap directions web link directly. This adds only a minimal `geo:` package-visibility query in the manifest (no new permissions); copying coordinates and the no-app Toast wording are unchanged.

## [0.6.0] — 2026-12-17

### Added

- **CI and Gradle wrapper**: GitHub Actions now runs the debug build, unit tests, lint and Python migration tests for pushes and pull requests, and the repository includes the Gradle 8.9 wrapper (`./gradlew`) for local builds and CI.
- **Backup and restore**: Profil has a "Backup & pulih" card to save the database and photos as one zip file and restore from it after a replacement warning. Imports are validated before live data is touched, a safety snapshot rolls back failures, and photo paths are re-linked for the current install. Version 7 backups are still accepted and migrated on a staged copy before live data changes; exports use schema v8.
- **Dedicated stray vet records**: stray profiles now list vet visits separately under "Rekod vet" with title, date, optional notes and a done toggle, separate from plain "Nota kesihatan". Room schema v7 → v8 adds `stray_vet_records` and moves existing `[Vet]`-prefixed health notes into it in the same transactional migration without duplicating rows; plain health notes and owned-cat vet records are untouched. Vet records cascade when their stray is deleted, and history includes both health notes and vet records.
- **Per-spot "Makan hari ni" checklist**: spot detail shows which linked cats have eaten today (Hadir-only still does not count) with a per-cat tap toggle, and Log Bagi Makan offers "Sama seperti semalam" to prefill from yesterday's latest log at that spot without copying the photo or note.

### Changed

- **Unslop UI polish**: removed the gradient hero cards and paw decoration, replaced interface emoji with one Material icon set, removed off-brand colours, moved spacing onto a 4dp grid, capped type weights at 600 and set an 11sp text floor. Features, section order and the casual Bahasa Melayu voice are unchanged.
- **Accessibility**: status and badge text now meets AA contrast, touch targets are at least 48dp, selectors and tabs expose their selected state, headings carry heading semantics, and calendar descriptions count real events.
- **Feeding attendance control**: per-cat Tak hadir / Hadir / Makan selector with truthful instructions, sized to fit small screens and large fonts. Hadir still does not count as fed.
- **Reminder taps open the app**: vet, owned-feed and spot-feed notifications now open the right cat or spot screen instead of doing nothing.
- **Notification permission timing**: POST_NOTIFICATIONS is requested when the first feeding schedule is saved, after a short Malay explanation, rather than on first launch. When notifications are off while a schedule exists, a "Notifikasi dimatikan" banner with a settings shortcut appears in Peringatan (owned and stray) and Profil.
- **TNR follow-ups stay visible**: overdue follow-ups are listed with "Lewat N hari" instead of disappearing, and Tandakan selesai clears the follow-up date.
- **Rotation-safe forms**: typed text, dates, times, dropdown and attendance selections, dialog state and chosen photos survive rotation in every form dialog.
- **Full history lists**: "Lihat semua" opens complete, date-grouped lists for owned feeding, spot meals, water/cleaning and sightings, and stray meals, sightings and notes.
- **Feeding source labels**: rows show "dari jadual HH:mm" or "dari log makan HH:mm" when the time matches a schedule or meal log. Display only; no new stored link.

### Fixed

- **Form dialogs hidden by the keyboard**: Batal/Simpan stay visible above the keyboard. Every form dialog now shrinks to the space that remains, scrolls its fields and keeps the action row pinned; this also covers the feed and sighting dialogs, whose keyboard padding previously did not apply.
- **Wording fixes**: spot-delete text now matches record retention, stray age shows Tak pasti on both dropdowns, the weight history and Rekod tab show one decimal like the weight screen, and copy reads nota kesihatan and Peringatan susulan.
- **Inline validation**: blank names and food, and missing or non-positive weight, keep the dialog open with an inline message instead of silently saving nothing. Photo-copy failures now show a message instead of failing quietly.
- **Safer deletes**: history records ask for confirmation and offer Undo. Group feed events stay confirm-only because their participant rows cascade.
- **Undo after delete**: the shared delete confirmation now keeps its Snackbar scope alive when the dialog closes, so the Undo action appears and restores deleted stray vet records, health notes and other guarded records.
- **Reminder re-navigation**: the reminder route is consumed once, so rotating after opening a reminder no longer jumps back to its target.
- **Small guards**: future dates are blocked in the sighting and birth-date pickers, an empty spot meal session cannot be saved, and the owned/stray mode switch is also available in Profil.
- **Large-font dialog controls and labels (HCI round 2)**: chip rows in dialogs now wrap onto new lines instead of clipping, calendar weekday headers scale down enough to stay in their columns, and long floating field labels moved above their boxes so they no longer overlap the input.

## [0.5.2] — 2026-12-11

### Added

- **Owned-cat neuter status** (`cats.neuterStatus`): Tak pasti (default for existing cats) / Belum neuter / Dah neuter. Picker in Edit Profil and status on the Ringkasan tab. Status only; a neuter date, clinic or cost stays in Vet records.
- **Uniform sex selector** shared by the owned-cat and stray dialogs: three equal-width, equal-height segments (Tak pasti / ♂ Jantan / ♀ Betina) on one centred line. Existing Jantan/Betina values are preserved; empty/unknown shows Tak pasti.
- **Stray estimated age as dropdowns**: Tahun (0–20) and Bulan (0–11); both empty means Tak pasti. Display text stays in `strays.estimatedAge` (`2 tahun 3 bulan`, `2 tahun`, `3 bulan`, empty), so stray storage needs no extra column. Existing values parse back into the dropdowns; unreadable formats (for example `2-3 tahun`) fall back to Tak pasti without crashing.

### Fixed

- **Lint permission guards**: added runtime `MissingPermission` checks around location updates (`Loc.kt`) and notification posting (`Reminders.kt`). Lint now reports 0 errors; granted and denied paths keep the same behaviour, with no new permission prompts or UI. The 15 pre-existing warnings are left untouched.

### Changed

- Room schema v6 → v7 with a non-destructive migration: `ALTER TABLE cats ADD COLUMN neuterStatus INTEGER NOT NULL DEFAULT 0`. Existing cats, records and photos are kept, and every existing cat starts as Tak pasti.
- Home-cat age stays as the birth-date picker and calculated age; only stray estimated age uses the Tahun/Bulan dropdowns.

## [0.5.1] — 2026-11-28

- Preserve legacy meals and sightings when a feeding spot was deleted or missing. Room schema v6 adds nullable location metadata while keeping existing records.
- Save group meals, attendance, water and cleaning together. Keep the form open and report the error if a save fails.
- Display the installed app version in the profile using Gradle version metadata.
- Open the selected map record and show a missing-record state when it is gone. Refresh daily totals at local midnight, exclude future meals and count each identified cat that ate once.
- Add map loading, retry and a scrollable offline list. Show GPS permission and acquisition feedback, save available accuracy, and label points selected by hand.
- Suppress archived spot alarms, restore them when the spot is reactivated, link owned-cat feeding schedules from reminders, and align the two TNR follow-up lists.
- Put feeding and sighting actions first on the stray dashboard. Apply cream Material surfaces, improve wrapping and touch targets, and retain the owned-cat calendar.

## [0.5.0] — 2026-11-28

Stray Care & Location Update. Database version 5.

### Added

- **Location support** (`location/Loc.kt`): one-shot foreground GPS fix via `LocationManager` (no Play Services), 15 s timeout, retries, last-known fallback up to 10 minutes old, accuracy in metres, and an "approximate" flag when only coarse permission is granted. No background tracking.
- **Maps** (`map/MapConfig.kt`, `map/KkMap.kt`): OpenStreetMap base map through osmdroid 6.1.20, behind a `MapTileProvider` interface so the tile source can be swapped in one place. Fixed User-Agent, on-disk tile cache (60 MB soft limit), persistent attribution, offline fallback to a saved-coordinate list, and open-in-Waze/Maps plus copy-coordinates actions.
- **Feeding spots** (`spots`): name, area, notes, photo, GPS pin, archive flag. Spot list with search and Semua/Aktif/Tidak aktif filters; spot detail with pin, linked cats, feeding schedules, feeding history, water/clean logs and sightings.
- **Cat ↔ spot links** (`cat_spots`): many-to-many, managed from the spot screen ("Kucing di sini") and the stray profile.
- **Group feeding log** (`feed_events` + `feed_participants`): one record per session with food type, quantity and unit, unidentified-cat count, water given, area cleaned, photo and note; per-cat Hadir / Tak hadir / Makan so presence is not counted as feeding.
- **Water & cleaning log** (`spot_logs`): separate history per spot.
- **Geotagged sightings**: coordinates, accuracy, optional spot link, photo, appetite, behaviour and health notes; entries can be corrected after the fact.
- **Rich stray profiles**: markings, estimated age, sex, and a four-tab profile (Ringkasan / Lokasi / Aktiviti / Nota) with quick actions for sighting, feeding, health note and location.
- **TNR tracker** (`tnrStatus` 0–4): Tak pasti / Belum neuter / Dijadual / Sedang proses / Dah neuter, with date, clinic, cost, photo, notes and follow-up date; progress bar and filters by status and spot.
- **Stray dashboard** rebuilt from real records only: registered strays, cats that ate today, TNR progress, spots that need attention, cats not seen within a configurable window (7/14/30 days), upcoming spot reminders, and today's sighting count.
- **Per-spot feeding reminders** (`spot_schedules`) with their own notification id range, restored after reboot.
- **Profile screen** (`ProfileScreen(vm)`) with stray settings, the not-seen threshold, and a privacy summary.

### Changed

- Feeding statistics now come from a single source of truth; v0.4's `stray_feedings` rows were migrated into `feed_events` + `feed_participants` and the old table was dropped, so no session is counted twice.
- Sighting timestamps can be edited; last-seen is always the newest sighting, so back-dated corrections cannot hide a fresher one.
- Deleting a spot keeps history: feeding and sighting rows lose the spot link (`SET NULL`) instead of being deleted; archiving is offered as the safer option.
- New permissions in the manifest: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`. All are requested at the moment of use, never at launch.

### Migration notes (v4 → v5)

- `strays.neutered = 1` → `tnrStatus = 4` (Dah neuter); `neutered = 0` → `tnrStatus = 1` (Belum neuter), preserving what v0.4 displayed. Cats whose status was never really decided should be re-marked "Tak pasti" by hand.
- `sightings` was rebuilt rather than altered, because SQLite cannot add a foreign key in place.
- Verified off-device: a v4 database built from `schemas/4.json` was migrated and compared against a fresh v5 database — columns, defaults, foreign keys and indices all match, and existing rows survive.

### Known limitations

- No emulator or device in the build environment, so runtime behaviour (GPS, permissions, map tiles, notifications, layouts) has never been observed by the developer of this release — only compiled.
- Stray vet visits are stored as `[Vet]`-prefixed health notes; there is no dedicated stray vet table yet.
- The stray dashboard's "fed today" figures are computed when records change, not at midnight.
- OpenStreetMap's public tiles are fine for personal use but must be replaced (or licensed) before any public release.

---

## [0.4.0] — 2026-11-27

Photos, routines and the stray mode foundation.

### Added

- Cat photos (picker → downscaled to ≤1200 px, EXIF rotation corrected, stored in app-private storage).
- Per-cat feeding schedules with `AlarmManager` reminders (no exact-alarm permission required; may drift under battery savers) and a reboot receiver that restores them.
- Gender and birth date on cat profiles, with birthday and age display.
- In-app month calendar per selected cat: vet due dates, feeding times, weight entries and birthdays.
- Mode switch (Kucing Sendiri / Stray) at the top of Home, remembered across launches; stray mode swaps the bottom navigation to five tabs and adds stray stats.
- Stray records: profiles, feeding spots, feedings, sightings, health notes and care team members, with stray home, stray detail, spots and stray reminders screens.
- Casual Bahasa Melayu copy across the app and notifications.

### Changed

- Home now leads with today's feeding state and upcoming vet dates instead of placeholder content.

---

## [0.3.0] — 2026-11-27

Cataloguing depth.

### Added

- Weight log per cat with a simple trend.
- Vet records with next-due dates, notes and a done flag.
- Feeding history with amounts.

### Changed

- Bottom navigation (Home / Cats / Reminders / Profile) and per-cat detail screens.

---

## [0.2.0] — 2026-11-27

The look.

### Added

- Layout from the design mockup with the orange theme: cream background, orange primary, peach containers, teal accents, dark brown text.
- Shared Compose components (cards, chips, stat tiles, section headers).

### Removed

- Mockup cards for community, education and health status, which are out of scope.

---

## [0.1.0] — 2026-11-27

First runnable build.

### Added

- Single-activity Compose app with Room (`kucingkita` database, version 1).
- Cat profiles (name, breed, notes) and basic feeding log entries.
- Minimal nav scaffold.
