# Roadmap

Ordered by what actually helps next, not by what is easiest. Nothing here is promised; items move as the app gets used.

Legend: ✅ shipped · 🔜 next · 💡 idea · 🧱 prerequisite for a public release

---

## Shipped

- ✅ **v0.1** — Room-backed cat profiles and feeding log.
- ✅ **v0.2** — Orange/cream/teal design system, shared components.
- ✅ **v0.3** — Weight, vet records, feeding history, bottom navigation.
- ✅ **v0.4** — Photos, feeding reminders, birthdays, per-cat calendar, stray mode foundation (strays, spots, sightings, feedings, health notes, care team).
- ✅ **v0.5** — Spots with GPS and maps, group feeding logs, geotagged sightings, rich stray profiles, TNR tracking, stray dashboard, database v5.

---

## 🔜 Next (v0.6 candidates)

These are the things most likely to be wanted the first week of real use.

1. **Per-spot "fed today" checklist** — the dashboard knows a spot was fed but not *which* cats still need a meal today, and repeating a session currently needs the whole dialog again. A one-tap "same as yesterday" plus a per-cat fed/unfed toggle per spot closes the loop.
2. **Backup and restore** — export the whole database (and photo folder) to a single file, share it anywhere, import it back. Room makes this simple; it is also the honest safety net for a device losing its data.
3. **Dedicated stray vet records** — replace the `[Vet]`-prefixed health notes with a `stray_vet` table (title, date, next due, clinic, cost, done), so stray and owned-cat vet history behave the same way.
4. **Notification actions** — "Dah bagi makan" straight from the reminder, which writes the feed event instead of only opening the app.
5. **Spot attention rules made explicit** — currently "needs attention" is a heuristic; show *why* a spot is flagged (no water for N days, no feeding log today, schedule missed) and let the threshold be configured.

---

## v0.6.0 HCI and usability follow-up

Implementation is deferred. The v0.5.1 [device checklist](TESTING.md) covers release sign-off.

- Implemented on `feat/home-neuter-sex-age`, pending review and device sign-off: owned-cat neuter status (Room v7), one uniform three-option sex selector in both dialogs, and stray estimated age as Tahun/Bulan dropdowns while keeping the display text in `estimatedAge`.
- Review feeding and sighting forms on small screens and with large fonts, especially cat attendance controls, date and time entry, and keyboard focus.
- Review the owned and stray reminder flows together. TNR follow-ups are currently shown in the app. Check whether users need scheduled TNR notifications and explicit completion.
- Test screen-reader navigation, colour contrast and the calendar's day-cell hit areas.
- Review history browsing and maintenance. The profile presents a recent subset of records, and feeding, cleaning and water history lack an explicit way to trace each care entry back to its source meal.
- Check map readability on slow links. The fallback lists locations locally, and base-map availability depends on the tile service.

## 💡 Ideas worth keeping in view

- Multiple photos per cat/spot, with one chosen as the banner.
- Weight chart (the data is already there; only the visualisation is missing).
- Stray "colony" view: cats grouped by spot with a per-spot summary card on the dashboard.
- Simple CSV/PDF export of feeding and TNR records for sharing with a local rescue group.
- Search across strays, spots and notes.
- Widget or quick-settings tile for "log feeding at nearest spot".
- Attendance streak per cat ("Bella dah 12 hari berturut datang").
- Optional encrypted cloud sync — deliberately last; it changes the privacy story, so it needs its own design pass (account model, encryption, conflict handling) before any code.

---

## 🧱 Before a public Play Store release

Not features, but hard requirements. The app was written personal-first; these gaps are intentional and documented rather than hidden.

- **Release signing**: keystore + signing config (debug builds only today), and a documented key-handling process outside the repo.
- **Gradle wrapper**: pin Gradle in-repo so builds are reproducible without a system install.
- **Tests**: at least Room migration tests (`MigrationTestHelper`) for every hop, plus a few ViewModel/repository tests. Off-device migration diffing is good but is not a substitute for instrumented tests.
- **On-device verification pass**: GPS, permission denial and re-request, map tiles, offline fallback, notification timing under battery saver, small and large screens, rotation, upgrade from an installed older build.
- **Tile source**: replace OpenStreetMap's public tiles with your own server or a licensed provider, and respect their attribution and usage policy.
- **Privacy policy + data safety form**: the app stores cat locations on-device and contacts a tile server. That has to be stated plainly, along with the "no analytics, no account" design.
- **Battery and background behaviour review**: `setAndAllowWhileIdle` is deliberate; confirm reminders are acceptable on aggressive OEM ROMs or document the trade-off.
- **Accessibility and localisation pass**: content descriptions for icons and photos, contrast check on peach/teal surfaces, and a decision on English strings (today the UI is Malay-only).
- **Licence**: choose one before publishing.

---

## Explicitly out of scope (for now)

- Account systems, social feeds, or a community wall.
- Background location tracking or movement histories for stray cats — markers only, on purpose.
- Advertising or any third-party analytics SDK.
- iOS.
