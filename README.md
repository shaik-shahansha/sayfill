# Sayfill

**Say it. It fills.** Multilingual voice form filling for any website — one script tag, no form rebuild.

[![npm](https://img.shields.io/npm/v/sayfill.svg)](https://www.npmjs.com/package/sayfill)
[![License: MIT](https://img.shields.io/badge/license-MIT-086c55.svg)](LICENSE)
[![Website](https://img.shields.io/badge/website-sayfill.com-086c55.svg)](https://sayfill.com/)

Sayfill adds a microphone to ordinary text fields and writes what you say into them. It works with the browser Web Speech API by default, or with the optional offline TinyASR engine, and offers 70+ language choices. Fill one field at a time, move through a form in guided mode, fill several fields from a short sentence, or fill a whole form from one natural sentence with whole-form free-flow mode (rules, local small model, or browser built-in AI).

[Live demo](https://sayfill.com/demo.html) · [Playground](https://sayfill.com/playground.html) · [Documentation](https://sayfill.com/docs.html) · [Website](https://sayfill.com/)

By [Shahansha Shaik](https://shahansha.com) · [LinkedIn](https://www.linkedin.com/in/shahansha) · [GitHub](https://github.com/shaik-shahansha)

**Android app (testing build):** [Sayfill Keyboard](https://sayfill.com/mobile.html) is a free, private, offline voice keyboard for Android in 75+ languages with a built-in QWERTY + swipe panel, light/dark themes and a four-tab companion app (General/Dictate/Languages/Notes) — on-device TinyASR, no account/ads/recordings, optional text-only local notes. [Download testing APK](https://github.com/shaik-shahansha/sayfill/releases/download/android-v1.0.0/sayfill-keyboard-1.0.0.apk) · [Android page](https://sayfill.com/mobile.html) · [Build/architecture](android/README.md) · [Play Store release kit](store/android/README.md) · [Privacy policy](https://sayfill.com/privacy.html).

**Windows app (portable testing build):** [Sayfill for Windows](https://sayfill.com/windows.html) brings local voice typing to any focused standard text field in apps and browsers on Windows 10/11 (64-bit) in 75+ languages. It adds a compact floating microphone bar, a global start/stop shortcut (default `Ctrl+Alt+Space`), auto-stop after a pause (2/3/5 seconds), a four-tab app (General/Dictate/Languages/Notes) and optional text-only local notes — on-device TinyASR, no account/ads/recordings, offline after one language pack download. The portable ZIP has no installer, no admin rights, no registry startup entries and no shortcuts; a signed Microsoft Store submission is planned for the future. [Download portable ZIP](https://github.com/shaik-shahansha/sayfill/releases/download/windows-v1.0.0/Sayfill-Windows-1.0.0.zip) · [Windows page](https://sayfill.com/windows.html) · [Build/architecture](windows/README.md) · [Release notes](windows/RELEASE-NOTES.md).

## Install

### CDN (recommended)

```html
<script src="https://cdn.jsdelivr.net/npm/sayfill@0.4.0/dist/sayfill.js"
  integrity="sha384-k8hCczgmAuCP71aRqZApqxCh7uWUvwHuyqdvz1gn8LFvfBX7+uVm9BAw0Vo2U9Xi"
  crossorigin="anonymous" defer></script>
```

### Direct from sayfill.com

```html
<script src="https://sayfill.com/dist/sayfill.js" defer></script>
```

### npm

```bash
npm install sayfill
```

## Usage

Sayfill auto-initializes and attaches its microphone to eligible text fields when they receive focus.

Configure it with data attributes:

```html
<script src="https://cdn.jsdelivr.net/npm/sayfill@0.4.0/dist/sayfill.js"
  data-sayfill-mode="labels"
  data-sayfill-engine="tinyasr"
  data-sayfill-languages="en,es,hi"
  defer></script>
```

| Option | Values | Notes |
| --- | --- | --- |
| `fillMode` | `field` (default), `guided`, `labels`, `form` | Dictate one field; auto-advance after pauses; fill fields by spoken name; or fill a whole form from one free-flow sentence |
| `engine` | `browser` (default), `tinyasr`, `auto` | Browser Web Speech API; on-device TinyASR WASM; or browser with TinyASR fallback |
| `languages` | `en,hi,te,...` | Limit the languages shown in the picker |
| `showLanguagePicker` | `true` (default) | Show the language selector next to the microphone |
| `selector` | All supported fields | CSS selector matching the fields to enable (not the form container) |
| `types` | All supported types | Restrict to field types: `text`, `search`, `email`, `tel`, `url`, `textarea`, `contenteditable` |
| `exclude` | None | CSS selector for fields or containers to skip |
| `formExtract` | `rules` | Whole-form mode extractor: `rules` (offline), `local` (Transformers.js small model), or `builtin` (Chrome/Edge `LanguageModel`) |
| `model` | SmolLM2-360M Instruct ONNX | Local model id when `formExtract` is `local` |
| `modelHost` | Hugging Face | Model download host, e.g. `https://www.modelscope.cn/models/` |
| `modelDtype` | `q4` | Quantization dtype for the local extractor |

Restrict via script attributes too: `data-sayfill-selector="#contact input" data-sayfill-types="email,tel" data-sayfill-exclude=".no-voice"`. Other script attributes: `data-sayfill-lang`, `data-sayfill-languages`, `data-sayfill-mode`, `data-sayfill-engine`, `data-sayfill-picker="false"`, `data-sayfill-pause-ms`, `data-sayfill-observe="false"`, and for whole-form mode: `data-sayfill-extract`, `data-sayfill-model`, `data-sayfill-model-host`, `data-sayfill-model-dtype`. Add `data-sayfill-ignore` to an individual field to exclude it.

Or configure it from JavaScript:

```js
Sayfill.init({
  languages: ['en', 'es', 'hi', 'ar'],
  language: 'en',
  fillMode: 'guided',
  engine: 'browser',
  onResult: (text, field) => console.log(field.name, text)
});
```

See the [documentation](https://sayfill.com/docs.html) for all options, callbacks, language codes and field safety rules.

## Fill modes

- **field** — dictate into the focused field. Moving focus to another eligible field moves the microphone there.
- **guided** — after a pause, advance to the next empty field in the same form.
- **labels** — fill multiple fields from one spoken sentence by field name. Say, for example, "name Asha city Pune subject admission".
- **form** — fill the whole form from one natural sentence. Focus a field, tap the microphone, speak, then tap stop. Choose the extractor with `data-sayfill-extract`: `rules` (default, deterministic and offline), `local` (Transformers.js small model in the browser), or `builtin` (Chrome/Edge built-in LanguageModel).

```html
<script src="https://cdn.jsdelivr.net/npm/sayfill@0.4.0/dist/sayfill.js"
  data-sayfill-mode="form"
  data-sayfill-extract="rules"
  defer></script>
```

For `local`, optionally set `data-sayfill-model`, `data-sayfill-model-host` (for example `https://www.modelscope.cn/models/`), and `data-sayfill-model-dtype="q4"`. For `builtin`, enable the Prompt API in Chrome/Edge; see the Playground for exact steps.

### Whole-form extraction engines

- **rules** (default) — deterministic field-pattern and select-option matching; instant, offline, no model.
- **local** — lazy-loads a Transformers.js small instruct model in the browser; downloads once and caches it.
- **builtin** — uses the browser built-in `LanguageModel` in Chrome or Edge after enabling the Prompt API.

In form mode, focus any field, speak one sentence, then tap the stop button. Sayfill fills matching inputs and selects and dispatches `input` and `change` events. Review model-filled values before submitting.

## Speech engines

- **Browser Web Speech API (default)** — built into Chromium-based browsers; no download. May require internet access and may process audio through the browser vendor.
- **TinyASR offline (`engine: 'tinyasr'`)** — runs on-device in a Web Worker. The first recording in a selected language downloads a small runtime and language model (about 30–38 MB gzipped), caches it, and transcribes locally afterward. Requires HTTPS, WebAssembly, `DecompressionStream`, `AudioWorklet` and Web Workers.
- **Auto (`engine: 'auto'`)** — uses the browser API when available and falls back to TinyASR.

TinyASR is open source (Apache-2.0) by the TinyASR authors, with models published by Telegram Messenger. The Sayfill npm package does not bundle TinyASR assets; the runtime and models are fetched on demand from the pinned upstream commit. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Languages

Sayfill includes 70+ language choices mirroring TinyASR's language list. Enable only the languages you need with `languages` / `data-sayfill-languages`; use `language` / `data-sayfill-lang` for the initial selection. With the browser engine, recognition support varies by browser and OS.

## Supported fields

Text, search, email, telephone and URL inputs, textareas, and simple `contenteditable="true"` regions are supported. Password, hidden, file, date, number, disabled and readonly fields are excluded. Add `data-sayfill-ignore` to exclude a field or container.

## Chrome extension

A Manifest V3 Chrome extension adds Sayfill to every text field on every website with no code changes. Its popup controls enable/disable, per-site pause/resume, speech engine (browser, TinyASR offline or Auto), fill mode, field types to enable, an optional per-site CSS selector, language picker visibility and languages. It is approved and live on the [Chrome Web Store](https://chromewebstore.google.com/detail/sayfill-%E2%80%94-voice-form-fill/mollemplabcjapbdkloemlkkhnbdfgdm); see the [Chrome extension page](https://sayfill.com/chrome-extension.html) for screenshots and FAQ. The source is in [`extension/`](extension) and installation instructions are in the [extension docs](https://sayfill.com/docs.html#extension). Whole-form `form` mode is currently available through the script tag and [Playground](https://sayfill.com/playground.html).

## Privacy and limitations

- Sayfill does not send field values to a Sayfill server and includes no account, analytics or tracking.
- The default browser engine may send audio to your browser vendor and may need internet access. For on-device transcription, enable the TinyASR offline engine. Whole-form mode runs locally in the browser: `rules` needs no network, `local` downloads the chosen model from the configured host once and caches it, and `builtin` uses the browser on-device model after browser download. No Sayfill server receives form data; remote AI is not implemented.
- Recognition is speech-to-text, not translation. Accuracy varies by language, microphone, device and engine; review names, numbers and other important fields before submitting.
- Host sites remain responsible for consent, accessibility, data processing and their own form submissions.

## Browser support

The browser engine needs `SpeechRecognition` or `webkitSpeechRecognition`; support and locale coverage vary. The offline engine needs WebAssembly, `DecompressionStream`, `AudioWorklet` and Web Workers. Whole-form `rules` needs no model; `local` needs WebGPU or WebAssembly and enough storage for the model cache; `builtin` needs Chrome or Edge Prompt API support and model eligibility. Microphone access requires HTTPS or localhost. Test in your target browsers, including mobile Chrome, before rollout.

## Contributing

Contributions, bug reports and language feedback are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and [open an issue](https://github.com/shaik-shahansha/sayfill/issues).

## License

[MIT](LICENSE) for Sayfill's original code. TinyASR runtime/models and other third-party components retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [`third_party/tinyasr-LICENSE.txt`](third_party/tinyasr-LICENSE.txt).
