# Sayfill Keyboard for Android — Changelog

All notable changes to the Android app are listed here. The web widget, Chrome extension and npm package use their own version track (`v0.4.0` at the time of this release).

## 1.0.0 — first public release (1 January 2027)

### Voice keyboard
- Voice-first Android IME (`com.sayfill.keyboard`) that works in standard text fields across apps and mobile browsers once selected as the Android keyboard; opens on the large microphone panel by default.
- On-device TinyASR engine via Rust/JNI for `arm64-v8a` and `x86_64`; no audio leaves the device and no audio files are written.
- Streaming word insertion while speaking, with Undo, Select all, Space, Backspace and Enter keys (Enter respects the editor's Search/Go/Send action). Optional **auto-stop after pause** setting (on by default, 2/3/5 seconds of silence) finishes dictation automatically after you stop speaking, both in the keyboard and the Dictate test pad.
- Backspace is immediate on touch-down, supports hold-to-repeat, and deletes the current selection (including after Select all).
- Share button in the keyboard header shares the last successful non-sensitive dictation via the Android share sheet.
- In-keyboard language panel listing all 76 locales; switching languages is one tap. Downloaded packs can be chosen offline; undownloaded ones open Sayfill to download.
- Secure password / no-learning fields are blocked from dictation and notes.
- Microphone state, listening indicator and cancel/stop handling; clean no-speech handling.

### Built-in QWERTY and swipe
- Second keyboard panel with a full QWERTY layout, Shift, `?123` symbols page, Space, Enter and hold-to-repeat Backspace, so you can type without leaving Sayfill.
- Voice header keyboard button opens QWERTY; QWERTY's Voice chip returns to the voice panel; QWERTY's small microphone button dictates inline from the keys. The keyboard remembers the last panel you used (voice or QWERTY) and reopens in it in every app, including after sending a message in chat apps; picking a layout in General still sets the starting panel.
- Row-aware key hit testing: taps in the side gutters before `a` and after `l`, and in small gaps between keys, type the nearest key in that row instead of being ignored.
- Sentence-aware auto-capitalization in QWERTY mode: the first letter of an empty field or new sentence is automatically capitalized (including the first letter of a swipe-typed word), while password/email/URL/phone fields are excluded and manual Shift still overrides.
- Local swipe (glide) typing over a bundled 12,000-word English frequency list (`assets/glide/qwerty_en.tsv`, CC BY-SA 4.0 derived from Voice Keyboard/FrequencyWords; notices included). Tap and swipe both work offline.
- Keyboard layout setting in the companion app: Voice (default) or QWERTY + swipe; applies next time the keyboard opens.

### Theme
- System (default), Light and Dark theme options in General → Theme for both the companion app and the keyboard; System follows the phone's dark mode.
- Small one-tap light/dark toggle in the keyboard header on both the voice and QWERTY panels. It preserves the open panel and writes an explicit Light or Dark preference (choose System in General to return to automatic mode).
- Dark palettes for the app tabs, dialogs, keyboard panels, swipe trail and QWERTY keys, with matching status/navigation bar icon contrast.

### Companion app
- Native mobile UI with fixed bottom navigation and four tabs:
  - **General** — setup checklist with explicit "Set Sayfill as default keyboard" step, Keyboard layout selector, and privacy summary.
  - **Dictate** — dedicated in-app test pad with language chip, Start speaking, and Share / Save note / Clear.
  - **Languages** — search by language or pack ID, downloaded packs sorted first (also in the keyboard language picker), 76 locales across 37 shared packs, honest download sizes, download progress, storage controls.
  - **Notes** — auto-save toggle (off by default), Save last test result, local note cards with Share / Copy / Delete, Share all / Clear all.
- Language pack downloads run asynchronously on a background-priority thread with throttled progress updates, so tabs and scrolling stay responsive during downloads (fixed app freeze while downloading).
- In-app Share actions for test-pad results and individual/all notes via Android's share sheet.
- 76 locales across 37 shared TinyASR language packs; HTTPS downloads from Hugging Face with GitHub raw mirror fallback, atomic install, and remove-pack controls.
- Optional Notes (off by default): auto-save keyboard dictations in non-sensitive fields or save the last test result; text-only local JSON storage; no audio, no cloud backup (`allowBackup=false`).
- Privacy summary, storage usage, and links to sayfill.com privacy/source.
- Edge-to-edge Android 15+ inset handling, light system-bar icons, accessible buttons and language list.

### Release and documentation
- Android 8.0+ (minSdk 26), targetSdk 36; direct boot not required; only `RECORD_AUDIO` and `INTERNET` permissions; cleartext HTTP disabled.
- Signed release APK and AAB produced with a local upload key (keystore and passwords are gitignored and must be backed up by the maintainer).
- Public `mobile.html` landing page, `privacy.html` policy, sitemap and deploy update; store listing, Data Safety, content rating, SEO, refreshed screenshots, icon and feature graphic prepared under `store/android/`. Screenshots now show realistic chat-app use (voice panel ready to reply and built-in QWERTY with a drafted message), natural sample text in Dictate/Notes, downloaded-first Languages, and dark theme.
- Third-party notices bundled in the app for TinyASR (Apache-2.0), Rust/JNI dependencies, and the swipe dictionary (Voice Keyboard/FrequencyWords, CC BY-SA 4.0).

### Known limits
- Swipe typing uses an English dictionary; the built-in QWERTY and voice panel are available for all supported dictation languages.
- One language per dictation session; no automatic language mixing.
- Language packs are 30–40 MB each and need one online download before offline use.
- No audio recording library, cloud sync, meeting transcription or AI summaries in v1.0.0.
- Android only; iOS is not part of this release.
