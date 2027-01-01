//! Host-side smoke test for the pinned TinyASR engine and model files.
//!
//! Usage:
//!   cargo run --release --example transcribe_wav -- \
//!     <model.tzf> <silero_vad.onnx> <tinypar.tpar|-> <16k-mono-16bit.wav> [language]
//!
//! This is a developer tool only; it is not part of the Android APK.

use std::env;
use std::fs;
use std::process;

use tinyasr::{Models, Transcription};

fn read_wav_pcm16_mono_16k(path: &str) -> Result<Vec<f32>, String> {
    let bytes = fs::read(path).map_err(|e| format!("read {path}: {e}"))?;
    if bytes.len() < 12 || &bytes[0..4] != b"RIFF" || &bytes[8..12] != b"WAVE" {
        return Err("not a RIFF/WAVE file".to_string());
    }
    let mut pos = 12usize;
    let mut fmt: Option<(u16, u16, u32, u16)> = None;
    while pos + 8 <= bytes.len() {
        let id = &bytes[pos..pos + 4];
        let size = u32::from_le_bytes(bytes[pos + 4..pos + 8].try_into().unwrap()) as usize;
        let body = pos + 8;
        if body + size > bytes.len() {
            break;
        }
        if id == b"fmt " && size >= 16 {
            let format = u16::from_le_bytes([bytes[body], bytes[body + 1]]);
            let channels = u16::from_le_bytes([bytes[body + 2], bytes[body + 3]]);
            let rate = u32::from_le_bytes(bytes[body + 4..body + 8].try_into().unwrap());
            let bits = u16::from_le_bytes([bytes[body + 14], bytes[body + 15]]);
            fmt = Some((format, channels, rate, bits));
        } else if id == b"data" {
            let (format, channels, rate, bits) = fmt.ok_or("WAV has data before fmt")?;
            if format != 1 || channels != 1 || bits != 16 {
                return Err(format!(
                    "need PCM 16-bit mono WAV, got format={format} channels={channels} bits={bits}"
                ));
            }
            if rate != 16_000 {
                return Err(format!("need 16 kHz WAV, got {rate} Hz"));
            }
            let data = &bytes[body..body + size];
            let mut pcm = Vec::with_capacity(data.len() / 2);
            for pair in data.chunks_exact(2) {
                pcm.push(i16::from_le_bytes([pair[0], pair[1]]) as f32 / 32768.0);
            }
            return Ok(pcm);
        }
        pos = body + size + (size & 1);
    }
    Err("WAV has no fmt/data chunk".to_string())
}

fn join_words(words: &[tinyasr::Word]) -> String {
    let mut out = String::new();
    for word in words {
        if word.text == "\n" || word.text == "\n\n" {
            out.push_str(&word.text);
            continue;
        }
        if !word.join && !out.is_empty() && !out.ends_with(char::is_whitespace) {
            out.push(' ');
        }
        out.push_str(&word.text);
    }
    out
}

fn main() {
    let args: Vec<String> = env::args().collect();
    if args.len() < 5 {
        eprintln!("usage: transcribe_wav <model.tzf> <silero_vad.onnx> <tinypar.tpar|-> <wav> [language]");
        process::exit(2);
    }
    let model_path = &args[1];
    let vad_path = &args[2];
    let para_path = &args[3];
    let wav_path = &args[4];
    let language = args.get(5).map(String::as_str).unwrap_or("en");

    let pcm = match read_wav_pcm16_mono_16k(wav_path) {
        Ok(v) => v,
        Err(e) => {
            eprintln!("error: {e}");
            process::exit(1);
        }
    };
    let mut models = match Models::load_file(model_path, vad_path) {
        Ok(m) => m,
        Err(e) => {
            eprintln!("error: could not load model: {e}");
            process::exit(1);
        }
    };
    if para_path != "-" {
        if let Err(e) = models.set_para_file(Some(std::path::Path::new(para_path))) {
            eprintln!("warning: paragraph model ignored: {e}");
        }
    }
    models.set_threads(4);
    let started = std::time::Instant::now();
    let mut transcription = match Transcription::new(&models, language, 4) {
        Ok(t) => t,
        Err(e) => {
            eprintln!("error: {e}");
            process::exit(1);
        }
    };
    transcription.push(&pcm);
    transcription.finish();
    let mut pieces = 0usize;
    for piece in &mut transcription {
        let text = join_words(&piece);
        if !text.trim().is_empty() {
            println!("{text}");
            pieces += 1;
        }
    }
    eprintln!(
        "lang={} duration={:.2}s pieces={} elapsed={:.2}s",
        transcription.lang(),
        transcription.duration(),
        pieces,
        started.elapsed().as_secs_f32()
    );
}
