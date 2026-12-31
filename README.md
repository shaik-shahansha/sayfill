# Sayfill

**Say it. It fills.** One JavaScript tag adds multilingual voice form filling to any website.

By [Shahansha Shaik](https://shahansha.com) · [LinkedIn](https://www.linkedin.com/in/shahansha) · [Other AI work: Genesis AGI](https://genesisagi.in) · [GitHub](https://github.com/shaik-shahansha)

A free, open-source embeddable widget plus a complete product website, live demo, documentation, release roadmap and npm package structure.

## What is included

- `index.html` — product homepage
- `demo.html` — live playground using the actual widget
- `docs.html` — installation and API documentation
- `roadmap.html` — honest delivery status and CDN release checklist
- `dist/sayfill.js` — distributable standalone widget
- `package.json` — published npm package metadata (`sayfill@0.1.0`)
- `tests/` — automated package smoke tests
- `.github/workflows/ci.yml` — GitHub Actions CI template
- `.github/workflows/pages.yml` — GitHub Pages deployment for the demo site
- `extension/` — Chrome extension (Manifest V3) for using Sayfill on every website without code changes
- `scripts/sync-extension.js` — copies `dist/sayfill.js` into `extension/sayfill.js`
- `docs/ARCHITECTURE.md` — engine boundaries and TinyASR integration notes
- `robots.txt`, `sitemap.xml` — search engine indexing for sayfill.com
- `CNAME` — GitHub Pages custom domain (sayfill.com)
- `assets/shahansha.jpg` — author photo used in the About section
- `assets/og-image.jpg` — 1200×630 social preview image
- `THIRD_PARTY_NOTICES.md`, `third_party/tinyasr-LICENSE.txt` — TinyASR attribution and Apache-2.0 license
- `LICENSE` — MIT license for this original widget/site code only

## Preview locally

```bash
python3 -m http.server 8080
```

Open `http://localhost:8080` for the homepage and `http://localhost:8080/demo.html` for the live plugin demo.

## Host the demo

The site is live at **https://sayfill.com/** (Hostinger) with a direct GitHub Pages mirror at **https://shaik-shahansha.github.io/sayfill/**.

- **SEO:** canonical, Open Graph, `robots.txt` and `sitemap.xml` all point to `https://sayfill.com/`; search engines treat Hostinger as canonical and the GitHub Pages copy as the mirror.
- **Do not set a custom domain in GitHub Pages settings.** That would make `github.io/sayfill` redirect to `sayfill.com`; keeping the custom domain empty lets corporate networks that block `sayfill.com` use the GitHub Pages copy.
- **Hostinger deploy:** `.github/workflows/hostinger.yml` uploads the public static files and `.htaccess` to `public_html` on every push to `main` after repository secrets `HOSTINGER_FTP_HOST`, `HOSTINGER_FTP_USER` and `HOSTINGER_FTP_PASS` are added. It validates canonical/OG/robots/sitemap SEO checks before uploading, never deletes remote files, and verifies live canonical tags, redirects and the direct GitHub Pages mirror afterward.
- **Fallback script for restricted networks:** `https://shaik-shahansha.github.io/sayfill/dist/sayfill.js`.

## Install the widget on another website

Published on npm as [`sayfill@0.1.0`](https://www.npmjs.com/package/sayfill). Use the version-pinned jsDelivr CDN:

```html
<script src="https://cdn.jsdelivr.net/npm/sayfill@0.1.0/dist/sayfill.js"
  integrity="sha384-WCeFGANK/3PmQ++v25I3wJLLX571rk/2+H1xIe9lDCu31LaOSvgHD+kX0YprfhyW"
  crossorigin="anonymous" defer></script>
```

Or load the same file directly from sayfill.com:

```html
<script src="https://sayfill.com/dist/sayfill.js" defer></script>
```

The default plugin auto-initializes. Choose a fill mode, engine and languages on the same tag:

```html
<script src="https://sayfill.com/dist/sayfill.js"
  data-sayfill-mode="labels"
  data-sayfill-engine="tinyasr"
  data-sayfill-languages="en,es,hi"
  defer></script>
```

| Option | Values | Notes |
| --- | --- | --- |
| `fillMode` | `field` (default), `guided`, `labels` | Dictate one field; auto-advance after pauses; or fill several fields from "name Asha city Pune ..." |
| `engine` | `browser` (default), `tinyasr`, `auto` | Browser Web Speech API; offline TinyASR WASM; or browser with TinyASR fallback |
| `languages` | `en,hi,te,...` | Enable only the languages you need |

With the **TinyASR offline engine**, the first recording in a language downloads the WASM runtime (about 0.9 MB), VAD, punctuation model and one language model (about 30–38 MB gzipped), caches them in the browser, then transcribes on-device. The default **browser engine** needs no download but may send audio to the browser provider and may require internet.

The same settings are available as `Sayfill.init({ fillMode, engine, languages, language, tinyasrBase, tinyasrModelBase, tinyasrCache })`. For language codes, keywords and exclusions see `docs.html`.

## Chrome extension

The Manifest V3 extension in `extension/` adds Sayfill to every text field on every website with no site changes. The popup controls enabled/disabled, per-site pause/resume, engine (browser or TinyASR offline), fill mode, language picker visibility, the multi-select list of languages shown in the picker and a default language saved across all websites.

- **Try it:** open `chrome://extensions`, enable Developer mode, click **Load unpacked**, and select the `extension/` folder.
- **Sync the widget:** run `npm run sync:extension` after editing `dist/sayfill.js` (tests verify `extension/sayfill.js` matches).
- **Package:** zip the contents of `extension/` (`manifest.json` at the zip root) for Chrome Web Store submission. The TinyASR WASM runtime, VAD and punctuation model are bundled in the extension; language models are downloaded as data on first use. Settings are stored in `chrome.storage.sync`; no form text or browsing history is collected.

## Honest limitations

The default browser Web Speech API depends on the browser and may use vendor cloud processing; support and language coverage vary, and some browsers have no recognition. The optional TinyASR engine is on-device after its runtime and language model download, but models are around 30–38 MB per language, require WebAssembly and `DecompressionStream`, and accuracy is smaller-model accuracy; users should review important fields. The Chrome extension is not yet on the Chrome Web Store. Live microphone/browser QA and production security review are still needed.

TinyASR is [Apache-2.0](https://github.com/dkaraush/tinyasr) code and models by Telegram Messenger. Sayfill's MIT license covers only its original code; the TinyASR runtime and models are downloaded from upstream on demand and are not bundled in the npm package. See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Testing

```bash
npm test
npm run check
npm run sync:extension
npm pack --dry-run
```

## Release status

**v0.1.0 beta**: live at [sayfill.com](https://sayfill.com/) (Hostinger) with a direct GitHub Pages mirror at [shaik-shahansha.github.io/sayfill](https://shaik-shahansha.github.io/sayfill/); published on npm as [`sayfill@0.1.0`](https://www.npmjs.com/package/sayfill); source is public on [GitHub](https://github.com/shaik-shahansha/sayfill). Chrome Web Store publishing is still pending.
