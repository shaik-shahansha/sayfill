# Google Play Store listing — Sayfill Keyboard 1.0.0

Everything in this file is ready to copy into Play Console (or use as the source for a fastlane `metadata/android/en-US/` layout). Character limits are checked against Play rules.

## Store identity

| Field | Value |
|---|---|
| App name | **Sayfill Keyboard** |
| Package / applicationId | `com.sayfill.keyboard` |
| Version name / code | `1.0.0` / `1` |
| Category | **Tools** (alt: Productivity — Tools fits a keyboard utility better) |
| Tags (choose up to 5) | Voice typing, Offline, Privacy, Multilingual, Accessibility (use closest available Play tag labels) |
| Pricing | Free, no in-app purchases, no ads |
| Contains ads | No |
| In-app purchases | No |
| App access | No login or account required |
| Primary language | English (United States) |
| Website | https://sayfill.com/mobile.html |
| Privacy policy | https://sayfill.com/privacy.html |
| Support | https://github.com/shaik-shahansha/sayfill/issues |
| Developer | Sayfill / Shahansha Shaik (developer name in Play Console must match your verified profile) |
| Public developer email | Add a monitored public address in Play Console (recommended: a dedicated Sayfill support alias; never commit it to this repo) |
| Release track | Production after Internal testing + Closed testing smoke pass |

## Title (max 30 characters)

```
Sayfill Keyboard: Voice Type
```

Length: 28 / 30. Includes brand and the “Voice Type” search phrase. Alternatives if you prefer: `Sayfill: Voice Keyboard` (24), `Sayfill Keyboard: Offline` (28).

## Short description (max 80 characters)

```
Free offline voice typing in 75+ languages. Private, on-device, no account.
```

Length: 75 / 80.

## Full description (max 4000 characters)

Copy the text block below (without the fence):

```text
Sayfill Keyboard is free, private voice typing for Android. Tap the microphone and speak in 75+ languages in chat apps, email, social apps, notes and standard text fields on the web. Language packs run fully on your phone with TinyASR, so after a one-time download you can dictate offline. Need to type by hand? A built-in QWERTY keyboard with local swipe typing is one tap away. No account, no ads, no analytics, no recordings.

TYPE OR SPEAK IN ANY APP
Use Sayfill wherever Android lets you choose a keyboard and the field accepts standard text input: WhatsApp, Telegram, Gmail, Slack, Messages, Instagram, LinkedIn, notes and browser forms. Password fields are blocked, and some custom-drawn editors may ignore keyboards.

VOICE FIRST, QWERTY INCLUDED
Sayfill opens on a large microphone panel with language switcher, Undo, Select all, Space, Backspace, Enter and Share. Tap the keyboard icon to open the built-in QWERTY layout, which adds Shift, symbols, a small voice button for inline dictation, and swipe typing (bundled English dictionary; tap typing works for every language). Choose Voice (default) or QWERTY + swipe as your opening layout in Settings.

75+ LANGUAGES, 37 SHARED PACKS
English, Hindi, Marathi, Urdu, Arabic, Spanish, Portuguese, Italian, French, German, Russian, Ukrainian, Bengali, Punjabi, Telugu, Tamil, Kannada, Malayalam, Chinese, Cantonese, Japanese, Korean, Vietnamese, Indonesian, Malay, Turkish, Persian, Polish, Dutch, Greek, Hebrew, Thai and many more. Related languages share a pack (for example en-ru-uk or hi-mr-ur) to save storage. Choose one language per dictation session.

OFFLINE AFTER ONE DOWNLOAD
The app is about 3.2 MB. Download a language pack once (roughly 30–40 MB) over HTTPS, then dictate with airplane mode on. Downloads run in the background so you can keep using the app.

PRIVATE BY DESIGN
TinyASR recognizes speech on-device. Audio is processed in memory, never written to disk, and discarded when dictation ends. No Sayfill server receives your voice or text. No account, no ads, no tracking SDKs.

NATIVE COMPANION APP
General tab: allow the microphone, enable the keyboard, set Sayfill as your default keyboard, choose the opening layout and System, Light or Dark theme. Dictate tab: try the test pad and Share, save or clear the result. Languages tab: search packs, see honest sizes and download in the background. Notes tab: review and share saved text. Android keyboards cannot run setup screens on their own, so the companion app handles onboarding and pack management. Tap the theme toggle in the keyboard header to switch light/dark instantly from either voice or QWERTY.

OPTIONAL LOCAL NOTES — OFF BY DEFAULT
Turn on “Auto-save keyboard dictations” or tap “Save last test result” to keep text-only notes in private app storage. Share a note, share all, copy or delete; notes never include audio, are not uploaded, and Android backup is disabled. Password/no-learning fields are excluded.

FREE AND OPEN SOURCE
The app code is MIT licensed; on-device recognition uses TinyASR (Apache-2.0). The swipe dictionary is a CC BY-SA 4.0 subset of Voice Keyboard's FrequencyWords-adapted English list. Read the source and report issues on GitHub.

PERMISSIONS
• Microphone: only while you are actively dictating.
• Internet: only to download language packs and helper files over HTTPS from Hugging Face or GitHub.

READ BEFORE INSTALLING
• Swipe typing uses a bundled English dictionary; tap typing and voice work in all supported languages.
• One language per session; no automatic mid-sentence language mixing.
• Language pack download needs internet first (30–40 MB).
• Android 8.0+ only in v1.0.0.
• No audio recording library, cloud sync, meeting transcription or AI summaries.
• Accuracy varies by language, microphone and background noise; review important text before sending.

PRIVACY POLICY
https://sayfill.com/privacy.html

OPEN SOURCE & SUPPORT
https://github.com/shaik-shahansha/sayfill
```

### Character-count verification

Run this from the repository root before pasting:

```powershell
node -e "const fs=require('fs');const md=fs.readFileSync('store/android/listing/play-store-listing.md','utf8');const m=md.match(/## Full description[\s\S]*?```text\r?\n([\s\S]*?)\r?\n```/);console.log('full description chars:',m[1].length)"
```

Current length: **3,959 / 4,000**. Short description: 75 / 80. What's new: 453 / 500. Re-run the command above after any edit.

## What's new — 1.0.0 (max 500 characters)

```text
First release of Sayfill Keyboard for Android.
• Voice typing in 75+ languages, on-device with TinyASR
• Built-in QWERTY + local swipe typing (English dictionary)
• Native General / Dictate / Languages / Notes tabs; background downloads
• System, light and dark themes + keyboard theme toggle
• Share notes/last dictation; Select all + reliable Backspace
• Optional text-only local notes, off by default
• No account, no ads, no recordings
Android 8.0+.
```

## Graphics and media assets (all generated in this repo)

| Play asset | Requirement | File |
|---|---|---|
| App icon | 512 × 512 PNG, 32-bit | `store/android/assets/icon-512.png` |
| Feature graphic | 1024 × 500 JPEG/PNG, no transparency | `store/android/assets/feature-graphic-1024x500.jpg` |
| Phone screenshots | 9:16, 1080 × 1920 PNG, 2–8 images | `store/android/assets/screenshots/01-setup.png` … `08-dark-theme.png` |
| 7-inch tablet screenshots | Optional | Not provided in v1.0.0; tablet layouts use the same phone layout. Uploading phone screenshots is sufficient for a phone-first app; generate tablet captures later if you target tablets prominently. |
| Promo video | Optional | Not provided |
| OG / social image | 1200 × 630 | `assets/og-mobile.jpg` (website) |

### Screenshot order and captions

Use this order when uploading. Do not add misleading overlay text; the screens are real release-build captures on Android 15.

1. `01-setup.png` — **“Ready in three steps.”** General tab setup card: microphone allowed, keyboard enabled, Sayfill set as default keyboard, and English pack ready offline.
2. `02-keyboard-layout.png` — **“Voice or QWERTY + swipe. System, Light or Dark.”** Keyboard layout and Theme selectors (Voice and System selected by default), with privacy card.
3. `03-dictate.png` — **“Try it in the Dictate tab.”** Dedicated in-app test pad with sample text “Book a table for six thirty tonight. Ask for a quiet corner.”, language chip, Start speaking, and Share / Save note / Clear.
4. `04-voice.png` — **“Tap to speak in any chat.”** Voice panel open in the Messages app while chatting with Maya: incoming message above the compose field, Tap to speak, English language chip, Share, keyboard switch, theme toggle and Undo / Select all / Space / Backspace / Enter.
5. `05-qwerty-swipe.png` — **“Built-in QWERTY + swipe.”** QWERTY panel in the same chat with the reply “Yes please book a table for six thirty. See you there.” drafted in the message field; Select all, Voice and theme toggle in the header.
6. `06-languages.png` — **“75+ languages, downloaded first.”** Searchable language list with English selected and downloaded packs (English, Spanish, Hindi, Portuguese, Russian) sorted first.
7. `07-notes.png` — **“Text-only notes, off by default.”** Notes tab with a saved note “Book a table for six thirty tonight. Ask for a quiet corner.” and Share / Copy / Delete plus Share all / Clear all.
8. `08-dark-theme.png` — **“Dark theme included.”** Dark-mode Dictate tab and dark QWERTY keyboard with “Book a table for six thirty tonight. Ask for a quiet corner.” typed; the keyboard header has a quick theme toggle.

### Video script (optional, 30–45 s)

1. Open Sayfill Keyboard companion app; show General setup checkmarks, the Voice / QWERTY + swipe layout switch and the Theme selector. 2. Open the Dictate tab, tap Start speaking and speak a sentence, stop; show the text, Share / Save note / Clear. 3. Open any app or browser form, switch keyboard to Sayfill, tap the microphone, speak, stop; show text inserted and Undo. 4. Open the built-in QWERTY from the keyboard icon, swipe a word or two, tap Select all + Backspace, then tap the theme toggle to flip light/dark. 5. End card: “Sayfill Keyboard — free, private, offline. sayfill.com/mobile”. Record on a physical device with real speech for authenticity.

## ASO keywords (use naturally in listing copy; Play has no keyword field)

Primary: `voice typing keyboard`, `offline dictation`, `speech to text keyboard`, `voice keyboard Android`, `voice to text`, `free dictation app`, `offline speech recognition`.
Secondary: `private keyboard`, `multilingual keyboard`, `on-device speech recognition`, `TinyASR`, `swipe typing keyboard`, `gesture typing keyboard`, `offline keyboard`, `Hindi voice typing`, `voice typing WhatsApp`, `keyboard for Gmail`, `voice typing without internet`, `no ads keyboard`, `open source keyboard`, `voice keyboard 75 languages`.
Priority language keywords for future localized listings: Hindi (हिंदी वॉइस टाइपिंग / वॉइस कीबोर्ड), Spanish (dictado por voz / teclado de voz), Portuguese (digitação por voz / teclado de voz), Arabic (الكتابة الصوتية / لوحة مفاتيح صوتية), Indonesian (mengetik suara / keyboard suara), French (dictée vocale / clavier vocal), German (Sprachtipp / Spracheingabe), Bengali (ভয়েস টাইপিং / ভয়েস কীবোর্ড), Urdu (صوتی ٹائپنگ / وائس کی بورڈ), Russian (голосовой набор / голосовая клавиатура). Do not machine-publish translations without a native review.

## Localization plan (Play Console → Store presence → Main store listing)

1. Start with English (US) for launch; the app UI itself is English-only in v1.0.0 while dictation supports 75+ languages.
2. First localization wave (after launch stability): Hindi, Spanish, Portuguese (Brazil), Arabic, Indonesian, French. Translate title, short description, full description and “What's new”; keep keywords natural and avoid claims of “any app”.
3. Localize screenshots for the first wave only if you have localized UI (the v1.0.0 UI is English, so localized store text with English screenshots is acceptable but less ideal).
4. Use Play Console Custom Store Listings for language-specific campaigns only after baseline metrics exist.

## Contact and support copy

```text
Sayfill Keyboard is an open-source project. For support, bug reports or privacy questions, open an issue at https://github.com/shaik-shahansha/sayfill/issues or visit https://sayfill.com/mobile.html. Please do not include passwords, private messages or audio in public issues.
```

## Play Console release notes (internal, max 500 chars)

```text
Internal testing 1.0.0 (1)
- First Android release of Sayfill Keyboard
- On-device TinyASR voice typing in 75+ languages (37 shared packs)
- Built-in QWERTY + local swipe typing (English dictionary); voice and QWERTY panels switch inside the keyboard
- Native General / Dictate / Languages / Notes tabs; background pack downloads with throttled progress
- System, Light and Dark themes in General + quick keyboard theme toggle (voice and QWERTY)
- Dedicated Dictate tab test pad with Share / Save note / Clear
- Share notes / last dictation, direct Select all, select-to-delete Backspace with hold-to-repeat
- Verified on Android 15 x86_64 emulator: release APK, English/Spanish pack download, Settings search typing/swiping, Select all + Backspace, notes/share, QWERTY mode persistence, dark theme + system dark following
- Signed release APK (RSA 4096) and AAB; checksums in android/release/SHA256SUMS.txt
- Privacy policy live at https://sayfill.com/privacy.html
```

## Version history

| Version | Code | Date | Notes |
|---|---|---|---|
| 1.0.0 | 1 | 2027-01-01 | First public release. After publishing, bump `versionCode` to 2 for any store update; never reuse 1. |
