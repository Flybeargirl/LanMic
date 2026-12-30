fn main() {
    #[cfg(windows)]
    {
        let mut res = winres::WindowsResource::new();
        res.set_icon("assets/tray_active.ico");
        res.set("ProductName", "LanMic Server");
        res.set("FileDescription", "LanMic LAN Wireless Microphone Server");
        let _ = res.compile();
    }
}
