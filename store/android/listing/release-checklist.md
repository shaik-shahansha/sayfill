# Release checklist — Sayfill Keyboard 1.0.0 (Android)

Status as prepared in this workspace. “Owner” items need Play Console/FTP/accounts or a physical device and cannot be completed from the build environment.

## A. Build, signing, test — completed

- [x] Android project builds: `assembleDebug`, `assembleRelease`, `bundleRelease` succeed; `lintVitalRelease` passes.
- [x] Native TinyASR bridge built for `arm64-v8a` and `x86_64`; JNI symbols verified; ELF LOAD alignment `0x4000` (16 KB page support).
- [x] Release APK signed with local upload key (PKCS12, RSA 4096); `apksigner verify` passes; cert SHA-256 `b39ec194ec8d50954a511a0da8f3e45b0916049af78311c58b7c9f307ac306c4`.
- [x] `zipalign -c -P 16 -v 4` passes on release APK.
- [x] Release AAB contains `base/lib/arm64-v8a/libsayfill_core.so` and `base/lib/x86_64/libsayfill_core.so`, `models.json`, third-party notices.
- [x] Signed artifacts staged in `android/release/` with `SHA256SUMS.txt` (gitignored):
  - `sayfill-keyboard-1.0.0.apk` (3,247,284 bytes) SHA-256 `1632b4aaf6899508e42e2f6141d8bd60974ead9cb50e2391567df4d050d26fb5`
  - `sayfill-keyboard-1.0.0.aab` (1,993,025 bytes) SHA-256 `1aae88c3277213df8a0e490a300f7628405e2f3f1e410d37027d7cb1a1ab44aa`
  - Recompute if any rebuild occurs: `Get-FileHash android\release\sayfill-keyboard-1.0.0.* -Algorithm SHA256`.
- [x] Release APK installed and launched on Android 15 (API 35) x86_64 emulator; microphone permission, native lib load, setup statuses verified. Final signed APK also installed on physical Samsung Galaxy S23 Ultra (Android 17, arm64-v8a) for owner testing.
- [x] English (`en-ru-uk`) and Spanish (`en-es-it-pt`) packs downloaded in release build through primary/fallback hosts; language switching and picker verified.
- [x] Sayfill IME enabled/selected; native four-tab companion UI verified: General setup checklist with default-keyboard card, Dictate test pad with Share/Save/Clear, Languages search/download, Notes list/share, bottom navigation.
- [x] Async pack download verified: download reached 98% while switching General ↔ Languages tabs; progress updated and UI stayed responsive (no freeze).
- [x] Keyboard renders above nav bar; voice panel and in-keyboard language panel work; inline mic listening/stop/no-speech handled; keyboard shown in another app (Android Settings search).
- [x] Built-in QWERTY verified: tap typing (`hell o`), Shift (`H`), symbols page, space/enter; swipe typing decoded `hello` and `thanks`; QWERTY default layout persisted to next keyboard open; QWERTY Voice chip returns to voice panel.
- [x] Select all + Backspace verified in Android Settings search (highlighted text, Backspace cleared it); hold-to-repeat Backspace verified; Share sheet opened from a saved note and from the Dictate tab.
- [x] Theme verified: General System/Light/Dark (default System) rebuilds app correctly with insets; system dark mode change updates app + keyboard under System; keyboard theme toggle works from voice and QWERTY panels, preserves the open panel, and updates General preference on return.
- [x] Downloaded-first ordering in Languages tab and in-keyboard language picker verified from implementation review; list reorders automatically after a pack finishes downloading or is removed.
- [x] Host TinyASR smoke test (`transcribe_wav`) passed on generated 16 kHz speech WAV.
- [x] Optional notes verified on release build: saved test-pad note, default off enforced in `Prefs.kt`, text-only local storage; auto-save toggle reviewed.
- [x] `npm test` and `npm run check` pass at repo root (includes `tests/mobile-release.test.js`).
- [x] `android/README.md`, `android/CHANGELOG.md`, third-party notices in app assets (including CC BY-SA 4.0 swipe dictionary), `scripts/build-native.ps1`, store docs, site pages and refreshed screenshots/graphics complete.

### Honest test gaps to re-run on a physical device before wide launch

- [ ] Owner: real-speech dictation on the physical arm64 phone for English + at least one non-Latin language (Hindi/Arabic/Chinese) across 2–3 real apps and a browser form; also test Dictate tab Start/Stop with real speech.
- [ ] Owner: verify Undo, keyboard header Share, Enter across messaging/email/browser fields; verify password/no-learning fields block dictation and notes.
- [ ] Owner: notes auto-save toggle in a real dictation flow (turn on, dictate, confirm text-only note appears, share/copy/delete/clear, turn off).
- [ ] Owner: test OEM keyboard switchers (Samsung, Xiaomi, Pixel) and Android 8–15 range if claiming broad support; minSdk 26 compiled but emulator was API 35, phone is Android 17.
- [ ] Owner: verify real microphone speech with QWERTY panel open (inline mic) and switching between voice/QWERTY under Samsung keyboard UI.
- [ ] Owner: verify System/Light/Dark themes and keyboard theme toggle on the physical Samsung phone (One UI) including system dark-mode switching.

## B. Repository hygiene — owner

- [ ] Commit the new Android project, `mobile.html`, `privacy.html`, tests, `store/android/`, docs updates and assets to git. Do **not** commit `android/keystore/`, `android/keystore.properties`, `android/release/`, `android/local.properties`, `store/android/assets/raw/`, build caches or `*.jks`.
- [ ] Confirm `git status --ignored` shows keystores/release outputs ignored; scan for secrets before pushing:
  `git grep -n -I -E "storePassword|keyPassword|sayfill-upload.jks" -- ':!android/keystore.properties' ':!android/README.md' ':!store/android/listing/release-checklist.md'` (only documentation references should appear).
- [ ] Back up `android/keystore/sayfill-upload.jks` and the store/key passwords from `android/keystore.properties` to a password manager + offline backup. Never push them. Losing the upload key can complicate future updates.
- [ ] Commit/tag Android release, e.g. `git tag android-v1.0.0 && git push origin main --tags` (once source committed). The web package version remains `0.4.0`; do not overwrite the npm/web release tag.
- [ ] Run `npm test` and `npm run check` once more after committing; confirm no test references missing files.

## C. Website deploy — owner

- [ ] Ensure `https://sayfill.com/mobile.html`, `https://sayfill.com/privacy.html`, `https://sayfill.com/assets/og-mobile.jpg`, the updated keyboard screenshots (`sayfill-keyboard-preview/setup/dictate/languages/picker/qwerty/notes/dark.png`) and updated `sitemap.xml` are live.
- [ ] Deploy via GitHub Actions (`HOSTINGER_FTP_HOST`, `HOSTINGER_FTP_USER`, `HOSTINGER_FTP_PASS` secrets) or run `python scripts/deploy-hostinger.py` locally with FTP env vars. The script runs `check_seo()` before connecting and uploads only the listed public files.
- [ ] Verify homepage Android callout carries the four screenshots + download instructions, and `https://sayfill.com/mobile.html#install` shows the testing APK link, SHA-256, install steps, GitHub Release links and Play-release note.
- [ ] Verify Privacy Policy and mobile URLs return 200 over HTTPS and render on mobile; check `/sitemap.xml` contains both new URLs.
- [ ] Verify OG preview with a social card validator; review page in browser at desktop + 390 px width.
- [ ] Submit sitemap to Google Search Console and Bing Webmaster Tools; request indexing for `/mobile.html` and `/privacy.html`; validate FAQ/SoftwareApplication rich results after indexing.
- [ ] Confirm Play URL `https://play.google.com/store/apps/details?id=com.sayfill.keyboard` resolves after publishing (landing page CTA already points there).

## D. Google Play Console — owner

- [ ] Create app in Play Console: name `Sayfill Keyboard`, package `com.sayfill.keyboard`, default language English (US), App, Free.
- [ ] Complete Play Console developer identity/payment profile verification as required (free app, no payments).
- [ ] Upload `sayfill-keyboard-1.0.0.aab` to **Internal testing** first; enroll in Play App Signing; confirm version code 1 / 1.0.0.
- [ ] Fill **Store listing** from [`play-store-listing.md`](play-store-listing.md): title (28 chars), short (75 chars), full (3,959 chars), what's new (453 chars), descriptions.
- [ ] Upload graphics from `store/android/assets/`: icon-512.png, feature-graphic-1024x500.jpg, screenshots 01–08 in order (incl. 08-dark-theme.png).
- [ ] Fill **App content** from [`play-console-submission.md`](play-console-submission.md): App access (no login + reviewer instructions), Ads (No), Data safety (no collection/sharing; encrypted in transit; local deletion in app), Content rating (Everyone / PEGI 3 expected), Target audience (13+; not designed for children), News/Government/Financial/Health (No/None), Advertising ID (not used).
- [ ] Enter public developer contact email and confirm website/support/privacy policy URLs.
- [ ] Add internal testers; install from Play; run the smoke checklist in `play-console-submission.md` on at least one real device; review Play pre-launch report for crashes/ANRs.
- [ ] Optional closed testing to gather feedback (check current Play testing requirements for your account type).
- [ ] Promote to **Production**, complete any policy declarations, and submit for review.
- [ ] Respond to review feedback within the Play window; do not upload a different build until review completes.
- [ ] After approval: verify Play listing live on mobile + desktop, update any links (landing CTA already correct), capture final Play URL for launch posts.
- [ ] Do not use the review/launch window to ship untested changes; any update needs `versionCode` 2+ and a new release checklist pass.

## E. GitHub release, F-Droid and launch — owner

- [ ] Create GitHub release tag `android-v1.0.0` with notes from [`github-release-notes.md`](github-release-notes.md); attach `sayfill-keyboard-1.0.0.apk`, `sayfill-keyboard-1.0.0.aab` (optional), and `SHA256SUMS.txt`.
- [ ] Add repository topics (android, voice-typing, keyboard, offline-speech-recognition, tinyasr, privacy, multilingual) and update root README/Android link (already references mobile page/docs; add release/Play badge once live).
- [ ] Optional F-Droid/IzzyOnDroid: commit source + tag, update commit hash in [`fdroid-metadata.yml`](fdroid-metadata.yml) and submit merge request; coordinate on building prebuilt native `.so` from source.
- [ ] Optional launch posts per [`seo.md`](seo.md) after Play is live; follow each community's rules and disclose you are the author.
- [ ] Post-launch: monitor Play vitals (crashes/ANRs), reviews, GitHub issues, Search Console queries; triage bugs for 1.0.1/1.1.0.
- [ ] Update `privacy.html` and Data safety if any future feature changes audio, notes, network, analytics or accounts (e.g., cloud sync, crash reporting, audio library) — do this before release, not after.

## F. Version bump instructions (future releases)

1. Update `versionCode` (always increment, never reuse) and `versionName` in `android/app/build.gradle.kts`.
2. Update `android/CHANGELOG.md`, `store/android/listing/play-store-listing.md` (“What's new”), `mobile.html` if feature claims change, and privacy policy if data handling changes.
3. Rebuild native `.so` if Rust changed (`android/scripts/build-native.ps1`), then `assembleRelease bundleRelease`.
4. Re-verify signing with `apksigner`; verify 16 KB alignment with `zipalign -c -P 16 -v 4`; re-check `llvm-readelf -l` LOAD alignment for any new native libs.
5. Re-run smoke checks + `npm test`; recapture screenshots if UI changed; update checksums and release notes; never reuse `1` as versionCode.
