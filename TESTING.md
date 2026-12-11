# KucingKita v0.5.1 device checklist

Use the debug APK on a test phone or emulator with disposable data first. To exercise the upgrade, install it over the existing v0.5.0 app. If Android reports a signing conflict, stop and keep the installed app and its data. A differently signed APK cannot update the installed copy.

| Check | Steps and expected result |
| --- | --- |
| In-place upgrade | On v0.5.0, create an owned cat and a stray with photos, an owned feeding schedule, a spot schedule, a group meal and two sightings. Install v0.5.1 as an update without uninstalling or clearing storage. Check that **Profil** displays **KucingKita v0.5.1**. Reopen both modes and check the records, photos, schedules, linked spots and selected mode. Force-stop and reopen to verify persistence. If a disposable v0.4 install is available, repeat with a stray linked to a spot you delete before upgrading. The old meal survives with no spot link. |
| Owned-cat care | Create or edit a profile with a photo and birthday. Add a feeding log, schedule, weight entry and vet record. Mark the vet item done and reopen it. Check the calendar month, day details, birthday and feeding, weight and vet entries. Switch between two cats and check that the records follow the selection. |
| Stray profiles and history | Add a stray with a photo, linked spots, a health note and a caretaker. Add two sightings, edit the older one and confirm the newest still determines when the cat was last seen. Open two different map markers in turn and verify each opens the correct profile or spot. |
| Individual and group feeding | Save one individual meal, then a group meal with one cat marked **Makan**, one **Hadir** and one absent. Add an unidentified cat, water and cleaning. Check feeding history and the two spot care logs. Repeat a meal for the same cat and confirm the count of identified cats stays the same. A present-only session should leave a spot needing attention. Check future records and the next local midnight against the dashboard totals. |
| GPS | On a fresh install, deny location in both the form and map picker. Check the message and save with a location description. Try location switched off, approximate permission and precise permission. Check the progress indicator and accuracy in metres when returned. Reopen a saved GPS record and verify that the label and accuracy persist. Pan the map and confirm that the new point is labelled as manually chosen. Open a blank picker and verify the default centre cannot be saved. |
| Maps and offline | With internet, open spot and sighting maps and switch between them. Try a slow connection, then turn off Wi-Fi and mobile data. Confirm that the list appears, can scroll beyond eight entries, and opens records including archived locations. Reconnect and check that the map loads again. Check **Cuba lagi** after a tile failure. In airplane mode, add and reopen a feeding record, a sighting with a plain-text location and a spot with no coordinates. |
| TNR and notifications | Save each TNR state, a follow-up date and a TNR note. Check the board, dashboard, and in-app follow-up list. Allow notifications and verify owned-cat and active-spot feeding alarms with the app backgrounded, plus a due vet reminder. Reboot to check restoration. Archive a scheduled spot and confirm its alarm is suppressed. Reactivate it and verify its schedule resumes. Repeat once with notifications denied, where supported. |
| Layout and branding | Use a narrow display and larger Android font and display sizes. Inspect navigation labels, dashboard actions, the calendar, profile actions, spot editor, location picker, TNR form and delete dialog. Check that controls remain reachable with the keyboard open, text wraps or scrolls, and dialog surfaces use the cream palette. |

## Unreleased: neuter, sex and stray age checklist

Use the debug APK from `feat/home-neuter-sex-age` on a test phone or emulator with disposable data first. This build adds Room schema v7, so also repeat the in-place upgrade check.

| Check | Steps and expected result |
| --- | --- |
| Upgrade keeps cats | Install over the existing app without uninstalling or clearing storage. Every existing owned cat opens with **Status neuter: Tak pasti**; names, breed, birthday, photos and all records are unchanged. Force-stop and reopen. |
| Owned-cat neuter status | Edit one cat. Set **Belum neuter**, save, reopen Edit Profil and the **Ringkasan** tab. Repeat for **Dah neuter** and **Tak pasti**. The picker and the Ringkasan row agree each time. |
| Sex selector, both dialogs | Open Edit Profil for an owned cat and for a stray. Both show the same three segments: **Tak pasti / ♂ Jantan / ♀ Betina**, equal width, equal height, one centred line; **Betina** must not wrap or grow taller. Select each option in turn, save and reopen; the selection persists. A cat saved earlier as Jantan or Betina still shows that value, and an empty/unknown value shows Tak pasti. |
| Stray age, years only | Edit a stray, pick **Tahun 2** and **Bulan 0**, save. The profile shows **2 tahun**. Reopen the dialog: 2 / 0 is selected. |
| Stray age, months only | Pick **Tahun 0** and **Bulan 3**, save. The profile shows **3 bulan**. Reopen: 0 / 3. |
| Stray age, both | Pick **Tahun 2** and **Bulan 3**, save. The profile shows **2 tahun 3 bulan**. Reopen: 2 / 3. |
| Stray age, Tak pasti | Set **0 tahun 0 bulan**, save. The profile shows **Tak pasti** and `estimatedAge` is empty. Reopen: 0 / 0. |
| Stray age, existing value | On a stray that already says **4 tahun 10 bulan**, open Edit Profil. The dropdowns show 4 / 10. Save without changing them; the profile still says **4 tahun 10 bulan**. Also try an old odd value such as `2-3 tahun`: the dialog shows Tak pasti and does not crash. |
| Home-cat age unchanged | An owned cat with a birth date still shows the birth-date picker and the calculated age (for example **4 tahun 10 bulan**) in the dialog and profile. |
| No-crash regression | Add and edit an owned cat and a stray, switch modes, open and close both delete dialogs, then reopen the app. No crash and no lost records. |

## Automated checks

Run these from the repository root with the Android SDK and Gradle configured.

- `gradle assembleDebug testDebugUnitTest lintDebug`
- `python3 -B -m unittest discover -s tests -v`
- Build the test APK with `gradle assembleDebugAndroidTest`. Install both debug APKs on a disposable Android target, then run `adb shell am instrument -w com.kucingkita.app.test/com.kucingkita.app.DatabaseRegressionRunner` for the Room transaction regression. It injects a failure after the first spot-care insert and verifies that no meal, participant or care log remains before retrying successfully.
