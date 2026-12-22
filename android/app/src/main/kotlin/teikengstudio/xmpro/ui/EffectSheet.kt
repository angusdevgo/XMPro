package teikengstudio.xmpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import teikengstudio.xmpro.player.EffectPreset
import teikengstudio.xmpro.player.MAX_VOLUME_BOOST

enum class AudioSheetTab { Quality, Effect }

/**
 * Unified "音质 | 音效" bottom sheet opened from the full-screen player.
 *
 * Keeps quality switching, curated sound presets (7 core presets + Off),
 * effect intensity, and volume boost in one calm, scannable surface without
 * nested cards or scrolling walls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioControlSheet(
    initialTab: AudioSheetTab = AudioSheetTab.Quality,
    showQualityTab: Boolean = true,
    selectedQuality: String = "auto",
    playingQuality: String = "",
    availableQualities: List<String> = emptyList(),
    qualitySwitching: Boolean = false,
    preset: String,
    strength: Int,
    volumeBoost: Int = 0,
    onQuality: (String) -> Unit = {},
    onPreset: (String) -> Unit,
    onStrength: (Int) -> Unit,
    onVolumeBoost: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var activeTab by remember(initialTab, showQualityTab) {
        mutableStateOf(if (showQualityTab) initialTab else AudioSheetTab.Effect)
    }
    val currentPreset = EffectPreset.of(preset)
    val boost = volumeBoost.coerceIn(0, MAX_VOLUME_BOOST)
    val scheme = MaterialTheme.colorScheme

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        // Header: clean two-tab selector (音质 | 音效) or single title in Settings.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showQualityTab) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SheetTabLabel(
                        label = "音质",
                        selected = activeTab == AudioSheetTab.Quality,
                        onClick = { activeTab = AudioSheetTab.Quality },
                    )
                    SheetTabLabel(
                        label = "音效",
                        selected = activeTab == AudioSheetTab.Effect,
                        onClick = { activeTab = AudioSheetTab.Effect },
                    )
                }
            } else {
                Text(
                    "音效与声音增强",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
            if (activeTab == AudioSheetTab.Quality) {
                val resolved = when {
                    playingQuality == "本地文件" -> "离线播放"
                    playingQuality.isNotEmpty() -> formatQuality(playingQuality).ifEmpty { playingQuality }
                    else -> ""
                }
                if (resolved.isNotEmpty()) {
                    Text(
                        "当前 $resolved",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else if (currentPreset != EffectPreset.Off || boost > 0) {
                TextButton(
                    onClick = {
                        if (currentPreset != EffectPreset.Off) onPreset(EffectPreset.Off.id)
                        if (boost > 0) onVolumeBoost(0)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("全部关闭")
                }
            }
        }

        if (activeTab == AudioSheetTab.Quality && qualitySwitching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .height(2.dp)
                    .clip(CircleShape),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 10.dp),
        ) {
            if (activeTab == AudioSheetTab.Quality) {
                QualityTabBody(
                    selectedQuality = selectedQuality,
                    playingQuality = playingQuality,
                    availableQualities = availableQualities,
                    switching = qualitySwitching,
                    onSelect = { quality ->
                        onQuality(quality)
                    },
                )
            } else {
                EffectTabBody(
                    current = currentPreset,
                    strength = strength,
                    boost = boost,
                    onPreset = onPreset,
                    onStrength = onStrength,
                    onVolumeBoost = onVolumeBoost,
                )
            }
        }
    }
}

/** Backwards-compatible entry used by Settings -> 播放设置 -> 音效. */
@Composable
fun EffectSheet(
    preset: String,
    strength: Int,
    volumeBoost: Int = 0,
    onPreset: (String) -> Unit,
    onStrength: (Int) -> Unit,
    onVolumeBoost: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    AudioControlSheet(
        initialTab = AudioSheetTab.Effect,
        showQualityTab = false,
        preset = preset,
        strength = strength,
        volumeBoost = volumeBoost,
        onPreset = onPreset,
        onStrength = onStrength,
        onVolumeBoost = onVolumeBoost,
        onDismiss = onDismiss,
    )
}

@Composable
private fun SheetTabLabel(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun QualityTabBody(
    selectedQuality: String,
    playingQuality: String,
    availableQualities: List<String>,
    switching: Boolean,
    onSelect: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    if (playingQuality == "本地文件") {
        Text(
            "当前正在播放离线文件，切换音质将对在线播放和后续集数生效。",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
    }
    AUDIO_QUALITY_OPTIONS.forEachIndexed { index, option ->
        val selected = selectedQuality.equals(option.id, ignoreCase = true)
        val unavailable = availableQualities.isNotEmpty() &&
            option.id != "auto" &&
            option.id !in availableQualities
        val resolvedHere = selectedQuality.equals("auto", ignoreCase = true) &&
            playingQuality.equals(option.id, ignoreCase = true)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !switching) { onSelect(option.id) }
                .padding(horizontal = 20.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            selected -> scheme.primary
                            unavailable -> scheme.onSurface.copy(alpha = 0.55f)
                            else -> scheme.onSurface
                        },
                    )
                    Text(
                        text = option.spec,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (selected) scheme.primary.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                    )
                    if (resolvedHere) {
                        Text(
                            text = "· 正在使用",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    } else if (unavailable) {
                        Text(
                            text = "· 本集不可用",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                }
                Text(
                    text = option.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "已选中",
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (index < AUDIO_QUALITY_OPTIONS.lastIndex) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                thickness = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.35f),
            )
        }
    }
}

@Composable
private fun EffectTabBody(
    current: EffectPreset,
    strength: Int,
    boost: Int,
    onPreset: (String) -> Unit,
    onStrength: (Int) -> Unit,
    onVolumeBoost: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Compact 2-column × 4-row grid for Off + 7 curated presets: all visible without scrolling.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (pair in EffectPreset.entries.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (option in pair) {
                    val active = option == current
                    Surface(
                        onClick = { onPreset(option.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) {
                            scheme.primaryContainer
                        } else {
                            scheme.surfaceContainer
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) {
                                    scheme.onPrimaryContainer.copy(alpha = 0.80f)
                                } else {
                                    scheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    if (current != EffectPreset.Off) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "效果强度",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
            )
            Slider(
                value = strength / 100f,
                onValueChange = { onStrength((it * 100).roundToInt()) },
                steps = 0,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            )
            Text(
                "$strength%",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        thickness = 0.5.dp,
        color = scheme.outlineVariant.copy(alpha = 0.4f),
    )

    // Volume boost control: flat inside the sheet (no nested bordered card).
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                tint = if (boost > 0) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "声音增强",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                Text(
                    if (boost == 0) {
                        "系统最大音量下可再增强 $MAX_VOLUME_BOOST 档"
                    } else {
                        "已增强 +$boost 档 · 自动防破音"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            if (boost > 0) {
                TextButton(
                    onClick = { onVolumeBoost(0) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("归零")
                }
            }
            Text(
                if (boost > 0) "+$boost 档" else "关闭",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (boost > 0) scheme.primary else scheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "原声",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            Slider(
                value = boost.toFloat(),
                onValueChange = { onVolumeBoost(it.roundToInt().coerceIn(0, MAX_VOLUME_BOOST)) },
                valueRange = 0f..MAX_VOLUME_BOOST.toFloat(),
                steps = MAX_VOLUME_BOOST - 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
            )
            Text(
                "+$MAX_VOLUME_BOOST",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (boost == MAX_VOLUME_BOOST) scheme.primary else scheme.onSurfaceVariant,
                fontWeight = if (boost == MAX_VOLUME_BOOST) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
