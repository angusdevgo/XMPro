use std::panic::{catch_unwind, AssertUnwindSafe};

use jni::objects::{JByteArray, JByteBuffer, JClass, JString};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

use crate::dsp::HiSoundDsp;
use crate::{crypto, history, manuscript, storage, ENGINE_VERSION};

fn ok_tag(payload: &str) -> String {
    let mut s = String::with_capacity(1 + payload.len());
    s.push('O');
    s.push_str(payload);
    s
}

fn err_tag(code: &str, msg: &str) -> String {
    format!("E{code}\n{msg}")
}

fn to_jstring(env: &mut JNIEnv, s: &str) -> jstring {
    match env.new_string(s) {
        Ok(js) => js.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn get_string_opt(env: &mut JNIEnv, s: &JString) -> Option<String> {
    if s.is_null() {
        return None;
    }
    env.get_string(s).ok().map(|js| js.into())
}

// ------------------------------------------------------------------ engine

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_nativeVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&mut env, ENGINE_VERSION)
}

// ------------------------------------------------------------------ DSP

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspCreate(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    catch_unwind(|| Box::into_raw(Box::new(HiSoundDsp::new())) as jlong).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }
    let _ = catch_unwind(|| unsafe {
        drop(Box::from_raw(handle as *mut HiSoundDsp));
    });
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspSetFormat(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    sample_rate: jint,
    channel_count: jint,
) {
    if handle == 0 {
        return;
    }
    let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
        (&mut *(handle as *mut HiSoundDsp)).set_format(sample_rate, channel_count);
    }));
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspConfigure(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    preset: jint,
    strength: jint,
    volume_boost: jint,
) {
    if handle == 0 {
        return;
    }
    let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
        (&mut *(handle as *mut HiSoundDsp)).configure(preset, strength, volume_boost);
    }));
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspReset(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }
    let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
        (&mut *(handle as *mut HiSoundDsp)).reset_state();
    }));
}

/// Zero-copy DirectByteBuffer PCM16 processing on the audio playback thread.
#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspProcessDirect(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    input: JByteBuffer,
    in_offset: jint,
    output: JByteBuffer,
    out_offset: jint,
    byte_count: jint,
) -> jint {
    if handle == 0 || byte_count <= 0 || in_offset < 0 || out_offset < 0 {
        return 0;
    }
    catch_unwind(AssertUnwindSafe(|| {
        let in_ptr = match env.get_direct_buffer_address(&input) {
            Ok(p) if !p.is_null() => p,
            _ => return 0,
        };
        let out_ptr = match env.get_direct_buffer_address(&output) {
            Ok(p) if !p.is_null() => p,
            _ => return 0,
        };
        let in_cap = match env.get_direct_buffer_capacity(&input) {
            Ok(c) => c,
            Err(_) => return 0,
        };
        let out_cap = match env.get_direct_buffer_capacity(&output) {
            Ok(c) => c,
            Err(_) => return 0,
        };
        let in_off = in_offset as usize;
        let out_off = out_offset as usize;
        let len = byte_count as usize;
        if in_off.saturating_add(len) > in_cap || out_off.saturating_add(len) > out_cap {
            return 0;
        }
        unsafe {
            let in_slice = std::slice::from_raw_parts(in_ptr.add(in_off), len);
            let out_slice = std::slice::from_raw_parts_mut(out_ptr.add(out_off), len);
            let dsp = &mut *(handle as *mut HiSoundDsp);
            dsp.process_pcm16_le(in_slice, out_slice) as jint
        }
    }))
    .unwrap_or(0)
}

/// ByteArray fallback for non-direct buffers (e.g. unit tests).
#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_dspProcessArray(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    input: JByteArray,
    output: JByteArray,
    byte_count: jint,
) -> jint {
    if handle == 0 || byte_count <= 0 {
        return 0;
    }
    catch_unwind(AssertUnwindSafe(|| {
        let len = byte_count as usize;
        let in_vec = match env.convert_byte_array(&input) {
            Ok(v) if v.len() >= len => v,
            _ => return 0,
        };
        let mut out_vec = vec![0u8; len];
        let written = unsafe {
            let dsp = &mut *(handle as *mut HiSoundDsp);
            dsp.process_pcm16_le(&in_vec[..len], &mut out_vec)
        };
        let signed: &[i8] =
            unsafe { std::slice::from_raw_parts(out_vec.as_ptr() as *const i8, written) };
        if env.set_byte_array_region(&output, 0, signed).is_err() {
            return 0;
        }
        written as jint
    }))
    .unwrap_or(0)
}

// ------------------------------------------------------------------ crypto

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_aesEncryptEnvelope(
    mut env: JNIEnv,
    _class: JClass,
    json: JString,
    key: JByteArray,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &json) {
            Some(s) => s,
            None => return err_tag("invalid_encoding", "空协议数据"),
        };
        let key_bytes = match env.convert_byte_array(&key) {
            Ok(k) => k,
            Err(_) => return err_tag("invalid_encoding", "密钥无效"),
        };
        match crypto::aes_encrypt_envelope(&text, &key_bytes) {
            Ok(enc) => ok_tag(&enc),
            Err(e) => err_tag("invalid_encoding", &e),
        }
    }))
    .unwrap_or_else(|_| err_tag("invalid_encoding", "原生加密异常"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_aesDecryptEnvelope(
    mut env: JNIEnv,
    _class: JClass,
    value: JString,
    key: JByteArray,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &value) {
            Some(s) => s,
            None => return err_tag("invalid_encoding", "喜马拉雅播放协议解码失败，可能需要更新客户端协议"),
        };
        let key_bytes = match env.convert_byte_array(&key) {
            Ok(k) => k,
            Err(_) => return err_tag("invalid_encoding", "喜马拉雅播放协议解码失败，可能需要更新客户端协议"),
        };
        match crypto::aes_decrypt_envelope(&text, &key_bytes) {
            Ok(dec) => ok_tag(&dec),
            Err(_) => err_tag(
                "invalid_encoding",
                "喜马拉雅播放协议解码失败，可能需要更新客户端协议",
            ),
        }
    }))
    .unwrap_or_else(|_| {
        err_tag(
            "invalid_encoding",
            "喜马拉雅播放协议解码失败，可能需要更新客户端协议",
        )
    });
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_decryptManuscriptUrl(
    mut env: JNIEnv,
    _class: JClass,
    encrypted: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &encrypted) {
            Some(s) => s,
            None => return err_tag("invalid_manuscript_url", "AI 文稿地址格式无效"),
        };
        match crypto::decrypt_manuscript_url(&text) {
            Ok(url) => ok_tag(&url),
            Err(e) => err_tag("invalid_manuscript_url", &e),
        }
    }))
    .unwrap_or_else(|_| err_tag("invalid_manuscript_url", "AI 文稿地址格式无效"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_decryptManuscriptBody(
    mut env: JNIEnv,
    _class: JClass,
    hex_cipher: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &hex_cipher) {
            Some(s) => s,
            None => return err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"),
        };
        match crypto::decrypt_manuscript_body(&text) {
            Ok(plain) => ok_tag(&plain),
            Err(_) => err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"),
        }
    }))
    .unwrap_or_else(|_| err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_decryptAndParseManuscript(
    mut env: JNIEnv,
    _class: JClass,
    hex_cipher: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &hex_cipher) {
            Some(s) => s,
            None => return err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"),
        };
        match manuscript::decrypt_and_parse_compact(&text) {
            Ok(compact) => ok_tag(&compact),
            Err(_) => err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"),
        }
    }))
    .unwrap_or_else(|_| err_tag("invalid_manuscript_body", "AI 文稿正文解码失败"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_freshTicket(
    mut env: JNIEnv,
    _class: JClass,
    uid: JString,
    device_id: JString,
    attributes: JString,
    now_seconds: jlong,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let uid_s = get_string_opt(&mut env, &uid).unwrap_or_default();
        let dev_s = get_string_opt(&mut env, &device_id).unwrap_or_default();
        let attr_s = get_string_opt(&mut env, &attributes);
        match crypto::fresh_ticket(&uid_s, &dev_s, attr_s.as_deref(), now_seconds) {
            Ok(t) => ok_tag(&t),
            Err(e) => err_tag("ticket_failed", &e),
        }
    }))
    .unwrap_or_else(|_| err_tag("ticket_failed", "票据生成失败"));
    to_jstring(&mut env, &res)
}

// ------------------------------------------------------------------ history

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_mergeHistoryJson(
    mut env: JNIEnv,
    _class: JClass,
    cloud_json: JString,
    local_json: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let c = get_string_opt(&mut env, &cloud_json).unwrap_or_else(|| "[]".to_string());
        let l = get_string_opt(&mut env, &local_json).unwrap_or_else(|| "[]".to_string());
        match history::merge_history_json(&c, &l) {
            Ok(out) => ok_tag(&out),
            Err(e) => err_tag("history_merge", &e),
        }
    }))
    .unwrap_or_else(|_| err_tag("history_merge", "历史合并异常"));
    to_jstring(&mut env, &res)
}

// ------------------------------------------------------------------ storage

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_validateStateJson(
    mut env: JNIEnv,
    _class: JClass,
    json: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let text = match get_string_opt(&mut env, &json) {
            Some(s) => s,
            None => return err_tag("corrupt", "资料格式无效，未保存更改"),
        };
        match storage::validate_state_json(&text) {
            Ok(()) => ok_tag(""),
            Err((code, msg)) => err_tag(&code, &msg),
        }
    }))
    .unwrap_or_else(|_| err_tag("corrupt", "资料格式无效，未保存更改"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_atomicWriteState(
    mut env: JNIEnv,
    _class: JClass,
    directory: JString,
    json: JString,
) -> jstring {
    let res = catch_unwind(AssertUnwindSafe(|| {
        let dir = match get_string_opt(&mut env, &directory) {
            Some(s) => s,
            None => return err_tag("write_failed", "资料目录无效"),
        };
        let text = match get_string_opt(&mut env, &json) {
            Some(s) => s,
            None => return err_tag("corrupt", "资料格式无效，未保存更改"),
        };
        match storage::atomic_write_state(&dir, &text) {
            Ok(()) => ok_tag(""),
            Err((code, msg)) => err_tag(&code, &msg),
        }
    }))
    .unwrap_or_else(|_| err_tag("write_failed", "资料保存失败，原有资料未被替换"));
    to_jstring(&mut env, &res)
}

#[no_mangle]
pub extern "system" fn Java_teikengstudio_xmpro_nativebridge_XmproNative_isNativeReady(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    JNI_TRUE
}

#[allow(dead_code)]
const _KEEP_FALSE: jboolean = JNI_FALSE;
