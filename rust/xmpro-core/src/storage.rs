use std::fs::{self, File};
use std::io::Write;
use std::path::Path;

use serde_json::Value;

pub const MAX_STATE_BYTES: usize = 64 * 1024 * 1024;

const SECRET_KEYS: &[&str] = &[
    "token",
    "device_id",
    "deviceId",
    "cookie",
    "cookie2",
    "x-tk",
    "headers",
    "password",
    "verificationCode",
];

fn inspect_secrets(node: &Value) -> Result<(), (String, String)> {
    match node {
        Value::Object(map) => {
            for (k, v) in map {
                if SECRET_KEYS.contains(&k.as_str()) {
                    return Err((
                        "secret_in_state".to_string(),
                        "登录秘密不能写入资料文件".to_string(),
                    ));
                }
                inspect_secrets(v)?;
            }
        }
        Value::Array(arr) => {
            for item in arr {
                inspect_secrets(item)?;
            }
        }
        Value::Number(n) => {
            if let Some(f) = n.as_f64() {
                if !f.is_finite() {
                    return Err(("corrupt".to_string(), "资料包含无效数字".to_string()));
                }
            }
        }
        _ => {}
    }
    Ok(())
}

/// Validates schema v1 structure and recursively rejects secret keys in native Rust.
pub fn validate_state_json(json: &str) -> Result<(), (String, String)> {
    if json.len() > MAX_STATE_BYTES {
        return Err((
            "too_large".to_string(),
            "资料超过大小限制，未保存更改".to_string(),
        ));
    }
    let value: Value = serde_json::from_str(json).map_err(|_| {
        (
            "corrupt".to_string(),
            "资料格式无效，未保存更改".to_string(),
        )
    })?;
    let obj = value.as_object().ok_or_else(|| {
        (
            "corrupt".to_string(),
            "资料格式无效，未保存更改".to_string(),
        )
    })?;

    let schema_ok = obj
        .get("schemaVersion")
        .and_then(|v| v.as_i64())
        .map_or(false, |v| v == 1);
    let active_ok = match obj.get("activeAccountId") {
        None | Some(Value::Null) | Some(Value::String(_)) => true,
        _ => false,
    };
    let primary_ok = match obj.get("primaryAccountId") {
        None | Some(Value::Null) | Some(Value::String(_)) => true,
        _ => false,
    };
    let history_ok = obj
        .get("history")
        .map_or(true, |v| v.is_object());
    let progress_ok = obj
        .get("officialProgress")
        .map_or(true, |v| v.is_object());

    let valid = schema_ok
        && obj.get("settings").map_or(false, |v| v.is_object())
        && obj.get("accounts").map_or(false, |v| v.is_object())
        && obj.get("downloads").map_or(false, |v| v.is_array())
        && obj.get("library").map_or(false, |v| v.is_object())
        && obj.get("queue").map_or(false, |v| v.is_object())
        && history_ok
        && progress_ok
        && active_ok
        && primary_ok;

    if !valid {
        return Err((
            "corrupt".to_string(),
            "资料格式无效，未保存更改".to_string(),
        ));
    }

    inspect_secrets(&value)
}

/// Validates and atomically writes `state.json` via synced temp file + `.bak` snapshot.
pub fn atomic_write_state(directory: &str, json: &str) -> Result<(), (String, String)> {
    validate_state_json(json)?;
    let dir = Path::new(directory);
    let state_file = dir.join("state.json");
    let backup_file = dir.join("state.json.bak");

    let mut rand_bytes = [0u8; 8];
    let _ = getrandom::getrandom(&mut rand_bytes);
    let suffix: String = rand_bytes.iter().map(|b| format!("{b:02x}")).collect();
    let tmp_file = dir.join(format!("state.{suffix}.tmp"));

    let write_res = (|| -> std::io::Result<()> {
        let mut f = File::create(&tmp_file)?;
        f.write_all(json.as_bytes())?;
        f.flush()?;
        f.sync_all()?;
        drop(f);
        if state_file.is_file() {
            let _ = fs::copy(&state_file, &backup_file);
        }
        fs::rename(&tmp_file, &state_file)?;
        Ok(())
    })();

    if write_res.is_err() {
        let _ = fs::remove_file(&tmp_file);
        return Err((
            "write_failed".to_string(),
            "资料保存失败，原有资料未被替换".to_string(),
        ));
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn valid_state() -> &'static str {
        r#"{"schemaVersion":1,"activeAccountId":null,"primaryAccountId":null,"settings":{},"accounts":{},"downloads":[],"library":{},"officialProgress":{},"queue":{}}"#
    }

    #[test]
    fn accepts_valid_state_and_rejects_secrets() {
        assert!(validate_state_json(valid_state()).is_ok());
        let with_secret = r#"{"schemaVersion":1,"activeAccountId":null,"primaryAccountId":null,"settings":{"token":"abc"},"accounts":{},"downloads":[],"library":{},"queue":{}}"#;
        let err = validate_state_json(with_secret).unwrap_err();
        assert_eq!(err.0, "secret_in_state");
    }

    #[test]
    fn atomic_write_creates_backup() {
        let dir = std::env::temp_dir().join("xmpro_rust_storage_test");
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        let d = dir.to_str().unwrap();
        atomic_write_state(d, valid_state()).unwrap();
        assert!(dir.join("state.json").is_file());
        atomic_write_state(d, valid_state()).unwrap();
        assert!(dir.join("state.json.bak").is_file());
        let _ = fs::remove_dir_all(&dir);
    }
}
