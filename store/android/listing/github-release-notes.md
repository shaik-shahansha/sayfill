# Sayfill Keyboard v1.0.0 for Android

**Free, private, offline voice typing in 75+ languages — in any standard text field on Android.**

Sayfill Keyboard v1.0.0 is the first Android release: a voice-first keyboard (IME) with a built-in QWERTY + swipe panel, plus a native tabbed companion app. It uses the on-device [TinyASR](https://github.com/dkaraush/tinyasr) engine through a Rust/JNI bridge, so your speech is recognized on your phone and never uploaded. No account, ads, analytics or recordings. MIT licensed app code; TinyASR is Apache-2.0; swipe dictionary is CC BY-SA 4.0 (see Credits).

- Website: <https://sayfill.com/mobile.html>
- Privacy policy: <https://sayfill.com/privacy.html>
- Play Store: <https://play.google.com/store/apps/details?id=com.sayfill.keyboard> (planned after testing)
- Testing download: <https://sayfill.com/mobile.html#install> → signed APK attached to this GitHub Release (`android-v1.0.0`)
- Source: <https://github.com/shaik-shahansha/sayfill/tree/main/android>

## Highlights

- **Voice typing in any app:** works in standard text fields wherever Android lets you pick Sayfill Keyboard — chat apps, email, social apps, notes and mobile browser forms. Password/no-learning fields are blocked.
- **Voice or QWERTY + swipe:** opens on the large microphone panel by default; tap the keyboard icon for a built-in QWERTY layout with Shift, symbols, a small inline-dictation mic and local swipe typing (bundled English dictionary). Choose Voice (default) or QWERTY + swipe as the opening layout in General settings; after that the keyboard remembers whichever panel you used last, even after sending a message or reopening it in another app. Taps in the side gaps next to `a` and `l` (and between keys) register the nearest key.
- **Light and dark themes:** choose System (default, follows your phone), Light or Dark in General → Theme for both the app and keyboard. A small theme toggle in the keyboard header switches instantly on both voice and QWERTY panels and remembers your choice.
- **75+ languages, 37 shared packs:** English, Hindi, Arabic, Spanish, Portuguese, Bengali, Russian, Japanese, French, German, Urdu, Indonesian, Malay, Punjabi, Marathi, Telugu, Tamil, Kannada, Malayalam, Chinese, Cantonese, Turkish, Vietnamese and more. Related languages share packs such as `en-ru-uk`, `hi-mr-ur`, `en-es-it-pt`, `ta-te-kn-ml`.
- **Offline after one download:** ~3.2 MB app; download a 30–40 MB language pack once over HTTPS (Hugging Face with GitHub raw mirror fallback), then dictate in airplane mode. Downloads run in the background with throttled progress so the app stays responsive.
- **Private by design:** audio is processed in memory by TinyASR and discarded when dictation stops. No audio files, no cloud, no Sayfill server, no account, no trackers.
- **Native tabbed companion app:** General (setup checklist + explicit Set Sayfill as default keyboard step, layout setting), Dictate (test pad with Share / Save note / Clear), Languages (search, sizes, background download, storage), and Notes (auto-save off by default, Share / Copy / Delete, Share all / Clear all).
- **Reliable keyboard controls:** immediate Backspace with hold-to-repeat, direct Select all (then Backspace clears the selection), Undo, Space and Enter; QWERTY auto-capitalizes the first letter of a field/sentence; header Share shares the last successful non-sensitive dictation.
- **Auto-stop after pause:** on by default (3 seconds of silence, choose 2 / 3 / 5 seconds in General → Auto-stop after pause, or turn it off). The transcript is kept and inserted as usual — handy when using the floating mic or the voice panel without reaching for Stop.
- **Optional local notes — off by default:** text-only transcripts in private app storage (max 200), no audio, no upload, backup disabled. Share individual notes or all notes via the Android share sheet.
- **Release quality:** Android 8.0+ (minSdk 26, targetSdk 36), arm64-v8a + x86_64, 16 KB page aligned, zipaligned, signed with RSA 4096 upload key. Only `RECORD_AUDIO` and `INTERNET` permissions.

## Downloads

| Artifact | Size | SHA-256 |
|---|---:|---|
| `sayfill-keyboard-1.0.0.apk` | 3,247,284 bytes | `cbc91fa916227d06938c10d179598f1e8a1021510270f2b59d511a4e3deaf26b` |
| `sayfill-keyboard-1.0.0.aab` | 1,995,440 bytes | `a0dc1fb910b5d9e8aa50426840fbdebe6fa3e4b0b7bb9c0d5f5981ea2dae3dc6` |

Verify after download:

```powershell
Get-FileHash sayfill-keyboard-1.0.0.apk -Algorithm SHA256
# expected: CBC91FA916227D06938C10D179598F1E8A1021510270F2B59D511A4E3DEAF26B
```

> The APK is signed with the project's local upload key (`CN=Sayfill Keyboard`, RSA 4096, cert SHA-256 `b39ec194ec8d50954a511a0da8f3e45b0916049af78311c58b7c9f307ac306c4`). If you install from this APK and later move to Google Play, Play App Signing may use a different signing certificate, so Android may require uninstalling first. Back up your notes before switching.

## Install on Android

1. Download `sayfill-keyboard-1.0.0.apk` (allow installing unknown apps for your browser/file manager if prompted).
2. Open the app, tap **Allow** for microphone.
3. On **General**, tap **Enable** for Enable Sayfill Keyboard, then **Choose** for Set Sayfill as default keyboard and pick **Sayfill Keyboard**.
4. Open the **Languages** tab and download your language pack (Spanish is ~34 MB; related languages share a pack). Downloads continue while you browse tabs.
5. On the **Dictate** tab, tap **Start speaking** to test first (Share / Save note / Clear are right there), then use any app with Sayfill Keyboard.
6. To type by hand, tap the keyboard icon in the voice header to open built-in QWERTY; swipe or tap, use the small mic for inline dictation, and tap **Voice** to return. QWERTY auto-capitalizes the first letter of a field or sentence. The keyboard reopens in whichever panel you used last, even after sending a message. In **General → Keyboard layout** you can make QWERTY + swipe or Voice the default opening panel. **General → Theme** sets System/Light/Dark, and the half-circle theme toggle in the keyboard header flips light/dark instantly. **General → Auto-stop after pause** stops listening automatically after 2/3/5 seconds of silence (on by default, 3 seconds).

For Play Internal testing install `sayfill-keyboard-1.0.0.aab` through Play Console instead.

## What was tested for this release

- Signed release APK installed and launched on Android 15 (API 35) x86_64 emulator; final signed APK also installed on a physical Samsung Galaxy S23 Ultra (Android 17, arm64-v8a) for owner testing.
- English (`en-ru-uk`) and Spanish (`en-es-it-pt`) packs downloaded through primary/fallback hosts; language switching and picker verified. Download progressed to 98% while switching General ↔ Languages tabs with no freeze.
- Native companion UI verified: General setup + default-keyboard card + Keyboard layout selector, Dictate test pad with sample text and Share/Save/Clear, Languages search/download/storage, Notes list with saved note, Share sheet, Copy/Delete, Share all/Clear all.
- Keyboard rendered with correct nav insets in Android Settings search and the app test pad. QWERTY tap typing (`hell o`), Shift (`H`), symbols page, space and Enter verified; swipe typing correctly decoded **hello** and **thanks**; Select all highlighted text and Backspace cleared it; backspace hold-to-repeat verified; QWERTY default persisted to the next keyboard open; QWERTY Voice chip returned to the voice panel; inline mic showed listening/stop/no-speech states cleanly. Last-panel retention (switch to QWERTY and it stays active when the keyboard reopens after closing until Voice is tapped) and row-gap key taps (gaps before `a` / after `l` type those keys) were verified on the Android emulator in Settings search; chat-app send/reopen behavior uses the same keyboard reopen path and is pending a final physical-phone check.
- Theme verified: General System/Light/Dark (System default), system dark-mode following, and the keyboard theme toggle from both voice and QWERTY panels (preserving the open panel). Marketing screenshots, OG image and Play feature graphic were refreshed with real chat-app captures (voice panel and QWERTY reply draft), natural Dictate/Notes text, downloaded-first Languages and a dark-theme capture.
- Host TinyASR smoke test transcribed synthetic speech at ~69× real time.
- `lintVitalRelease`, `apksigner verify`, `zipalign -P 16` and AAB native-lib checks passed.
- Automated `npm test` (web widget + mobile/store/SEO tests) passed.

**Real-speech dictation on a physical phone is still being verified by the owner.** Please report issues with device model, Android version, app and language at <https://github.com/shaik-shahansha/sayfill/issues>.

## Known limits in v1.0.0

- Swipe typing uses a bundled English dictionary; tap typing and voice work in all supported languages.
- One language per dictation session; no automatic mid-sentence mixing.
- Language pack needs one online download (30–40 MB each) before offline use.
- Standard text fields only; some custom-drawn/canvas editors may not accept keyboard input.
- Android 8.0+ only; no iOS app, audio recording library, cloud sync, meeting transcription or AI summaries.
- Accuracy varies by language, microphone and background noise; review important text before sending.

## Credits

- TinyASR by dkaraush and contributors — Apache-2.0; models from Telegram Messenger's TinyASR distribution.
- Swipe dictionary: filtered English subset from Voice Keyboard's FrequencyWords-adapted list (Voice Keyboard code MIT; dictionary data CC BY-SA 4.0, derived from FrequencyWords by Hermit Dave). License and notices ship in `android/app/src/main/assets/glide/`.
- Rust JNI bridge dependencies — see `THIRD_PARTY_NOTICES.txt` in the app assets and repository `THIRD_PARTY_NOTICES.md`.
- Sayfill code — MIT License, by Shahansha Shaik.

## Support

- Issues: <https://github.com/shaik-shahansha/sayfill/issues>
- Website: <https://sayfill.com/mobile.html>
- Privacy: <https://sayfill.com/privacy.html>

Please do not include passwords, private messages or audio in public issues.
