# Play Console submission guide — Sayfill Keyboard 1.0.0

Use this alongside [`play-store-listing.md`](play-store-listing.md). It contains the exact answers and reviewer instructions for Play Console → **Test and release**, **App content**, **Store settings** and **Data safety**.

## 1. Create the app

| Play Console field | Answer |
|---|---|
| App name | Sayfill Keyboard |
| Default language | English (United States) |
| App or game | App |
| Free or paid | Free |
| Declarations | Confirm you comply with Play policies; because this is open-source MIT code, check whether you are enrolled in the Play Console **Open Source** / fundraising settings only if applicable. |
| Package name | `com.sayfill.keyboard` (must match exactly; cannot be changed later) |
| Developer account type | Personal or organization per your Play Console profile; complete identity verification before production review. |

## 2. Upload the release bundle

- Preferred upload: `android/release/sayfill-keyboard-1.0.0.aab` (Android App Bundle). Play generates split APKs from it.
- Direct APK for local testing: `android/release/sayfill-keyboard-1.0.0.apk`.
- SHA-256 checksums: `android/release/SHA256SUMS.txt` (verify before upload).
- Version name **1.0.0**, version code **1**.
- Min SDK **26** (Android 8.0), target/compile SDK **36**.
- Native ABIs: `arm64-v8a`, `x86_64`. The x86_64 build lets reviewers test on an emulator; real phones use arm64.
- 16 KB page-size compliance: both `libsayfill_core.so` files have `LOAD` alignment `0x4000`; `zipalign -c -P 16 -v 4` passes on the release APK.
- Release signing: upload key (PKCS12, RSA 4096, cert SHA-256 `b39ec194ec8d50954a511a0da8f3e45b0916049af78311c58b7c9f307ac306c4`). Enroll in **Play App Signing** when prompted; upload key signs uploads, Google manages the app signing key. Keep `android/keystore/sayfill-upload.jks` and `android/keystore.properties` backed up and private.

### Release track sequence

1. **Internal testing**: upload AAB, add your own testers, install from Play, run the smoke checklist below.
2. **Closed testing** (optional but recommended; Play may require 12 testers for 14 days for personal developer accounts created after Nov 2023 — check current rule): same build; verify no Play pre-launch report crashes, permission prompt text, IME selection on at least one physical device.
3. **Production**: promote the tested build; complete all App content declarations first. Publish manually for the first release so you control the store page go-live.

## 3. App access (no login)

| Question | Answer |
|---|---|
| Is any part of the app restricted? | **No.** All features are accessible without account, login, invitation or purchase. |
| Provide credentials | Not applicable. |

### Reviewer instructions (paste into “Instructions for reviewers”)

```text
Sayfill Keyboard is a voice-first Android keyboard (IME) + tabbed companion app. It has voice and built-in QWERTY/swipe panels. No account, login or purchase is required.

How to test:
1. Install and open "Sayfill Keyboard" from the launcher. The app has four bottom tabs: General, Dictate, Languages, Notes.
2. On General, tap "Allow" to grant the Microphone permission, or grant it in Android Settings > Apps > Sayfill Keyboard > Permissions.
3. Tap "Enable" for Enable Sayfill Keyboard, then "Choose" for "Set Sayfill as default keyboard" and pick "Sayfill Keyboard" from the system picker. The setup card should show Microphone Allowed, Enable Sayfill Keyboard Enabled, and Set Sayfill as default keyboard Default.
4. If a language pack is not downloaded, open the Languages tab (search is available), find a language such as English or Spanish, and tap its Download button. Downloads run in the background while you keep using the app. The first download attempts Hugging Face and automatically falls back to GitHub if needed. Internet is required only for this download; dictation itself is on-device and works offline.
5. Open the Dictate tab and tap "Start speaking". The button changes to listening; speak (or use a device mic) or tap stop. On an emulator without real speech, "No speech detected" is expected and handled cleanly without a crash. Share, Save note and Clear actions are next to the test pad; notes are off by default.
6. To test the keyboard in another app: open any app with a standard text field (for example Settings search, Messages, or a browser form), focus the field and select Sayfill Keyboard. The voice panel opens by default. Tap the microphone, speak, then tap stop. Use Undo, Select all, Space, Backspace (hold to repeat) or Enter/Search. Tap the language chip ("Español" / "English") to open the in-keyboard language panel.
7. Tap the keyboard icon in the voice header to open the built-in QWERTY panel. Tap keys, or swipe across letters to type English words (for example swipe "hello"); the small round microphone dictates inline, and the "Voice" chip returns to the voice panel. In General > Keyboard layout, "QWERTY + swipe" can be chosen as the opening layout (Voice is the default).
8. Theme: in General > Theme choose System (default), Light or Dark; the app rebuilds in that theme. The keyboard header also has a small theme toggle (half-circle icon) on both voice and QWERTY panels; tapping it switches light/dark immediately, keeps the current panel open, and saves an explicit Light/Dark preference until System is chosen again. System follows the phone's dark mode.
9. Header Share shares the last successful non-sensitive dictation. Optional notes are OFF by default; the Notes tab and Dictate tab let you save/share/copy/delete notes. No audio is ever saved.
10. Password fields are blocked from dictation and notes by design.

Helpful facts:
- There are no ads, in-app purchases, analytics SDKs, accounts or cloud storage.
- Only RECORD_AUDIO and INTERNET permissions are declared.
- Language pack download hosts: huggingface.co (primary) and raw.githubusercontent.com (fallback mirror).
- Offline testing: after downloading a pack, enable airplane mode and dictate again.
- Data: local notes and packs can be removed in the app; uninstalling removes all app data.
```

## 4. Ads, monetization, and store settings

| Play Console item | Answer |
|---|---|
| Contains ads | **No** |
| In-app purchases | **No** |
| App pricing | Free |
| App category | Tools (alternative: Productivity) |
| Tags | Voice typing / Offline / Privacy / Multilingual / Accessibility (choose available labels) |
| Contact email | Public monitored developer email (owner enters in Play Console; not committed here) |
| Website | `https://sayfill.com/mobile.html` |
| Privacy policy URL | `https://sayfill.com/privacy.html` (must be publicly reachable before review) |
| Support email / URL | GitHub Issues URL is in listing; add support email if Play requires one for your account |
| App name / short / full / what's new | Copy exact blocks from [`play-store-listing.md`](play-store-listing.md) |
| Store listing graphics | Icon: `assets/icon-512.png`; feature graphic: `assets/feature-graphic-1024x500.jpg`; screenshots: `assets/screenshots/01-setup.png` … `08-dark-theme.png` |

## 5. Data safety form

Play's Data Safety form is about data your app **collects or shares off the device**. Sayfill Keyboard processes audio ephemerally on-device and stores optional notes only locally.

| Data safety question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | No audio, transcripts, notes, identifiers, contacts, location, or diagnostics leave the device to Sayfill. TinyASR runs on-device; there is no analytics/crash SDK. |
| Data types collected | **None** | Nothing is transmitted off-device to the developer or third parties as user data. Language-pack downloads request a public file over HTTPS; standard request metadata (IP/user agent) is received by Hugging Face/GitHub as with any download and is not used by Sayfill to collect user data. |
| Data types shared | **None** | No sale, sharing, ads or analytics. |
| Is all user data encrypted in transit? | **Yes** | Network requests are HTTPS-only; cleartext traffic is disabled in the manifest. |
| Does your app allow users to request data deletion? | **Yes** (local data can be deleted in-app) | Notes can be deleted individually or cleared in the companion app; removing downloaded packs deletes them; uninstalling removes all app data. There is no account or server-side data to delete. If Play's form treats “No data collected” as not requiring account deletion, choose the option that accurately states users can delete local data in-app. |
| Data retention | **No server-side retention.** Audio is discarded after each dictation; notes persist on-device until deleted or app uninstalled. | Matches implementation (`allowBackup=false`, text-only notes cap 200). |
| Independent security review | **No** | Not commissioned for v1.0.0. |
| Families policy / Designed for Families | **No** | Not targeted at children; see target audience below. |

### Data safety free-form notes (if the form shows a notes box)

```text
Sayfill Keyboard processes microphone audio on-device using TinyASR. Audio is held in memory only during active dictation and is discarded when dictation stops; no audio files are written. The app has no account, ads, analytics, or crash-reporting SDK, and sends no transcripts or notes off device. Optional local notes are off by default; when enabled they are stored as text in private app storage and can be deleted in-app or by uninstalling. Network access is used only to download language packs over HTTPS from huggingface.co with a raw.githubusercontent.com mirror fallback.
```

Keep the Play Console Data safety answers consistent with [`../../../privacy.html`](../../../privacy.html) and `android/README.md`. If a future release adds cloud sync, crash reporting or an audio library, update the policy and Data safety form before shipping.

## 6. Permissions declarations

Only two permissions are declared in `AndroidManifest.xml`:

| Permission | Type | Core functionality | Play action |
|---|---|---|---|
| `android.permission.RECORD_AUDIO` | Runtime dangerous permission | Dictation (microphone). Requested in-app with a clear prompt; used only while listening; system microphone indicator is visible. | Microphone is a sensitive permission. Declare it accurately in Data safety; provide the reviewer instructions above. No background audio, accessibility service, or call/SMS permissions are used. |
| `android.permission.INTERNET` | Normal | Downloading language packs/helpers over HTTPS only. | No special declaration; explain in App content privacy notes. |

Explicitly **not** requested: contacts, files, location, SMS, call log, accessibility, overlay/display-over-other-apps, camera, query-all-packages, advertising ID, exact alarms, background microphone. The IME requests `BIND_INPUT_METHOD` from the system (not a user-granted dangerous permission). No sensitive-permission exemption form is expected for microphone beyond the standard runtime prompt and data safety declarations; if Play Console shows a sensitive-permission declaration for `RECORD_AUDIO`, select “Voice dictation / accessibility” with the reviewer notes above.

## 7. Content rating (IARC questionnaire)

| Questionnaire section | Answer |
|---|---|
| Category | **Utility, Productivity, Communication, or Other** |
| Violence (violent acts, blood, weapons) | No / none |
| Sexuality / nudity / sexual content | No / none |
| Language (profanity, crude humor, drugs/alcohol references in user content) | No |
| Controlled substances (drugs, alcohol, tobacco) | No |
| Horror / fear / disturbing content | No |
| Gambling (real money, simulated gambling) | No |
| User-generated content exposed to other users | No — the keyboard inserts text only into the user's own field; Sayfill has no social feed, chat network or server. |
| Users can interact / communicate with other users | No — Sayfill itself does not provide communication; it types into other apps chosen by the user. |
| Share user location / personal information | No |
| Digital purchases / ads | No |
| Unrestricted web access / browser | No |
| Miscellaneous (miscellaneous content, user-generated content sharing) | No |

Expected result: **Everyone / ESRB Everyone / PEGI 3 / USK 0 / IARC 3+**. The app contains no violence, sexual content, profanity, drugs, gambling, ads or social communication of its own. Confirm the result in Play Console and apply it to all tracks.

## 8. Target audience and content

| Question | Recommended answer |
|---|---|
| Target age groups | **13+** (general utility; not designed for children). Do not select under-13 groups unless you are prepared for the Play Families policy requirements. |
| Is the app designed for children? | **No** |
| Does the app appeal primarily to children? | **No** |
| Teacher-approved / Designed for Families | Not applicable |
| Ads targeted to children | No ads |

Privacy policy states the app is not directed to children under 13 and collects no personal data. Keep this consistent with your target-audience choices and local law.

## 9. Other App content declarations

| Declaration | Answer |
|---|---|
| App access | No login; all features available |
| Ads | No ads |
| News app | No |
| Government app | No |
| COVID-19 contact tracing / status | No |
| Data safety | Completed as above |
| Content rating | IARC questionnaire as above |
| Target audience | 13+, not designed for children |
| Financial features | None (no lending, crypto, payments, banking) |
| Health features | None |
| Advertising ID | Not used (`com.google.android.gms.permission.AD_ID` not declared; no Play Services dependency) |
| Deceptive behavior / functionality | No; keep listing copy honest about swipe being English-only, one language per dictation session, and optional local notes off by default |
| Store listing contact / privacy | Public URLs live and reachable before review |

## 10. Internal testing smoke checklist (run on a real device where possible)

- [ ] Install from Play internal testing link; app launches from launcher with native General / Dictate / Languages / Notes tabs and bottom navigation.
- [ ] First-run microphone prompt appears and explains use in context.
- [ ] General tab: Enable keyboard → system keyboard list → Sayfill Keyboard; Set Sayfill as default keyboard → system picker → Sayfill Keyboard; statuses show Allowed / Enabled / Default.
- [ ] Languages tab: search works, Spanish or English pack downloads while switching tabs; progress updates smoothly and UI never freezes.
- [ ] Dictate tab: start, speak, stop → text appears; Share opens share sheet; Save note adds to Notes tab; Clear works; Undo removes last insertion.
- [ ] Other app (WhatsApp/Settings search/Messages/browser form): voice panel opens by default; dictate, stop; text inserts; Enter/Search works; Space works; Select all then Backspace deletes all selected text; backspace hold repeats; Share shares last non-sensitive dictation.
- [ ] Keyboard icon opens built-in QWERTY; tap typing, Shift, `?123` symbols, space, enter, backspace repeat work; swipe English words (e.g. hello/thanks) inserts word + space; small mic dictates inline; Voice chip returns to voice panel.
- [ ] General > Keyboard layout set to QWERTY + swipe → next keyboard open shows QWERTY; revert to Voice default.
- [ ] General > Theme: System / Light / Dark switch the app correctly; with System, changing phone dark mode updates app and keyboard; theme toggle in keyboard header switches light/dark from both voice and QWERTY panels and keeps the panel.
- [ ] Language picker switches between two downloaded packs; chosen language persists after keyboard restart.
- [ ] Password field: keyboard refuses dictation/notes (no text inserted, no note saved).
- [ ] Optional note auto-save on → test pad result saved; note list shows Share/Copy/Delete and Share all/Clear all; toggle off again.
- [ ] Airplane mode after pack download → dictation and QWERTY work offline.
- [ ] Remove downloaded packs → pack deleted, storage usage updates, offline dictation prompts for pack.
- [ ] No ads, no account, no unexpected network calls during dictation (inspect with a network monitor or `adb shell netstat`/PCAP if desired).
- [ ] Play pre-launch report: no crashes/ANRs on device(s); review accessibility warnings.
- [ ] Privacy policy URL loads; listing screenshots match the app.

## 11. Post-submission monitoring

- Review Play Console pre-launch report, Android vitals (ANR/crash rate), and Data safety warnings.
- Respond to review feedback within the 7-day window if Play requests changes (common first-pass asks: clarify keyboard limitations, test instructions, or privacy policy contact).
- Do not publish a new build until all App content declarations show “Completed” and the release is in “Ready to send for review” / published state.
- After approval: update the Play Store link in `mobile.html` if needed — during testing the Android page and homepage point to the signed APK on GitHub Releases (`android-v1.0.0` tag). When Play is live, make Google Play the primary CTA and keep the GitHub APK as a secondary direct-download option. Add the Play badge to the README/landing page if desired, and cut the GitHub tag/release using [`github-release-notes.md`](github-release-notes.md).
