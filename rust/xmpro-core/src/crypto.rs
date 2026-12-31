use aes::Aes128;
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use base64::Engine;
use cipher::generic_array::GenericArray;
use cipher::{BlockDecrypt, BlockEncrypt, KeyInit};
use des::Des;
use md5::{Digest as Md5Digest, Md5};
use sha2::Sha256;

pub const PLAY_KEY: [u8; 16] = [
    0xbf, 0x56, 0x79, 0x2c, 0x14, 0x5e, 0x70, 0x6d, 0x1d, 0xd2, 0x6c, 0x04, 0xfe, 0xba, 0x6a, 0x8c,
];
pub const DURATION_KEY: [u8; 16] = *b"jkq1hsksjxg4mf2y";
pub const MANUSCRIPT_URL_KEY: [u8; 16] = [
    0x57, 0x76, 0xf2, 0x1b, 0x9e, 0x99, 0x11, 0x38, 0x8a, 0xac, 0xfe, 0x44, 0x80, 0x68, 0xf1, 0x6a,
];
pub const MANUSCRIPT_TEXT_KEY: [u8; 8] = *b"xmly&asr";
const TICKET_MATERIAL: [u8; 29] = [
    0xb0, 0xb1, 0xa8, 0xac, 0x34, 0xe6, 0x6e, 0xfa, 0x95, 0xc7, 0xf4, 0x15, 0x7c, 0xf8, 0xb6, 0xba,
    0x33, 0xdf, 0xc2, 0x07, 0x5e, 0x41, 0xfb, 0x96, 0x4f, 0x2e, 0x12, 0xdc, 0xaa,
];
const ACTIVITY_MATERIAL: &str = "q35435432sadks2i3546p2ndkcaqiwurhqfebt4kn";

/// O(N) lookup-table hex decoder with zero intermediate String allocations.
#[inline]
fn hex_nibble(b: u8) -> Option<u8> {
    match b {
        b'0'..=b'9' => Some(b - b'0'),
        b'a'..=b'f' => Some(b - b'a' + 10),
        b'A'..=b'F' => Some(b - b'A' + 10),
        _ => None,
    }
}

pub fn decode_hex(input: &str) -> Result<Vec<u8>, String> {
    let bytes = input.as_bytes();
    if bytes.is_empty() || bytes.len() % 2 != 0 {
        return Err("invalid hex length".to_string());
    }
    let mut out = Vec::with_capacity(bytes.len() / 2);
    let mut i = 0;
    while i < bytes.len() {
        let hi = hex_nibble(bytes[i]).ok_or_else(|| "invalid hex char".to_string())?;
        let lo = hex_nibble(bytes[i + 1]).ok_or_else(|| "invalid hex char".to_string())?;
        out.push((hi << 4) | lo);
        i += 2;
    }
    Ok(out)
}

fn pkcs7_unpad(buf: &mut Vec<u8>, block_size: usize) -> Result<(), String> {
    if buf.is_empty() || buf.len() % block_size != 0 {
        return Err("invalid padded length".to_string());
    }
    let pad = *buf.last().unwrap() as usize;
    if pad == 0 || pad > block_size || pad > buf.len() {
        return Err("invalid pkcs7 pad".to_string());
    }
    let start = buf.len() - pad;
    if !buf[start..].iter().all(|&b| b as usize == pad) {
        return Err("corrupt pkcs7 pad".to_string());
    }
    buf.truncate(start);
    Ok(())
}

/// Encrypts UTF-8 JSON with AES-128-ECB/PKCS7 and wraps URL-safe unpadded Base64 at 76 chars.
pub fn aes_encrypt_envelope(json: &str, key: &[u8]) -> Result<String, String> {
    let raw = json.as_bytes();
    if raw.len() > 2 * 1024 * 1024 {
        return Err("协议数据过大".to_string());
    }
    let cipher = Aes128::new_from_slice(key).map_err(|_| "invalid aes key".to_string())?;
    let pad_len = 16 - (raw.len() % 16);
    let mut buf = Vec::with_capacity(raw.len() + pad_len);
    buf.extend_from_slice(raw);
    buf.resize(raw.len() + pad_len, pad_len as u8);

    for chunk in buf.chunks_exact_mut(16) {
        cipher.encrypt_block(GenericArray::from_mut_slice(chunk));
    }

    let encoded = URL_SAFE_NO_PAD.encode(&buf);
    let mut wrapped = String::with_capacity(encoded.len() + encoded.len() / 76 + 2);
    let bytes = encoded.as_bytes();
    let mut i = 0;
    while i < bytes.len() {
        let end = (i + 76).min(bytes.len());
        wrapped.push_str(&encoded[i..end]);
        wrapped.push('\n');
        i = end;
    }
    if wrapped.is_empty() {
        wrapped.push('\n');
    }
    Ok(wrapped)
}

/// Decrypts the newline-wrapped URL-safe/standard Base64 AES-128-ECB envelope.
pub fn aes_decrypt_envelope(value: &str, key: &[u8]) -> Result<String, String> {
    if value.len() > 4 * 1024 * 1024 {
        return Err("too long".to_string());
    }
    let mut normalized = Vec::with_capacity(value.len() + 3);
    let mut seen_eq = 0usize;
    for b in value.bytes() {
        if b == b'\r' || b == b'\n' {
            continue;
        }
        if b == b'=' {
            seen_eq += 1;
            if seen_eq > 2 {
                return Err("invalid padding".to_string());
            }
            normalized.push(b'=');
            continue;
        }
        if seen_eq > 0 {
            return Err("invalid alphabet".to_string());
        }
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'+' | b'/' => normalized.push(b),
            b'-' => normalized.push(b'+'),
            b'_' => normalized.push(b'/'),
            _ => return Err("invalid alphabet".to_string()),
        }
    }
    let rem = normalized.len() % 4;
    if rem != 0 {
        for _ in 0..(4 - rem) {
            normalized.push(b'=');
        }
    }
    let mut bytes = STANDARD
        .decode(&normalized)
        .map_err(|_| "base64 decode failed".to_string())?;
    if bytes.is_empty() || bytes.len() % 16 != 0 {
        return Err("invalid length".to_string());
    }
    let cipher = Aes128::new_from_slice(key).map_err(|_| "invalid aes key".to_string())?;
    for chunk in bytes.chunks_exact_mut(16) {
        cipher.decrypt_block(GenericArray::from_mut_slice(chunk));
    }
    pkcs7_unpad(&mut bytes, 16)?;
    String::from_utf8(bytes).map_err(|_| "invalid utf8".to_string())
}

pub fn decrypt_manuscript_url(encrypted: &str) -> Result<String, String> {
    let url = aes_decrypt_envelope(encrypted, &MANUSCRIPT_URL_KEY)?
        .trim()
        .to_string();
    if !url.starts_with("http://") && !url.starts_with("https://") {
        return Err("AI 文稿地址格式无效".to_string());
    }
    Ok(url)
}

/// Single-pass lookup-table HEX decode + in-place DES/ECB/PKCS5 decrypt for AI manuscript body.
pub fn decrypt_manuscript_body(hex_cipher: &str) -> Result<String, String> {
    let clean = hex_cipher.trim();
    if clean.is_empty() || clean.len() % 2 != 0 || clean.len() > 16 * 1024 * 1024 {
        return Err("invalid hex length".to_string());
    }
    let mut raw = decode_hex(clean)?;
    if raw.is_empty() || raw.len() % 8 != 0 {
        return Err("invalid block size".to_string());
    }
    let cipher = Des::new_from_slice(&MANUSCRIPT_TEXT_KEY).map_err(|_| "invalid des key")?;
    for chunk in raw.chunks_exact_mut(8) {
        cipher.decrypt_block(GenericArray::from_mut_slice(chunk));
    }
    pkcs7_unpad(&mut raw, 8)?;
    String::from_utf8(raw).map_err(|_| "invalid utf8".to_string())
}

/// Activity API MD5 signature over sorted `k=v&` + ACTIVITY_MATERIAL, ASCII-lowercased.
pub fn activity_signature(pairs: &[(String, String)]) -> String {
    let mut sorted: Vec<(&str, &str)> = pairs
        .iter()
        .map(|(k, v)| (k.as_str(), v.as_str()))
        .collect();
    sorted.sort_by(|a, b| a.0.cmp(b.0));

    let mut canonical = Vec::with_capacity(256);
    for (k, v) in sorted {
        canonical.extend_from_slice(k.as_bytes());
        canonical.push(b'=');
        canonical.extend_from_slice(v.as_bytes());
        canonical.push(b'&');
    }
    canonical.extend_from_slice(ACTIVITY_MATERIAL.as_bytes());
    for b in &mut canonical {
        if (b'A'..=b'Z').contains(b) {
            *b += 32;
        }
    }
    let digest = Md5::digest(&canonical);
    let mut hex = String::with_capacity(32);
    const HEX: &[u8; 16] = b"0123456789abcdef";
    for byte in digest {
        hex.push(HEX[(byte >> 4) as usize] as char);
        hex.push(HEX[(byte & 0x0F) as usize] as char);
    }
    hex
}

/// Builds the authenticated `TAC` ticket used by track resolution endpoints.
pub fn fresh_ticket(
    uid: &str,
    device_id: &str,
    attributes: Option<&str>,
    now_seconds: i64,
) -> Result<String, String> {
    let mut id_input = String::with_capacity(uid.len() + 1 + device_id.len());
    id_input.push_str(uid);
    id_input.push('|');
    id_input.push_str(device_id);
    let identity = Md5::digest(id_input.as_bytes());

    let mut uuid = [0u8; 16];
    getrandom::getrandom(&mut uuid).map_err(|_| "csprng failed".to_string())?;
    uuid[6] = (uuid[6] & 0x0F) | 0x40;
    uuid[8] = (uuid[8] & 0x3F) | 0x80;

    let mut payload = [0u8; 36];
    payload[0] = ((now_seconds >> 24) & 0xFF) as u8;
    payload[1] = ((now_seconds >> 16) & 0xFF) as u8;
    payload[2] = ((now_seconds >> 8) & 0xFF) as u8;
    payload[3] = (now_seconds & 0xFF) as u8;
    payload[4..20].copy_from_slice(&identity);
    for i in 0..16 {
        payload[20 + i] = uuid[i] ^ identity[i];
    }

    let default_attr;
    let attr = match attributes {
        Some(a) if !a.is_empty() => a,
        _ => {
            default_attr = format!("b=lite&s=lite_track_play_url&&u={uid}");
            &default_attr
        }
    };
    let suffix = format!("com.ximalaya.ting.lite!1.3.24!3.4.10.3!{attr}");

    let mut hasher = Sha256::new();
    hasher.update(&payload);
    hasher.update(b"TAC");
    hasher.update(&TICKET_MATERIAL);
    hasher.update(suffix.as_bytes());
    let digest = hasher.finalize();

    let mut body = Vec::with_capacity(36 + 32 + suffix.len());
    body.extend_from_slice(&payload);
    body.extend_from_slice(&digest);
    body.extend_from_slice(suffix.as_bytes());

    let mut out = String::with_capacity(3 + body.len() * 4 / 3 + 4);
    out.push_str("TAC");
    URL_SAFE_NO_PAD.encode_string(&body, &mut out);
    Ok(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn aes_envelope_round_trip() {
        let plain = r#"{"trackId":123456,"quality":"m4a_128","msg":"你好世界"}"#;
        let enc = aes_encrypt_envelope(plain, &PLAY_KEY).unwrap();
        assert!(enc.ends_with('\n'));
        let dec = aes_decrypt_envelope(&enc, &PLAY_KEY).unwrap();
        assert_eq!(dec, plain);
    }

    #[test]
    fn des_manuscript_round_trip() {
        let plain = br#"[{"start":0,"end":1200,"text":"hello"}]"#;
        let cipher = Des::new_from_slice(&MANUSCRIPT_TEXT_KEY).unwrap();
        let pad = 8 - (plain.len() % 8);
        let mut buf = plain.to_vec();
        buf.resize(plain.len() + pad, pad as u8);
        for c in buf.chunks_exact_mut(8) {
            cipher.encrypt_block(GenericArray::from_mut_slice(c));
        }
        let hex: String = buf.iter().map(|b| format!("{b:02x}")).collect();
        let dec = decrypt_manuscript_body(&hex).unwrap();
        assert_eq!(dec, std::str::from_utf8(plain).unwrap());
    }

    #[test]
    fn ticket_format_valid() {
        let t = fresh_ticket("10001", "dev-abc", None, 1_700_000_000).unwrap();
        assert!(t.starts_with("TAC"));
        let decoded = URL_SAFE_NO_PAD.decode(&t[3..]).unwrap();
        assert!(decoded.len() > 68);
        assert_eq!(
            &decoded[0..4],
            &[
                ((1_700_000_000i64 >> 24) & 0xFF) as u8,
                ((1_700_000_000i64 >> 16) & 0xFF) as u8,
                ((1_700_000_000i64 >> 8) & 0xFF) as u8,
                (1_700_000_000i64 & 0xFF) as u8,
            ]
        );
    }
}
