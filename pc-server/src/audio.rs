use cpal::traits::{DeviceTrait, HostTrait, StreamTrait};
use ringbuf::traits::*;
use ringbuf::HeapCons;
use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::Arc;

pub const INPUT_SAMPLE_RATE: u32 = 48_000;

pub struct AudioOutput {
    _stream: cpal::Stream,
    pub device_name: String,
    pub sample_rate: u32,
}

/// 查找 VB-CABLE 虚拟输入端，优先匹配 48000Hz (F32/I16)，否则自动线性重采样
pub fn start_vb_cable_output(
    mut cons: HeapCons<i16>,
    gain_percent: Arc<AtomicU32>,
) -> Result<AudioOutput, String> {
    let host = cpal::default_host();
    let device = host
        .output_devices()
        .map_err(|e| format!("枚举音频设备失败: {}", e))?
        .find(|d| {
            d.name()
                .map(|n| n.contains("CABLE Input"))
                .unwrap_or(false)
        })
        .ok_or_else(|| "未找到 VB-CABLE (CABLE Input)，请先安装虚拟声卡驱动".to_string())?;

    let device_name = device.name().unwrap_or_else(|_| "CABLE Input".to_string());

    let preferred_config = device
        .supported_output_configs()
        .ok()
        .and_then(|mut configs| {
            configs.find(|c| {
                matches!(
                    c.sample_format(),
                    cpal::SampleFormat::F32 | cpal::SampleFormat::I16
                ) && c.min_sample_rate().0 <= INPUT_SAMPLE_RATE
                    && c.max_sample_rate().0 >= INPUT_SAMPLE_RATE
            })
        })
        .map(|c| c.with_sample_rate(cpal::SampleRate(INPUT_SAMPLE_RATE)));

    let config = match preferred_config {
        Some(c) => c,
        None => device
            .default_output_config()
            .map_err(|e| format!("获取默认声卡配置失败: {}", e))?,
    };

    let out_rate = config.sample_rate().0;
    let channels = config.channels() as usize;
    let sample_format = config.sample_format();
    let step = INPUT_SAMPLE_RATE as f64 / out_rate as f64;

    let mut frac_pos: f64 = 0.0;
    let mut prev_sample: f32 = 0.0;
    let mut curr_sample: f32 = 0.0;

    let mut next_sample_f32 = move || -> f32 {
        let gain = gain_percent.load(Ordering::Relaxed) as f32 / 100.0;
        let raw = if out_rate == INPUT_SAMPLE_RATE {
            cons.try_pop().unwrap_or(0) as f32 / 32768.0
        } else {
            frac_pos += step;
            while frac_pos >= 1.0 {
                prev_sample = curr_sample;
                curr_sample = cons.try_pop().unwrap_or(0) as f32 / 32768.0;
                frac_pos -= 1.0;
            }
            prev_sample + (curr_sample - prev_sample) * (frac_pos as f32)
        };
        (raw * gain).clamp(-1.0, 1.0)
    };

    let err_fn = |err| eprintln!("音频流错误: {}", err);

    let stream = match sample_format {
        cpal::SampleFormat::F32 => device.build_output_stream(
            &config.into(),
            move |data: &mut [f32], _| {
                for frame in data.chunks_mut(channels) {
                    let s = next_sample_f32();
                    for out in frame.iter_mut() {
                        *out = s;
                    }
                }
            },
            err_fn,
            None,
        ),
        cpal::SampleFormat::I16 => device.build_output_stream(
            &config.into(),
            move |data: &mut [i16], _| {
                for frame in data.chunks_mut(channels) {
                    let s = (next_sample_f32() * 32767.0) as i16;
                    for out in frame.iter_mut() {
                        *out = s;
                    }
                }
            },
            err_fn,
            None,
        ),
        _ => return Err("VB-CABLE 采样格式不受支持".to_string()),
    }
    .map_err(|e| format!("创建音频输出流失败: {}", e))?;

    stream
        .play()
        .map_err(|e| format!("启动音频输出流失败: {}", e))?;

    Ok(AudioOutput {
        _stream: stream,
        device_name,
        sample_rate: out_rate,
    })
}
