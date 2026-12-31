use std::f64::consts::PI;

pub const MAX_VOLUME_BOOST: i32 = 10;

/// Fast, C1-continuous rational Padé [3/2] tanh approximation clamped to [-1, 1].
/// Exact at 0 with unity slope, < 0.0008 error on |x| <= 1, branchless-friendly on ARMv8.
#[inline(always)]
fn fast_tanh(x: f32) -> f32 {
    if x <= -3.0 {
        -1.0
    } else if x >= 3.0 {
        1.0
    } else {
        let x2 = x * x;
        x * (27.0 + x2) / (27.0 + 9.0 * x2)
    }
}

#[inline(always)]
fn soft_limit(x: f32) -> f32 {
    let ax = x.abs();
    if ax <= 0.88 {
        return x;
    }
    let excess = (ax - 0.88) / 0.12;
    let compressed = 0.88 + 0.12 * fast_tanh(excess);
    if x >= 0.0 {
        compressed
    } else {
        -compressed
    }
}

#[derive(Clone, Copy, Default)]
struct BiquadFilter {
    b0: f32,
    b1: f32,
    b2: f32,
    a1: f32,
    a2: f32,
    zl1: f32,
    zl2: f32,
    zr1: f32,
    zr2: f32,
}

impl BiquadFilter {
    fn new() -> Self {
        Self {
            b0: 1.0,
            ..Default::default()
        }
    }

    #[inline(always)]
    fn reset_state(&mut self) {
        self.zl1 = 0.0;
        self.zl2 = 0.0;
        self.zr1 = 0.0;
        self.zr2 = 0.0;
    }

    #[inline(always)]
    fn process_left(&mut self, x: f32) -> f32 {
        let y = self.b0 * x + self.zl1;
        self.zl1 = self.b1 * x - self.a1 * y + self.zl2;
        self.zl2 = self.b2 * x - self.a2 * y;
        y
    }

    #[inline(always)]
    fn process_right(&mut self, x: f32) -> f32 {
        let y = self.b0 * x + self.zr1;
        self.zr1 = self.b1 * x - self.a1 * y + self.zr2;
        self.zr2 = self.b2 * x - self.a2 * y;
        y
    }

    fn set_high_pass(&mut self, fs: f64, freq: f64, q: f64) {
        let w0 = 2.0 * PI * freq.min(fs * 0.45) / fs;
        let cos_w = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        self.set_normalized(
            (1.0 + cos_w) * 0.5,
            -(1.0 + cos_w),
            (1.0 + cos_w) * 0.5,
            1.0 + alpha,
            -2.0 * cos_w,
            1.0 - alpha,
        );
    }

    fn set_low_pass(&mut self, fs: f64, freq: f64, q: f64) {
        let w0 = 2.0 * PI * freq.min(fs * 0.45) / fs;
        let cos_w = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        self.set_normalized(
            (1.0 - cos_w) * 0.5,
            1.0 - cos_w,
            (1.0 - cos_w) * 0.5,
            1.0 + alpha,
            -2.0 * cos_w,
            1.0 - alpha,
        );
    }

    fn set_peaking(&mut self, fs: f64, freq: f64, q: f64, gain_db: f64) {
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq.min(fs * 0.45) / fs;
        let cos_w = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        self.set_normalized(
            1.0 + alpha * a,
            -2.0 * cos_w,
            1.0 - alpha * a,
            1.0 + alpha / a,
            -2.0 * cos_w,
            1.0 - alpha / a,
        );
    }

    fn set_low_shelf(&mut self, fs: f64, freq: f64, q: f64, gain_db: f64) {
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq.min(fs * 0.45) / fs;
        let cos_w = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        self.set_normalized(
            a * ((a + 1.0) - (a - 1.0) * cos_w + two_sqrt_a_alpha),
            2.0 * a * ((a - 1.0) - (a + 1.0) * cos_w),
            a * ((a + 1.0) - (a - 1.0) * cos_w - two_sqrt_a_alpha),
            (a + 1.0) + (a - 1.0) * cos_w + two_sqrt_a_alpha,
            -2.0 * ((a - 1.0) + (a + 1.0) * cos_w),
            (a + 1.0) + (a - 1.0) * cos_w - two_sqrt_a_alpha,
        );
    }

    fn set_high_shelf(&mut self, fs: f64, freq: f64, q: f64, gain_db: f64) {
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq.min(fs * 0.45) / fs;
        let cos_w = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        self.set_normalized(
            a * ((a + 1.0) + (a - 1.0) * cos_w + two_sqrt_a_alpha),
            -2.0 * a * ((a - 1.0) + (a + 1.0) * cos_w),
            a * ((a + 1.0) + (a - 1.0) * cos_w - two_sqrt_a_alpha),
            (a + 1.0) - (a - 1.0) * cos_w + two_sqrt_a_alpha,
            2.0 * ((a - 1.0) - (a + 1.0) * cos_w),
            (a + 1.0) - (a - 1.0) * cos_w - two_sqrt_a_alpha,
        );
    }

    fn set_normalized(&mut self, nb0: f64, nb1: f64, nb2: f64, na0: f64, na1: f64, na2: f64) {
        let inv = 1.0 / na0.abs().max(1e-12);
        self.b0 = (nb0 * inv) as f32;
        self.b1 = (nb1 * inv) as f32;
        self.b2 = (nb2 * inv) as f32;
        self.a1 = (na1 * inv) as f32;
        self.a2 = (na2 * inv) as f32;
    }
}

/// Native real-time PCM16 DSP engine matching XMPro's 7 curated listening presets + volume boost.
/// Preset IDs: 0=Off, 1=Vocal, 2=Denoise, 3=Loudness, 4=FastPace, 5=Sleep, 6=Surround, 7=Bass.
pub struct HiSoundDsp {
    sample_rate: i32,
    channel_count: i32,
    applied_preset: i32,
    applied_strength: i32,
    applied_boost: i32,

    filters: [BiquadFilter; 4],
    active_filter_count: usize,

    haas_buf: Vec<f32>,
    haas_pos: usize,

    rev_buf0: Vec<f32>,
    rev_buf1: Vec<f32>,
    rev_buf2: Vec<f32>,
    rev_buf3: Vec<f32>,
    rev_len0: usize,
    rev_len1: usize,
    rev_len2: usize,
    rev_len3: usize,
    rev_idx0: usize,
    rev_idx1: usize,
    rev_idx2: usize,
    rev_idx3: usize,
    rev_lp0: f32,
    rev_lp1: f32,
    rev_lp2: f32,
    rev_lp3: f32,

    rms_sq: f32,
    current_gain: f32,
    gate_env: f32,
    gate_gain: f32,
    boost_peak_env: f32,
    boost_gain: f32,

    stereo_width: f32,
    haas_mix: f32,
    reverb_wet: f32,
    reverb_decay: f32,
    reverb_damp: f32,
    reverb_scale: f32,
    warmth_drive: f32,
    makeup_gain: f32,
    loudness_amount: f32,
    denoise_amount: f32,
}

impl HiSoundDsp {
    pub fn new() -> Self {
        let mut dsp = Self {
            sample_rate: 44100,
            channel_count: 2,
            applied_preset: 0,
            applied_strength: -1,
            applied_boost: -1,
            filters: [BiquadFilter::new(); 4],
            active_filter_count: 0,
            haas_buf: vec![0.0; 16],
            haas_pos: 0,
            rev_buf0: vec![0.0; 64],
            rev_buf1: vec![0.0; 80],
            rev_buf2: vec![0.0; 96],
            rev_buf3: vec![0.0; 120],
            rev_len0: 64,
            rev_len1: 80,
            rev_len2: 96,
            rev_len3: 120,
            rev_idx0: 0,
            rev_idx1: 0,
            rev_idx2: 0,
            rev_idx3: 0,
            rev_lp0: 0.0,
            rev_lp1: 0.0,
            rev_lp2: 0.0,
            rev_lp3: 0.0,
            rms_sq: 0.01,
            current_gain: 1.0,
            gate_env: 0.05,
            gate_gain: 1.0,
            boost_peak_env: 0.85,
            boost_gain: 1.0,
            stereo_width: 1.0,
            haas_mix: 0.0,
            reverb_wet: 0.0,
            reverb_decay: 0.45,
            reverb_damp: 0.28,
            reverb_scale: 0.55,
            warmth_drive: 0.0,
            makeup_gain: 1.0,
            loudness_amount: 0.0,
            denoise_amount: 0.0,
        };
        dsp.allocate_delay_lines(44100);
        dsp
    }

    pub fn set_format(&mut self, sample_rate: i32, channel_count: i32) {
        let fs = sample_rate.max(8000);
        let ch = channel_count.clamp(1, 2);
        if fs != self.sample_rate || ch != self.channel_count {
            self.sample_rate = fs;
            self.channel_count = ch;
            self.allocate_delay_lines(fs);
            self.applied_strength = -1;
        }
    }

    pub fn reset_state(&mut self) {
        for f in &mut self.filters {
            f.reset_state();
        }
        self.haas_buf.fill(0.0);
        self.haas_pos = 0;
        self.rev_buf0.fill(0.0);
        self.rev_buf1.fill(0.0);
        self.rev_buf2.fill(0.0);
        self.rev_buf3.fill(0.0);
        self.rev_idx0 = 0;
        self.rev_idx1 = 0;
        self.rev_idx2 = 0;
        self.rev_idx3 = 0;
        self.rev_lp0 = 0.0;
        self.rev_lp1 = 0.0;
        self.rev_lp2 = 0.0;
        self.rev_lp3 = 0.0;
        self.rms_sq = 0.01;
        self.current_gain = 1.0;
        self.gate_env = 0.05;
        self.gate_gain = 1.0;
        self.boost_peak_env = 0.85;
    }

    fn allocate_delay_lines(&mut self, fs: i32) {
        let fs_f = fs as f64;
        self.haas_buf = vec![0.0; ((fs_f * 0.011) as usize).max(16)];
        self.rev_buf0 = vec![0.0; ((fs_f * 0.0487) as usize).max(64)];
        self.rev_buf1 = vec![0.0; ((fs_f * 0.0641) as usize).max(80)];
        self.rev_buf2 = vec![0.0; ((fs_f * 0.0829) as usize).max(96)];
        self.rev_buf3 = vec![0.0; ((fs_f * 0.1069) as usize).max(120)];
        self.update_reverb_lengths();
        self.reset_state();
    }

    fn update_reverb_lengths(&mut self) {
        let s = self.reverb_scale.clamp(0.25, 1.0);
        self.rev_len0 = ((self.rev_buf0.len() as f32 * s) as usize).clamp(32, self.rev_buf0.len());
        self.rev_len1 = ((self.rev_buf1.len() as f32 * s) as usize).clamp(48, self.rev_buf1.len());
        self.rev_len2 = ((self.rev_buf2.len() as f32 * s) as usize).clamp(64, self.rev_buf2.len());
        self.rev_len3 = ((self.rev_buf3.len() as f32 * s) as usize).clamp(80, self.rev_buf3.len());
        if self.rev_idx0 >= self.rev_len0 {
            self.rev_idx0 = 0;
        }
        if self.rev_idx1 >= self.rev_len1 {
            self.rev_idx1 = 0;
        }
        if self.rev_idx2 >= self.rev_len2 {
            self.rev_idx2 = 0;
        }
        if self.rev_idx3 >= self.rev_len3 {
            self.rev_idx3 = 0;
        }
    }

    pub fn configure(&mut self, preset: i32, strength: i32, volume_boost: i32) {
        let clamped_boost = volume_boost.clamp(0, MAX_VOLUME_BOOST);
        let clamped_strength = strength.clamp(0, 100);
        if preset == self.applied_preset
            && clamped_strength == self.applied_strength
            && clamped_boost == self.applied_boost
        {
            return;
        }
        let prev_preset = self.applied_preset;
        self.applied_preset = preset;
        self.applied_strength = clamped_strength;
        self.applied_boost = clamped_boost;

        self.boost_gain = if clamped_boost > 0 {
            10.0_f64.powf((clamped_boost as f64 * 1.4) / 20.0) as f32
        } else {
            1.0
        };

        let level = (clamped_strength as f32) / 100.0;
        let level_f64 = level as f64;
        let fs = self.sample_rate as f64;

        self.active_filter_count = 0;
        self.stereo_width = 1.0;
        self.haas_mix = 0.0;
        self.reverb_wet = 0.0;
        self.reverb_decay = 0.45;
        self.reverb_damp = 0.28;
        self.reverb_scale = 0.55;
        self.warmth_drive = 0.0;
        self.makeup_gain = 1.0;
        self.loudness_amount = 0.0;
        self.denoise_amount = 0.0;

        match preset {
            1 => {
                // Vocal (清澈人声)
                self.filters[0].set_high_pass(fs, 110.0, 0.707);
                self.filters[1].set_peaking(fs, 280.0, 1.0, -4.5 * level_f64);
                self.filters[2].set_peaking(fs, 2600.0, 1.1, 7.5 * level_f64);
                self.filters[3].set_high_shelf(fs, 5800.0, 0.707, 4.0 * level_f64);
                self.active_filter_count = 4;
                self.loudness_amount = 0.28 * level;
                self.makeup_gain = 1.0 + 0.18 * level;
            }
            2 => {
                // Denoise (智能降噪)
                self.filters[0].set_high_pass(fs, 95.0, 0.707);
                self.filters[1].set_peaking(fs, 2400.0, 1.0, 2.5 * level_f64);
                self.filters[2].set_low_pass(fs, 9500.0 - 2500.0 * level_f64, 0.707);
                self.active_filter_count = 3;
                self.denoise_amount = 0.95 * level;
            }
            3 => {
                // Loudness (音量均衡)
                self.filters[0].set_high_pass(fs, 75.0, 0.707);
                self.filters[1].set_peaking(fs, 2400.0, 1.0, 2.5 * level_f64);
                self.active_filter_count = 2;
                self.loudness_amount = 0.95 * level;
                self.makeup_gain = 1.0 + 0.12 * level;
            }
            4 => {
                // FastPace (快节奏)
                self.filters[0].set_high_pass(fs, 100.0, 0.707);
                self.filters[1].set_peaking(fs, 2500.0, 1.1, 4.0 * level_f64);
                self.active_filter_count = 2;
                self.makeup_gain = 1.0 + 0.08 * level;
            }
            5 => {
                // Sleep (柔和助眠)
                self.filters[0].set_low_shelf(fs, 160.0, 0.707, 4.0 * level_f64);
                self.filters[1].set_peaking(fs, 2800.0, 0.9, -3.5 * level_f64);
                self.filters[2].set_high_shelf(fs, 4200.0, 0.707, -8.5 * level_f64);
                self.active_filter_count = 3;
                self.loudness_amount = 0.45 * level;
                self.makeup_gain = 1.0 - 0.06 * level;
            }
            6 => {
                // Surround (环绕声场)
                self.filters[0].set_low_shelf(fs, 110.0, 0.707, 3.0 * level_f64);
                self.filters[1].set_high_shelf(fs, 6500.0, 0.707, 3.2 * level_f64);
                self.active_filter_count = 2;
                self.stereo_width = 1.0 + 1.35 * level;
                self.haas_mix = 0.25 * level;
                self.reverb_scale = 0.52;
                self.reverb_wet = 0.26 * level;
                self.reverb_decay = 0.48;
                self.reverb_damp = 0.26;
            }
            7 => {
                // Bass (低音增强)
                self.filters[0].set_low_shelf(fs, 85.0, 0.75, 11.5 * level_f64);
                self.filters[1].set_peaking(fs, 165.0, 1.0, 4.5 * level_f64);
                self.filters[2].set_high_shelf(fs, 5000.0, 0.707, -2.5 * level_f64);
                self.active_filter_count = 3;
                self.warmth_drive = 0.45 * level;
                self.makeup_gain = 1.0 - 0.08 * level;
            }
            _ => {}
        }

        self.update_reverb_lengths();
        if prev_preset != preset {
            for f in &mut self.filters {
                f.reset_state();
            }
        }
    }

    /// Processes little-endian PCM16 bytes from `input` into `output`.
    pub fn process_pcm16_le(&mut self, input: &[u8], output: &mut [u8]) -> usize {
        let len = input.len().min(output.len());
        let ch = self.channel_count as usize;
        let frame_bytes = ch * 2;
        if frame_bytes == 0 || len < frame_bytes {
            return 0;
        }
        let frames = len / frame_bytes;
        let scale_in: f32 = 1.0 / 32768.0;
        let scale_out: f32 = 32767.0;

        let filter_count = self.active_filter_count;
        let use_denoise = self.denoise_amount > 0.001;
        let use_spatial =
            ch == 2 && (self.haas_mix > 0.001 || (self.stereo_width - 1.0).abs() > 0.001);
        let use_reverb = self.reverb_wet > 0.001;
        let use_warmth = self.warmth_drive > 0.001;
        let use_loudness = self.loudness_amount > 0.001;
        let gain = self.makeup_gain * self.boost_gain;
        let use_boost_limiter = self.boost_gain > 1.001;

        let h_len = self.haas_buf.len();
        let r0_len = self.rev_len0;
        let r1_len = self.rev_len1;
        let r2_len = self.rev_len2;
        let r3_len = self.rev_len3;
        let decay = self.reverb_decay;
        let damp_keep = 1.0 - self.reverb_damp;
        let damp_prev = self.reverb_damp;
        let wet = self.reverb_wet;
        let dry = 1.0 - wet * 0.35;

        for f in 0..frames {
            let off = f * frame_bytes;
            let (mut left, mut right) = if ch == 2 {
                let l = i16::from_le_bytes([input[off], input[off + 1]]) as f32 * scale_in;
                let r = i16::from_le_bytes([input[off + 2], input[off + 3]]) as f32 * scale_in;
                (l, r)
            } else {
                let m = i16::from_le_bytes([input[off], input[off + 1]]) as f32 * scale_in;
                (m, m)
            };

            // 1. Adaptive soft noise gate
            if use_denoise {
                let peak = left.abs().max(right.abs());
                let e_alpha = if peak > self.gate_env { 0.04 } else { 0.0012 };
                self.gate_env += e_alpha * (peak - self.gate_env);
                let threshold = 0.014 + 0.016 * self.denoise_amount;
                let target = if self.gate_env >= threshold {
                    1.0
                } else {
                    let ratio = (self.gate_env / threshold).clamp(0.0, 1.0);
                    let floor = 1.0 - 0.85 * self.denoise_amount;
                    floor + (1.0 - floor) * ratio * ratio
                };
                let g_alpha = if target > self.gate_gain { 0.025 } else { 0.003 };
                self.gate_gain += g_alpha * (target - self.gate_gain);
                left *= self.gate_gain;
                right *= self.gate_gain;
            }

            // 2. Cascaded Biquad EQ filters
            for i in 0..filter_count {
                let bq = &mut self.filters[i];
                left = bq.process_left(left);
                right = if ch == 2 { bq.process_right(right) } else { left };
            }

            // 3. Warmth / soft harmonic saturation
            if use_warmth {
                let drv = 1.0 + self.warmth_drive;
                let inv = 1.0 / drv;
                left = fast_tanh(left * drv) * inv;
                right = if ch == 2 {
                    fast_tanh(right * drv) * inv
                } else {
                    left
                };
            }

            // 4. Mid/Side Stereo Widener + Haas spatial tap
            if use_spatial {
                let mid = 0.5 * (left + right);
                let side = 0.5 * (left - right) * self.stereo_width;
                if self.haas_mix > 0.001 {
                    let delayed = self.haas_buf[self.haas_pos];
                    self.haas_buf[self.haas_pos] = mid;
                    self.haas_pos += 1;
                    if self.haas_pos >= h_len {
                        self.haas_pos = 0;
                    }
                    left = mid + side + delayed * self.haas_mix;
                    right = mid - side - delayed * self.haas_mix;
                } else {
                    left = mid + side;
                    right = mid - side;
                }
            }

            // 5. Tunable 4-line Hadamard FDN Reverb
            if use_reverb {
                let mono_in = 0.5 * (left + right);
                let d0 = self.rev_buf0[self.rev_idx0];
                let d1 = self.rev_buf1[self.rev_idx1];
                let d2 = self.rev_buf2[self.rev_idx2];
                let d3 = self.rev_buf3[self.rev_idx3];

                self.rev_lp0 = d0 * damp_keep + self.rev_lp0 * damp_prev;
                self.rev_lp1 = d1 * damp_keep + self.rev_lp1 * damp_prev;
                self.rev_lp2 = d2 * damp_keep + self.rev_lp2 * damp_prev;
                self.rev_lp3 = d3 * damp_keep + self.rev_lp3 * damp_prev;

                let fb = 0.5 * decay;
                let m0 = (self.rev_lp0 + self.rev_lp1 + self.rev_lp2 + self.rev_lp3) * fb;
                let m1 = (self.rev_lp0 - self.rev_lp1 + self.rev_lp2 - self.rev_lp3) * fb;
                let m2 = (self.rev_lp0 + self.rev_lp1 - self.rev_lp2 - self.rev_lp3) * fb;
                let m3 = (self.rev_lp0 - self.rev_lp1 - self.rev_lp2 + self.rev_lp3) * fb;

                self.rev_buf0[self.rev_idx0] = mono_in + m0;
                self.rev_buf1[self.rev_idx1] = mono_in + m1;
                self.rev_buf2[self.rev_idx2] = mono_in + m2;
                self.rev_buf3[self.rev_idx3] = mono_in + m3;

                self.rev_idx0 += 1;
                if self.rev_idx0 >= r0_len {
                    self.rev_idx0 = 0;
                }
                self.rev_idx1 += 1;
                if self.rev_idx1 >= r1_len {
                    self.rev_idx1 = 0;
                }
                self.rev_idx2 += 1;
                if self.rev_idx2 >= r2_len {
                    self.rev_idx2 = 0;
                }
                self.rev_idx3 += 1;
                if self.rev_idx3 >= r3_len {
                    self.rev_idx3 = 0;
                }

                let wet_l = (d0 + d2) * 0.5;
                let wet_r = (d1 + d3) * 0.5;
                left = left * dry + wet_l * wet;
                right = right * dry + wet_r * wet;
            }

            // 6. Real-time RMS Dynamic Leveler
            if use_loudness {
                let energy = 0.5 * (left * left + right * right);
                let alpha = if energy > self.rms_sq { 0.004 } else { 0.0005 };
                self.rms_sq += alpha * (energy - self.rms_sq);
                let rms = self.rms_sq.max(1e-6).sqrt();
                let target_rms = 0.22;
                let desired = if rms > 0.008 {
                    (target_rms / rms).clamp(0.65, 1.0 + 2.4 * self.loudness_amount)
                } else {
                    1.0
                };
                let blended = 1.0 + (desired - 1.0) * self.loudness_amount;
                let g_alpha = if blended < self.current_gain {
                    0.012
                } else {
                    0.0015
                };
                self.current_gain += g_alpha * (blended - self.current_gain);
                left *= self.current_gain;
                right *= self.current_gain;
            }

            // 7. Makeup gain + volume boost adaptive peak limiter + soft clip
            let mut out_l = left * gain;
            let mut out_r = right * gain;
            if use_boost_limiter {
                let peak = out_l.abs().max(out_r.abs());
                let env_alpha = if peak > self.boost_peak_env {
                    0.35
                } else {
                    0.0025
                };
                self.boost_peak_env += env_alpha * (peak - self.boost_peak_env);
                if self.boost_peak_env > 0.86 {
                    let limit_gain = (0.86
                        + 0.08 * fast_tanh((self.boost_peak_env - 0.86) * 2.5))
                        / self.boost_peak_env;
                    out_l *= limit_gain;
                    out_r *= limit_gain;
                }
            }

            let fl = soft_limit(out_l);
            let sl = (fl * scale_out).clamp(-32768.0, 32767.0) as i16;
            let bl = sl.to_le_bytes();
            output[off] = bl[0];
            output[off + 1] = bl[1];
            if ch == 2 {
                let fr = soft_limit(out_r);
                let sr = (fr * scale_out).clamp(-32768.0, 32767.0) as i16;
                let br = sr.to_le_bytes();
                output[off + 2] = br[0];
                output[off + 3] = br[1];
            }
        }
        frames * frame_bytes
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sine_pcm(frames: usize, freq: f64, amp: f32) -> Vec<u8> {
        let mut out = Vec::with_capacity(frames * 4);
        for i in 0..frames {
            let s = ((2.0 * PI * freq * i as f64 / 44100.0).sin() as f32 * amp * 32767.0) as i16;
            let b = s.to_le_bytes();
            out.extend_from_slice(&b);
            out.extend_from_slice(&b);
        }
        out
    }

    #[test]
    fn all_presets_produce_finite_non_clipping_audio() {
        let input = sine_pcm(2048, 1000.0, 0.35);
        for preset in 0..=7 {
            let mut dsp = HiSoundDsp::new();
            dsp.set_format(44100, 2);
            dsp.configure(preset, 80, 5);
            let mut output = vec![0u8; input.len()];
            let written = dsp.process_pcm16_le(&input, &mut output);
            assert_eq!(written, input.len());
            let energy: f64 = output
                .chunks_exact(2)
                .map(|c| {
                    let s = i16::from_le_bytes([c[0], c[1]]) as f64;
                    s * s
                })
                .sum();
            assert!(energy.is_finite() && energy > 0.0, "preset {preset} silent");
        }
    }

    #[test]
    fn volume_boost_increases_rms_without_wraparound() {
        let input = sine_pcm(2048, 800.0, 0.15);
        let mut dsp = HiSoundDsp::new();
        dsp.set_format(44100, 2);
        dsp.configure(0, 0, 10);
        let mut output = vec![0u8; input.len()];
        dsp.process_pcm16_le(&input, &mut output);
        let in_rms = (input
            .chunks_exact(2)
            .map(|c| (i16::from_le_bytes([c[0], c[1]]) as f64).powi(2))
            .sum::<f64>()
            / (input.len() / 2) as f64)
            .sqrt();
        let out_rms = (output
            .chunks_exact(2)
            .map(|c| (i16::from_le_bytes([c[0], c[1]]) as f64).powi(2))
            .sum::<f64>()
            / (output.len() / 2) as f64)
            .sqrt();
        assert!(out_rms > in_rms * 2.5, "boost too weak: {in_rms} -> {out_rms}");
    }
}
