# Architecture

## v0.1.0

Default engine (browser):

Host page -> `dist/sayfill.js` -> eligible DOM input -> floating Shadow DOM mic/language picker -> browser SpeechRecognition -> native input value + `input` event.

Optional engine (TinyASR offline):

`engine: 'tinyasr'` -> on first record, download TinyASR WASM runtime, Silero VAD, optional punctuation model and the selected language model -> cache them in Cache Storage -> microphone -> `AudioWorklet` 16 kHz mono PCM -> Web Worker running TinyASR WASM -> streaming `commit` / `replace` / `partial` word events -> native input value + `input` event (all fill modes reused).

There is no backend, database or tracking. The default browser engine may send audio to the browser vendor. The offline engine runs on-device after its runtime and model download; the plugin never uploads field values.

## TinyASR assets and licensing

- Upstream: https://github.com/dkaraush/tinyasr (Apache-2.0), models published by Telegram Messenger at https://huggingface.co/TelegramMessenger/TinyASR.
- Asset source: pinned upstream commit `c2e03f26442ab2e4b9e14c3919a85eede2f86d84`, fetched from `raw.githubusercontent.com` with CORS. `tinyasrBase` can point to a self-hosted copy of the same `web/` and `models/` layout.
- Runtime/worker glue in `dist/sayfill.js` is adapted from TinyASR's web demo. The Apache-2.0 text is in `third_party/tinyasr-LICENSE.txt`; see `THIRD_PARTY_NOTICES.md`.
- The npm package does not bundle TinyASR WASM or models. Models are 30–38 MiB gzipped per language group; several languages share a model. The cache key is `sayfill-tinyasr-v1`.
- The language list mirrors TinyASR's 75 languages; `tinyTarget()` maps BCP-47 codes to TinyASR model groups and codes (including `zh-Hant`, `nb`/`nn`, `sr_latn`, `uz-Latn`, `ku`/`ckb`).

## Offline engine follow-ups

1. Add optional `tinylid` spoken-language auto detection and UI.
2. Improve download controls (cancel in-flight fetch, clear cached models, show stored size).
3. Evaluate multi-threaded WASM (`tinyasr-mt.wasm`) where cross-origin isolation can be configured; GitHub Pages cannot send COOP/COEP headers without a service-worker workaround.
4. Benchmark latency, memory, battery and accuracy on low-cost Android devices, noisy environments and code-switched speech.
5. Verify upstream notices again before each pinned commit bump.

## Integration limitations

- Basic DOM fields are the primary supported target.
- Rich editors may lose formatting if treated as simple contenteditable fields.
- Controlled React/Angular/Vue fields and shadow-root inputs need dedicated compatibility testing.
- Cross-origin iframes cannot be controlled by a parent-page script.
- Accessibility, security and data-protection testing are release gates, not assumed properties.
