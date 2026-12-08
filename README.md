# Cellar

Personal wine cellar app for Android. Works fully offline: all data stays on the phone.

## Features (v0.1)
- Wines: producer, cuvée, vintage, colour, appellation, region, grapes, drink window, price, notes.
- Label scan: photo (camera or gallery) → on-device OCR (Google ML Kit) → pre-filled form.
- Cellar map: racks with rows × columns; tap a slot to place, move or drink a bottle.
- History: each bottle drunk, with date, 1–5 stars and a note.
- Backup / restore: one .zip (data + label photos). Save it to kDrive, Drive or the NAS.

## Build
GitHub Actions builds the APK on every push to `main`
(Actions → latest run → Artifacts → `Cellar-apk`). Install it on the phone and allow
"install unknown apps" for your browser or file manager.

Local build (Android Studio, or Gradle 8.11 + Android SDK 35):
`gradle :app:assembleRelease`

## Tech
Kotlin, Jetpack Compose, Room (SQLite), CameraX, ML Kit Text Recognition.
