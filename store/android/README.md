# Sayfill Keyboard — Android release & store kit

Everything needed to submit **Sayfill Keyboard v1.0.0** to Google Play, publish the GitHub release, deploy the landing page/privacy policy and prepare SEO/ASO. Built and verified against the signed release APK/AAB produced from `android/`.

## What is here

| Path | What it is |
|---|---|
| `listing/play-store-listing.md` | Play title (28/30), short description (75/80), full description (3,959/4,000), what's new (453/500), category/tags, screenshot order, ASO keywords, localization, support copy |
| `listing/play-console-submission.md` | App access review instructions (no login), ads/pricing, Data safety answers, permissions, IARC content rating, target audience, internal-testing smoke checklist |
| `listing/seo.md` | Website SEO map, on-page changes, structured data, deploy/QA commands, Play ASO plan, launch channel ideas and honest keyword rules |
| `listing/release-checklist.md` | Completed build/test items, owner-only go-live steps, checksums, version-bump rules |
| `listing/github-release-notes.md` | Ready-to-paste GitHub release notes for tag `android-v1.0.0` with checksums and install steps |
| `listing/fdroid-metadata.yml` | F-Droid metadata template and caveats (needs Linux native build recipe + source commit) |
| `assets/icon-512.png` | 512×512 Play icon (brand green + white mic, matches in-app vector icon) |
| `assets/feature-graphic-1024x500.jpg` | 1024×500 Play feature graphic |
| `assets/screenshots/` | Eight 1080×1920 release-build phone screenshots (`01-setup` … `08-dark-theme`): setup checklist, keyboard layout + theme selector, Dictate tab, voice panel, QWERTY swipe, languages, notes/share, dark theme |

Related files outside this folder:

- `android/release/` — signed `sayfill-keyboard-1.0.0.apk`, `sayfill-keyboard-1.0.0.aab`, `SHA256SUMS.txt` (**gitignored local artifacts**).
- `android/keystore/` + `android/keystore.properties` — local signing key (gitignored; back up, never commit).
- `mobile.html`, `privacy.html`, `assets/og-mobile.jpg`, `assets/sayfill-keyboard-*.png` — public website pages/assets updated for this release (preview, setup, dictate, languages, picker, qwerty, notes, dark).
- `android/README.md` — build, architecture, privacy, keyboard-base decision and limitations.
- `tests/mobile-release.test.js` — automated checks for pages, metadata, store assets and App/listing promises.

## Fast path to publication

1. **Read [`listing/release-checklist.md`](listing/release-checklist.md)** once; it separates what is already done from owner-only steps.
2. **Back up signing material** (`android/keystore/sayfill-upload.jks` + passwords in `android/keystore.properties`). Do not commit or share it.
3. **Commit & tag source.** New Android code, pages, store docs and assets are in the working tree. Commit, push and tag `android-v1.0.0`. Verify `git status` contains no keystore, release folder, local.properties, build folder or `store/android/assets/raw/`.
4. **Deploy the site** with `scripts/deploy-hostinger.py` (FTP env vars or GitHub Action). Confirm `https://sayfill.com/mobile.html` and `https://sayfill.com/privacy.html` are live before Play review.
5. **Play Console:** create app (`com.sayfill.keyboard`), upload `android/release/sayfill-keyboard-1.0.0.aab` to Internal testing, enroll in Play App Signing, copy listing fields, add graphics, complete App content using `play-console-submission.md`, add a public support email, run internal smoke test, then promote to Production and submit for review.
6. **GitHub release:** publish tag `android-v1.0.0` with `github-release-notes.md`, attach the APK/AAB/checksums.
7. **After approval:** verify the Play link on `mobile.html`, submit sitemap in Search Console/Bing, request indexing, launch per `seo.md`.
8. **Optional:** F-Droid/IzzyOnDroid once a Linux native-build recipe exists (see `fdroid-metadata.yml` caveat).

## Release facts

- Package: `com.sayfill.keyboard` · version 1.0.0 (code 1) · minSdk 26 (Android 8.0) · target 36
- Artifacts:
  - APK `1632b4aaf6899508e42e2f6141d8bd60974ead9cb50e2391567df4d050d26fb5` (3,247,284 bytes)
  - AAB `1aae88c3277213df8a0e490a300f7628405e2f3f1e410d37027d7cb1a1ab44aa` (1,993,025 bytes)
- Signing cert SHA-256: `b39ec194ec8d50954a511a0da8f3e45b0916049af78311c58b7c9f307ac306c4` (RSA 4096, PKCS12 upload key)
- 16 KB page support: ELF LOAD alignment `0x4000`; `zipalign -P 16` passes.
- Privacy policy URL for Play: `https://sayfill.com/privacy.html`
- Website: `https://sayfill.com/mobile.html`
- Testing distribution: signed APK via GitHub Releases (`android-v1.0.0`), linked from `sayfill.com/mobile.html#install` and the homepage Android section; Google Play URL after review: `https://play.google.com/store/apps/details?id=com.sayfill.keyboard`

## Claims discipline

Keep these facts consistent across Play, GitHub, website and any press:

- Audio is processed in memory on-device and never saved/uploaded; no account, no ads, no analytics.
- Optional notes are off by default, text-only, local, max 200, excluded from password/no-learning fields, no cloud backup.
- Native tabbed companion app (General / Dictate / Languages / Notes) with setup checklist, explicit default-keyboard step, test pad with Share / Save / Clear, async pack downloads, and optional local notes.
- Keyboard opens on the voice panel by default; built-in QWERTY + swipe panel is one tap away and can be chosen as the opening layout in General settings. QWERTY includes Shift, symbols, hold-to-repeat Backspace and a small mic for inline dictation.
- Undo, direct Select all, Space, Backspace (deletes selections, hold-to-repeat) and Enter; header Share shares the last successful non-sensitive dictation.
- Swipe dictionary is bundled English only (12,000 common words, local); tap typing works for any language.
- Theme options are System (default, follows phone dark mode), Light and Dark in General → Theme; the keyboard header has a quick light/dark toggle on both panels. Theme choice is stored locally.
- One language per dictation session; pack download (30–40 MB) required once before offline use; 75+ languages across 37 shared packs.
- Android 8.0+ only; no iOS app, cloud sync, audio library, meeting transcription or AI summaries in v1.0.0.
- Only `RECORD_AUDIO` and `INTERNET` permissions; internet used only for HTTPS pack/helper downloads from Hugging Face with GitHub mirror fallback.

## Known test gaps (owner, physical device)

The signed release was tested on an Android 15 x86_64 emulator (install/launch, mic permission, English/Spanish pack download and switching, async download responsiveness across tabs, native four-tab UI including Dictate test pad with Share/Save/Clear, notes save/share/copy UI, QWERTY tap/shift/symbols, swipe decoding for “hello” and “thanks”, Select all + Backspace deletion in Settings search, hold-to-repeat Backspace, QWERTY default persistence, inline mic listening/stop/no-speech, language picker, keyboard in Settings search, System/Light/Dark theme switching in the app, keyboard theme toggle from both panels, and system dark-mode following). The signed APK was also installed on a physical Samsung Galaxy S23 Ultra (Android 17, arm64-v8a) for owner testing. Before wide launch, run real-speech dictation on the phone across 2–3 apps/browser, verify Undo/Share/secure-field blocking, theme switching on One UI, and notes auto-save on real dictations. See `release-checklist.md` section A.

## Mockup/temp files

`store/android/assets/raw/` (intermediate 1080×2400 captures and alternate screens) is not part of the release kit and has been removed. Regenerate Play-size screenshots by setting `adb shell wm size 1080x1920` and using the steps in `android/README.md`.
