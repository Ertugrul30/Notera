# Notera

Notera is a local-first handwriting and note-taking app for Android tablets, built with Kotlin, Jetpack Compose, and Material 3.

## Features

- Vector ink with multiple pen types, pressure curves, eraser modes, and shape recognition
- Notebooks, layers, page formats, templates, selection/lasso tools, stickers, and study tapes
- Turkish handwriting recognition with ML Kit Digital Ink, plus text recognition and document scanning
- Audio recording synced with notes
- PDF and image export, versioned open note format (`.ink.json`) export/import, full ZIP backup, and optional Google Drive backup
- In-app update checks against GitHub Releases

## Requirements

- Android 8.0 (API 26) or newer
- JDK 17
- Android SDK Platform 35 (compile SDK)

## Build

The project includes the Gradle wrapper, so no local Gradle installation is required.

```bash
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Release build

Release builds are signed with a local keystore that must never be committed. Create a `keystore.properties` file in the project root (it is gitignored) with:

```properties
storeFile=keystore/notera-release.jks
storePassword=...
keyAlias=notera
keyPassword=...
```

Environment variables `NOTERA_STORE_PASSWORD`, `NOTERA_KEY_ALIAS`, and `NOTERA_KEY_PASSWORD` take precedence over the properties file. Then run:

```bash
./gradlew assembleRelease
```

## Tests

```bash
./gradlew testDebugUnitTest
```

CI runs unit tests and builds the debug APK for every pull request and push to `main`.

## Project structure

```text
app/src/main/java/com/inknote/app/
├── audio/         Audio recording and note synchronization
├── data/          Room database, entities, DAOs, repository, serialization, preferences
├── export/        PDF, backup, Google Drive, open note format, image, and document import/export
├── model/         Strokes, shapes, layers, stickers, tapes, and canvas models
├── recognition/   ML Kit handwriting recognition, OCR, and document scanning
├── security/      Notebook PIN hashing and verification
├── tools/         Lasso, scribble erase, and shape recognition helpers
├── ui/            Compose screens, components, canvas rendering, and theme
├── update/        GitHub Releases update checker and APK downloader
└── viewmodel/     Editor, home, and settings state management
```

## Permissions and privacy

Notes are stored locally on the device in a Room database and app-private files.

- `INTERNET`: downloads the ML Kit Turkish handwriting model on first use, checks GitHub Releases for updates, and supports optional Google Drive backup.
- `RECORD_AUDIO`: records audio attached to notes (optional feature).
- `REQUEST_INSTALL_PACKAGES`: installs APK updates downloaded from this repository's GitHub Releases.

Google Drive backup is opt-in and uses the `drive.file` scope, so Notera can only access files it creates in the user's Drive. Backup archives are uploaded unencrypted to the user's own Drive.

## Contributing

Open an issue or pull request on GitHub. Please keep changes focused and include tests for logic changes.

## License

Notera is licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE).
