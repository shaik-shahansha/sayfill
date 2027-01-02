#!/usr/bin/env python3
"""Upload the static Sayfill site to Hostinger over FTP.

Only explicit public site files are uploaded. Remote files are never deleted.
SEO-critical tags and URLs are validated before connecting.
"""
import ftplib
import io
import os
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent

PAGES = {
    "index.html": "https://sayfill.com/",
    "demo.html": "https://sayfill.com/demo.html",
    "playground.html": "https://sayfill.com/playground.html",
    "docs.html": "https://sayfill.com/docs.html",
    "roadmap.html": "https://sayfill.com/roadmap.html",
    "mobile.html": "https://sayfill.com/mobile.html",
    "windows.html": "https://sayfill.com/windows.html",
    "chrome-extension.html": "https://sayfill.com/chrome-extension.html",
    "privacy.html": "https://sayfill.com/privacy.html",
    "terms.html": "https://sayfill.com/terms.html",
    "ai-disclaimer.html": "https://sayfill.com/ai-disclaimer.html",
    "cookies.html": "https://sayfill.com/cookies.html",
}

PAGE_OG_IMAGES = {
    "mobile.html": "https://sayfill.com/assets/og-mobile.jpg?v=2",
    "windows.html": "https://sayfill.com/assets/og-windows.jpg?v=1",
    "chrome-extension.html": "https://sayfill.com/assets/og-chrome-extension.jpg?v=1",
}

SITE_FILES = [
    "index.html",
    "demo.html",
    "playground.html",
    "docs.html",
    "roadmap.html",
    "mobile.html",
    "windows.html",
    "chrome-extension.html",
    "privacy.html",
    "terms.html",
    "ai-disclaimer.html",
    "cookies.html",
    "site.css",
    "site.js",
    "demo.js",
    "playground.js",
    "freeflow.js",
    "dist/sayfill.js",
    "favicon.ico",
    "assets/og-image.jpg",
    "assets/apple-touch-icon.png",
    "assets/og-mobile.jpg",
    "assets/og-windows.jpg",
    "assets/og-chrome-extension.jpg",
    "assets/sayfill-chrome-hero.jpg",
    "assets/sayfill-chrome-demo.jpg",
    "assets/sayfill-chrome-home.jpg",
    "assets/sayfill-chrome-popup.jpg",
    "assets/shahansha.jpg",
    "assets/sayfill-windows-general.png",
    "assets/sayfill-windows-dictate.png",
    "assets/sayfill-windows-languages.png",
    "assets/sayfill-windows-notes.png",
    "assets/sayfill-windows-floating.png",
    "assets/sayfill-keyboard-preview.png",
    "assets/sayfill-keyboard-setup.png",
    "assets/sayfill-keyboard-dictate.png",
    "assets/sayfill-keyboard-languages.png",
    "assets/sayfill-keyboard-picker.png",
    "assets/sayfill-keyboard-qwerty.png",
    "assets/sayfill-keyboard-dark.png",
    "assets/sayfill-keyboard-notes.png",
    "robots.txt",
    "sitemap.xml",
    "LICENSE",
    "THIRD_PARTY_NOTICES.md",
    "third_party/tinyasr-LICENSE.txt",
]

HTACCESS = (
    b"RewriteEngine On\n"
    b"RewriteCond %{HTTP_HOST} ^www\\.sayfill\\.com$ [NC]\n"
    b"RewriteRule ^ https://sayfill.com%{REQUEST_URI} [L,R=301,QSA]\n"
    b"RewriteCond %{THE_REQUEST} \\s/+index\\.html[\\s?] [NC]\n"
    b"RewriteRule ^index\\.html$ https://sayfill.com/ [R=301,L,QSA]\n"
)


def check_seo():
    for page, canonical in PAGES.items():
        html = (ROOT / page).read_text(encoding="utf-8")
        if f'<link rel="canonical" href="{canonical}">' not in html:
            raise SystemExit(f"SEO guard failed: {page} canonical must be {canonical}")
        if f'<meta property="og:url" content="{canonical}">' not in html:
            raise SystemExit(f"SEO guard failed: {page} og:url must be {canonical}")
        og_image = PAGE_OG_IMAGES.get(page, "https://sayfill.com/assets/og-image.jpg")
        if f'<meta property="og:image" content="{og_image}">' not in html:
            raise SystemExit(f"SEO guard failed: {page} og:image must be {og_image}")
        if re.search(r'<meta\s+name="robots"[^>]*content="[^"]*noindex', html, re.I):
            raise SystemExit(f"SEO guard failed: {page} must not contain noindex")

    robots = (ROOT / "robots.txt").read_text(encoding="utf-8")
    if "Sitemap: https://sayfill.com/sitemap.xml" not in robots or "Disallow: /" in robots:
        raise SystemExit("SEO guard failed: robots.txt must allow crawling and point to sayfill.com sitemap")

    sitemap = (ROOT / "sitemap.xml").read_text(encoding="utf-8")
    for url in PAGES.values():
        if f"<loc>{url}</loc>" not in sitemap:
            raise SystemExit(f"SEO guard failed: sitemap.xml is missing {url}")


def ensure_dir(ftp, name):
    try:
        ftp.mkd(name)
    except ftplib.error_perm:
        pass


def open_ftp(host, user, password):
    ftp = ftplib.FTP()
    ftp.connect(host, 21, timeout=60)
    ftp.login(user, password)
    ftp.set_pasv(True)
    if ftp.pwd().rstrip("/").split("/")[-1] != "public_html":
        ftp.cwd("public_html")
    for directory in ("dist", "assets", "third_party"):
        ensure_dir(ftp, directory)
    ftp.voidcmd("TYPE I")
    return ftp


def close_ftp(ftp):
    if ftp is None:
        return
    try:
        ftp.quit()
    except Exception:
        try:
            ftp.close()
        except Exception:
            pass


def main():
    host = os.environ.get("FTP_HOST", "").strip()
    user = os.environ.get("FTP_USER", "").strip()
    password = os.environ.get("FTP_PASS", "")
    if not host or not user or not password:
        raise SystemExit("FTP_HOST, FTP_USER and FTP_PASS environment variables are required")

    check_seo()
    missing = [rel for rel in SITE_FILES if not (ROOT / rel).is_file()]
    if missing:
        raise SystemExit("Missing site files: " + ", ".join(missing))

    uploads = [(rel, rel, (ROOT / rel).read_bytes()) for rel in SITE_FILES]
    uploads.append((".htaccess", ".htaccess", HTACCESS))

    ftp = None
    try:
        for label, remote_name, data in uploads:
            for attempt in range(1, 4):
                try:
                    if ftp is None:
                        ftp = open_ftp(host, user, password)
                    ftp.storbinary(f"STOR {remote_name}", io.BytesIO(data))
                    remote_size = ftp.size(remote_name)
                    if remote_size != len(data):
                        raise ftplib.error_temp(f"Upload mismatch for {label}: {remote_size} != {len(data)}")
                    print(f"uploaded {label} ({remote_size} bytes)")
                    break
                except ftplib.all_errors as exc:
                    close_ftp(ftp)
                    ftp = None
                    if attempt == 3:
                        raise SystemExit(f"Failed to upload {label}: {exc}") from exc
                    print(f"reconnecting for {label}: {type(exc).__name__}")
    finally:
        close_ftp(ftp)

    print(f"Deployed {len(SITE_FILES)} files + .htaccess to {host}/public_html")
    return 0


if __name__ == "__main__":
    sys.exit(main())
