# LanMic

极简、轻量、零配对的局域网手机无线麦克风（Windows + Android）。

> 电脑端开机自启常驻托盘，手机端点一下即直接对电脑说话；无需 ADB 无线调试，无需配对码，无需双端反复确认。

## 核心特性
- **反向常驻架构**：电脑端固定作为服务端常驻托盘，手机端主动即点即连。
- **局域网自动发现**：同 Wi-Fi 下自动发现电脑，免手动核对 IP（亦支持手动填 IP 兜底）。
- **极致轻便**：Windows 端 Rust 单文件（约 2~3 MB，零依赖）；Android 端纯原生 Kotlin（零重型库，Release APK < 1 MB，适配 Android 11 ~ 17）。
- **长时间稳定挂机**：UDP 10ms 裸流 + 动态防延迟水位 + Android 前台麦克风服务 + 低延迟 Wi-Fi 锁。
- **下拉快捷开关**：支持 Android 下拉通知栏 Quick Settings 磁贴，不打开 App 也能一键开关。

## 云端编译（GitHub Actions）
本项目已配置 `.github/workflows/build.yml`：
1. 推送到 GitHub `main` 分支后，在仓库 **Actions** 页面自动并行编译 `LanMic-Android.apk` 与 `LanMic-Server-Windows-x64.exe`，可直接下载 Artifacts。
2. 推送版本标签（如 `git tag v1.0.0 && git push origin v1.0.0`）将自动创建 GitHub Release 并附带安装包。
3. 如需使用自定义正式签名密钥签名 APK，在仓库 `Settings -> Secrets and variables -> Actions` 中添加 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 即可（未配置时默认使用 debug 签名，仍可直接安装使用）。

## 使用前准备
1. **Windows 端**：安装免费虚拟声卡 [VB-CABLE](https://vb-audio.com/Cable/)，在 Windows 声音设置将默认录音设备设为 `CABLE Output`；管理员运行一次 `firewall_setup.bat` 放行 UDP `19876/19877`；运行 `LanMic-Server-Windows-x64.exe` 并右键托盘勾选 **开机自动启动**。
2. **Android 端**：安装 `LanMic-Android.apk`，授予录音与通知权限，点击页面底部提示设为“电池无限制”即可。

## License
MIT
