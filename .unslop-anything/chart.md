# Chart

Stack: Android app `com.kucingkita.app` v0.6.0 — Kotlin 2.2.10, Jetpack Compose (BOM 2024.09.00, Material 3), AGP 8.5.2, Gradle 8.9, compileSdk/targetSdk 34, minSdk 26, JVM target 17, Room 2.7.2. Package `com.kucingkita.app`, single `:app` module.
Platforms: Android phone (minSdk 26; tablets/foldables/other form factors untested and not specifically supported)
Visits: off (template web terminology; this is a native Android app with no web visits or visit log — all data stays on device)

## Top tasks
1. Log feeding and sightings for community cats at a feeding spot (Beranda "Aksi pantas" / Spot detail "Makan hari ni")
2. See who needs attention today — unfed spots, water not recorded, TNR follow-ups, cats unseen too long (Beranda "Spot perlu perhatian", Peringatan)
3. Keep owned cats' records: feeding schedule/log, weight, vet reminders (Kucing Aku detail, Kalendar)

## Users and context
Malaysian cat caretakers, many feeding strays outdoors. One-handed, outdoors, attention split, cats waiting: checks are quick glances, logging is big taps. First screen must answer "who needs me today?".

## Brand
- Color: light-only palette from `ui/Theme.kt` (only `lightColorScheme`; no `darkColorScheme` or `isSystemInDarkTheme` since v0.2):
  - Surfaces: Cream `#FFF8EE` (background/surface), CardCream `#FFFCF7` (cards), Peach `#FCE8D0` (primaryContainer/surfaceVariant), TealLight `#D6F0EA` (secondaryContainer).
  - Brand/accent: Orange `#E8761E`, Teal `#2E9E8F`; filled actions ActionOrange `#B74B05`, ActionTeal `#08796D`; text Brown `#4A1F0A`.
  - Text/status tokens: TextOrange `#A34300`, TextTeal `#067064`, TextMuted `#6B5A4C`, LateText `#A32A1E` / LateBg `#FBE0DC`, RecoveryText `#7A5A00` / RecoveryBg `#FDF3D5`, Hairline `#144A1F0A`; calendar Hari jadi marker `#8C4A1E` (local `EvType.BDAY` in `ui/CalendarUi.kt`).
  - Shapes: RoundedCornerShape 6 / 10 / 12 / 16 / 20dp (extraSmall → extraLarge).
- Type: no custom `fontFamily` and no bundled font files in `res/`; platform default sans (Roboto on Android) through the Material 3 type scale. `TabularNums` uses `fontFeatureSettings = "tnum"` for weights, times and counters.
- Keep: paw wordmark (orange "Kucing" + teal "Kita"); cream/orange/teal palette; Malay-first plain-spoken copy ("Cth. belakang Blok A, dekat tong sampah" is the house hint style); paw-print markers for today's feeding (filled = dah makan, outlined = belum) — signature, shape+count, never colour alone
- Style: none yet (custom theme; do not drift to a template/Material seed look)

## Accepted
- §2.7 empty feed amount (P1): omit the unit when the amount is empty and render `{food}` only; reason: the notification "Dah bagi makan" action legitimately logs an empty amount by design (Item 4), so requiring/blocking save would break it. Decider: Lead (for Faris), 2026-12-24.
- Dark theme / §7 dark screencaps: PROPOSED WAIVER/flag — the app is light-only by design since v0.2 (only `lightColorScheme`, no `darkColorScheme`/`isSystemInDarkTheme`), so dark screencaps are impossible without designing a new dark theme, which is a restyle/new-design decision for Faris. No dark theme is built in the unslop passes; Reviewer captures night-mode evidence (unchanged light UI) for the record. Decider: Lead (for Faris), 2026-12-24.

## Off limits
- Business logic, data flow, analytics: UI passes never change these
- Navigation structure: only per the approved unslop spec decisions (stable 5-tab bar, single mode switch on Beranda) — overturn only by recording a new decision here
- Add/change screens owned by another team: coordinate, do not restyle unilaterally
