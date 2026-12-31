# Contributing to Sayfill

Thanks for helping make Sayfill better. Bug reports, accessibility feedback, language/accuracy reports and pull requests are welcome.

## Repository layout

- `dist/sayfill.js` — standalone widget (also published to npm)
- `index.html`, `demo.html`, `docs.html`, `roadmap.html`, `site.css`, `site.js`, `demo.js` — product site and live demo
- `assets/` — author photo and social preview image
- `extension/` — Manifest V3 Chrome extension
- `tests/` — Node test suite
- `scripts/sync-extension.js` — copies `dist/sayfill.js` into `extension/sayfill.js`
- `scripts/deploy-hostinger.py`, `.github/workflows/` — CI, GitHub Pages and Hostinger deployment
- `docs/ARCHITECTURE.md` — engine boundaries and TinyASR integration notes
- `THIRD_PARTY_NOTICES.md`, `third_party/` — TinyASR attribution and Apache-2.0 license text

## Local preview

```bash
python3 -m http.server 8080
```

Open `http://localhost:8080/` for the homepage, `http://localhost:8080/demo.html` for the live demo, and `http://localhost:8080/docs.html` for the docs.

## Testing and checks

```bash
npm test
npm run check
npm run sync:extension
npm pack --dry-run
```

`npm test` covers package/site invariants and the widget's focus, fill modes, language filtering and TinyASR opt-in behavior. Run `npm run sync:extension` after editing `dist/sayfill.js`; tests verify `extension/sayfill.js` matches.

## Widget and extension changes

- Keep the browser Web Speech API as the default engine.
- Keep `package.json` version and `extension/manifest.json` version aligned; tests enforce this.
- Update the version and pinned CDN/SRI references in `README.md`, `index.html` and `docs.html` when releasing a new widget version.
- Package the extension by zipping the contents of `extension/` so `manifest.json` is at the zip root.
- Never commit secrets or credentials.

## Deployment

- `sayfill.com` is the canonical site (Hostinger). `.github/workflows/hostinger.yml` uploads the public static files plus `.htaccess` on relevant pushes to `main` after repository secrets are configured. The script validates canonical/OG/robots/sitemap tags before uploading and verifies live canonical tags, redirects and the GitHub Pages mirror afterward.
- `https://shaik-shahansha.github.io/sayfill/` is a direct GitHub Pages mirror for networks that block `sayfill.com`. Keep the GitHub Pages custom domain setting empty so it does not redirect.
- Canonical, Open Graph, `robots.txt` and `sitemap.xml` must keep pointing to `https://sayfill.com/`.

## Pull request checklist

- [ ] `npm test` and `npm run check` pass.
- [ ] `npm run sync:extension` run if `dist/sayfill.js` changed.
- [ ] Demo, docs and mobile layouts checked in a browser.
- [ ] SEO/canonical URLs remain on `https://sayfill.com/`.
- [ ] No credentials or local release artifacts are committed.
