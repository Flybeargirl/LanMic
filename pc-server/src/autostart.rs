use std::env;
use winreg::enums::*;
use winreg::RegKey;

const RUN_KEY_PATH: &str = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
const APP_VALUE_NAME: &str = "LanMicServer";

pub fn is_enabled() -> bool {
    let hkcu = RegKey::predef(HKEY_CURRENT_USER);
    if let Ok(key) = hkcu.open_subkey(RUN_KEY_PATH) {
        let val: Result<String, _> = key.get_value(APP_VALUE_NAME);
        return val.is_ok();
    }
    false
}

pub fn set_enabled(enable: bool) -> Result<(), String> {
    let hkcu = RegKey::predef(HKEY_CURRENT_USER);
    let (key, _) = hkcu
        .create_subkey(RUN_KEY_PATH)
        .map_err(|e| format!("无法打开注册表: {}", e))?;

    if enable {
        let exe_path = env::current_exe()
            .map_err(|e| format!("无法获取当前程序路径: {}", e))?;
        let quoted = format!("\"{}\"", exe_path.display());
        key.set_value(APP_VALUE_NAME, &quoted)
            .map_err(|e| format!("写入开机自启失败: {}", e))?;
    } else {
        let _ = key.delete_value(APP_VALUE_NAME);
    }
    Ok(())
}
