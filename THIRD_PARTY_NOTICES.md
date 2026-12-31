# Third-party notices

Sayfill's own source code is licensed under the MIT License (see `LICENSE`).

## TinyASR

The optional offline engine uses TinyASR and adapts a small worker adapter from its web demo.

- Project: https://github.com/dkaraush/tinyasr
- Models: https://huggingface.co/TelegramMessenger/TinyASR
- License: Apache License 2.0 (full text in [`third_party/tinyasr-LICENSE.txt`](third_party/tinyasr-LICENSE.txt))
- Copyright: TinyASR authors and contributors

The Sayfill npm package does **not** include the TinyASR WebAssembly runtime, Silero VAD, punctuation model or language models. They are downloaded on demand by the browser from the pinned TinyASR GitHub commit when a site enables `engine: 'tinyasr'`. Sites that self-host these files must keep the TinyASR license and attribution notices.

TinyASR's README also credits its training data and components, including YODAS v3 (CC BY 3.0) and Silero VAD (MIT). Verify the upstream notices before redistributing TinyASR assets.
