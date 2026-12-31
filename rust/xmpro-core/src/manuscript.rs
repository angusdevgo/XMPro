use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::crypto;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CompactWord {
    pub w: String,
    pub s: i64,
    pub e: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CompactSegment {
    pub s: i64,
    pub e: i64,
    pub t: String,
    pub w: Vec<CompactWord>,
}

fn value_as_i64(v: Option<&Value>, default: i64) -> i64 {
    match v {
        Some(Value::Number(n)) => n
            .as_i64()
            .or_else(|| n.as_f64().map(|f| f as i64))
            .unwrap_or(default),
        Some(Value::String(s)) => s.trim().parse::<i64>().unwrap_or(default),
        _ => default,
    }
}

/// Parses raw timed AI manuscript JSON into compact normalized segments.
pub fn parse_timed_json(raw_json: &str) -> Result<Vec<CompactSegment>, String> {
    let parsed: Value =
        serde_json::from_str(raw_json.trim()).map_err(|_| "invalid manuscript json".to_string())?;
    let array = match &parsed {
        Value::Array(arr) => arr,
        Value::Object(map) => map
            .get("segments")
            .or_else(|| map.get("data"))
            .or_else(|| map.get("list"))
            .and_then(|v| v.as_array())
            .ok_or_else(|| "missing segments array".to_string())?,
        _ => return Err("unexpected manuscript root".to_string()),
    };

    let mut segments = Vec::with_capacity(array.len());
    for item in array {
        let obj = match item.as_object() {
            Some(o) => o,
            None => continue,
        };
        let start = value_as_i64(obj.get("start"), 0).max(0);
        let end = value_as_i64(obj.get("end"), start).max(start);

        let raw_words = obj
            .get("wordPieces")
            .or_else(|| obj.get("words"))
            .and_then(|v| v.as_array());
        let mut words = Vec::with_capacity(raw_words.map_or(0, |a| a.len()));
        if let Some(w_arr) = raw_words {
            for w_val in w_arr {
                let w_obj = match w_val.as_object() {
                    Some(o) => o,
                    None => continue,
                };
                let token = w_obj
                    .get("word")
                    .and_then(|v| v.as_str())
                    .unwrap_or_default();
                if token.is_empty() {
                    continue;
                }
                let ws = value_as_i64(w_obj.get("start"), start).max(0);
                let we = value_as_i64(w_obj.get("end"), ws).max(ws);
                words.push(CompactWord {
                    w: token.to_string(),
                    s: ws,
                    e: we,
                });
            }
        }

        let mut text = obj
            .get("text")
            .and_then(|v| v.as_str())
            .unwrap_or_default()
            .trim()
            .to_string();
        if text.is_empty() && !words.is_empty() {
            let mut joined = String::new();
            for w in &words {
                joined.push_str(&w.w);
            }
            text = joined.trim().to_string();
        }
        if text.is_empty() {
            continue;
        }
        segments.push(CompactSegment {
            s: start,
            e: end,
            t: text,
            w: words,
        });
    }

    if segments.is_empty() {
        return Err("empty manuscript".to_string());
    }
    Ok(segments)
}

/// Combined single-pass pipeline: HEX decode -> DES/ECB decrypt -> serde_json parse -> compact JSON.
pub fn decrypt_and_parse_compact(hex_cipher: &str) -> Result<String, String> {
    let raw_json = crypto::decrypt_manuscript_body(hex_cipher)?;
    let segments = parse_timed_json(&raw_json)?;
    serde_json::to_string(&segments).map_err(|_| "serialize failed".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_word_pieces_and_fallback_text() {
        let json = r#"[
            {"start": 1000, "end": 3500, "text": "你好世界", "wordPieces": [
                {"word": "你好", "start": 1000, "end": 2000},
                {"word": "世界", "start": 2000, "end": 3500}
            ]},
            {"start": 3600, "end": 4200, "wordPieces": [
                {"word": "继续", "start": 3600, "end": 4200}
            ]}
        ]"#;
        let segs = parse_timed_json(json).unwrap();
        assert_eq!(segs.len(), 2);
        assert_eq!(segs[0].t, "你好世界");
        assert_eq!(segs[0].w.len(), 2);
        assert_eq!(segs[1].t, "继续");
    }
}
