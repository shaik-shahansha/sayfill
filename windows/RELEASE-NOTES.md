# Sayfill for Windows v1.0.0 — portable testing build

First public testing build of Sayfill for Windows: free, private, local voice typing in 75+ languages with a floating microphone bar, a global shortcut and offline language packs.

## Download

- Asset: `Sayfill-Windows-1.0.0.zip`
- Size: 612,355 bytes (~0.6 MB)
- SHA-256: `d4561694a30d8a472b3c1e255ec66585cba81a42bbcc8ddcd8eb9d3cd5815636`
- Requirements: Windows 10 or Windows 11, 64-bit. .NET Framework 4.8 is built into Windows.
- Release page: https://github.com/shaik-shahansha/sayfill/releases/tag/windows-v1.0.0

The ZIP is a portable folder. Extract it and run `Sayfill.exe`. Keep `sayfill_core.dll`, `models.json` and `README.txt` beside it. There is no installer, no admin rights required, no registry startup entry and no shortcut created.

> Testing build note: this build is not code-signed with a commercial certificate yet. Windows SmartScreen may warn about a new unsigned app — choose **More info → Run anyway** only if you downloaded it from this official GitHub release. A signed Microsoft Store submission is planned for the future.

## Highlights

- **Floating microphone bar:** compact always-on-top pill with settings gear, center mic and close button. Drag to move, right-click for options, tray icon to restore. `×` hides the bar for the current session; it returns next launch.
- **Global shortcut:** start/stop dictation from any app. Default `Ctrl+Alt+Space`; presets `Ctrl+Alt+D`, `Ctrl+Shift+Space`, `Ctrl+Alt+R` in General → Dictation behaviour.
- **Auto-stop after a pause:** on by default at 3 seconds; choose 2, 3 or 5 seconds or turn it off. Short safety timeout if no speech is detected.
- **Local TinyASR v10 engine:** speech recognition runs on your PC; audio is processed in memory and discarded. No recordings, no uploads, no account, no ads, no analytics.
- **75+ languages / 37 shared packs:** download a pack once in Languages, then dictate offline. Downloaded packs are listed first; search by language or pack ID; select or remove packs.
- **Types anywhere:** inserts transcripts into the focused standard text field in chat apps, email, notes, documents and browsers. If focus changes before completion, the transcript is copied to the clipboard instead.
- **Four-tab app:** General, Dictate test pad (Copy / Save note / Clear / last transcript), Languages and optional text-only local Notes (off by default).
- **Local data:** settings, notes and language packs live in `%LOCALAPPDATA%\Sayfill`.

## Install in 4 steps

1. Download `Sayfill-Windows-1.0.0.zip` and **Extract All** to a folder such as `C:\Sayfill`.
2. Run `Sayfill.exe`. If SmartScreen appears, choose **More info → Run anyway** only for the official release.
3. Allow microphone access: **Settings → Privacy & security → Microphone → Let desktop apps access your microphone**.
4. Open **Languages** → download a language pack once → open **Dictate** → **Start speaking**. Then use the floating mic or `Ctrl+Alt+Space` in any app.

## Good to know

- Windows 10/11 64-bit only in v1.0.0.
- Voice-first on Windows; built-in QWERTY + swipe remains part of Sayfill Keyboard for Android.
- Standard text fields work best. Elevated/administrator windows block input injection from a normal-privilege app; run Sayfill as administrator or use the clipboard fallback.
- Microsoft Store submission is planned for the future; for now download the portable ZIP and open `Sayfill.exe`.
- Source and build instructions: https://github.com/shaik-shahansha/sayfill/tree/main/windows
- Full guide and screenshots: https://sayfill.com/windows.html

## Credits

Sayfill is MIT licensed. TinyASR is Apache-2.0 by the TinyASR authors; model files are published by Telegram Messenger.
