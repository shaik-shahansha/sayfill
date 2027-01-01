# Sayfill Keyboard for Android

Free, private, offline voice typing for Android in 75+ languages. Sayfill Keyboard is a voice-first Android input method (IME) plus a tabbed companion app. It opens on a large microphone panel by default and includes a built-in QWERTY panel with local swipe typing, so you can dictate, type or glide in standard text fields across chat apps, email, notes and mobile web forms. TinyASR recognizes speech on-device; audio is never saved or uploaded.

- Public page: <https://sayfill.com/mobile.html>
- Privacy policy: <https://sayfill.com/privacy.html>
- Release 1.0.0 artifacts (signed APK/AAB + SHA256): `android/release/` (local, gitignored)
- Store submission kit: [`../store/android/README.md`](../store/android/README.md)

## What is in this folder

| Path | Purpose |
|---|---|
| `app/` | Android application module: companion UI (`MainActivity`), IME (`ime/SayfillImeService`), dictation engine, model catalog/downloader, local notes, resources and JNI libraries |
| `core/` | Rust/JNI bridge crate (`sayfill_core`) over TinyASR; host example `examples/transcribe_wav.rs` |
| `third_party/tinyasr/` | Vendored TinyASR source at pinned commit `caecfc07cc1ebc5cc13337642ae7641c56455a6d` (Apache-2.0) |
| `scripts/generate-models.mjs` | Regenerates `app/src/main/assets/models.json` from TinyASR metadata and Sayfill locales |
| `scripts/build-native.ps1` | Rebuilds `libsayfill_core.so` for `arm64-v8a` and `x86_64` using the Android NDK |
| `keystore/`, `keystore.properties` | Local upload key and signing properties — **gitignored, never commit** |
| `release/` | Staged signed APK/AAB and checksums — **gitignored** |

## Build and run

### Requirements

- JDK 17 or newer (built and tested with JDK 21)
- Android SDK: platform 36, build-tools, platform-tools, emulator (for local testing)
- Android NDK 28.2.13676358 (only needed when rebuilding the Rust native library)
- Rust stable with targets `aarch64-linux-android` and `x86_64-linux-android`:
  `rustup target add aarch64-linux-android x86_64-linux-android`
- Node.js 18+ only for regenerating the model catalog

`local.properties` (with `sdk.dir=...`) is gitignored. Android Studio or `ANDROID_HOME` can also provide the SDK.

### Debug build

```powershell
cd android
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The Gradle wrapper pins Gradle 8.14 and AGP 8.13.1 / Kotlin 2.2.20 are resolved from the standard repositories. If your network intercepts TLS and the wrapper cannot download Gradle, use a locally installed Gradle 8.14 with `gradle assembleDebug` instead.

### Native library

Prebuilt `libsayfill_core.so` files for `arm64-v8a` and `x86_64` are in `app/src/main/jniLibs/`. After changing anything in `core/` or `third_party/tinyasr/`, rebuild and restage them before building the APK:

```powershell
cd android
.\scripts\build-native.ps1
```

On Linux/macOS, set `CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER` / `CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER` to the NDK clang wrappers, `CC_<triple>` and `AR_<triple>` similarly, then run `cargo build --release --target <triple>` in `core/` and copy the `.so` into `app/src/main/jniLibs/<abi>/libsayfill_core.so`.

Rust crate type is `cdylib` + `rlib`; JNI exports are `Java_com_sayfill_keyboard_core_TinyAsrNative_*`. Host smoke test (no Android needed):

```powershell
cd android/core
cargo run --release --example transcribe_wav -- <model.tzf> <silero_vad.onnx> <tinypar.tpar|-> <16k-mono.wav> <lang>
```

### Model catalog

`app/src/main/assets/models.json` describes 76 locales, 37 shared language packs and 3 helper files (`silero_vad.onnx`, `tinypar.tpar`, `tinylid.bin`). Regenerate from the repository root with:

```powershell
node android/scripts/generate-models.mjs
```

Pack and helper files are downloaded on demand over HTTPS from Hugging Face (`huggingface.co`), with a GitHub raw mirror fallback. No model files are bundled in the APK.

### Run on an emulator or device

```powershell
adb install -r android\release\sayfill-keyboard-1.0.0.apk
adb shell pm grant com.sayfill.keyboard android.permission.RECORD_AUDIO
adb shell ime enable com.sayfill.keyboard/.ime.SayfillImeService
adb shell ime set com.sayfill.keyboard/.ime.SayfillImeService
adb shell am start -n com.sayfill.keyboard/.MainActivity
```

Open the companion app, download a language pack, and tap the test pad to see the keyboard. For screenshots at Play's 9:16 size, run `adb shell wm size 1080x1920` (restore with `adb shell wm size reset`).

> Do not `adb shell am force-stop com.sayfill.keyboard` after selecting the IME: Android treats a force-stopped keyboard as unavailable and falls back to another keyboard (the app's setup status correctly reports “enabled — pick Sayfill” in that state).

## Signing and release

1. Create an upload keystore once (or use the existing local `keystore/sayfill-upload.jks` + `keystore.properties` generated for this release). **Back up both files and the password in a password manager; never commit them.** Losing the upload key can make future updates harder (Play App Signing upload key reset may be possible, but a local backup is the reliable path).
2. `keystore.properties` format (relative to `android/`):

   ```properties
   storeFile=keystore/sayfill-upload.jks
   storePassword=...
   keyAlias=sayfill-upload
   keyPassword=...
   ```

   When this file is absent, Gradle produces an unsigned release build; this is convenient for F-Droid/source builders.
3. Build:

   ```powershell
   cd android
   .\gradlew.bat assembleRelease bundleRelease
   ```

4. Stage and verify (use the latest build-tools):

   ```powershell
   copy app\build\outputs\apk\release\app-release.apk release\sayfill-keyboard-1.0.0.apk
   copy app\build\outputs\bundle\release\app-release.aab release\sayfill-keyboard-1.0.0.aab
   "%LOCALAPPDATA%\Android\Sdk\build-tools\<version>\apksigner.bat" verify --verbose --print-certs release\sayfill-keyboard-1.0.0.apk
   ```

5. SHA-256 checksums for the staged 1.0.0 artifacts are in `release/SHA256SUMS.txt`. The current signed release was built with cert SHA-256 `b39ec194ec8d50954a511a0da8f3e45b0916049af78311c58b7c9f307ac306c4` (RSA 4096, PKCS12).

Release notes and store copy live in [`../store/android/`](../store/android/). The complete go-live checklist is in [`../store/android/listing/release-checklist.md`](../store/android/listing/release-checklist.md).

## Architecture

```
MainActivity (companion app)                 SayfillImeService (Android IME)
  bottom tabs: General / Dictate / Languages / Notes   voice panel: header chips + mic + 5-key action row
  setup checklist, default-keyboard card                (Undo / Select all / Space / Backspace / Enter)
  Voice or QWERTY + swipe layout setting,               QWERTY panel: inline mic, swipe/tap keys,
  System / Light / Dark theme setting                   Select all / Voice / theme chips, symbols, hold-to-repeat ⌫
  language search + background pack download           in-keyboard language panel, header Share + theme toggle
  test pad (Dictate tab) with Share / Save note / Clear dark/light palette follows theme setting
  notes list with Share / Copy / Delete                 header Share for the last non-sensitive dictation
            \                                     /
             DictationManager (app singleton, single-thread executor)
               AudioRecord 16 kHz mono -> TinyAsrNative (JNI)
                 -> core/src/lib.rs -> TinyASR Session (on-device)
               events -> streaming word accumulator -> main-thread callbacks
```

- **MainActivity** uses a native mobile layout with a fixed bottom navigation bar and four tabs:
  - **General** walks through microphone permission, enabling the keyboard and setting Sayfill as the default keyboard (with explicit status and a system picker button), then offers a **Keyboard layout** setting (Voice default or QWERTY + swipe), a **Theme** setting (System default, Light or Dark), and a privacy summary.
  - **Dictate** is the in-app test pad: language chip, editable text box, Start/Stop speaking, and Share / Save note / Clear actions.
  - **Languages** has search, native + English names, pack size, download/use/selected states and on-device storage controls; downloaded packs are sorted first in the list, and remain first after a download completes or after pack removal. The in-keyboard language picker uses the same downloaded-first order. Pack downloads run on a background-priority thread; progress callbacks are throttled (~8/sec) and update only the active card/progress bar, so switching tabs and scrolling stay responsive while a pack downloads.
  - **Notes** toggles auto-save (off by default), saves the last test result, and lists local notes with Share, Copy and Delete plus Share all / Clear all.
- **SayfillImeService** hosts two panels. Voice is the default: microphone, status, language chip, Share, switch-to-QWERTY button, theme toggle and app shortcut, with Undo / Select all / Space / Backspace / Enter below. Tapping the keyboard icon opens the built-in **QWERTY** panel, whose Voice chip returns to the voice panel; the small round mic on the QWERTY toolbar dictates inline and a theme chip switches light/dark from either panel. Both panels and the app follow the System/Light/Dark theme setting (System follows the phone's dark mode); the keyboard toggle writes an explicit Light or Dark preference, and rebuilding keeps the current panel. Backspace deletes the current selection (or sends DEL) and repeats at 55 ms after 380 ms when held; **Select all** uses the editor's select-all action (with Ctrl+A/selection fallback) and then Backspace clears the block. The keyboard's Share button shares the last successful non-sensitive dictation.
- **QwertyView** is a custom-drawn 4-row QWERTY view with Shift, symbols page, space, enter, hold-to-repeat backspace, swipe input and light/dark palettes. **SwipeDecoder** matches the gesture path locally against a bundled 12,000-word English frequency list (`assets/glide/qwerty_en.tsv`); no network or cloud service is involved in typing or glide suggestions.
- **DictationManager** caches one loaded TinyASR model, streams 16 kHz mono PCM from `AudioRecord`, balances sessions across keyboard and test pad, and releases models for pack removal. Audio buffers live in memory only.
- **TinyAsrNative → core/src/lib.rs** loads model/para/VAD files from app-private storage, creates a TinyASR session, pushes PCM, finishes, and serializes events as JSON for Kotlin (`commit`, `replace`, `partial`, `eou`).
- **ModelStorage / ModelDownloader** keep packs under `files/models/` with atomic temp-file installs, expected-size checks, throttled progress callbacks and primary/fallback hosts.
- **LocalNotes** stores at most 200 text-only notes in `files/notes.json`; audio is never stored. Password/no-learning fields are skipped by the IME.
- **Prefs** stores selected locale, opt-in `saveDictations` (default `false`), `keyboardMode` (`voice` default or `qwerty`) and `themeMode` (`system` default, `light` or `dark`).
- Only `RECORD_AUDIO` and `INTERNET` are declared. `allowBackup=false`, `usesCleartextTraffic=false`, no analytics/ads/crash SDKs.

## Languages and models

The catalog exposes 76 locale entries (75 TinyASR languages plus a regional variant entry) mapped to 37 shared packs. One language is active per dictation session. Examples of shared packs: `en-ru-uk` (English, Russian, Ukrainian), `en-es-it-pt` (English, Spanish, Italian, Portuguese), `hi-mr-ur` (Hindi, Marathi, Urdu), `ta-te-kn-ml` (Telugu, Tamil, Kannada, Malayalam), `gu-bn-pa-si-or-as`, `fr-de`, `zh`, `id-ms`, `tt-ba`, `tr-az`, `th-lo`, `ku`. Helper files (`silero_vad.onnx`, `tinypar.tpar`, `tinylid.bin`) are shared across packs. See `app/src/main/assets/models.json` for URLs and sizes.

## Keyboard and companion-app decisions

### Open-source keyboard base

We evaluated MIT/Apache/GPL keyboard projects before writing code:

- **MIT:** [`wasi-master/wmkeyboard`](https://github.com/wasi-master/wmkeyboard) is the most complete modern MIT keyboard (Kotlin/Compose, privacy-first); [`rustemar/voice-keyboard`](https://github.com/rustemar/voice-keyboard) is the closest MIT voice-keyboard reference with TinyASR support; [`deepakness/TinyDictate`](https://github.com/deepakness/TinyDictate) is a direct MIT TinyASR peer; `kotlalipopus/Expressive-Keyboard` is MIT.
- **Apache-2.0:** FlorisBoard, AnySoftKeyboard.
- **GPL-3.0 (not MIT):** HeliBoard, Unexpected Keyboard, Sayboard. We did not copy GPL code, to keep Sayfill's MIT licensing clean.

For v1.0.0 Sayfill uses its own small, original IME rather than forking a full keyboard: it keeps the APK around 3.2 MB, makes TinyASR/JNI integration and privacy review simple, and avoids inheriting another project's feature surface or license obligations. The current build includes an original built-in QWERTY panel with tap typing, shift, symbols, hold-to-repeat Backspace and local glide typing; the swipe gesture matcher (`SwipeDecoder`) is also Sayfill code. For the glide dictionary we took a filtered 12,000-word subset of Voice Keyboard's FrequencyWords-adapted English list (`assets/glide/qwerty_en.tsv`, CC BY-SA 4.0; attribution and full license ship in `assets/glide/` and `THIRD_PARTY_NOTICES.txt`). No Voice Keyboard source code was copied. If a later release needs multi-language swipe dictionaries or richer suggestions, `wasi-master/wmkeyboard` remains the strongest MIT base to evaluate first (retaining its MIT notices).

### Why a companion app as well as a keyboard?

Android keyboards cannot reliably show onboarding, request runtime permissions, browse/download language packs, or present rich settings on their own. The companion app is therefore required for setup (microphone, enable/select default keyboard), pack management, the test pad, optional local notes, sharing, storage controls and privacy information. The keyboard itself stays lean: voice and QWERTY/swipe panels, language switcher, Share, Select all, Undo, Space, Backspace and Enter. The companion app uses native bottom tabs and icons rather than a scrolling web-style page. It is not a cloud client: there is no account, sync or upload.

### Recordings and notes: inspired by Memo/Wisper, not cloned

We reviewed [`io.memo.app`](https://play.google.com/store/apps/details?id=io.memo.app) (“Wisper AI”) as inspiration only. That product uses an Android `AccessibilityService` floating bubble, records audio for voice notes/meetings, stores audio/transcripts in the cloud, and adds AI summaries/rewrites. Sayfill deliberately does **not** copy that model:

- No `AccessibilityService`, no overlay bubble and no drawing over other apps.
- **No audio recordings are ever saved** on the device or in the cloud. Audio exists only as in-memory buffers during an active dictation session.
- **Notes are optional and off by default**, text-only, stored in app-private `files/notes.json`, capped at 200 entries, excluded from password/no-learning fields, and never uploaded. Android backup is disabled.
- No cloud audio, meeting transcription, AI summaries or account system in v1.0.0. Any future audio-library/cloud feature would require explicit opt-in, clear storage disclosures and an updated privacy policy; it is not part of this release.

## Privacy and security summary

- Microphone is used only while listening; Android shows the system microphone indicator.
- No audio files, no uploads, no analytics, no ads, no tracking, no account.
- The only network calls are language-pack/helper downloads over HTTPS from Hugging Face or GitHub, with a fallback mirror; request metadata (IP, user agent) is seen by those hosts as with any download.
- Notes, settings and packs live in the app-private sandbox; `allowBackup=false`, `fullBackupContent=false`.
- Password / no-learning fields are blocked from dictation and notes.
- Third-party notices are bundled in `app/src/main/assets/` (`TinyASR` Apache-2.0 full text and dependency summary; Voice Keyboard/FrequencyWords CC BY-SA 4.0 swipe dictionary notice and license under `assets/glide/`).

Full policy: <https://sayfill.com/privacy.html> (source: [`../privacy.html`](../privacy.html)).

## Testing

Validated on an Android 15 (API 35) x86_64 emulator with the signed release APK, and installed on a physical Samsung Galaxy S23 Ultra (Android 17, arm64-v8a) for owner testing:

- Release APK installs, launches, requests/uses microphone permission, and loads `libsayfill_core.so`.
- English (`en-ru-uk`) and Spanish (`en-es-it-pt`) packs download through the Hugging Face → GitHub mirror fallback, install atomically, and appear as offline-ready. A download was started and allowed to reach 98% while switching between General and Languages tabs; the UI and progress stayed responsive, confirming downloads no longer block the main thread. Switching packs works.
- Tabbed companion UI verified (General / Dictate / Languages / Notes bottom navigation): General setup checklist (microphone allowed, keyboard enabled, **Set Sayfill as default keyboard** with Default ✓ state), Keyboard layout segmented setting, Dictate test pad with sample text + Share/Save/Clear, Languages search + download/selected cards, language picker, Notes list with saved note, Share/Copy/Delete and Share all / Clear all, and share sheet launch from a note and from the Dictate tab.
- Built-in QWERTY verified in Android Settings search and the app test pad: tap typing (`hell o`), Shift (`H`), symbols page (`?123` / `ABC`), space and enter; swipe typing decoded **hello** and **thanks** correctly and inserted a trailing space; hold-to-repeat Backspace and direct **Select all** worked (selection highlight shown, then Backspace deleted the whole selected text in Settings search).
- Panel switching verified in both directions: voice header keyboard icon opens QWERTY; QWERTY **Voice** chip returns to the voice panel; QWERTY default setting persisted to the next keyboard open; inline mic in QWERTY showed “Listening… tap mic to stop”, dimmed the keys, and handled the emulator's no-speech case cleanly.
- Voice panel verified with header chips (language, Share, keyboard, app), Undo, Select all, Space, Backspace, Enter/Search, in-keyboard language picker, and status updates.
- Theme verified in the release build: General → Theme (System default / Light / Dark) rebuilds the app live with correct insets; choosing System and switching the system to dark mode turns both the app and keyboard dark; the keyboard's small theme toggle works from both voice and QWERTY panels, preserves the open panel, and updates the app's stored preference on return.
- Companion test pad dictation starts/stops cleanly; optional notes storage, share sheet, and UI list/copy/delete verified; notes default remains off.
- Host TinyASR `transcribe_wav` smoke test recognized synthetic English speech at ~69× real time.
- Android lint (`lintVitalRelease`) passes; signed APK verified with `apksigner`; `zipalign -P 16` passes; AAB contains both native ABIs.
- `npm test` at repo root includes mobile/store/SEO checks.

Not covered by automated tests: speech accuracy across all 37 packs, physical-device microphone acoustics, OEM keyboard-switcher quirks, Play Console review (owner action). Real-speech dictation verification is pending on the physical phone. See [`../store/android/listing/release-checklist.md`](../store/android/listing/release-checklist.md).

## Known limitations (v1.0.0)

- Swipe typing uses a bundled English dictionary only; other languages get tap typing on the built-in QWERTY panel. Tap and swipe both work offline.
- One language per dictation session; language switching is manual.
- Standard Android text fields only; password fields are blocked, and custom-drawn/canvas editors may not accept keyboard input.
- Initial language pack needs internet (30–40 MB per pack; shared across related languages).
- Android 8.0+ only; no iOS app, audio recording library, cloud sync, meeting transcription or AI summaries in this release.
- TinyASR accuracy varies with language, microphone and noise; review important text before sending.

## License

Sayfill code is MIT licensed (see repository `LICENSE`). Vendored TinyASR is Apache-2.0 (`third_party/tinyasr/LICENSE`). Model files are downloaded from Telegram Messenger's TinyASR distribution on Hugging Face. The swipe dictionary (`assets/glide/qwerty_en.tsv`) is a CC BY-SA 4.0 subset derived from Voice Keyboard's FrequencyWords-adapted English list; see `app/src/main/assets/THIRD_PARTY_NOTICES.txt` and `app/src/main/assets/glide/`.
