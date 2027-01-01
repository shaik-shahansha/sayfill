# SEO & ASO plan — Sayfill Keyboard 1.0.0

This covers the public website (`sayfill.com`), the Google Play listing (ASO) and launch content for the Android keyboard. It is a practical checklist, not a promise of rankings. No search-volume figures are invented here; validate exact volumes in Play Console search terms and Google Search Console after launch.

## 1. Positioning and keyword map

**One-line positioning:** Free, private, offline voice typing for Android in 75+ languages — with a built-in QWERTY + swipe keyboard, light/dark themes and a native tabbed companion app, for any standard text field.

**Honest qualifiers to keep in every listing/page:** voice-first default with optional built-in QWERTY + swipe (swipe dictionary is English-only), one language per session, pack download needed once, Android 8+ only, no recordings, optional local notes off by default, themes are System/Light/Dark stored on-device.

| Cluster | Primary keywords / phrases | Landing target |
|---|---|---|
| Product / brand | Sayfill Keyboard, Sayfill voice keyboard, Sayfill Android app, Sayfill voice typing | `mobile.html`, Play listing |
| Core category | voice typing keyboard, voice keyboard Android, speech to text keyboard, voice to text app, dictation keyboard | `mobile.html` title/H1/FAQ, Play title/short/full |
| Offline / privacy | offline voice typing, offline dictation, private keyboard, no ads keyboard, on-device speech recognition, voice typing without internet | `mobile.html` hero/cards/FAQ, privacy.html, Play short/full |
| Multilingual | 75+ languages, multilingual keyboard, Hindi voice typing, voice typing in Spanish/Arabic/Bengali/Urdu/Indonesian, TinyASR languages | `mobile.html` language section, Play full description |
| Use cases | voice typing in WhatsApp, voice typing in Gmail, voice typing in mobile browser, voice typing forms, dictate messages hands-free | `mobile.html` cards/FAQ, Play screenshots/copy |
| Typing / glide | swipe typing keyboard, gesture typing keyboard, QWERTY voice keyboard, offline swipe keyboard (English dictionary) | `mobile.html` keyboard section, Play full description/screenshots |
| Theme / comfort | dark mode keyboard, voice keyboard dark theme, light and dark keyboard | `mobile.html` theme section, Play screenshots/copy |
| Open source / tech | MIT keyboard, open source voice keyboard, TinyASR Android, Rust JNI keyboard | GitHub README, `android/README.md`, Show HN/dev posts |
| Comparison | offline alternative to cloud dictation, keyboard with no account, privacy-first voice keyboard | Blog/FAQ content (phase 2) |
| Web product (existing) | voice form filling, web voice input, Chrome extension | `index.html`, `docs.html`, `playground.html` (keep existing SEO intact) |

Existing site keywords for Sayfill for websites remain unchanged; the Android page targets mobile intent so it should not cannibalize the web form-filling page. Both link to each other via the shared nav and footer.

## 2. On-page SEO implemented

### New pages

| Page | URL | Title | Meta description | Structured data |
|---|---|---|---|---|
| Mobile landing | `/mobile.html` | `Sayfill Keyboard \| Free offline voice typing in 75+ languages` (60 chars) | `Free offline voice typing for Android in 75+ languages. Dictate in chat, email and web forms with on-device AI. No account, no ads, no recordings.` (146 chars) | `SoftwareApplication` (Android 8.0+, version 1.0.0, price 0, Play `downloadUrl`, MIT license, features, screenshots, author) + `FAQPage` (6 Q&As) |
| Privacy policy | `/privacy.html` | `Privacy Policy \| Sayfill Keyboard` | On-device voice typing, no recordings/account/ads/analytics, optional local notes | `WebPage` metadata via canonical + OG; policy content in crawlable HTML |

Both pages have: canonical, `og:url`, `og:title`, `og:description`, `og:image` (`assets/og-mobile.jpg` for mobile, `assets/og-image.jpg` for privacy), image dimensions/alt, Twitter card, viewport, favicon, theme-color, no `noindex`. `privacy.html` uses `index,follow`.

`mobile.html` content structure:
- Hero H1: “Type with your voice in any app.” — category + use-case intent; CTA to Play and GitHub releases; pills (free, 75+ languages, on-device TinyASR, MIT).
- Real screenshots (540×960 web-optimized from 1080×1920 release captures) with descriptive alt text and captions; no mock UI or fake transcripts. Assets cover the native General setup tab, Dictate tab, voice panel, built-in QWERTY + swipe, dark theme, Languages list, in-keyboard language picker and Notes/Share.
- H2 sections: why it differs (any app / 75+ languages / private), companion app details, inside the app (screenshots), honest limits, FAQ, final CTA.
- Language names appear in natural text (English, Hindi, Arabic, Spanish, Portuguese, Bengali, Russian, Japanese, French, German, Urdu, Indonesian, Malay, Punjabi, Marathi, Telugu, Tamil, Kannada, Malayalam, Chinese, Cantonese, Turkish, Vietnamese).
- Accessibility: semantic headings, `<figure>`/`<figcaption>`, alt text, high-contrast palette from `site.css`, keyboard-focusable links/buttons, no autoplay media.

### Crawl and discovery changes

- `sitemap.xml`: added `https://sayfill.com/mobile.html` (priority 0.9, monthly) and `https://sayfill.com/privacy.html` (priority 0.3, yearly); `lastmod` 2027-01-01. Existing five pages retained.
- `robots.txt`: already `Allow: /` and `Sitemap: https://sayfill.com/sitemap.xml`; unchanged and valid.
- Shared header nav on all seven public pages now includes **Android app**; footers on existing pages include Android app link; privacy page links back to Home/Docs/GitHub. This gives every existing indexed page an internal link to `mobile.html` and spreads link equity. Existing footer `<a href="docs.html#privacy">Privacy & limitations</a>` still resolves.
- `scripts/deploy-hostinger.py`: `PAGES` now validates canonical/OG/noindex for `mobile.html` and `privacy.html`; `SITE_FILES` now uploads the two pages, `assets/og-mobile.jpg` and the web screenshots (preview, setup, dictate, languages, picker, qwerty, notes, dark). SEO guard fails the deploy if a canonical/OG URL or sitemap entry is missing.
- Social sharing: `assets/og-mobile.jpg` (1200×630 JPEG) shows the headline, value props (“Voice, QWERTY + swipe in 75+ languages”, “Light and dark themes”) and a real QWERTY swipe screenshot; `assets/sayfill-keyboard-*.png` are 540×960 PNGs.

### Technical performance

- Static HTML/CSS only on the new pages (no external JS libraries, no fonts, no analytics beacons). `site.css` is shared; images have explicit `width`/`height`, `loading="lazy"` (except hero) and `decoding="async"` to reduce layout shift.
- Web images are resized to 540×960 (~70–160 KB each) instead of shipping 1080×1920 captures; OG image is ~90 KB.
- Deploy with the existing Hostinger workflow after setting repository secrets `HOSTINGER_FTP_HOST`, `HOSTINGER_FTP_USER`, `HOSTINGER_FTP_PASS` and running `scripts/deploy-hostinger.py` (or let `.github/workflows/hostinger.yml` do it on push when configured).
- Verify after deploy: `https://sayfill.com/mobile.html`, `https://sayfill.com/privacy.html`, `https://sayfill.com/assets/og-mobile.jpg`, `https://sayfill.com/sitemap.xml`, and rich-result test for FAQ/SoftwareApplication. Submit sitemap in Google Search Console and Bing Webmaster Tools; use URL Inspection → Request indexing for the two new URLs.

### QA commands

```powershell
npm test
npm run check
python scripts/deploy-hostinger.py   # only with FTP env vars; validates SEO guard and uploads
node -e "const fs=require('fs'); for (const f of ['mobile.html','privacy.html']) { const h=fs.readFileSync(f,'utf8'); console.log(f, /canonical/.test(h), /og:image/.test(h)); }"
```

Preview locally with any static server (for example `python -m http.server 8080`) and check desktop + 390 px mobile widths. Because `mobile.html` has no JS, it can be tested with JavaScript disabled.

## 3. Google Play ASO

### Title, short description, full description

- Title: **`Sayfill Keyboard: Voice Type`** (28/30). Brand + category keyword. Do not exceed 30 or add emojis/keyword stuffing; Play may reject misleading titles.
- Short description: **`Free offline voice typing in 75+ languages. Private, on-device, no account.`** (75/80). Leads with free + offline + multilingual + private; no “best/#1” claims.
- Full description: 3,959/4,000 characters (see [`play-store-listing.md`](play-store-listing.md)). Primary keywords appear naturally in the first 2 sentences, section headings and feature bullets: *voice typing, offline, 75+ languages, keyboard, private, on-device, no ads/no account/no recordings, TinyASR, swipe typing, QWERTY, dark theme*. Long-tail phrases: *voice typing in WhatsApp, Gmail, browser forms, Hindi voice typing, offline dictation*.

### Screenshots and conversion

- Upload 8 phone screenshots in the order given in the listing doc (1080×1920 PNG, 9:16): setup, keyboard layout + theme selector, Dictate tab, voice panel, QWERTY swipe, languages, notes/share, dark theme. Lead with setup and the Dictate tab to show onboarding + testing, then voice, QWERTY and dark theme; keep UI readable at thumbnail size.
- Feature graphic (1024×500) uses the same headline (“Voice typing in any app.”), “Voice, QWERTY and swipe” / “Light and dark themes” sublines and a real QWERTY swipe screenshot. Icon (512×512) is the brand mic on green matching the in-app vector icon.
- “What's new” (453/500) states the honest swipe-dictionary scope (English), offline pack size and permissions context; this reduces negative reviews from users expecting every language in swipe or cloud recordings.
- Ratings: ask for a rating inside the app only after a successful dictation test would be good practice, but no in-app rating prompt exists in v1.0.0 — do not fake ratings. Add a non-intrusive prompt in a later version if needed.

### Localization (wave 2)

- Launch listing in English (US); UI strings are English in v1.0.0 while dictation supports 75+ languages. Localizing store text before localizing UI can still help discovery; label screenshots honestly.
- Wave 1 translations: Hindi, Spanish (ES + LatAm), Portuguese (BR), Arabic, Indonesian, French. Keep the title under 30 and short description under 80 in each language; native review required before publishing.
- Use language names and native scripts in the full description (the app already shows native names).
- Store listing experiments (Play Console A/B tests) can test screenshot order and short description after baseline traffic exists; test one variable at a time.

### Play Console keywords and search terms

- After launch, review Play Console → **Acquisition reports → Search terms** weekly. Add high-impression, low-install terms naturally to the short/full description if accurate.
- Avoid misleading keywords: do not claim “works in every app”, “unlimited languages”, “records meetings”, “AI summaries”, “iOS” or “100% accurate”. Those violate honest-listing expectations and attract refunds/bad reviews.
- Category: Tools. Tags: voice typing, offline, privacy, multilingual, accessibility. Add an Accessibility tag only if listing claims remain accurate (voice input can help motor accessibility, but Sayfill is not a certified accessibility service).

## 4. Launch and authority building (follow each community's rules)

1. **GitHub release** `android-v1.0.0` with APK, checksums and release notes; add topics to the repo: `android`, `voice-typing`, `keyboard`, `offline-speech-recognition`, `tinyasr`, `privacy`, `multilingual`.
2. **F-Droid / IzzyOnDroid**: submit once the Android source is committed and tagged (see [`fdroid-metadata.yml`](fdroid-metadata.yml)). F-Droid users are a strong fit for MIT/privacy/offline apps. Note prebuilt `.so` files require a source build recipe; coordinate with F-Droid reviewers.
3. **Show HN** (Show HN: Sayfill Keyboard – free offline voice typing in 75+ languages for Android) — focus on the technical story: TinyASR + Rust/JNI + 37 shared packs + privacy architecture + MIT. Be transparent about limitations and answer questions.
4. **Reddit** r/Android (check self-promotion rules), r/opensource, r/PrivacyGuides (check rules), r/India / language communities only with relevant language-specific posts, not drive-by spam.
5. **TinyASR / open-source speech communities**: share integration notes and the per-pack architecture; contribute fixes back upstream if applicable.
6. **Product Hunt** (optional): schedule a launch only when Play is live and screenshots/GIF are polished.
7. **Accessibility and language communities**: offer the app where voice typing genuinely helps; avoid exploiting disability communities for marketing.
8. **Content plan (phase 2)**:
   - “How we run 75+ languages offline in a 3 MB Android keyboard” (engineering, links to GitHub).
   - “Why Sayfill does not store your recordings” (privacy, compares with cloud dictation and explains optional notes).
   - Language-specific how-to pages only if native-reviewed (e.g., “Hindi voice typing offline on Android”); avoid doorway pages.
   - Comparison page: offline on-device dictation vs cloud speech keyboards — neutral, factual, dated.
9. **Press kit**: `store/android/README.md`, icon, feature graphic, screenshots, OG image, founder bio from `index.html`, privacy policy URL.

## 5. Link and social previews

- Primary share text:

  ```text
  Sayfill Keyboard is free, private voice typing for Android in 75+ languages. On-device TinyASR, offline after one pack, no account, no ads, no recordings. Built-in QWERTY + swipe typing too. MIT open source.
  ```

- Links: `https://sayfill.com/mobile.html` (site), `https://play.google.com/store/apps/details?id=com.sayfill.keyboard` (Play after live), GitHub releases for direct APK.
- Play install links from posts can carry `?utm_source=...`; if you later add website analytics, update `privacy.html` first. The website itself currently ships no analytics.
- Verify OG preview with the Facebook Sharing Debugger / X card validator / LinkedIn Post Inspector after deployment; OG image URL must be absolute HTTPS (it is).

## 6. Measurement and reporting

| Source | What to watch | Cadence |
|---|---|---|
| Google Search Console | Impressions/clicks for `mobile.html` and `privacy.html`, queries: voice typing keyboard, offline voice typing, 75 languages, Sayfill Keyboard; rich result validity (SoftwareApplication/FAQ) | Weekly after indexing; otherwise monthly tooling only |
| Play Console acquisition | Search terms, installs by country/language, store listing conversion, crash/ANR rate | Weekly for first 8 weeks |
| Play Console ratings/reviews | Recurring objections (swipe language limits, pack size, language accuracy), feature requests | Every release cycle |
| GitHub | Stars, issues, APK downloads, traffic referrers | Monthly |
| Website | Optional privacy-friendly page views; do not add third-party trackers without updating the privacy policy | Monthly |

## 7. SEO/ASO launch checklist

- [x] `mobile.html` and `privacy.html` built with canonical, OG/Twitter, JSON-LD, descriptive alt text and real screenshots.
- [x] `sitemap.xml`, internal nav/footer links and `scripts/deploy-hostinger.py` updated; SEO guard includes new pages.
- [x] Web screenshot assets downsized (540×960), OG image 1200×630 generated.
- [x] Play title ≤30, short description ≤80, full description ≤4000, “What's new” ≤500 verified.
- [x] Store icon 512×512, feature graphic 1024×500, eight 1080×1920 screenshots prepared (including dark theme); OG image refreshed with QWERTY swipe screen and light/dark mention.
- [x] `npm test` includes mobile/SEO/store asset assertions.
- [ ] **Owner:** deploy the site (FTP secrets / GitHub Action) and confirm URLs are public before submitting to Play review.
- [ ] **Owner:** submit sitemap to Google Search Console/Bing, request indexing for `/mobile.html` and `/privacy.html`, validate structured data.
- [ ] **Owner:** publish Play listing and replace/verify Play URL works; update release links if the listing takes time to propagate.
- [ ] **Owner:** after Play goes live, run launch posts; add Search Console/Play metrics review cadence.
- [ ] **Owner (wave 2):** native-reviewed translations and language-specific content.
