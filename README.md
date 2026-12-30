# Velo

Velo is a native Android, offline-first semantic document and receipt vault (`com.velo.vault`). It uses Kotlin, Jetpack Compose, Room with SQLCipher, bundled ML Kit Latin/Devanagari OCR, MediaPipe Universal Sentence Encoder embeddings, and optional on-device Gemini Nano answers.

## Privacy model

- The final APK is inspected in CI. `INTERNET`, `ACCESS_NETWORK_STATE`, camera, and broad storage/media permissions are removed from the merged manifest and cause a failed build if they return.
- Document pages are encrypted with an Android Keystore AES-GCM key. The SQLCipher passphrase is wrapped by that key and is never stored as plaintext in preferences.
- Imports and camera captures use system pickers or the system camera app. Velo does not request broad storage or camera permission.
- Backup is one ZIP containing an authenticated AES-GCM/PBKDF2 encrypted payload. Import validates every ZIP path, decrypts and validates the complete payload, stages encrypted pages, and only then replaces the vault in one database transaction.
- Gemini Nano is optional and hidden/unavailable where AICore does not support it. Semantic and keyword search remain available without it.

## Build

The repository includes a Gradle 8.13 wrapper and a debug-only PKCS12 signing key so repeated debug installs keep the same vault. The Universal Sentence Encoder is **not** committed: `downloadUseModel` fetches the official model during the build, verifies SHA-256 `89ad3c74175dd8caa398cc22b657296d94302d20c525c12b58b29420f7249749`, and stores it uncompressed in assets.

```bash
./gradlew testDebugUnitTest assembleDebug
```

GitHub Actions (`.github/workflows/build-apk.yml`) runs the same tests and build with JDK 17 and Android SDK 36, checks the final APK permissions, and uploads `app-debug`.

## Tests

Plain JVM tests cover strict date and INR parsing, calculated-expiry labeling, deterministic chunking, hybrid ranking, embedding BLOB conversion, encrypted backup round-trip, wrong-passphrase rejection, and ZIP path traversal rejection.

## Device notes

The ML Kit scanner needs Google Play services, at least 1.7 GB RAM, and a one-time system download. OCR quality, semantic ranking, biometrics, AGSL rendering, background re-locking, sharing, and SAF backup restore need a real-phone pass. Gemini Nano availability depends on the device and Android AICore. No cloud service is required by the vault itself.
