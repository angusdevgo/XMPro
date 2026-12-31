use std::collections::HashMap;

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct HistoryEntryDto {
    pub track_number: String,
    pub track_id: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub album_key: String,
    pub duration: f64,
    pub cover_url: Option<String>,
    pub position_seconds: f64,
    pub updated_at: i64,
}

impl HistoryEntryDto {
    fn key(&self) -> &str {
        if !self.album_key.is_empty() {
            &self.album_key
        } else {
            &self.track_id
        }
    }
}

/// High-speed native merge of cloud history and local playback positions.
/// Mirrors `HistoryMerger.merge` semantics: newest per album wins while preserving
/// richer cloud metadata (cover, album title, duration) when local snapshots omit them.
pub fn merge_history_json(cloud_json: &str, local_json: &str) -> Result<String, String> {
    let cloud: Vec<HistoryEntryDto> =
        serde_json::from_str(cloud_json).map_err(|_| "invalid cloud history json".to_string())?;
    let local: Vec<HistoryEntryDto> =
        serde_json::from_str(local_json).map_err(|_| "invalid local history json".to_string())?;

    let mut by_key: HashMap<String, HistoryEntryDto> = HashMap::with_capacity(cloud.len() + local.len());

    for record in cloud {
        let key = record.key().to_string();
        match by_key.get(&key) {
            Some(existing) if existing.updated_at >= record.updated_at => {}
            _ => {
                by_key.insert(key, record);
            }
        }
    }

    for mut local_rec in local {
        let key = local_rec.key().to_string();
        match by_key.get(&key) {
            None => {
                by_key.insert(key, local_rec);
            }
            Some(existing) if local_rec.updated_at > existing.updated_at => {
                if local_rec.title.is_empty() {
                    local_rec.title = existing.title.clone();
                }
                if local_rec.artist.is_empty() {
                    local_rec.artist = existing.artist.clone();
                }
                if local_rec.album.is_empty() {
                    local_rec.album = existing.album.clone();
                }
                if local_rec.album_key.is_empty() {
                    local_rec.album_key = existing.album_key.clone();
                }
                if local_rec.duration <= 0.0
                    && local_rec.track_id == existing.track_id
                    && existing.duration > 0.0
                {
                    local_rec.duration = existing.duration;
                }
                if local_rec
                    .cover_url
                    .as_deref()
                    .map_or(true, |s| s.is_empty())
                {
                    local_rec.cover_url = existing.cover_url.clone();
                }
                by_key.insert(key, local_rec);
            }
            _ => {}
        }
    }

    let mut merged: Vec<HistoryEntryDto> = by_key.into_values().collect();
    merged.sort_by(|a, b| b.updated_at.cmp(&a.updated_at));
    serde_json::to_string(&merged).map_err(|_| "serialize history failed".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn merges_local_newer_with_cloud_metadata() {
        let cloud = serde_json::to_string(&vec![HistoryEntryDto {
            track_number: "100".into(),
            track_id: "xmly:100".into(),
            title: "Ep 1".into(),
            artist: "Anchor".into(),
            album: "Book A".into(),
            album_key: "900".into(),
            duration: 600.0,
            cover_url: Some("https://img/a.jpg".into()),
            position_seconds: 12.0,
            updated_at: 1000,
        }])
        .unwrap();
        let local = serde_json::to_string(&vec![HistoryEntryDto {
            track_number: "100".into(),
            track_id: "xmly:100".into(),
            title: "Ep 1".into(),
            artist: "".into(),
            album: "".into(),
            album_key: "900".into(),
            duration: 0.0,
            cover_url: None,
            position_seconds: 45.0,
            updated_at: 2000,
        }])
        .unwrap();
        let res = merge_history_json(&cloud, &local).unwrap();
        let items: Vec<HistoryEntryDto> = serde_json::from_str(&res).unwrap();
        assert_eq!(items.len(), 1);
        assert_eq!(items[0].position_seconds, 45.0);
        assert_eq!(items[0].album, "Book A");
        assert_eq!(items[0].duration, 600.0);
        assert_eq!(items[0].cover_url.as_deref(), Some("https://img/a.jpg"));
    }
}
