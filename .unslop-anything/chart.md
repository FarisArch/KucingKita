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
- §1.1 Log Sighting sheet font-2.0 wording — amended wording accepted: the behaviour pills are tappable at open at default text size, and scroll-clear at font scale 2.0; clipping cannot yield (§1.1 done-when stands: nothing clipped or hidden under the fixed Batal/Simpan bar at any scroll position). 2.0 screencaps are attached: `B-sighting-font2-fresh-open.png` and `B-sighting-font2-scrolled-bottom.png` (copied into `kucingkita-unslop-p0-delivery/`); field order and instruction meaning unchanged. Decider: Faris, 2026-12-24 (seq4509).
- §1.2 Calendar grayscale — colour-only waiver vetoed. Shape, not colour, must separate Vet from Makan: Vet = filled circle (ActionOrange), Makan = filled square (ActionTeal), Berat = hollow ring (Brown), Hari jadi = diamond. Distinguishable in grayscale, including the selected orange day cell and the legend, is the floor. Decider: Faris, 2026-12-24 (seq4509).
- Dark theme / §7 dark screencaps — DEFERRAL (permanent waiver denied). Dark theme is deferred to the P1 exit gate (before release/UI sign-off, §7) and is not built in this unslop pass; dark screencaps are a P1 exit gate. When built, dark must be a designed palette, not a rushed inversion. Expiry: P1 exit gate. Decider: Faris, 2026-12-24 (seq4509).
- Detector waiver — the 12 pre-existing noticeable findings at baseline `89f94fc`/`e148d7d` are waived: 11x `unvirtualized-list` (`FeedDialogs.kt:136`; `Screens.kt:181,311,371,460,609`; `SightingDialogs.kt:94`; `SpotScreens.kt:158,442`; `StrayScreens.kt:117,374`) and 1x `fixed-text-size` (`CalendarUi.kt:87`). Reason: pre-existing list-virtualisation/performance refactor, out of unslop UI scope. Dated 2026-12-24, decider Faris. The waiver covers ONLY these 12 at that baseline; zero NEW findings remains the gate for everything P1 introduces. Decider: Faris, 2026-12-24 (seq4509).
- TalkBack — stays "unverified" (not upgraded to passed). Real-device TalkBack proof over the §3-changed screens is a P1 exit gate. Decider: Faris, 2026-12-24 (seq4509).

## Off limits
- Business logic, data flow, analytics: UI passes never change these
- Navigation structure: only per the approved unslop spec decisions (stable 5-tab bar, single mode switch on Beranda) — overturn only by recording a new decision here
- Add/change screens owned by another team: coordinate, do not restyle unilaterally
