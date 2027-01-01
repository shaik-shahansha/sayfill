//! JNI bridge for Sayfill's Android keyboard.
//!
//! Kotlin owns all UI, audio capture, downloads and text insertion. This crate only exposes the
//! pinned TinyASR engine: load a model pack, run a streaming session, and return TinyASR's JSON
//! events to Kotlin. No audio or text leaves the device from this layer.

use jni::objects::{JFloatArray, JObject, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use std::fmt::Write as _;
use std::path::Path;
use tinyasr::{Event, Models, Options, Session, Word};

fn throw(env: &mut JNIEnv<'_>, message: &str) {
    let _ = env.throw_new("java/lang/IllegalStateException", message);
}

fn jstr_to_string(env: &mut JNIEnv<'_>, value: &JString<'_>) -> Result<String, String> {
    env.get_string(value)
        .map(|s| s.into())
        .map_err(|e| format!("could not read JNI string: {e}"))
}

fn new_jstring(env: &mut JNIEnv<'_>, value: &str) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(e) => {
            let _ = env.throw_new("java/lang/IllegalStateException", format!("could not create JNI string: {e}"));
            std::ptr::null_mut()
        }
    }
}

/// Model handles are opaque pointers owned by Kotlin. Kotlin guarantees a handle is freed only
/// after all sessions created from it have been freed.
unsafe fn model_ref<'a>(handle: jlong) -> Option<&'a Models> {
    if handle == 0 {
        None
    } else {
        Some(&*(handle as *const Models))
    }
}

unsafe fn session_mut<'a>(handle: jlong) -> Option<&'a mut Session<'static>> {
    if handle == 0 {
        None
    } else {
        Some(&mut *(handle as *mut Session<'static>))
    }
}

fn escape_json(out: &mut String, text: &str) {
    for ch in text.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => {
                let _ = write!(out, "\\u{:04x}", c as u32);
            }
            c => out.push(c),
        }
    }
}

fn push_words(out: &mut String, words: &[Word]) {
    out.push('[');
    for (i, w) in words.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str("{\"text\":\"");
        escape_json(out, &w.text);
        let _ = write!(
            out,
            "\",\"start\":{:.3},\"end\":{:.3},\"join\":{}}}",
            w.start,
            w.end,
            if w.join { "true" } else { "false" }
        );
    }
    out.push(']');
}

fn events_to_json(events: &[Event]) -> String {
    let mut out = String::from("[");
    for (i, event) in events.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        match event {
            Event::Commit(words) => {
                out.push_str("{\"type\":\"commit\",\"words\":");
                push_words(&mut out, words);
                out.push('}');
            }
            Event::Replace(words) => {
                out.push_str("{\"type\":\"replace\",\"words\":");
                push_words(&mut out, words);
                out.push('}');
            }
            Event::Partial { open, tail } => {
                out.push_str("{\"type\":\"partial\",\"open\":");
                push_words(&mut out, open);
                out.push_str(",\"tail\":");
                push_words(&mut out, tail);
                out.push('}');
            }
            Event::Eou { at, p } => {
                let _ = write!(out, "{{\"type\":\"eou\",\"at\":{:.3},\"p\":{:.3}}}", at, p);
            }
        }
    }
    out.push(']');
    out
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeVersion(
    _env: JNIEnv<'_>,
    _this: JObject<'_>,
) -> jint {
    tinyasr::version() as jint
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeLoadModel(
    mut env: JNIEnv<'_>,
    _this: JObject<'_>,
    asr_path: JString<'_>,
    vad_path: JString<'_>,
    para_path: JString<'_>,
    threads: jint,
) -> jlong {
    let asr = match jstr_to_string(&mut env, &asr_path) {
        Ok(v) => v,
        Err(e) => {
            throw(&mut env, &e);
            return 0;
        }
    };
    let vad = match jstr_to_string(&mut env, &vad_path) {
        Ok(v) => v,
        Err(e) => {
            throw(&mut env, &e);
            return 0;
        }
    };
    let para = match jstr_to_string(&mut env, &para_path) {
        Ok(v) => v,
        Err(e) => {
            throw(&mut env, &e);
            return 0;
        }
    };
    if !Path::new(&asr).is_file() {
        throw(&mut env, &format!("speech model file is missing: {asr}"));
        return 0;
    }
    if !Path::new(&vad).is_file() {
        throw(&mut env, &format!("VAD file is missing: {vad}"));
        return 0;
    }
    let mut models = match Models::load_file(&asr, &vad) {
        Ok(m) => m,
        Err(e) => {
            throw(&mut env, &format!("could not load speech model: {e}"));
            return 0;
        }
    };
    if !para.is_empty() && Path::new(&para).is_file() {
        // Paragraphing is optional; a bad optional file must not prevent dictation.
        let _ = models.set_para_file(Some(Path::new(&para)));
    }
    let threads = threads.clamp(1, 8) as usize;
    models.set_threads(threads);
    Box::into_raw(Box::new(models)) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeFreeModel(
    _env: JNIEnv<'_>,
    _this: JObject<'_>,
    model_handle: jlong,
) {
    if model_handle != 0 {
        unsafe {
            drop(Box::from_raw(model_handle as *mut Models));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeCreateSession(
    mut env: JNIEnv<'_>,
    _this: JObject<'_>,
    model_handle: jlong,
    language: JString<'_>,
) -> jlong {
    let lang = match jstr_to_string(&mut env, &language) {
        Ok(v) => v,
        Err(e) => {
            throw(&mut env, &e);
            return 0;
        }
    };
    let Some(models) = (unsafe { model_ref::<'static>(model_handle) }) else {
        throw(&mut env, "speech model is not loaded");
        return 0;
    };
    match Session::new(models, &lang, Options::default()) {
        Ok(session) => Box::into_raw(Box::new(session)) as jlong,
        Err(e) => {
            throw(&mut env, &format!("could not start recognition: {e}"));
            0
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativePush(
    mut env: JNIEnv<'_>,
    _this: JObject<'_>,
    session_handle: jlong,
    samples: JFloatArray<'_>,
) -> jstring {
    let Some(session) = (unsafe { session_mut(session_handle) }) else {
        throw(&mut env, "recognition session is not active");
        return std::ptr::null_mut();
    };
    let len = match env.get_array_length(&samples) {
        Ok(n) if n > 0 => n as usize,
        Ok(_) => {
            let json = events_to_json(&[]);
            return new_jstring(&mut env, &json);
        }
        Err(e) => {
            throw(&mut env, &format!("could not read audio array: {e}"));
            return std::ptr::null_mut();
        }
    };
    let mut pcm = vec![0.0f32; len];
    if let Err(e) = env.get_float_array_region(&samples, 0, &mut pcm) {
        throw(&mut env, &format!("could not read audio samples: {e}"));
        return std::ptr::null_mut();
    }
    let events = session.push(&pcm);
    let json = events_to_json(&events);
    new_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeFinish(
    mut env: JNIEnv<'_>,
    _this: JObject<'_>,
    session_handle: jlong,
) -> jstring {
    let Some(session) = (unsafe { session_mut(session_handle) }) else {
        throw(&mut env, "recognition session is not active");
        return std::ptr::null_mut();
    };
    let events = session.finish();
    let json = events_to_json(&events);
    new_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_sayfill_keyboard_core_TinyAsrNative_nativeFreeSession(
    _env: JNIEnv<'_>,
    _this: JObject<'_>,
    session_handle: jlong,
) {
    if session_handle != 0 {
        unsafe {
            drop(Box::from_raw(session_handle as *mut Session<'static>));
        }
    }
}
