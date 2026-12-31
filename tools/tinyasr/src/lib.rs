//! JNI bridge between Wamid (`speech/TinyAsrNative.kt`) and Telegram's TinyASR.
//! Every call comes from one thread (TinyAsrEngine's), which is pinned to the big cores.

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::Arc;

use jni::objects::{JClass, JObjectArray, JShortArray, JString};
use jni::sys::{jboolean, jint, jlong, jstring};
use jni::JNIEnv;
use tinyasr::{Event, Models, Options, Session, Word};

struct Take {
    // Declared before `_models`, so it is dropped first: it borrows from them.
    session: Session<'static>,
    _models: Arc<Models>,
    committed: String,
    open: String,
}

impl Take {
    /// Applies the events; true when a sentence was just closed and nothing is left open.
    fn apply(&mut self, events: Vec<Event>) -> bool {
        let mut closed = false;
        for e in events {
            match e {
                Event::Commit(w) => {
                    append(&mut self.committed, &w);
                    closed = closed || !w.is_empty();
                }
                Event::Replace(w) => {
                    self.committed.clear();
                    append(&mut self.committed, &w);
                }
                Event::Partial { open, tail } => {
                    self.open.clear();
                    append(&mut self.open, &open);
                    append(&mut self.open, &tail);
                }
                Event::Eou { .. } => {}
            }
        }
        closed && self.open.is_empty()
    }

    /// Three lines: whether the sentence ended (1/0), the settled text, the text that may still change.
    fn report(&self, ended: bool) -> String {
        let line = |s: &str| s.replace('\n', " ");
        format!("{}\n{}\n{}", ended as u8, line(&self.committed), line(&self.open))
    }
}

fn append(to: &mut String, words: &[Word]) {
    for w in words {
        if !to.is_empty() && !w.join {
            to.push(' ');
        }
        to.push_str(&w.text);
    }
}

fn fail(env: &mut JNIEnv, message: &str) {
    if !env.exception_check().unwrap_or(true) {
        let _ = env.throw_new("java/lang/IllegalStateException", message);
    }
}

/// Runs `f`; an error or a panic is thrown in Java and `none` returned.
fn guard<T>(env: &mut JNIEnv, none: T, f: impl FnOnce(&mut JNIEnv) -> Result<T, String>) -> T {
    match catch_unwind(AssertUnwindSafe(|| f(env))) {
        Ok(Ok(v)) => v,
        Ok(Err(e)) => {
            fail(env, &e);
            none
        }
        Err(_) => {
            fail(env, "tinyasr panicked");
            none
        }
    }
}

fn text(env: &mut JNIEnv, s: &JString) -> Result<String, String> {
    env.get_string(s).map(Into::into).map_err(|e| e.to_string())
}

/// Keeps this thread (and the helpers it starts) on the fastest cores; returns how many there are, 0 if unknown.
#[cfg(any(target_os = "android", target_os = "linux"))]
fn pin_to_big_cores() -> usize {
    let caps: Vec<u32> = (0..64)
        .map_while(|n| std::fs::read_to_string(format!("/sys/devices/system/cpu/cpu{n}/cpu_capacity")).ok())
        .map(|s| s.trim().parse().unwrap_or(0))
        .collect();
    let max = caps.iter().copied().max().unwrap_or(0);
    if max == 0 {
        return 0;
    }
    let big: Vec<usize> = (0..caps.len()).filter(|&i| caps[i] * 10 >= max * 9).collect();
    // SAFETY: a zeroed cpu_set_t is an empty set, and every index is below 64.
    unsafe {
        let mut set: libc::cpu_set_t = std::mem::zeroed();
        for &i in &big {
            libc::CPU_SET(i, &mut set);
        }
        libc::sched_setaffinity(0, std::mem::size_of_val(&set), &set);
    }
    big.len()
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_load<'a>(
    mut env: JNIEnv<'a>, _: JClass<'a>, asr: JString<'a>, vad: JString<'a>,
) -> jlong {
    guard(&mut env, 0, |env| {
        let (asr, vad) = (text(env, &asr)?, text(env, &vad)?);
        let mut models = Models::load_file(asr, vad)?;
        models.set_threads(pin_to_big_cores().clamp(1, 4));
        Ok(Arc::into_raw(Arc::new(models)) as jlong)
    })
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_free(_: JNIEnv, _: JClass, models: jlong) {
    if models != 0 {
        // SAFETY: `models` came from `load` and is freed once; open takes hold their own reference.
        drop(unsafe { Arc::from_raw(models as *const Models) });
    }
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_begin<'a>(
    mut env: JNIEnv<'a>, _: JClass<'a>, models: jlong, lang: JString<'a>, phrases: JObjectArray<'a>, low_cpu: jboolean,
) -> jlong {
    guard(&mut env, 0, |env| {
        if models == 0 {
            return Err("no model".into());
        }
        let lang = text(env, &lang)?;
        let n = env.get_array_length(&phrases).map_err(|e| e.to_string())?;
        let mut words = Vec::with_capacity(n as usize);
        for i in 0..n {
            let s = JString::from(env.get_object_array_element(&phrases, i).map_err(|e| e.to_string())?);
            words.push(text(env, &s)?);
            let _ = env.delete_local_ref(s);
        }
        // SAFETY: `models` is live (see `free`); one more reference is taken for this take.
        let models = unsafe {
            Arc::increment_strong_count(models as *const Models);
            Arc::from_raw(models as *const Models)
        };
        // SAFETY: the Arc's contents don't move, and `Take` drops the session before its Arc.
        let forever: &'static Models = unsafe { &*Arc::as_ptr(&models) };
        let mut session = Session::new(forever, &lang, Options { low_cpu: low_cpu != 0, ..Options::default() })?;
        let refs: Vec<&str> = words.iter().map(String::as_str).collect();
        session.set_context_phrases(&refs, 0.0);
        let take = Take { session, _models: models, committed: String::new(), open: String::new() };
        Ok(Box::into_raw(Box::new(take)) as jlong)
    })
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_push<'a>(
    mut env: JNIEnv<'a>, _: JClass<'a>, take: jlong, pcm: JShortArray<'a>, count: jint,
) -> jstring {
    guard(&mut env, std::ptr::null_mut(), |env| {
        // SAFETY: `take` came from `begin`, is used by one thread and not yet ended.
        let take = unsafe { (take as *mut Take).as_mut() }.ok_or("no take")?;
        let mut buf = vec![0i16; count.max(0) as usize];
        env.get_short_array_region(&pcm, 0, &mut buf).map_err(|e| e.to_string())?;
        let x: Vec<f32> = buf.iter().map(|&s| s as f32 / 32768.0).collect();
        let events = take.session.push(&x);
        let ended = take.apply(events);
        Ok(env.new_string(take.report(ended)).map_err(|e| e.to_string())?.into_raw())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_finish<'a>(
    mut env: JNIEnv<'a>, _: JClass<'a>, take: jlong,
) -> jstring {
    guard(&mut env, std::ptr::null_mut(), |env| {
        // SAFETY: as in `push`.
        let take = unsafe { (take as *mut Take).as_mut() }.ok_or("no take")?;
        let events = take.session.finish();
        take.apply(events);
        Ok(env.new_string(take.report(true)).map_err(|e| e.to_string())?.into_raw())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_shortcutalter_app_speech_TinyAsrNative_end(_: JNIEnv, _: JClass, take: jlong) {
    if take != 0 {
        // SAFETY: `take` came from `begin` and is ended once.
        drop(unsafe { Box::from_raw(take as *mut Take) });
    }
}
