fn main() {
    #[cfg(windows)]
    {
        let mut res = winres::WindowsResource::new();
        res.set_icon("assets/tray_active.ico");
        res.set("ProductName", "LanMic Server");
        res.set("FileDescription", "LanMic v1.2.0 - Developed by BiuBiu");
        res.set("LegalCopyright", "MIT License - Developed by BiuBiu");
        let _ = res.compile();
    }
}
