<div align="center">

<img src="assets/showcase/banner_hero.png" alt="LanMic Banner" width="100%"/>

# LanMic

**极简、零配对、轻量级局域网无线麦克风（Windows + Android）**

`v1.2.0` · `Developed by BiuBiu` · `MIT Open Source`

[![Windows](https://img.shields.io/badge/Windows-10%20%2F%2011%20(x64)-0F172A?style=flat-square&logo=windows)](https://github.com/Flybeargirl/LanMic/releases)
[![Android](https://img.shields.io/badge/Android-11%20–%2017%20(API%2030%2B)-10B981?style=flat-square&logo=android)](https://github.com/Flybeargirl/LanMic/releases)
[![License](https://img.shields.io/badge/License-MIT-3B82F6?style=flat-square)](LICENSE)

</div>

---

## 项目简介

**LanMic** 是一款把 Android 手机直接变成 Windows 电脑无线麦克风的开源工具。

它的核心目标只有一个：**在同一局域网下，彻底省去繁琐的配对码、IP 核对与 ADB 无线调试，让电脑开机静默待机，手机点一下即可直接开口说话。**

---

## 开发背景与演进过程

市面上将手机用作电脑麦克风的软件主要存在两类体验痛点：

1. **连接方向倒置**：将手机作为服务端、电脑作为客户端。每次使用必须先在手机端打开 App 并点击运行，再切回电脑端核对 IP 并点击连接，双端操作割裂且繁琐。
2. **过度依赖 ADB 无线调试**：部分免装 App 方案依赖安卓开发者选项与无线调试端口，手机重启、Wi-Fi 波动或系统休眠极易导致端口重置掉线，无法做到“稳定挂机直到电脑关机”。

因此，**LanMic** 确立了**反向常驻 + 纯原生零依赖 + 稳定优先**的路线：

* **v1.0.0（核心验证版）**：用 Rust 实现单文件 Windows 托盘服务端，用纯原生 Kotlin（零第三方 UI 库）实现轻量 Android 客户端；通过局域网 UDP 自动发现与 10ms 低延迟 PCM 推流跑通双端闭环，并接入 GitHub Actions 全云端自动编译。
* **v1.1.0（多主题与开源规范版）**：新增 4 套深浅主题、右上角隐藏式菜单、底部署名与系统版本标注、Android 14–17 下拉磁贴兜底逻辑与托盘关于子菜单。
* **v1.2.0（统一视觉与稳定性增强版）**：彻底移除割裂的原生系统弹窗，改为零依赖自绘底部抽屉组件；修复系统强制深色模式导致浅色主题反色的问题；引入 1 秒双向心跳在线检测、不断连一键静音、可选近场防误收门控与外放回声消除开关，以及 Windows 端多手机防串音锁定与系统录音设置捷径。

---

## 核心优势

* **一点即说，全程零配对**：电脑端开机静默常驻托盘，手机端通过局域网 UDP 广播自动发现电脑，记住目标后点开 App（或下拉通知栏磁贴）立即收音。
* **极致轻便，零运行环境依赖**：
  * Windows 服务端：Rust 原生编译单文件 `.exe`（`< 750 KB`），无需安装 Python / Java / .NET / Electron。
  * Android 客户端：零第三方重型依赖，Release APK 体积 `< 80 KB`，冷启动毫秒级响应。
* **稳定优先，长时间不断流**：
  * 手机端挂载 `FOREGROUND_SERVICE_MICROPHONE` 前台服务 + `PARTIAL_WAKE_LOCK` + `WIFI_MODE_FULL_LOW_LATENCY` 低延迟 Wi-Fi 锁，息屏挂机不掉线。
  * 1 秒双向心跳检测电脑真实在线状态，电脑重启或 Wi-Fi 闪断后自动无感恢复；支持一键静音而不中断连接。
  * 电脑端内置动态环形缓冲水位控制（防延迟越积越慢）、自动线性重采样（防变调）与多手机防串音锁定。
* **克制统一的极简界面**：内置 4 套主题，所有菜单、主题选择、结构化使用说明与关于页面均为自绘底部抽屉，视觉风格完全统一。

---

## 架构原理与工作流

<img src="assets/showcase/workflow_diagram.png" alt="LanMic Architecture Workflow" width="100%"/>

---

## 多主题界面预览

<img src="assets/showcase/themes_showcase.png" alt="LanMic Themes Showcase" width="100%"/>

内置 4 套主题，点击右上角菜单即可即时切换（已禁用系统强制暗黑反色，浅色模式纯净准确）：
* **曜石翠绿（Obsidian Emerald）**：默认深色主题，高对比度青翠收音态。
* **午夜冰蓝（Midnight Cyan）**：深海蓝底色搭配冰青光环，冷静耐看。
* **暖金录音棚（Amber Studio）**：炭褐暖色调搭配琥珀指示色，夜间护眼。
* **极简雾白（Minimal Light）**：纯净浅色主题，自动适配浅色系统状态栏与导航栏。

---

## 适用场景与适用范围

| 适用场景 | 说明 |
| :--- | :--- |
| **电脑语音输入与 AI 对话** | 台式机无外接麦克风或不想戴耳麦时，直接用手机高灵敏度麦克风向输入法或 AI 工具口述内容 |
| **远程会议与语音通话** | 适配微信、腾讯会议、Zoom、Teams、Discord 等所有桌面软件；电脑音箱外放开会可在设置开启系统回声消除 |
| **摆脱笔记本风扇/键盘噪音** | 将手机放在嘴边支架收音，避开轻薄本/游戏本自带麦克风的机身共振与散热噪音 |
| **录屏配音与轻量移动演示** | 在 OBS Studio、剪映中选用 `CABLE Output` 即可直录，脱离有线麦克风束缚 |
| **闲置旧安卓机再利用** | 开源零广告零遥测，旧安卓机插电放桌面即可变身固定桌面麦克风 |

### 适用范围与系统支持

| 平台 | 支持版本 | 依赖要求 |
| :--- | :--- | :--- |
| **Windows 服务端** | Windows 10 / Windows 11（64 位 x64） | 需安装免费虚拟声卡驱动 [VB-CABLE](https://vb-audio.com/Cable/) |
| **Android 客户端** | Android 11 – Android 17（API 30+） | 无需 Root、无需开启开发者模式或无线调试 |
| **网络环境** | 同一局域网 Wi-Fi（路由器未开启 AP 隔离） | 放行电脑入站 UDP `19876` 与 `19877` 端口 |

---

## 快速上手（使用说明）

### 第一步：准备 Windows 电脑端（仅首次配置一次）
1. 下载并安装免费虚拟声卡驱动 [VB-CABLE Virtual Audio Device](https://vb-audio.com/Cable/)（解压后以管理员身份运行 `VBCABLE_Setup_x64.exe` 安装并重启电脑）。
2. 打开 Windows 声音设置（也可在 LanMic 托盘右键直接点击 **打开系统录音设备设置**）：
   * **输出（播放）**：切回你原本的音箱或耳机（避免被 VB-CABLE 抢占导致电脑无声）。
   * **输入（录制）**：将 `CABLE Output` 设为**默认设备**和**默认通信设备**。
   * *提示*：如果此前安装过 WO Mic 等虚拟麦克风，建议在“录制”页将其禁用，防止抢占通道。
3. 右键以**管理员身份**运行 `firewall_setup.bat`，一键放行 UDP `19876` 和 `19877` 端口。
4. 运行 `LanMic-Server-Windows-x64.exe`，任务栏右下角出现灰色麦克风图标；右键托盘可勾选 **开机自动启动** 及切换音量增益（`100% / 125% / 150%`）。

### 第二步：安装 Android 手机端
1. 安装 `LanMic-Android.apk`，首次打开授予录音与通知权限。
2. 点击界面底部提示（或进入右上角菜单 → 基础设置），将 LanMic 设为**电池无限制**，并在系统多任务界面为应用加锁。
3. 同一 Wi-Fi 下应用将自动发现电脑并进入收音态，电脑托盘同步变为**绿色**，直接开口说话即可。
4. *进阶快捷方式*：
   * 收音时点击底部 **一键静音** 可临时静音而不中断连接。
   * 下拉手机通知栏添加 **LanMic** 磁贴，日常无需打开 App 也能一键启停。

### 一键静音 vs 点击停止（重要）

| 操作 | 行为 | 适用场景 |
| :--- | :--- | :--- |
| **一键静音** | 保持前台连接与 1 秒心跳，仅暂停音频发送；恢复收音几乎无延迟 | 会议 / 连麦临时闭麦 |
| **点击停止** | 彻底断开连接并释放麦克风硬件，恢复待机省电 | 语音输入结束后 |

**后台与息屏稳定运行**：应用切至后台或息屏后仍可持续收音。已挂载麦克风前台服务 + `PARTIAL_WAKE_LOCK` + 低延迟 Wi-Fi 锁；建议在基础设置中将 LanMic 设为**电池无限制**并在多任务界面加锁，避免系统回收后台。

---

## 云端编译与二次开发（GitHub Actions）

本项目内置完整 CI/CD 流水线（`.github/workflows/build.yml`），本地无需安装 Rust 或 Android SDK：
* 推送代码至 `main` 分支，GitHub Actions 自动并行编译 `LanMic-Android.apk` 与 `LanMic-Server-Windows-x64.exe`。
* 推送版本标签（如 `git tag v1.2.0 && git push origin v1.2.0`）自动发布 GitHub Release 并挂载双端产物。
* 详细二进制通信协议见 [ARCHITECTURE.md](ARCHITECTURE.md)，版本记录见 [CHANGELOG.md](CHANGELOG.md)。

---

## 关于与协议

* **Project Developed by BiuBiu**
* 本项目基于 [MIT License](LICENSE) 开源，欢迎自由使用、反馈与二次开发。
