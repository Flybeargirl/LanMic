#![windows_subsystem = "windows"]

mod audio;
mod autostart;
mod net;

use ringbuf::traits::Split;
use ringbuf::HeapRb;
use std::process::Command;
use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};
use tao::event_loop::{ControlFlow, EventLoopBuilder};
use tray_icon::menu::{CheckMenuItem, Menu, MenuEvent, MenuItem, PredefinedMenuItem, Submenu};
use tray_icon::{Icon, TrayIconBuilder};

const APP_VERSION: &str = "v1.2.0";
const REPO_URL: &str = "https://github.com/Flybeargirl/LanMic";
const VBCABLE_URL: &str = "https://vb-audio.com/Cable/";

const ICON_IDLE_BYTES: &[u8] = include_bytes!("../assets/tray_idle.png");
const ICON_ACTIVE_BYTES: &[u8] = include_bytes!("../assets/tray_active.png");
const ICON_ERROR_BYTES: &[u8] = include_bytes!("../assets/tray_error.png");

fn load_icon(bytes: &[u8]) -> Icon {
    let img = image::load_from_memory(bytes)
        .expect("内置图标解码失败")
        .into_rgba8();
    let (w, h) = img.dimensions();
    Icon::from_rgba(img.into_raw(), w, h).expect("创建托盘图标失败")
}

fn open_url(url: &str) {
    let _ = Command::new("cmd").args(["/C", "start", "", url]).spawn();
}

fn open_recording_devices() {
    let _ = Command::new("control").arg("mmsys.cpl,,1").spawn();
}

fn main() {
    let event_loop = EventLoopBuilder::new().build();

    let icon_idle = load_icon(ICON_IDLE_BYTES);
    let icon_active = load_icon(ICON_ACTIVE_BYTES);
    let icon_error = load_icon(ICON_ERROR_BYTES);

    let rb = HeapRb::<i16>::new(9600);
    let (prod, cons) = rb.split();

    let gain_percent = Arc::new(AtomicU32::new(100));
    let conn_state = Arc::new(Mutex::new(net::ConnectionState::default()));

    let audio_res = audio::start_vb_cable_output(cons, gain_percent.clone());
    let has_audio = audio_res.is_ok();
    let audio_status_text = match &audio_res {
        Ok(out) => format!("声卡: {} ({}Hz)", out.device_name, out.sample_rate),
        Err(err) => format!("错误: {}", err),
    };

    if has_audio {
        net::spawn_discovery_responder();
        net::spawn_audio_receiver(prod, conn_state.clone());
    }

    let local_ip = net::detect_local_ip();

    let menu = Menu::new();
    let item_status = MenuItem::new(
        if has_audio { "状态: 待机中 (等待手机)" } else { "状态: 未检测到 VB-CABLE" },
        false,
        None,
    );
    let item_ip = MenuItem::new(format!("本机局域网 IP: {}", local_ip), false, None);
    let item_audio = MenuItem::new(audio_status_text, false, None);

    let gain_100 = CheckMenuItem::new("音量增益 100%", true, true, None);
    let gain_125 = CheckMenuItem::new("音量增益 125%", true, false, None);
    let gain_150 = CheckMenuItem::new("音量增益 150%", true, false, None);

    let item_autostart = CheckMenuItem::new("开机自动启动", true, autostart::is_enabled(), None);
    let item_sound_panel = MenuItem::new("打开系统录音设备设置", true, None);
    let item_vbcable = MenuItem::new("下载 VB-CABLE 虚拟声卡", true, None);

    let about_menu = Submenu::new(format!("关于 LanMic {}", APP_VERSION), true);
    let item_author = MenuItem::new("Developed by BiuBiu", false, None);
    let item_sys = MenuItem::new("适用系统: Windows 10/11 (x64) · Android 11–17", false, None);
    let item_license = MenuItem::new("开源协议: MIT License", false, None);
    let item_repo = MenuItem::new("打开项目主页 (GitHub)", true, None);
    let _ = about_menu.append(&item_author);
    let _ = about_menu.append(&item_sys);
    let _ = about_menu.append(&item_license);
    let _ = about_menu.append(&PredefinedMenuItem::separator());
    let _ = about_menu.append(&item_repo);

    let item_quit = MenuItem::new("退出 LanMic", true, None);

    let _ = menu.append(&item_status);
    let _ = menu.append(&item_ip);
    let _ = menu.append(&item_audio);
    let _ = menu.append(&PredefinedMenuItem::separator());
    let _ = menu.append(&gain_100);
    let _ = menu.append(&gain_125);
    let _ = menu.append(&gain_150);
    let _ = menu.append(&PredefinedMenuItem::separator());
    let _ = menu.append(&item_autostart);
    let _ = menu.append(&item_sound_panel);
    if !has_audio {
        let _ = menu.append(&item_vbcable);
    }
    let _ = menu.append(&about_menu);
    let _ = menu.append(&item_quit);

    let initial_icon = if has_audio { icon_idle.clone() } else { icon_error.clone() };
    let tray_icon = TrayIconBuilder::new()
        .with_menu(Box::new(menu))
        .with_tooltip(format!("LanMic {} - 等待手机连接", APP_VERSION))
        .with_icon(initial_icon)
        .build()
        .expect("创建系统托盘失败");

    let menu_rx = MenuEvent::receiver();
    let mut last_visual: (bool, bool, String) = (false, false, String::new());
    let mut last_ui_tick = Instant::now();

    let _audio_guard = audio_res;

    event_loop.run(move |_event, _, control_flow| {
        *control_flow = ControlFlow::WaitUntil(Instant::now() + Duration::from_millis(200));

        while let Ok(ev) = menu_rx.try_recv() {
            if ev.id == item_quit.id() {
                *control_flow = ControlFlow::Exit;
                return;
            } else if ev.id == item_repo.id() {
                open_url(REPO_URL);
            } else if ev.id == item_vbcable.id() {
                open_url(VBCABLE_URL);
            } else if ev.id == item_sound_panel.id() {
                open_recording_devices();
            } else if ev.id == item_autostart.id() {
                let target = item_autostart.is_checked();
                let _ = autostart::set_enabled(target);
            } else if ev.id == gain_100.id() {
                gain_percent.store(100, Ordering::Relaxed);
                gain_100.set_checked(true);
                gain_125.set_checked(false);
                gain_150.set_checked(false);
            } else if ev.id == gain_125.id() {
                gain_percent.store(125, Ordering::Relaxed);
                gain_100.set_checked(false);
                gain_125.set_checked(true);
                gain_150.set_checked(false);
            } else if ev.id == gain_150.id() {
                gain_percent.store(150, Ordering::Relaxed);
                gain_100.set_checked(false);
                gain_125.set_checked(false);
                gain_150.set_checked(true);
            }
        }

        if has_audio && last_ui_tick.elapsed() >= Duration::from_millis(300) {
            last_ui_tick = Instant::now();
            if let Ok(st) = conn_state.lock() {
                let cur = (st.connected, st.muted, st.client_ip.clone());
                if cur != last_visual {
                    last_visual = cur;
                    if st.connected && !st.muted {
                        let _ = tray_icon.set_icon(Some(icon_active.clone()));
                        let txt = format!("状态: 收音中 ({})", st.client_ip);
                        item_status.set_text(&txt);
                        let _ = tray_icon.set_tooltip(Some(format!("LanMic {} - 收音中 ({})", APP_VERSION, st.client_ip)));
                    } else if st.connected && st.muted {
                        let _ = tray_icon.set_icon(Some(icon_idle.clone()));
                        let txt = format!("状态: 手机已静音 ({})", st.client_ip);
                        item_status.set_text(&txt);
                        let _ = tray_icon.set_tooltip(Some(format!("LanMic {} - 手机已静音 ({})", APP_VERSION, st.client_ip)));
                    } else {
                        let _ = tray_icon.set_icon(Some(icon_idle.clone()));
                        item_status.set_text("状态: 待机中 (等待手机)");
                        let _ = tray_icon.set_tooltip(Some(format!("LanMic {} - 等待手机连接", APP_VERSION)));
                    }
                }
            }
        }
    });
}
