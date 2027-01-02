# Sayfill for Windows

Free, private, local voice typing for Windows 10/11 (64-bit) in 75+ languages. A compact floating microphone bar and a global shortcut type into whatever standard text field is focused — chat apps, email, notes, documents and browser forms. The speech engine runs entirely on your PC with TinyASR; after one language pack download, dictation works offline.

**Product page:** [sayfill.com/windows](https://sayfill.com/windows.html) · **Testing download:** [Sayfill-Windows-1.0.0.zip](https://github.com/shaik-shahansha/sayfill/releases/download/windows-v1.0.0/Sayfill-Windows-1.0.0.zip) · **Release notes:** [windows-v1.0.0](https://github.com/shaik-shahansha/sayfill/releases/tag/windows-v1.0.0)

## Portable, no installer

The Windows build is a portable folder, not an installer:

- No `Setup.exe`, no admin rights, no embedded executables/DLLs
- No registry startup entries, no shortcuts created on your behalf
- No files written outside the extracted folder and `%LOCALAPPDATA%\Sayfill`
- ZIP contents: `Sayfill.exe`, `sayfill_core.dll`, `models.json`, `README.txt`

Keep `Sayfill.exe`, `sayfill_core.dll` and `models.json` together in one folder (for example `C:\Sayfill`) and run `Sayfill.exe`. A signed Microsoft Store package is planned for the future; for now download the portable ZIP and open `Sayfill.exe`.

## Features

- **Floating microphone bar:** compact 156×54 pill that stays on top of other apps without stealing focus. Gear opens Sayfill, center mic starts/stops dictation, `×` hides the bar for the current session (it returns next launch), drag anywhere to move, right-click for a menu. A tray icon can re-show it.
- **Global shortcut:** default `Ctrl+Alt+Space` starts/stops dictation from any app. Presets: `Ctrl+Alt+Space`, `Ctrl+Alt+D`, `Ctrl+Shift+Space`, `Ctrl+Alt+R` (General → Dictation behaviour).
- **Auto-stop after a pause:** on by default at 3 seconds; choose 2, 3 or 5 seconds, or turn it off. If no speech is detected after starting, recording also stops after a short safety timeout (~6 seconds).
- **75+ languages / 37 shared packs:** download a pack once in the Languages tab; related languages share one pack (for example `en-ru-uk` covers English, Russian and Ukrainian). Downloaded packs are listed first; search by language or pack ID; select or remove packs.
- **Four-tab companion app:** General (status, floating bar, dictation behaviour, shortcut), Dictate (test pad, Copy, Save note, Clear, last transcript), Languages (download manager), Notes (optional local text-only notes, auto-save off by default).
- **Type into any focused field:** uses Win32 `SendInput` to type the transcript into the focused standard text field. If focus changes before dictation finishes, the transcript is copied to the clipboard instead.
- **Private by design:** audio is processed in memory by the local TinyASR engine and discarded when dictation stops. No account, no ads, no analytics, no recordings. Internet is used only for language pack downloads.

## Install and first run

1. Download `Sayfill-Windows-1.0.0.zip` from the GitHub release and **Extract All** to a folder such as `C:\Sayfill`.
2. Run `Sayfill.exe`. The testing build is unsigned, so Windows SmartScreen may show a warning: choose **More info → Run anyway** only if you downloaded it from the official release.
3. If Windows blocks microphone access, enable **Settings → Privacy & security → Microphone → Let desktop apps access your microphone**. Check **Settings → System → Sound** if your input device is disabled.
4. Open **Languages** and download a language pack once (English, for example). Open **Dictate** and click **Start speaking** to test.
5. Click into any app or browser field and click the floating mic, or press `Ctrl+Alt+Space`. Speak, then stop (or let auto-stop finish). The transcript is inserted at your cursor.

## Data and uninstall

- Settings, optional text-only notes and downloaded language packs: `%LOCALAPPDATA%\Sayfill`
- To update: replace the app files with a newer ZIP; your data stays in `%LOCALAPPDATA%\Sayfill`
- To uninstall: delete the extracted folder and, if desired, `%LOCALAPPDATA%\Sayfill`
- No registry entries, startup items or shortcuts are created

## Limitations

- Windows 10/11 64-bit only in v1.0.0 (.NET Framework 4.8 is built into Windows 10/11)
- Voice-first on Windows: no QWERTY panel (built-in QWERTY + swipe is in Sayfill Keyboard for Android)
- Standard text fields work best; some custom-drawn editors, games and password fields may not accept injected text
- Windows blocks input injection into elevated/administrator windows from a normal-privilege process; run Sayfill as administrator or paste the clipboard fallback
- The portable testing build is not code-signed with a commercial certificate; SmartScreen or managed-PC security tools may warn. Code signing and a Microsoft Store submission are planned for the future
- Recognition is speech-to-text, not translation; accuracy varies by language, microphone and environment

## Architecture

- `native/` — Rust crate exposing a C ABI around TinyASR (`sayfill_core.dll`): model load/free, session create/push/finish/free, version, thread count, last error.
- `src/` — C# WinForms app targeting .NET Framework 4.8, compiled with the in-box `csc.exe`:
  - `Program.cs`, `AppController.cs` — app lifecycle, single-instance window, tray icon, global hotkeys, floating bar visibility, dictation orchestration
  - `MainForm.cs` — four tabs (General / Dictate / Languages / Notes), centered cards, auto-stop and shortcut settings
  - `FloatingWidget.cs` — compact always-on-top pill and status caption
  - `Dictation.cs` — microphone capture loop, RMS speech/silence detection for auto-stop, TinyASR session streaming
  - `Native.cs` — WinMM `waveIn` capture, TinyASR P/Invoke, `SendInput` text injector, hotkey registration
  - `Catalog.cs` — bundled `models.json` manifest, language pack downloads with mirror fallback and gzip unpack
  - `Store.cs` — preferences and notes JSON in `%LOCALAPPDATA%\Sayfill`, paths beside the exe
  - `UiHelpers.cs` — palette, cards, controls and icon/mic glyph drawing
- `build.ps1` — builds the portable folder `dist\Sayfill\` only (no installer). Native DLL must be built first with Cargo:
  - `cd native && cargo build --release --target x86_64-pc-windows-msvc`
  - then from repo root: `powershell -ExecutionPolicy Bypass -File windows\build.ps1 -SkipNative`

Data manifest: `models.json` is copied from the TinyASR catalog used by the Android app (76 locales, 37 shared packs, TinyASR v10, helpers `lid`, `para`, `vad`). Language packs download from public Hugging Face / GitHub hosts listed in the manifest.

## Release

- Version: 1.0.0 (portable testing build)
- ZIP: `Sayfill-Windows-1.0.0.zip` (612,355 bytes)
- SHA-256: `d4561694a30d8a472b3c1e255ec66585cba81a42bbcc8ddcd8eb9d3cd5815636`
- Tag/release: `windows-v1.0.0`
- Expected runtime: Windows 10/11 64-bit with built-in .NET Framework 4.8

## License and credits

Sayfill's original code is MIT licensed. TinyASR is Apache-2.0 by the TinyASR authors; model files are published by Telegram Messenger. See the repository's `THIRD_PARTY_NOTICES.md` and `third_party/tinyasr-LICENSE.txt`.
