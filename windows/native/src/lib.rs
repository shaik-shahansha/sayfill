//! C ABI bridge from Sayfill for Windows to the pinned TinyASR engine.
//!
//! The C# desktop app owns all UI, audio capture, downloads and text insertion. This crate only
//! loads a model pack, runs a streaming session, and returns TinyASR JSON events. No audio or text
//! leaves the machine from this layer.

use std::cell::RefCell;
use std::ffi::{c_char, c_int, c_void, CStr, CString};
use std::fmt::Write as _;
use std::path::Path;

use tinyasr::{Event, Models, Options, Session, Word};

struct NativeSession {
    session: Session<'static>,
    last_json: CString,
}

thread_local! {
    static LAST_ERROR: RefCell<CString> = RefCell::new(CString::new("").unwrap());
}

fn set_error(message: impl AsRef<str>) {
    let clean = message.as_ref().replace('\0', " ");
    LAST_ERROR.with(|slot| {
        *slot.borrow_mut() = CString::new(clean).unwrap_or_else(|_| CString::new("unknown error").unwrap());
    });
}

unsafe fn c_str<'a>(ptr: *const c_char, name: &str) -> Result<&'a str, String> {
    if ptr.is_null() {
        return Err(format!("{name} is missing"));
    }
    CStr::from_ptr(ptr)
        .to_str()
        .map_err(|e| format!("{name} is not valid UTF-8: {e}"))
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

fn store_json(session: &mut NativeSession, events: &[Event]) -> *const c_char {
    let json = events_to_json(events).replace('\0', " ");
    session.last_json = CString::new(json).unwrap_or_else(|_| CString::new("[]").unwrap());
    session.last_json.as_ptr()
}

#[no_mangle]
pub extern "C" fn sayfill_version() -> c_int {
    tinyasr::version() as c_int
}

#[no_mangle]
pub extern "C" fn sayfill_default_threads() -> c_int {
    std::thread::available_parallelism()
        .map(|n| n.get().clamp(1, 8) as c_int)
        .unwrap_or(4)
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_load_model(
    asr_path: *const c_char,
    vad_path: *const c_char,
    para_path: *const c_char,
    threads: c_int,
) -> *mut c_void {
    let asr = match c_str(asr_path, "speech model path") {
        Ok(v) => v,
        Err(e) => {
            set_error(e);
            return std::ptr::null_mut();
        }
    };
    let vad = match c_str(vad_path, "VAD path") {
        Ok(v) => v,
        Err(e) => {
            set_error(e);
            return std::ptr::null_mut();
        }
    };
    let para = if para_path.is_null() {
        ""
    } else {
        match c_str(para_path, "paragraph model path") {
            Ok(v) => v,
            Err(_) => "",
        }
    };
    if !Path::new(asr).is_file() {
        set_error(format!("speech model file is missing: {asr}"));
        return std::ptr::null_mut();
    }
    if !Path::new(vad).is_file() {
        set_error(format!("VAD file is missing: {vad}"));
        return std::ptr::null_mut();
    }
    let mut models = match Models::load_file(asr, vad) {
        Ok(m) => m,
        Err(e) => {
            set_error(format!("could not load speech model: {e}"));
            return std::ptr::null_mut();
        }
    };
    if !para.is_empty() && Path::new(para).is_file() {
        // Paragraphing is optional; a bad optional file must not prevent dictation.
        let _ = models.set_para_file(Some(Path::new(para)));
    }
    let threads = threads.clamp(1, 8) as usize;
    models.set_threads(threads);
    Box::into_raw(Box::new(models)) as *mut c_void
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_free_model(model: *mut c_void) {
    if !model.is_null() {
        drop(Box::from_raw(model as *mut Models));
    }
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_create_session(
    model: *const c_void,
    language: *const c_char,
) -> *mut c_void {
    if model.is_null() {
        set_error("speech model is not loaded");
        return std::ptr::null_mut();
    }
    let lang = match c_str(language, "language") {
        Ok(v) => v,
        Err(e) => {
            set_error(e);
            return std::ptr::null_mut();
        }
    };
    let models = &*(model as *const Models);
    match Session::new(models, lang, Options::default()) {
        Ok(session) => {
            let native = NativeSession {
                session,
                last_json: CString::new("[]").unwrap(),
            };
            Box::into_raw(Box::new(native)) as *mut c_void
        }
        Err(e) => {
            set_error(format!("could not start recognition: {e}"));
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_push(
    session: *mut c_void,
    samples: *const f32,
    len: c_int,
) -> *const c_char {
    if session.is_null() {
        set_error("recognition session is not active");
        return std::ptr::null();
    }
    let native = &mut *(session as *mut NativeSession);
    if len <= 0 || samples.is_null() {
        return store_json(native, &[]);
    }
    let slice = std::slice::from_raw_parts(samples, len as usize);
    let events = native.session.push(slice);
    store_json(native, &events)
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_finish(session: *mut c_void) -> *const c_char {
    if session.is_null() {
        set_error("recognition session is not active");
        return std::ptr::null();
    }
    let native = &mut *(session as *mut NativeSession);
    let events = native.session.finish();
    store_json(native, &events)
}

#[no_mangle]
pub unsafe extern "C" fn sayfill_free_session(session: *mut c_void) {
    if !session.is_null() {
        drop(Box::from_raw(session as *mut NativeSession));
    }
}

#[no_mangle]
pub extern "C" fn sayfill_last_error() -> *const c_char {
    LAST_ERROR.with(|slot| slot.borrow().as_ptr())
}
