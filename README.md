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
and publishes it as a Release: https://github.com/jagica/wine-cellar/releases/latest
Download the .apk on the phone, open it, and allow
"install unknown apps" for your browser or file manager.

Local build (Android Studio, or Gradle 8.11 + Android SDK 35):
`gradle :app:assembleRelease`

## Tech
Kotlin, Jetpack Compose, Room (SQLite), CameraX, ML Kit Text Recognition.

## Author
Jacques Gilbert ([jagica](https://github.com/jagica))
