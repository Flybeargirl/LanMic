# LanMic 技术架构与通信协议规范 (v1.1.0)

## 1. 设计原则
- **连接方向正向化**：PC 作为常驻服务端（开机自启、托盘静默），手机作为主动客户端（点开即推流）。
- **零配对、免无线调试**：不使用 ADB / Shizuku / 配对码，仅依靠标准局域网 UDP 广播发现 + UDP 音频直连。
- **极致轻便**：Windows 端 Rust 单文件（约 600 KB，零依赖）；Android 端纯原生 Android SDK（零第三方 UI 库依赖，Release APK 约 50 KB）。
- **云端 CI/CD**：内置 `.github/workflows/build.yml`，Push 即自动产出 `.apk` 和 `.exe`，打 `v*` Tag 自动发布 GitHub Release。

## 2. 网络协议（轻量二进制协议）

### 2.1 局域网自动发现（UDP 端口 `19877`）
- **探测请求**（手机 -> `255.255.255.255:19877`）：`LANMIC_DISCOVER_V1`
- **发现应答**（电脑 -> 手机源 IP:端口）：
  ```json
  {"name":"PC-HOSTNAME","port":19876,"sample_rate":48000,"version":"1.1.0"}
  ```

### 2.2 音频流与状态控制（UDP 端口 `19876`）
统一 **8 字节小端（Little-Endian）包头**：

| 偏移 | 长度 | 字段 | 说明 |
| :--- | :--- | :--- | :--- |
| 0..2 | 2 B | Magic | 固定 `0x4C, 0x4D` (`"LM"`) |
| 2 | 1 B | Type | `0x01`=PCM 音频帧，`0x02`=心跳 Ping，`0x03`=主动断开，`0x04`=电脑 Pong 回执 |
| 3 | 1 B | Flags | 保留位，默认 `0x00` |
| 4..8 | 4 B | Seq | `u32` 递增包序号（防乱序） |
| 8..N | 可变 | Payload | 16-bit Signed PCM 单声道 48000Hz，单包 960 字节（10ms） |

## 3. 防抖动与稳定性策略
- **单包 10ms（968 字节）**：远低于局域网 MTU（1500 字节），避免 IP 分片丢包。
- **动态水位控制**：PC 端环形缓冲容量 200ms，堆积超过 120ms 自动丢弃溢出帧，防止延迟累积；超时 1.2s 无包切回待机并静音归零。
- **采样率自适应**：优先申请 48000Hz；若 VB-CABLE 锁定其他采样率，自动线性插值重采样防变调。
- **Android 11–17 前台保活**：`FOREGROUND_SERVICE_MICROPHONE` + `PARTIAL_WAKE_LOCK` + `WIFI_MODE_FULL_LOW_LATENCY`，下拉磁贴支持 Android 14+ 后台受限时自动唤醒主界面开启收音。
