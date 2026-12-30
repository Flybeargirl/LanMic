use ringbuf::traits::*;
use ringbuf::HeapProd;
use std::net::{IpAddr, UdpSocket};
use std::sync::{Arc, Mutex};
use std::thread;
use std::time::{Duration, Instant};

pub const AUDIO_PORT: u16 = 19876;
pub const DISCOVERY_PORT: u16 = 19877;

const MAGIC_0: u8 = 0x4C; // 'L'
const MAGIC_1: u8 = 0x4D; // 'M'
const PKT_AUDIO: u8 = 0x01;
const PKT_PING: u8 = 0x02;
const PKT_DISCONNECT: u8 = 0x03;
const PKT_PONG: u8 = 0x04;
const FLAG_MUTED: u8 = 0x01;
const DISCOVER_REQ: &[u8] = b"LANMIC_DISCOVER_V1";

#[derive(Clone, Debug, Default)]
pub struct ConnectionState {
    pub connected: bool,
    pub muted: bool,
    pub client_ip: String,
    pub last_seen: Option<Instant>,
}

/// 启动局域网自动发现响应线程（UDP 19877）
pub fn spawn_discovery_responder() {
    thread::spawn(move || {
        let socket = match UdpSocket::bind(("0.0.0.0", DISCOVERY_PORT)) {
            Ok(s) => s,
            Err(_) => return,
        };
        let _ = socket.set_broadcast(true);
        let host_name = hostname::get()
            .ok()
            .and_then(|s| s.into_string().ok())
            .unwrap_or_else(|| "Windows-PC".to_string());

        let clean_name = host_name.replace('"', "").replace('\\', "");
        let reply = format!(
            "{{\"name\":\"{}\",\"port\":{},\"sample_rate\":48000,\"version\":\"1.2.0\"}}",
            clean_name, AUDIO_PORT
        );

        let mut buf = [0u8; 256];
        loop {
            if let Ok((len, src)) = socket.recv_from(&mut buf) {
                if &buf[..len] == DISCOVER_REQ {
                    let _ = socket.send_to(reply.as_bytes(), src);
                }
            }
        }
    });
}

/// 启动音频接收线程（UDP 19876），支持双向心跳、单设备防串音锁定与动态防延迟水位
pub fn spawn_audio_receiver(
    mut prod: HeapProd<i16>,
    state: Arc<Mutex<ConnectionState>>,
) {
    thread::spawn(move || {
        let socket = match UdpSocket::bind(("0.0.0.0", AUDIO_PORT)) {
            Ok(s) => s,
            Err(_) => return,
        };
        let _ = socket.set_read_timeout(Some(Duration::from_millis(300)));

        let mut buf = [0u8; 4096];
        let mut last_seq: u32 = 0;
        let mut active_addr: Option<IpAddr> = None;
        let mut active_last_seen: Option<Instant> = None;

        loop {
            match socket.recv_from(&mut buf) {
                Ok((len, src)) => {
                    if len < 8 || buf[0] != MAGIC_0 || buf[1] != MAGIC_1 {
                        continue;
                    }
                    let pkt_type = buf[2];
                    let flags = buf[3];
                    let seq = u32::from_le_bytes([buf[4], buf[5], buf[6], buf[7]]);
                    let src_ip = src.ip();

                    // 多手机防串音锁定：若已有活跃设备在 1.8 秒内发包，忽略其他 IP 的音频包
                    let locked_by_other = match (active_addr, active_last_seen) {
                        (Some(cur), Some(ts)) if cur != src_ip && ts.elapsed() < Duration::from_millis(1800) => true,
                        _ => false,
                    };

                    match pkt_type {
                        PKT_AUDIO => {
                            if locked_by_other {
                                continue;
                            }
                            if active_addr != Some(src_ip) {
                                active_addr = Some(src_ip);
                                last_seq = 0;
                            }
                            active_last_seen = Some(Instant::now());

                            if seq > 0 && seq < last_seq && (last_seq - seq) < 100 {
                                continue;
                            }
                            last_seq = seq;

                            // 环形缓冲总容量 9600 (200ms)；堆积 > 120ms 自动跳帧防延迟累加
                            if prod.vacant_len() >= 3840 {
                                for chunk in buf[8..len].chunks_exact(2) {
                                    let sample = i16::from_le_bytes([chunk[0], chunk[1]]);
                                    let _ = prod.try_push(sample);
                                }
                            }

                            if let Ok(mut st) = state.lock() {
                                st.connected = true;
                                st.muted = false;
                                st.client_ip = src_ip.to_string();
                                st.last_seen = active_last_seen;
                            }
                        }
                        PKT_PING => {
                            // 始终回复 PONG，让手机端准确感知电脑在线状态
                            let pong = [MAGIC_0, MAGIC_1, PKT_PONG, 0, buf[4], buf[5], buf[6], buf[7]];
                            let _ = socket.send_to(&pong, src);

                            if !locked_by_other {
                                active_addr = Some(src_ip);
                                active_last_seen = Some(Instant::now());
                                if let Ok(mut st) = state.lock() {
                                    st.connected = true;
                                    st.muted = (flags & FLAG_MUTED) != 0;
                                    st.client_ip = src_ip.to_string();
                                    st.last_seen = active_last_seen;
                                }
                            }
                        }
                        PKT_DISCONNECT => {
                            if active_addr == Some(src_ip) {
                                active_addr = None;
                                active_last_seen = None;
                                last_seq = 0;
                                if let Ok(mut st) = state.lock() {
                                    st.connected = false;
                                    st.muted = false;
                                    st.client_ip.clear();
                                    st.last_seen = None;
                                }
                            }
                        }
                        _ => {}
                    }
                }
                Err(_) => {
                    // 超过 2.6 秒未收到任何音频或心跳包，切回待机状态
                    if let Some(last) = active_last_seen {
                        if last.elapsed() > Duration::from_millis(2600) {
                            active_addr = None;
                            active_last_seen = None;
                            last_seq = 0;
                            if let Ok(mut st) = state.lock() {
                                st.connected = false;
                                st.muted = false;
                                st.client_ip.clear();
                                st.last_seen = None;
                            }
                        }
                    }
                }
            }
        }
    });
}

/// 获取本机局域网 IP（通过内核路由表匹配，不发出公网数据包）
pub fn detect_local_ip() -> String {
    UdpSocket::bind("0.0.0.0:0")
        .and_then(|s| {
            s.connect("8.8.8.8:80")?;
            s.local_addr()
        })
        .map(|addr| addr.ip().to_string())
        .unwrap_or_else(|_| "127.0.0.1".to_string())
}
