# Sayfill Mobile — Research and Product Plan

**Status:** Android v1.0.0 implemented with voice panel + built-in QWERTY/swipe keyboard, System/Light/Dark themes and a four-tab companion app (General / Dictate / Languages / Notes); tested on Android 15 emulator, installed on physical Samsung Galaxy S23 Ultra (Android 17), and prepared for release  
**Implementation:** [`android/`](android/README.md) · **Release/store kit:** [`store/android/`](store/android/README.md) · **Public page:** [`mobile.html`](mobile.html) · **Privacy:** [`privacy.html`](privacy.html)  
**Research snapshot:** 1 January 2027  
**Scope:** Android, iOS, and mobile web; universal voice-to-text for chat apps, other apps, and web forms  
**Working product name:** **Sayfill Keyboard** — “Say it. It types.” (master brand: **Sayfill — Say it. It fills.**)

---

## TL;DR

- **Recommendation: build an Android-first, offline-first voice keyboard using TinyASR.**
  Make the core free for all 75+ languages with no word caps, no account, no ads, no screen reading, and no auto-send. Ship the Android keyboard plus a small companion app first. Polish the existing mobile web widget in parallel as a fast, low-risk win.
- **Do not start with an iOS universal keyboard.** Apple's keyboard extensions cannot access the microphone directly; third-party keyboard workflows depend on an app switch and have become more restricted. Treat iOS as a gated second phase: companion app and Share Extension first, keyboard only if a real-device/App Review spike proves the handoff works.
- **The gap is real and defensible.** Paid leaders such as Wispr Flow are cloud-only, charge roughly $10–15/month, and target newer devices. Google and Apple are improving built-in dictation, but their best features are platform- or device-gated. Sayfill can own a different position: **free, private, offline, 75+ languages, low-end-friendly, and open**.
- **The moat is economic and architectural.** TinyASR runs natively on-device with about 30–38 MiB of gzipped model data per language group and roughly 120 MiB RAM. There is no per-minute speech bill, so “free for everyone” is technically credible rather than a promotional cap.
- **The biggest risks are quality and trust, not buildability.** Code-switching (for example Hinglish), accents, noisy environments, and low-end phone performance need measured release gates. Android keyboard enablement and iOS restrictions are onboarding and platform risks.
- **First release target:** a 2–3 week technical spike, a closed Android beta around week 10, and a public Android launch around week 12 with a small focused team and community language testers. iOS adds roughly 6–10 weeks only if the gates pass.

---

## 1. What Sayfill already has

### 1.1 Product assets

| Asset | Current state | Why it matters for mobile |
|---|---|---|
| Brand and site | Sayfill.com, live demo, docs, playground, roadmap | Existing distribution and trust; can host downloads, privacy pages, and model manifests |
| Browser widget | One script tag; adds a mic to ordinary text fields and `contenteditable` | Proven UX language for voice input; mobile web can be improved immediately |
| Fill modes | `field`, `guided`, `labels`, `form` | Unique form-filling story; labels mode has built-in keywords for 15 languages; whole-form free-flow has rules, local model, and built-in AI routes |
| Engines | Browser Web Speech API (default), optional TinyASR WASM offline, auto fallback | Existing TinyASR integration, language map, caching logic, and worker glue can inform the native build |
| Language table | 76 selectable locale entries in `dist/sayfill.js` | Maps to TinyASR's documented 75 languages/script variants across 36 model packs |
| TinyASR | Apache-2.0 Rust library and INT4 Zipformer models; native C API; ~30–38 MiB gzipped per model; ~120 MiB RAM; streaming partials plus second pass; punctuation, capitalization, paragraph splitting, Silero VAD, `tinylid` spoken-language ID (78 languages, ~4 MiB) | The enabler for a free, on-device, multilingual mobile keyboard |
| Distribution | npm, jsDelivr, GitHub; Chrome extension source in `extension/` with store review pending | No mobile install base yet; Chrome extension does not solve mobile apps |
| Privacy stance | No Sayfill server, account, analytics, or tracking in the current widget | Strong starting point for a “private by architecture” mobile product |
| Tests and docs | Node tests, package/version checks, privacy and limitations documentation | Keep the same honesty: no “works in every app” or “equal accuracy in every language” claims |

### 1.2 What does not exist yet

- No native Android or iOS app and no mobile keyboard.
- Mobile web is not yet a substitute for universal typing. A website script can only write into its own page; a PWA or mobile browser page cannot inject text into WhatsApp, Telegram, Instagram, or another app.
- The existing widget is desktop-oriented and has not been validated on a mobile device matrix. Its mic/positioning behavior, virtual-keyboard interaction, Safari support, and mobile Chrome behavior need explicit testing.
- The Chrome extension is desktop Chrome only; it does not reach mobile apps.
- Current public traction is pre-launch: during this research the GitHub repository was newly created with no stars, and the npm registry returned `0.2.0` as `latest` while the local repository states `0.4.0`. Verify publication state before announcing. This plan assumes a cold start.

### 1.3 Language coverage: what “75+” means

The current `LOCALES` table contains **76 selectable locale entries**. The documentation mirrors TinyASR's **75 languages and script variants**, grouped into **36 model packs**. A language pack is shared across related languages, so one download can cover several languages:

- `en-ru-uk` covers English, Russian, Ukrainian.
- `hi-mr-ur` covers Hindi, Marathi, and Urdu.
- `ta-te-kn-ml` covers Tamil, Telugu, Kannada, Malayalam.
- `gu-bn-pa-si-or-as` covers Gujarati, Bengali, Punjabi, Sinhala, Odia, Assamese.

This is a strong story for India and multilingual users: a single ~30 MB pack can cover several languages offline. But “75+” is not “every language on Earth.” Notable gaps in the current TinyASR set include Swahili, Hausa, Yoruba, Igbo, Zulu, Nepali, Pashto, Filipino/Tagalog, and Somali. Expansion beyond the first 75 is a later engine/language evaluation, not an MVP promise.

---

## 2. User problem and target users

### 2.1 The job to be done

> **When I am on my phone and need to write a message, email, note, or form in my language, I want to tap once and speak so my words appear at the cursor — without typing on a tiny keyboard, paying per word, or sending my voice to a server.**

The product is not just transcription in an app. In chat and messaging, the value is **getting text into the field I am already using, with my keyboard open, without leaving the app**.

### 2.2 Priority users

| Segment | What they need | Why Sayfill can win |
|---|---|---|
| Chat-first mobile users in multilingual markets | Fast text in WhatsApp, Telegram, Instagram, SMS, and regional apps; local scripts and languages; low data cost | Free, offline, shared language packs, low-end focus, privacy |
| Multilingual students and professionals | Dictate emails, notes, prompts, and documents; mix languages occasionally; occasional polish | Free core, no weekly quota, later optional BYOK/cloud polish for users who want it |
| Privacy-sensitive and offline users | No cloud audio, no account, no screen reading; works in travel, field work, legal/health settings | On-device default; no server; no context capture |
| Accessibility users | Large touch targets, stable focus, no forced timer, screen-reader support, hands-free options | Voice-first keyboard with accessible controls and no auto-send |
| Low-end Android users | Small storage footprint, on-demand packs, low RAM, works without constant internet | 30–38 MiB packs, local inference, no cloud dependency |
| Website owners and developers | Voice on mobile web forms without rebuilding the form | Existing Sayfill JS widget and form modes; mobile polish extends the same brand |

### 2.3 Barriers to adoption

1. **Setup friction:** users must enable and select a keyboard on Android and grant microphone access. This must be a low-friction setup checklist with a dedicated Dictate test tab before activation.
2. **Download friction:** 30–38 MiB is small for broadband but real on metered mobile data. Ask before downloading, show size, suggest Wi-Fi, make downloads resumable, and allow deletion.
3. **Trust:** keyboards see everything typed. Sayfill must clearly state what it never does: no password-field recording, no clipboard reading, no screen context, no server upload, no ads, no selling data.
4. **Accuracy expectations:** users compare against Google/Apple dictation and paid AI products. Under-promise language parity; certify languages with native-speaker QA and label beta languages honestly.
5. **Editing friction:** no auto-send; easy undo/backspace; handle selection replacement cleanly; make switching languages obvious.
6. **Platform reality:** iOS cannot match Android's seamless keyboard experience today; product and marketing must not pretend otherwise.

### 2.4 Jobs Sayfill should not take on in v1

- Meeting recording/notetaking (Wispr Flow, Aqua, Willow and others are already there).
- Full grammar assistant or general-purpose keyboard replacement.
- Translation or conversational AI assistant.
- Cloud-only AI rewriting.
- Automatically sending messages or submitting forms.

---

## 3. Market and competitor landscape

### 3.1 Market signals

- **Demand is validated.** Sensor Tower data reported by TechCrunch estimated Wispr Flow was downloaded more than **2.5 million times globally from October 2025 to April 2026**. Wispr raised **$280M at a $2B valuation in August 2026**, bringing total funding to about **$361M**.
- **Mobile monetization is uneven.** In the same Sensor Tower period, India contributed about **14% of Wispr Flow installs but only ~2% of in-app purchase revenue**. In India, usage was roughly 50:50 desktop/mobile, versus an 80:20 desktop-heavy mix in the US. Wispr launched Hinglish support and India-specific annual pricing at about **₹320/month ($3.4)**, with ambitions to go lower. This is strong evidence that a **free, local-language, mobile-first product** addresses a real gap.
- **Platform players are raising the floor.** Google's Gboard **Rambler** (announced May 2026) adds Gemini-powered dictation with filler removal, self-correction, and code-switching; initial rollout was limited to Pixel and Samsung devices, with a mix of on-device and cloud processing. Apple's **iOS 27** adds enhanced systemwide dictation with spelling, punctuation, and capitalization, while Apple has also made third-party keyboard activation more restrictive. Standalone apps now need a stronger reason than “basic dictation.”
- **Privacy and offline are real segments.** Superwhisper, Spokenly, Google AI Edge Eloquent, Hex, Cloudless, FUTO, and Sayboard show demand for on-device or user-controlled transcription. Most are English-centric, paid, new-OS-only, or narrow in language coverage.
- **App Store ratings show a concentrated top.** As of 1 January 2027, US App Store rating counts (not installs) were roughly: Wispr Flow 22.9k at 4.84; Willow 1.15k at 4.60; Typeless 925 at 4.53; Superwhisper 878 at 4.38; Aqua Voice 140 at 4.51; Spokenly 125 at 4.43; Google AI Edge Eloquent 37 at 4.08. India ratings showed Wispr Flow at 5.2k and Twik at 939. Treat these as directional attention signals, not market share.

### 3.2 “WhisperFlow” and “Whisper” are not one competitor

The name is fragmented:

- **Wispr Flow** is the category leader.
- **Whisperflow.app / WhisperDuo** is a separate app with Mac/Android ambitions; its site says iOS is not yet available.
- **Butterfly AI's Whisper Flow / Whisper Type** is another separate Android keyboard/floating-mic product.
- **Whisperflow.de** is a Mac-only open-source product.
- **Whisper** itself is a speech-model family used by many apps (including Spokenly); it is not a single universal mobile keyboard.

Do not position against a fictional monolith called “WhisperFlow.” Competitors are **Wispr Flow and the paid AI-dictation category**, plus **free built-in keyboards** and **open-source/offline keyboards**.

### 3.3 Paid and cloud AI dictation products

| Product | Surfaces and how it works | Languages | Pricing (US list unless noted) | Processing / privacy | Strength | Gap or opening |
|---|---|---|---|---|---|---|
| **Wispr Flow** | iPhone keyboard; Android floating bubble without replacing the keyboard; Mac/Windows/Linux | 100+ languages, including Hinglish | Free weekly allowance; Pro **$15/mo or $12/mo annual**; India ~₹320/mo annual | Cloud only; requires internet; context awareness and cloud history are opt-out controls | Best-known brand, AI cleanup, self-corrections, dictionary, app-aware tone, meeting notetaker, strong trust certifications | No offline; subscription; Android 13+; reads limited screen context for context awareness; heavy AI/meeting focus |
| **Superwhisper** | iPhone keyboard; Android floating button; desktop | 100+ languages | Free tier; Pro listed at **$8.49/mo, $84.99/yr, $249.99 lifetime** | Local models, bring-your-own cloud/API keys; no audio/transcript storage on its servers by default | Privacy-first, offline/local option, custom modes, proven desktop base | Current iOS listing requires iOS 26; paid; local model size/performance depends on device |
| **Willow Voice** | iPhone keyboard; Android floating mic; Mac/Windows | 100+ languages | Free basic tier; Pro **$15/mo or $12/mo annual** | Cloud processing; advertises Privacy Mode and some offline capability; mobile offline availability needs verification | Polished writing, app-specific tone, auto-learning dictionary, strong accessibility/GTM | Subscription; cloud reliance; claims like “3x more accurate” are vendor claims |
| **Typeless** | iOS keyboard; Android floating bubble/voice keyboard; desktop | 100+ languages, claims mixed-language input | Free weekly word limit; Pro **$30/mo or $12/mo annual** | Cloud; Android listing claims zero cloud retention and no training | Mixed-language positioning, clean writing, strong growth in India | Weekly cap; price; reviewers mention keyboard switching for corrections |
| **Aqua Voice** | Full iPhone keyboard; Android floating button; Mac/Windows | Android listing says 50 dictation languages | First 2,000 words free; Pro **$12/mo or $10/mo annual** | Cloud; privacy mode disables retention, not offline | Voice-directed edits, context awareness, developer/professional focus, full keyboard | Expensive; iOS 26+; cloud; smaller language range than 100+ claims elsewhere |
| **Spokenly** | iPhone keyboard; Android floating button; desktop; Chrome extension | 100+ languages | Free unlimited local dictation; Local+ **$39 once**; Pro **$15/mo or $12/mo annual** | Local Whisper/Parakeet models, cloud models, or user-supplied API keys | Local-first option, model choice, flexible pricing | Smaller brand; model setup/performance complexity; niche discovery |
| **WhisperFlow variants** | Varies: Mac/Android keyboard, floating mic, or keyboard | 56+ languages claimed by one variant | Free caps vary (e.g., 2,000 characters/month or 1,000 words/week); ~$12/mo premium | Some claim offline while store listings describe cloud transcription; verify per app | Shows name confusion and demand for low-cost options | Inconsistent claims and fragmented brands; not a single benchmark target |

### 3.4 Built-in, privacy-first, and open-source alternatives

| Product | What it is | Strength | Gap or opening |
|---|---|---|---|
| **Apple Dictation** | Built into iOS and macOS keyboards; enhanced systemwide dictation in iOS 27 | Zero install, free, broad language list, many languages on-device, system integration | Apple-only; fewer customization and app-specific controls; not the same across regions/devices; enhanced features depend on new OS/hardware |
| **Gboard voice typing / Rambler** | Built-in Android keyboard; Pixel/Samsung advanced features; Rambler adds Gemini cleanup and code-switching | Massive distribution, free, improving fast, Android system integration | Rambler initially limited to Pixel/Samsung; mixed on-device/cloud; platform-locked; not a cross-platform privacy-first product |
| **Samsung Keyboard, SwiftKey, Yandex Keyboard** | Built-in or mainstream third-party keyboards with voice features | Free, familiar, language-specific strengths, prediction/typing features | Voice depth varies; many keyboard languages are not voice languages; not privacy-transparent or universal by language |
| **Google AI Edge Eloquent** | Free offline-first iOS dictation app using on-device Gemma models | Validates on-device AI cleanup; private; free | Early, iOS-only, smaller rating base; not a universal 75-language keyboard |
| **FUTO Voice Input / Keyboard** | Android keyboard/voice input with offline Whisper models | Strong privacy; one-time license; offline | Limited/whisper-dependent language coverage; power-user setup |
| **Sayboard** | Open-source Android voice keyboard using downloadable Vosk models | Offline, no voice data sent; multiple languages | Smaller language range than 75+; project-scale UX and polish |
| **HeliBoard** | Open-source keyboard with optional voice input services | Privacy-friendly keyboard base | Not itself a broad speech model; voice depends on external service |
| **WhisperInput, Hex, Cloudless** | Experimental/indie offline voice keyboards | Prove local dictation can work with no account | English/French limited, early UX, small device/language coverage |

### 3.5 What the leaders do better

- Better “ready to send” output: filler removal, self-corrections, app-specific tone, lists, punctuation, dictionary learning.
- Context awareness: reading names/terms from the destination screen.
- Better onboarding, trust certifications, marketing, and desktop-mobile sync.
- Full keyboards and richer editing, especially on iOS.
- Faster iteration on quality for well-resourced languages.

### 3.6 Where the gap is

1. **Free unlimited core across 75+ languages.** Paid leaders cap free tiers or charge monthly.
2. **Offline and private by default.** Most leaders transcribe in the cloud; privacy modes reduce retention but do not make the product offline.
3. **Low-end and older devices.** Several leaders require Android 13+ or iOS 18.3+/26+. Sayfill can target older phones and small model packs.
4. **Underrepresented and Indic languages.** Language counts are high, but quality is often English-first; Hinglish and mixed-language speech remain pain points.
5. **True no-account, no-screen-reading design.** No context capture and no clipboard reading are trust advantages.
6. **Form-aware voice input.** Sayfill's field-type formatting and form-filling heritage are unique if connected to the keyboard.
7. **Open source and self-hosting.** Users, organizations, and language communities can inspect and contribute.

### 3.7 Competitive implication

Do **not** try to outspend Wispr, Google, or Apple on AI rewriting, meeting notes, or enterprise sales. Win the user the leaders under-serve:

> **A free, private, offline-capable voice keyboard that works in the languages people actually speak on the phones they actually own.**

Then add polish, optional cloud/BYOK convenience, and form-fill depth only after the core is trusted and sticky.

---

## 4. Product definition and positioning

### 4.1 Positioning statement

For multilingual mobile users who want to type in chat apps, email, notes, and web forms without a keyboard, **Sayfill Keyboard** is a free, private voice keyboard that turns natural speech into text at the cursor in 75+ languages — offline after a small language pack download, with no account, no word limit, no ads, and no screen reading. Unlike cloud-first AI dictation subscriptions, Sayfill runs on-device first and remains usable on affordable phones.

### 4.2 Brand and messaging

- **Master brand:** Sayfill — “Say it. It fills.”
- **Mobile product name:** Sayfill Keyboard
- **Keyboard line:** “Say it. It types.”
- **Primary promise:** “Voice typing in any app. 75+ languages. Free. Private. Offline.”
- **Proof points:** no account, no word cap, no cloud upload, 30–38 MiB language packs, works in chat apps and most standard text fields, open source.
- **Claims to avoid:** “works in every app,” “100% accurate,” “fluent in every language,” “replaces typing everywhere,” “works offline” (say “works offline after downloading a language pack” and “initial download requires internet”).

### 4.3 Product principles

1. **Free core, forever.** All 75+ languages, offline use, privacy, and core dictation must not be paywalled.
2. **On-device by default.** The microphone path never leaves the phone unless the user explicitly opts into a future cloud option for a specific dictation.
3. **Works where you already type.** A keyboard/IME is the primary surface, not a separate destination app.
4. **No silent or ambient capture.** No always-listening, no auto-send, no screen scraping, no reading other apps' text, no background recording.
5. **Honest language quality.** List languages only with clear “certified” or “beta” labels; do not imply equal accuracy everywhere.
6. **Light on data, storage, battery, and attention.** Small model packs, on-demand downloads, no account, no feed, no notifications unless user asks.
7. **Open and inspectable.** Public source for Sayfill code; pinned, checksummed model artifacts; clear third-party notices.

### 4.4 Non-goals for v1

- Meeting recorder, notetaker, or call transcription.
- Cloud LLM rewriting or app-specific tone generation.
- Translation.
- Full predictive keyboard with swipe typing, emoji AI, or themes marketplace.
- Android floating bubble via AccessibilityService.
- Form autofill across apps.
- Accounts, cloud sync, team dashboards, or enterprise admin.

---

## 5. Product experience

### 5.1 Surface strategy

| Surface | Role | Priority |
|---|---|---|
| **Android keyboard (IME) + companion app** | Universal text entry in chat, email, notes, and browser form fields | **MVP** |
| **Mobile web widget polish** | Site owners add Sayfill to mobile forms; quick validation of mobile UX and language packs | **Phase 0 quick win** |
| **iOS app + Share Extension** | Dictate into a pad, copy/share result; companion for model management and test pad | **Phase 2** |
| **iOS keyboard extension** | Insert last dictation / gated app-switch handoff | **Phase 2 experiment after spike** |
| **Android floating bubble** | Dictate without replacing keyboard | Later / only if policy and user tests justify |
| **Desktop/browser extension** | Existing Chrome extension; future parity | Later |

### 5.2 Android MVP experience

#### Setup flow (target: under 2 minutes, no login)

1. **Install and open.** One screen explains: free, offline, private; no account.
2. **Test pad.** User taps mic, says a sample phrase, sees text appear, downloads the suggested language pack if not installed. Shows size, Wi-Fi recommendation, and progress.
3. **Enable keyboard.** Button opens Android input-method settings; instructions enable Sayfill; then choose Sayfill as the active keyboard. The app verifies activation if possible.
4. **First chat demo.** A short guide shows switching to WhatsApp/Telegram and tapping the mic.

No email, phone number, account, ads, or analytics prompt at onboarding.

#### Keyboard layout and controls

- Large central **mic** button (≥ 48 dp target) with clear idle/listening/stopping states.
- Tap-to-start / tap-to-stop by default; optional hold-to-talk in settings.
- **Live partial text** inserted as composing text, replaced by the final result on stop.
- **Cancel** gesture or button; slide away to cancel; no text inserted on cancel.
- **Undo** last Sayfill insertion; backspace, space, enter/return; respect the editor's send/go action when user taps it. Never auto-send.
- **Language chip** showing current language; tap to open searchable language picker; recent/favorite languages.
- **Keyboard switch** button to jump back to the previous keyboard (important for quick edits and users not ready to commit full-time).
- **Expandable search/punctuation controls** as needed; emoji/quick phrases later.
- **Recording status** visible in keyboard area and status/notification affordance where allowed; no hidden recording.
- Light/dark theme; landscape; safe areas; foldable/tablet layout in later release.
- **Built-in QWERTY and swipe (implemented):** voice stays the default opening panel, with a keyboard icon switching to a built-in QWERTY layout (Shift, symbols, hold-to-repeat Backspace, small inline-dictation mic, Select all, and a Voice chip back to voice). Swipe/glide typing uses an original local decoder and a bundled 12,000-word English dictionary (CC BY-SA 4.0 subset from Voice Keyboard/FrequencyWords); tap typing and voice work in all supported languages. General settings lets users choose Voice (default) or QWERTY + swipe as the opening layout. Direct Select all and selection-aware Backspace fix editing friction; header Share shares the last non-sensitive dictation.
- **Light/dark themes (implemented):** General → Theme selects System (default, follows the phone), Light or Dark for both the app and keyboard. A small half-circle theme toggle in the voice and QWERTY keyboard headers flips light/dark immediately, preserves the current panel, and stores an explicit preference until System is chosen again. All colors, dialogs, keyboard panels, swipe trails and keys have dark palettes; the choice is local only.

#### Field-aware behavior (Sayfill differentiator, small effort)

Use the current editor's `EditorInfo.inputType` only — no screen reading, no surrounding-text harvesting — to apply lightweight formatting:

- **Email fields:** convert spoken “name at example dot com” to `name@example.com` where confident.
- **Phone fields:** normalize spoken digits, spaces, plus sign.
- **URL fields:** normalize “dot” to `.` and add `https://` only when clearly appropriate; never force.
- **Multi-line message fields:** preserve paragraphs after TinyASR's paragraph splitting.
- **Chat fields:** never alter tone or add/remove content; punctuation/capitalization from the engine only.

This is deterministic, offline, and reinforces Sayfill's form-filling identity without adding cloud cost.

#### Safety behavior

- **Password fields:** detect password variations in `EditorInfo.inputType` and disable recording and dictation UI. Clear any buffers; never show partial text. Show a simple “Protected field — voice input off” state.
- **Incognito/private/autofill/no-learning flags:** honor `IME_FLAG_NO_PERSONALIZED_LEARNING`; disable history, learning, and any cloud option; keep local dictation only if safe and allowed.
- **No context reading:** do not use AccessibilityService, do not read clipboard, do not read surrounding text for personalization, do not log keystrokes or text.
- **No auto-send or auto-submit.**

#### Companion app

- **Test pad** with language switcher and sample phrases.
- **Language packs:** browse all supported languages in native names + English; see pack size, shared languages, download/delete/update; Wi-Fi-only toggle; storage usage; resumable downloads; verification status.
- **Settings:** cleanup level, punctuation, auto-stop on silence, haptics, theme, model deletion, default language, privacy explanation.
- **Help:** enable keyboard, troubleshooting in specific apps, accuracy feedback, third-party notices, open-source licenses.
- **Local only:** settings stored on device. No account.

### 5.3 iOS experience (Phase 2, gated)

**Hard constraints to design around:**

- Apple's custom keyboard extensions do not have direct microphone access. Full Access expands sandbox/network/shared-container access but does not turn the keyboard into an audio recorder.
- iOS replaces custom keyboards with the system keyboard in secure fields and phone-pad fields, and app developers can reject custom keyboards entirely.
- iOS 26.4-era changes have made third-party dictation keyboard activation harder; iOS 27 adds stronger built-in dictation. The workflow must be verified on current iOS and against App Review before building a full iOS keyboard.
- Keyboard extensions are memory- and lifetime-constrained; a large on-device ASR model should run in the containing app, not inside the keyboard extension.

**Recommended first iOS release:**

1. **Sayfill app** with test pad, model manager, offline dictation, and “Copy result” (marked sensitive where applicable).
2. **Share Extension** to dictate/share text into apps that accept shared text.
3. **Shortcuts / App Intents / Action Button / Control Center** entry to open Sayfill quickly.
4. **Keyboard extension after a spike only:** tapping the mic key opens the Sayfill app to record; the app transcribes on-device, stores the latest result in the shared App Group, and shows how to return to the host app. On return, the keyboard inserts the result when allowed or offers an “Insert last dictation” key. This requires Full Access; explain exactly why, and keep network/audio upload out of the keyboard.
5. If the handoff fails review or feels unreliable in real use, ship the **app + share/copy** experience only and position iOS honestly as “quick dictation pad” rather than universal keyboard parity.

Do not promise one-tap iOS dictation in marketing until the spike passes on real devices and current App Review rules.

### 5.4 Mobile web quick win (Phase 0)

Even though mobile web cannot type into other apps, it is the fastest way to improve the existing product and learn:

- Audit `demo.html`, `docs.html`, and `playground.html` on iOS Safari, Android Chrome, Samsung Internet, and Firefox Android.
- Make the Sayfill widget touch-first: ≥ 44 px targets, language picker readable on small screens, no focus theft from the field, positioning above the software keyboard / within the visual viewport, safe-area insets, and no off-screen overflow.
- Test the TinyASR WASM offline path on mid-range Android and older iOS; show download size and cache status clearly.
- Improve mobile copy: explain that browser speech support varies and that TinyASR works offline after download.
- Optionally add a simple installable **Sayfill test pad / quick copy PWA** on sayfill.com for trying languages and copying text. Do not present it as a universal keyboard; it cannot type into other apps.

### 5.5 Form filling and Sayfill's long-term mobile edge

- Keep the existing script-tag form widget for site owners; mobile polish improves conversion and accessibility for their forms.
- The Android keyboard can dictate into web forms in any browser, and field-aware formatting makes forms better.
- Later experiments (not MVP): Android Autofill integration for name/address/contact fields; iOS AutoFill; form-aware voice commands inside hosted Sayfill forms; share-to-Sayfill from a form.
- Do not use AccessibilityService to scrape form fields in v1. That creates policy, trust, and maintenance risk.

### 5.6 Scope and priority matrix

| Priority | Feature |
|---|---|
| **Must — MVP** | Android IME + companion app; native TinyASR; 36 model packs covering 75+ languages; on-demand download with checksum and delete; searchable language picker; live partial + final text; insert/replace selection; undo; secure-field blocking; no account/ads/telemetry by default; no history by default; light/dark; TalkBack + large targets; privacy policy + licenses; field-aware email/phone/URL formatting; Play Store + GitHub APK |
| **Should — next** | Auto language detection (`tinylid`) as optional beta; custom local word replacements; conservative filler/self-correction cleanup for Tier A languages; recent/favorite languages; Wi-Fi-only download toggle; iOS app + Share Extension; mobile web polish; in-app “test phrase” and feedback flow; community QA pack labeling |
| **Could — later** | iOS keyboard extension if viable; optional BYOK cloud cleanup/transcription; voice shortcuts/snippets; simple QWERTY row; Android floating bubble; translation; autofill; desktop sync; themes; language expansion beyond 75 |
| **Won't — v1** | Accounts, cloud default, ads, data sale, meeting notetaker, always-on listening, auto-send, screen scraping, full grammar assistant, paid language packs, word caps |

---

## 6. Language and accuracy strategy

### 6.1 Availability vs quality

Sayfill should launch with **all current 75+ languages available for download**, but communicate quality honestly:

| Tier | Meaning | Launch treatment |
|---|---|---|
| **Certified (Tier A)** | Native-speaker QA on a defined benchmark, device matrix, and clean/noisy samples; acceptable error and latency | Marked ready; store screenshots and language picker surface these first |
| **Supported / Beta (Tier B)** | Model is available from TinyASR and basic QA passes, but no deep native-speaker certification yet | Downloadable with a “Beta” badge; collect feedback; do not claim parity |
| **Coming later / gap** | Language not in current TinyASR coverage (e.g., Swahili, Hausa, Yoruba, Nepali, Filipino/Tagalog, Pashto, Somali) | Do not list as available; evaluate other engines/models later |

**Proposed first certification wave (12 languages):** English, Hindi, Bengali, Marathi, Urdu, Tamil, Telugu, Spanish, Portuguese (Brazil), Arabic, Indonesian, French.  
**Second wave:** Chinese (Simplified/Traditional), Russian, Japanese, Korean, German, Vietnamese, Turkish, Punjabi, Gujarati, Kannada, Malayalam, Odia, Assamese, Sinhala, and others based on tester capacity. These lists are proposals for discussion, not final launch claims.

### 6.2 Benchmarks and release gates

- Test on at least three Android device classes: entry-level (3–4 GB RAM, older CPU), mid-range, and flagship.
- Quiet and noisy audio; reading passage and spontaneous speech; names, phone numbers, emails, and addresses; accented speakers.
- Metrics: word error rate for spaced languages; character error rate for Chinese/Japanese/Thai and other scripts where WER misleads; human edit rate (“ready to send” without correction); first-partial latency; final latency after stop; peak memory; battery/thermal behavior.
- Do not rely only on TinyASR's published FLEURS/Common Voice benchmarks or flagship-device numbers. Those show feasibility; they are not proof for real chat speech on a low-end phone.
- Release gates are proposed in Section 11 and can be calibrated during beta.

### 6.3 Code-switching and Hinglish

This is a major market requirement and a current technical weakness:

- TinyASR runs one language per recognition session. Sayfill's current language list supports Hindi/Marathi/Urdu in Devanagari/Arabic scripts, not seamless Roman-script Hinglish mixed with English.
- Competitors are investing here: Wispr Flow has a Hinglish model and India pricing; Gboard Rambler advertises code-switching; Typeless claims mixed-language input.
- **MVP:** allow switching language between dictations; remember recent languages; do not market mixed-language support. Collect consented examples in a benchmark (no audio upload by default; opt-in tester program).
- **R&D track:** test transliteration-aware post-processing, English+Indic model combinations, and alternative engines (e.g., Whisper-family, IndicConformer, Sherpa-ONNX) for code-switched speech. Only add a “Hinglish / mixed” mode when measured edit rate beats single-language selection.

### 6.4 Auto language detection

TinyASR's `tinylid` (78 languages, ~4 MiB) makes an optional **Auto** mode plausible. Treat it as beta:

- Detect the dominant spoken language from the first few seconds when the user chooses Auto.
- Show the detected language prominently; let the user override before committing.
- Do not auto-switch models mid-sentence in MVP; model loading and latency make that risky.
- Keep manual language selection as the default for predictability.

### 6.5 Cleanup policy

- Rely on TinyASR for punctuation, capitalization, paragraph splitting, and its second-pass accuracy.
- Add **conservative, deterministic cleanup** only where high confidence:
  - remove fillers (`um`, `uh`, equivalent lists per certified language);
  - collapse accidental repeated words;
  - handle explicit self-corrections (“actually”, “no wait”) only after native-speaker evaluation;
  - never rewrite meaning, never shift tone, never translate, never add content.
- Make cleanup optional and reversible (undo restores inserted text; ideally show a setting per language).
- No on-device LLM rewriting in MVP: language coverage, size, battery, and quality are not yet justified for a free 75+ language app.
- Later: optional BYOK/cloud polish for users who explicitly want tone/rewrite; never default.

### 6.6 UI localization

- Keyboard UI must be readable in Tier A languages; start with English + Hindi + Spanish + a community translation pipeline, expand as translations are verified.
- Language names always appear in their native script plus English search terms, so users can find their language even if the UI language differs.
- Onboarding and privacy explanation should be localized in the first certification wave.

---

## 7. Technical architecture

### 7.1 Recommended stack

- **Android:** Kotlin app + `InputMethodService` keyboard; Jetpack Compose for companion UI; AndroidX; DataStore for settings; no webview in the keyboard path.
- **Shared ASR core:** Rust built from TinyASR (Apache-2.0) with a thin shared Rust layer for audio preprocessing, model lifecycle, VAD, streaming state, deterministic cleanup, and field-aware formatting. Expose C ABI; use JNI on Android and a static library/XCFramework bridge on iOS later.
- **iOS (Phase 2):** SwiftUI app + keyboard extension + Share Extension; Rust core via C/Swift bridge; app does recording/transcription because keyboard extensions cannot access the microphone.
- **Web:** keep the existing JS widget; do not embed the WASM engine inside the native IME. Share model manifests, language data, test vectors, and docs.
- **Backend:** none for MVP. Static model manifest and downloads from HTTPS CDN/mirrors; static site for privacy/docs. No account service, no audio server, no telemetry backend.

### 7.2 High-level flow

```
Android host app / browser field
        |
        v
InputMethodService (Kotlin)
  - keyboard UI, composing text, selection, undo
  - EditorInfo checks: password / no-learning
        |
        v
Sayfill core (Rust, JNI)
  - AudioRecord 16 kHz mono -> VAD -> TinyASR streaming partials
  - on stop: second-pass final text -> deterministic formatting
        |
        v
InputConnection: setComposingText(partial) -> commitText(final)
        |
        v
Destination app field (chat, email, browser form)
```

No network call occurs in this path. The model manager downloads packs only in the companion app when the user asks.

### 7.3 Model packs and manifest

- Build one tiny model manifest (signed or hash-verified; shipped in app and refreshable).
- Each pack entry includes: id, TinyASR file name, language tags, human-facing language names, uncompressed size, download size, SHA-256, engine/model version, minimum app version, mirrors, license notice.
- Download behavior: Wi-Fi suggestion with explicit cellular confirmation; resumable; checksum verification; atomic install; storage check; cancel; delete; show installed/update available; verify manifest signature/hash.
- Pin upstream TinyASR commit and model hashes; never execute remote code; update packs independently of app when compatible.
- Host on sayfill.com/CDN with GitHub Releases or other mirrors as fallback; self-hosting supported for organizations.
- Show shared-pack languages before download (e.g., “One 33 MB pack covers Hindi, Marathi, Urdu offline”).

Example manifest shape:

```json
{
  "manifest_version": 1,
  "engine": "tinyasr",
  "engine_compat": "1.x",
  "packs": [
    {
      "id": "hi-mr-ur",
      "file": "hi-mr-ur.tzf",
      "languages": ["hi", "mr", "ur"],
      "download_bytes": 33000000,
      "sha256": "<sha256>",
      "license": "Apache-2.0",
      "min_app_version": "1.0.0"
    }
  ]
}
```

### 7.4 Keyboard integration details

- **Streaming insertion:** use `setComposingText` for partial results so apps show live text without repeated deletion; on stop, replace the composing region with the final text and commit. Test across WhatsApp, Telegram, Instagram, Gmail, Slack, Chrome address/form fields, and SMS.
- **Undo:** track characters inserted by the current dictation; undo deletes only those characters if the cursor is still in the expected range; otherwise disable or safely cancel.
- **Selection replacement:** if text is selected when dictation starts, replace selection with final text; keep behavior predictable.
- **I/O:** use 16 kHz mono PCM similar to the existing TinyASR capture; keep mic capture minimal; use VAD to trim silence; release audio resources promptly.
- **Model lifecycle:** load lazily on first dictation; keep warm briefly while keyboard is active; unload after inactivity or on memory pressure; never block keyboard UI while loading; show clear loading state.
- **Editor flags:** inspect `EditorInfo.inputType` for password variations; inspect `IME_FLAG_NO_PERSONALIZED_LEARNING`; use `EditorInfo.imeOptions` for action button behavior. Do not request extracted text for context.
- **No AccessibilityService, no overlay permission, no contacts, no clipboard read** in MVP.
- **Manifest/permissions:** standard IME binding (`BIND_INPUT_METHOD`), `RECORD_AUDIO` runtime permission, `INTERNET` only for model management (app code path; keyboard path makes no network calls), no background service.
- **Min/target OS:** propose `minSdk 26` (Android 8) or `minSdk 28` depending on device results; target API 36 per current Play requirements. Ship `arm64-v8a` first; evaluate 32-bit only if low-end reach requires it and TinyASR performance accepts it.

### 7.5 Technical reuse from the current repo

- Port the language table mapping from `dist/sayfill.js` (76 locale entries, 36 pack mapping, native names) into shared data/tests.
- Reuse the deterministic form-field semantics (email/phone normalization) from `freeflow.js` where applicable, as field-aware formatting rules.
- Reuse privacy language, third-party notices, release/testing discipline, and documentation style.
- Do not reuse browser-only code in the IME; avoid WebView/WASM in the keyboard path for latency and memory.

### 7.6 Testing and CI

- Rust core unit tests: model manifest validation, checksum, language mapping, formatting rules, cleanup rules.
- Android instrumentation: IME composing/commit/undo, password-field blocking, no-learning flag, selection replacement, rotation, process death, no-network-while-dictating assertion.
- App-compatibility matrix: WhatsApp, Telegram, Instagram, Gmail, Slack, Chrome, Samsung Internet, SMS, Notes; note unsupported custom editors honestly.
- Device matrix: at least one entry-level, one mid-range, one flagship; Android 8/10/12/14+ where supported; one tablet/foldable if claiming support.
- Model/license tests: all packs referenced by manifest exist, hashes match, notices present.
- Security checks: no audio/transcript logging; no network during dictation; release signing; dependency/license audit.

---

## 8. Privacy, security, and compliance

### 8.1 Data map (MVP)

| Data | Where it lives | Retention | User control |
|---|---|---|---|
| Microphone audio | RAM only, local inference | Discarded on stop/cancel; never uploaded | Stop/cancel anytime; password fields blocked |
| Transcript | Keyboard composition buffer + destination app field | Sayfill does not store it; destination app's own policy applies | Undo before sending; no history by default |
| Settings and selected languages | App-private local storage | Until changed/uninstall | Clear in app/uninstall |
| Language packs | App-private storage | Until deleted/uninstall | Download/delete anytime |
| Model downloads | HTTPS from static CDN; no account/ID | Server/CDN logs may be standard technical logs | Self-host option; no audio in requests |
| Crash diagnostics | Platform crash reports by default; optional in-app feedback | Per platform policy | No text/audio in reports; opt-in for any additional telemetry |
| Analytics | None by default | — | If added later, opt-in, aggregate, no text/audio/IDs |

### 8.2 Trust rules

- **No account, no ads, no data sale, no model training on user speech.**
- **No cloud by default.** If cloud fallback is added later, it must be explicit per session, clearly name the provider, explain what is sent, and work only with user consent. BYOK keys stored in platform secure storage.
- **No screen context, no clipboard reading, no contacts, no accessibility service** in MVP.
- **No password/secure field capture.** For Android, inspect input type flags; for iOS, the system replaces custom keyboards in secure fields, and the companion app must not record in secure contexts.
- **No auto-send.**
- **Clear active recording state** with visible mic state and a stop/cancel control.
- **Clipboard:** avoid using it for normal insertion; if the user explicitly copies, mark clip sensitive on Android and offer clear-clipboard guidance. Never auto-read clipboard.
- **Supply chain:** pin TinyASR commit and models, verify hashes, publish third-party notices (Apache-2.0 TinyASR, MIT Silero VAD, YODAS attribution, etc.), and include license screens in app.
- **Security disclosure:** publish a vulnerability contact and policy on sayfill.com; no secrets in source; signed releases.

### 8.3 Store and regulatory checklist

- Google Play Data Safety form and permission declarations; microphone and internet justification; no accessibility permission in MVP.
- Apple privacy nutrition labels; microphone usage description; keyboard Full Access explanation if keyboard extension is built; App Review notes explaining on-device processing.
- GDPR and India DPDP Act review: no personal data collection by Sayfill in MVP keeps obligations simpler, but destination apps and platform crash reporting still matter; have counsel review privacy policy and consent copy.
- Open-source license compliance and third-party notices.
- Accessibility review with TalkBack and large text; contrast; touch target sizes; no timing-only interactions.
- Age rating: general utility, not directed to children.

---

## 9. Feasibility, effort, and roadmap

### 9.1 What is easy, medium, and hard

| Difficulty | Work | Effort | Value |
|---|---|---|---|
| **Easy** | Mobile polish of current Sayfill web widget and docs | 0.5–1.5 dev-weeks | Immediate improvement for mobile forms; validates touch UX |
| **Easy** | Native TinyASR benchmark harness on 3 Android devices and 5 languages | 1 dev-week | Answers the biggest feasibility question before committing |
| **Easy** | Android IME proof: mic button, live partial text, commit into chat field | 1 dev-week | Proves keyboard integration in real apps |
| **Easy** | Store assets, privacy copy, demo scripts in 6–12 languages, license screen | 1 dev-week | Reduces trust/download friction |
| **Medium** | Model manifest, downloader, storage manager, checksum/update flows | 1.5–2.5 dev-weeks | Core enabler for small packs and free scale |
| **Medium** | Production Android keyboard UI, accessibility, settings, onboarding, test pad | 2–3 dev-weeks | Usable, trustworthy product |
| **Medium** | Rust core integration, audio pipeline, streaming/second-pass insertion, undo, field-aware formatting | 3–4 dev-weeks | Core dictation quality and stability |
| **Medium** | Searchable language picker, native names, pack grouping, Tier A QA | 1.5–3 dev-weeks | Makes 75+ languages understandable and usable |
| **Medium** | Conservative deterministic cleanup for Tier A languages | 1–2 dev-weeks | Improves “ready to send” without cloud cost |
| **Medium** | iOS app + test pad + Share Extension | 3–5 dev-weeks | Gives iPhone users a useful private dictation pad |
| **Hard** | iOS keyboard extension with app-switch handoff and App Review | 2–3 dev-weeks spike; 5–8 dev-weeks if viable | Potentially useful, but platform-fragile |
| **Hard** | Code-switching (Hinglish etc.) model/R&D | 3–6+ dev-weeks research | Huge market value, uncertain accuracy |
| **Hard** | Low-end real-time performance and battery optimization | Ongoing 2–4 dev-weeks | Required for “everyone” promise |
| **Hard** | On-device AI cleanup / optional cloud BYOK | 4+ dev-weeks | Polish, but not core differentiator initially |
| **Hard** | New languages beyond TinyASR (Swahili, Hausa, Nepali, Filipino, etc.) | 3–6+ dev-weeks per engine/benchmark track | Expands true global coverage |

Estimates are for planning, not commitments, and assume focused engineering time plus community language testers.

### 9.2 Phased plan

| Phase | Time (indicative) | Deliverables | Exit gate |
|---|---|---|---|
| **Phase 0 — De-risk and quick wins** | Weeks 0–2 | Mobile web widget audit + fixes; Android TinyASR benchmark app on 3 device classes; IME proof in WhatsApp/Chrome; model manifest draft; baseline privacy/UX tests | **Gate 0:** TinyASR runs at acceptable speed/memory on target low-end device for at least English + 2 Indian languages; IME proof inserts live text in chat apps |
| **Phase 1 — Android MVP** | Weeks 2–10 | Production keyboard + companion app; native Rust core; model manager; 75+ languages available with Tier A/B labels; onboarding; accessibility; offline/no-network tests; security review; Play closed beta | **Gate 1:** Beta users complete activation and dictation in chat apps; crash-free and latency targets; zero audio uploads; privacy review passed |
| **Phase 1.5 — Public Android launch** | Weeks 10–12 | Public Google Play listing, GitHub APK, F-Droid evaluation; docs, FAQ, privacy page; 12-language Tier A QA; launch assets; support/feedback loop | **Gate 2:** Play policy compliance, store rating/feedback thresholds, no blocker quality bugs |
| **Phase 2 — iOS and polish** | Weeks 10–18 (partly parallel) | iOS app + Share Extension + test pad; optional keyboard spike; auto language detection beta; deterministic cleanup; custom word replacements; localized UI expansion | **Gate 3:** iOS workflow accepted and reliable on current iOS; if not, ship app/share only without keyboard |
| **Phase 3 — Expansion** | Month 4–6 | Optional BYOK/cloud polish; code-switch beta if benchmark passes; form/autofill experiments; more languages; deeper accessibility features; desktop sync exploration | Each feature passes privacy, cost, and quality gates before public release |

**Team assumption:** 1–2 engineers who can ship Android/Kotlin and Rust (plus iOS/Swift skill or contractor for Phase 2), with community native-speaker testers. A solo part-time developer should roughly double the calendar time.

### 9.3 Critical gates and fallbacks

| Gate | Question | If it fails |
|---|---|---|
| **G0 Performance** | Does TinyASR give usable latency, memory, and accuracy on an entry-level Android phone? | Try smaller/alternative models (e.g., Sherpa-ONNX/Whisper quantized) or raise minimum device floor; do not ship “free for everyone” claim on hardware that cannot run it |
| **G1 Sticky use** | Do beta users enable the keyboard and dictate repeatedly in chat apps? | Fix onboarding/switch friction; test hold-to-talk vs tap; add basic QWERTY if switching to other keyboards is the blocker |
| **G2 Trust/quality** | Are there zero uploads in dictation, no secure-field recording, and acceptable edit rates? | Block release; fix privacy/accuracy issues before scale |
| **G3 iOS viability** | Does the app-switch/keyboard workflow work on current iOS and pass review? | Ship iOS app + Share Extension only; defer keyboard |
| **G4 Code-switch** | Does a mixed-language benchmark show a measurable win? | Keep one language per session; do not market code-switching until proven |

---

## 10. Economics and sustainability

### 10.1 Why free is credible

- **Zero marginal speech cost:** on-device TinyASR avoids per-minute ASR fees. Cloud-only competitors must cover inference, model, and support costs, which is why paid tiers and caps exist.
- **Illustrative contrast:** Google Cloud Speech-to-Text V2 standard list pricing is about **$0.016/audio minute**. At 1,000 users × 30 minutes/month, that would be roughly **$480/month** before AI cleanup and other costs (list-price illustration, not a quote; discounts/terms vary). A free on-device product avoids this variable bill.
- **Small, cacheable downloads:** each user downloads only one or a few 30–38 MiB packs. 10,000 users downloading one 35 MB pack is about 350 GB of one-time egress, manageable through a CDN and mirrors, with no per-dictation server cost.
- **Open-source and self-hosting:** organizations and communities can host model files themselves, reducing dependency on a single CDN.

### 10.2 Cost buckets

| Cost | Nature | Notes |
|---|---|---|
| Engineering | Dominant | 10–13 dev-weeks for Android MVP; iOS adds 4–8+ |
| QA devices | One-time/low | At least 3 Android reference devices; borrow/community testers where possible |
| Store fees | Fixed | Google Play one-time registration; Apple Developer Program annual fee (verify current fees by region) |
| Hosting/CDN | Variable, small | Static model packs and site; monitor egress; mirrors; compression already applied to models |
| Legal/privacy | One-time/recurring | Privacy policy, license review, optional security assessment |
| Design/assets/localization | Small–medium | Store assets, demo videos, community translations |
| Support/community | Ongoing | GitHub issues, community QA, language testers |

### 10.3 Sustainability without paywalling the core

1. **Donations** (existing Buy Me a Coffee link) and GitHub Sponsors.
2. **Grants and mission-aligned funding** for language access, accessibility, digital inclusion, and open-source infrastructure.
3. **Donor/volunteer language QA** with public recognition and contributor guidelines.
4. **Optional paid convenience later**, only if it never removes core language/offline/privacy access: e.g., hosted model mirror for organizations, managed cloud fallback with BYOK or fair-use, white-label form widget support, priority enterprise support.
5. **No ads, no data sale, no training on user speech, no core word cap.**

---

## 11. Go-to-market and launch

### 11.1 Launch sequence

1. **Closed beta (30–50 users)** across at least 5 languages and 3 device classes; recruit native speakers from GitHub, Indic language communities, accessibility groups, and student networks. Use a short structured test script and a feedback form; do not collect audio by default.
2. **Public Android launch** on Google Play, GitHub Releases APK, and F-Droid (evaluate policy/licensing). Update sayfill.com with a dedicated mobile page, 15–30 second demo videos, privacy explainer, and “Try on web” demo.
3. **Community launch:** Hacker News “Show HN” (open-source/offline angle), Product Hunt, Android communities, Indian language/tech communities, accessibility networks, and language-learning communities. Avoid spam; lead with a demo and honest limitations.
4. **iOS waitlist / app + share launch** only after Android is stable and the iOS spike has a clear go/no-go.
5. **Localized launch waves:** store listing and demo clips in Tier A languages; community ambassadors for beta languages.

### 11.2 Messaging that works

- **Headline:** “Speak in your language. Type in any app. Free, private, offline.”
- **Proof:** 75+ languages, 30–38 MiB packs, no account, no word cap, works in WhatsApp/Telegram/Gmail/Chrome forms, open source.
- **Honesty:** “Works in apps that use standard text fields. Password fields and some custom editors are excluded. Download a language pack once, then dictate offline.”
- **Demos:** 15-second clips in WhatsApp/Telegram/web forms; show airplane mode after download; show language switch; show no account; show English, Hindi, Spanish, Arabic, Tamil, etc.
- **Audience-specific hooks:** privacy users (“your voice never leaves your phone”), multilingual users (“one pack covers Hindi, Marathi, Urdu”), low-end users (“small packs, works without internet”), accessibility users (“large mic, no timeout, no auto-send”), site owners (“existing Sayfill script; mobile form support”).

### 11.3 Onboarding optimization

- Put the **test pad before keyboard setup** so users experience the magic before granting permissions.
- Show **language pack size and Wi-Fi recommendation** honestly; pre-select device language pack.
- Explain **why microphone and keyboard access are needed** in one short sentence each.
- Use Android's direct settings intents and return-state detection; provide a short troubleshooting page for OEM-specific keyboard settings.
- Track activation locally/opt-in or through beta studies; do not log text.

---

## 12. Metrics and validation

Because Sayfill is privacy-first and accountless, metrics must be minimal and opt-in. Proposed targets are for beta calibration, not guarantees:

| Area | Metric | Method | Proposed beta target |
|---|---|---|---|
| Activation | Install → keyboard enabled → first successful insertion | Beta cohort / opt-in aggregate funnel | ≥ 50–60% of guided beta users |
| Speed to value | Median time to first successful dictation | Beta study | ≤ 10 minutes |
| Retention | Users dictating in week 4 after activation | Beta follow-up / opt-in aggregate | ≥ 30–40% |
| Usage | Dictation sessions per active user per week | Opt-in aggregate counters only; no text | ≥ 5 sessions/week for retained users |
| Quality | WER/CER on language benchmark; human edit/undo rate | Offline benchmark + beta study | Tier A WER/CER targets set per language after baseline; undo rate < 10% |
| Latency | Final text after stop; first partial | On-device benchmark | Final p50 ≤ 1.0 s on mid-range; p90 ≤ 2.0 s; calibrate low-end |
| Performance | Real-time factor, peak memory, crash-free sessions, battery | Benchmark + platform vitals | RTF ≥ 1.5× on entry target; peak memory within budget (~300 MB total target); crash-free ≥ 99.5% |
| Privacy | Network calls during dictation; audio files written; secure-field recordings | Automated test + manual audit | 0 / 0 / 0 |
| Trust | Store rating; feedback sentiment; data/privacy questions | Store + community | ≥ 4.3 rating; no privacy blocker |
| Sustainability | Donations/grants; CDN egress cost per 1,000 downloads | Finance dashboard | Cover hosting/store costs at beta scale; growing contributor base |

**Learning questions for beta:**

- Tap-to-stop vs auto-stop on silence: which feels more reliable in chat?
- Is switching from Gboard a blocker? Do users want a basic QWERTY for corrections?
- Which languages are tried first vs retained? Is the “Beta” label trusted or confusing?
- Does field-aware email/phone formatting help or surprise users?
- How often do users correct names/numbers, and would local word replacements help?
- Is offline a top-3 reason to install, or a secondary trust signal?
- What percentage of users want cloud/AI rewrite if it means leaving the phone?

---

## 13. Risks and mitigations

| Risk | Likelihood / impact | Mitigation |
|---|---|---|
| **Low-end performance or memory** | Medium / High | Gate 0 benchmark; lazy load/unload models; arm64 first; consider smaller/alternative engines; clear compatibility messaging |
| **Accuracy gaps in accents, noise, rare languages** | High / High | Tier A/B labeling; native-speaker QA; conservative claims; deterministic cleanup only; optional later cloud fallback for hard cases |
| **Code-switching (Hinglish etc.)** | High / High | Explicit R&D track; do not claim until measured; test hybrid models; allow quick language switch between messages |
| **iOS platform restrictions / App Review** | High / High | Android-first; app + Share Extension first; keyboard only after real-device spike; fallback without keyboard; no private APIs |
| **Google/Apple free features close the gap** | Medium–High / High | Compete on free unlimited 75+ languages, offline/privacy, older devices, form-aware input, open source; ship fast and focus on under-served languages |
| **Play Store policy / accessibility misuse** | Medium / High | No AccessibilityService or overlay in MVP; standard IME only; accurate Data Safety; no misleading claims |
| **Trust/permission fear** | High / Medium | On-device clearly explained; no account; no telemetry; open source; test pad first; privacy policy; security disclosure; independent review |
| **Model/license compliance** | Low–Medium / High | Pin commit/hashes; include Apache-2.0/MIT/CC notices; legal review; no remote code execution |
| **Download friction / data costs** | Medium / Medium | 30–38 MiB packs; Wi-Fi prompt; resumable; shared pack explanation; mirrors/self-host; regional launch partnerships |
| **Maintainer capacity / burnout** | Medium / High | Narrow MVP; reuse existing assets; community QA; grants/donations; avoid feature creep (no notetaker/LLM rewrite in v1) |
| **Brand/name confusion with WhisperFlow/Wispr/others** | Medium / Medium | Consistent “Sayfill Keyboard” naming; clear comparison page; don't use competitor trademarks in app name |
| **Privacy incident or malicious update** | Low / High | No audio upload path; signed releases; reproducible builds goal; dependency audit; minimal permissions; disclosure policy |
| **Cloud/BYOK complexity/abuse later** | Medium / Medium | Keep optional and off by default; BYOK local secure storage; rate limits if any server proxy; clear provider disclosure |

---

## 14. Decisions needed

1. **Approve the Android-first, offline-first strategy** and the “free core forever” principle?
2. **Device floor:** `minSdk 26` vs `28`; arm64-only vs 32-bit support; which reference low-end devices to buy/borrow?
3. **Which 12 languages form the first certified wave**, and who owns native-speaker QA for each?
4. **No telemetry at launch**, or opt-in aggregate metrics only? (Recommendation: no telemetry at launch; rely on opt-in beta studies and store console data.)
5. **iOS scope:** app + Share Extension only, or budget the keyboard spike immediately? (Recommendation: spike only after Android beta; commit to full iOS keyboard only if Gate 3 passes.)
6. **Cleanup:** deterministic rules only in v1, with no AI rewrite? (Recommendation: yes.)
7. **Sustainability:** donations/grants first; when (if ever) to add optional paid convenience?
8. **Form strategy:** mobile web polish only in v1; Android Autofill later? (Recommendation: yes.)
9. **Model hosting:** sayfill.com/CDN primary + GitHub mirror, or GitHub Releases primary? Need a bandwidth budget and self-host docs.
10. **Brand:** approve “Sayfill Keyboard — Say it. It types.” and store naming.

---

## Appendix A — Current language coverage and model packs

**Selectable locale entries (76):**

```
en, zh, zh-TW, yue, es, hi, ar, pt, bn, ru, ja, fr, de, ur, id, ms, pa, mr, te, ta, kn, ml, gu, or, as, si, tr, az, ko, vi, it, fa, th, lo, my, km, am, pl, uk, cs, sk, ro, sq, nl, af, sv, da, nb, nn, is, fi, et, lv, lt, hu, el, bg, sr, hr, bs, sl, mk, be, he, hy, ka, kk, ky, uz, tg, tk, tt, ba, mn, ku, ckb
```

**TinyASR model packs (36 files; language tags as mapped in Sayfill):**

```
en-ru-uk.tzf               en, ru, uk
en-es-it-pt.tzf            es, it, pt
uz.tzf                     uz-Latn, uz-Latin-Russian, uz-Cyrl
fa.tzf                     fa
en-km.tzf                  km
ar.tzf                     ar
id-ms.tzf                  id, ms
fr-de.tzf                  fr, de
zh.tzf                     zh-Hans, zh-Hant
tr-az.tzf                  tr, az
hi-mr-ur.tzf               hi, hi-Deva, mr, mr-Deva, ur
pl-cs-sk.tzf               pl, cs, sk
bg-sr-hr-bs-sl-mk.tzf      bg, sr, sr_latn, hr, bs, sl, mk
ko.tzf                     ko
vi.tzf                     vi
nl-sv-no-da-is-af.tzf      nl, sv, no-Bokmål, no-Nynorsk, da, is, af
ja.tzf                     ja, ja-Hira, ja-Kana
he.tzf                     he
kk-ky.tzf                  kk, ky
th-lo.tzf                  th, lo
my.tzf                     my
gu-bn-pa-si-or-as.tzf      gu, bn, pa, si, or, as
ta-te-kn-ml.tzf            ta, te, kn, ml
hu-fi-et.tzf               hu, fi, et
ro-sq.tzf                  ro, sq
el.tzf                     el
ka-hy.tzf                  ka, hy
yue.tzf                    yue
lt-lv.tzf                  lt, lv
ku.tzf                     ku-Kurmanji, ku-Sorani
tt-ba.tzf                  tt, ba
mn.tzf                     mn
tg.tzf                     tg
tk.tzf                     tk
am.tzf                     am
be.tzf                     be
```

Notes:
- The count of mapped language tags (including script variants and aliases) is larger than the documented 75 languages/script variants; use Sayfill's language table as the product-facing source of truth.
- TinyASR claims ~30–38 MiB gzipped per model, ~120 MiB RAM, streaming plus second pass, punctuation/capitalization, paragraph splitting, Silero VAD, and `tinylid` language identification (78 languages, ~4 MiB).
- Gaps to evaluate later include Swahili, Hausa, Yoruba, Igbo, Zulu, Nepali, Pashto, Filipino/Tagalog, and Somali.

---

## Appendix B — Sources

### Local repository
- [README.md](./README.md)
- [docs/ARCHITECTURE.md](./docs/ARCHITECTURE.md)
- [docs.html](./docs.html)
- [roadmap.html](./roadmap.html)
- [dist/sayfill.js](./dist/sayfill.js)
- [freeflow.js](./freeflow.js)
- [extension/manifest.json](./extension/manifest.json)
- [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)
- [package.json](./package.json)

### TinyASR and speech engines
- TinyASR repository and README: https://github.com/dkaraush/tinyasr
- TinyASR C header: https://github.com/dkaraush/tinyasr/blob/main/include/tinyasr.h
- TinyASR models: https://huggingface.co/TelegramMessenger/TinyASR
- whisper.cpp: https://github.com/ggml-org/whisper.cpp
- sherpa-onnx: https://github.com/k2-fsa/sherpa-onnx
- Moonshine: https://github.com/moonshine-ai/moonshine
- Vosk models: https://alphacephei.com/vosk/models
- AI4Bharat IndicConformer: https://github.com/AI4Bharat/IndicConformerASR

### Competitor products and listings
- Wispr Flow: https://wisprflow.ai/ ; https://wisprflow.ai/pricing ; https://wisprflow.ai/android ; https://wisprflow.ai/privacy ; https://wisprflow.ai/features ; https://wisprflow.ai/accessibility ; https://wisprflow.ai/comparison/apple-dictation-alternative ; https://wisprflow.ai/comparison/google-voice-typing-alternative
- Superwhisper: https://superwhisper.com/ ; https://apps.apple.com/us/app/superwhisper/id6471464415
- Willow Voice: https://willowvoice.com/ ; https://apps.apple.com/us/app/willow-dictation-ai-keyboard/id6753057525
- Typeless: https://www.typeless.com/ ; https://www.typeless.com/pricing
- Aqua Voice: https://aquavoice.com/ ; https://aquavoice.com/ios ; https://aquavoice.com/pricing
- Spokenly: https://spokenly.app/ ; https://spokenly.app/pricing
- Google AI Edge Eloquent: https://apps.apple.com/us/app/google-ai-edge-eloquent/id6756505519
- Apple Dictation guide: https://support.apple.com/guide/iphone/dictate-text-iph2c0651d2/ios
- Gboard voice typing help: https://support.google.com/gboard/answer/11197787
- Gboard language help: https://support.google.com/gboard/answer/7068494
- Microsoft SwiftKey: https://www.microsoft.com/en-us/swiftkey
- FUTO Voice Input/Keyboard: https://voiceinput.futo.tech/ ; https://keyboard.futo.tech/
- Sayboard: https://github.com/ElishaAz/Sayboard
- HeliBoard: https://github.com/HeliBorg/HeliBoard
- WhisperInput: https://github.com/alex-vt/WhisperInput
- Whisperflow.app: https://whisperflow.app/
- Butterfly Whisper Flow/Type: https://whisperflow.org/
- Whisperflow.de: https://whisperflow.de/

### Market and funding reporting
- TechCrunch, “Wispr raises $280M at $2B valuation as it looks beyond dictation” (Aug 17, 2026): https://techcrunch.com/2026/08/17/wispr-raises-280m-at-2b-valuation-as-it-looks-beyond-dictation/
- TechCrunch, “Voice AI in India is hard — Wispr Flow is betting on it anyway” (May 9, 2026): https://techcrunch.com/2026/05/09/voice-ai-in-india-is-hard-wispr-flow-is-betting-on-it-anyway/
- TechCrunch, “Google adds Gemini-powered dictation to Gboard” (May 12, 2026): https://techcrunch.com/2026/05/12/google-adds-gemini-powered-dictation-to-gboard-which-could-be-bad-news-for-dictation-startups/
- TechCrunch, “Apple introduces systemwide dictation” (Jun 8, 2026): https://techcrunch.com/2026/06/08/apple-introduces-systemwide-dictation/
- Apple App Store search/lookup API for rating counts and listing details (accessed 1 Jan 2027): https://itunes.apple.com/search ; https://itunes.apple.com/lookup

### Platform documentation
- Android IME guide: https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method
- Android `EditorInfo`: https://developer.android.com/reference/android/view/inputmethod/EditorInfo
- Android `SpeechRecognizer`: https://developer.android.com/reference/android/speech/SpeechRecognizer
- Google Play target API requirements: https://support.google.com/googleplay/android-developer/answer/11926878
- Google Play accessibility service policy: https://support.google.com/googleplay/android-developer/answer/10964491
- Apple custom keyboard guide: https://developer.apple.com/library/archive/documentation/General/Conceptual/ExtensibilityPG/CustomKeyboard.html
- Apple `SFSpeechRecognizer`: https://developer.apple.com/documentation/speech/sfspeechrecognizer
- Apple SpeechAnalyzer / SpeechTranscriber (WWDC25): https://developer.apple.com/videos/play/wwdc2025/277/
- Apple App Review Guidelines: https://developer.apple.com/app-store/review/guidelines/
- MDN Web Speech API: https://developer.mozilla.org/en-US/docs/Web/API/Web_Speech_API
- MDN getUserMedia: https://developer.mozilla.org/en-US/docs/Web/API/MediaDevices/getUserMedia

### Pricing references
- Google Cloud Speech-to-Text pricing: https://cloud.google.com/speech-to-text/pricing
- Azure Speech pricing: https://azure.microsoft.com/en-us/pricing/details/speech/
- Sarvam API pricing: https://www.sarvam.ai/api-pricing

### Caveat
Competitor features, pricing, store ratings, and OS requirements change frequently. Re-check official pages and app-store listings immediately before launch. Vendor language counts, benchmark claims, and user counts are marketing claims unless independently verified.
