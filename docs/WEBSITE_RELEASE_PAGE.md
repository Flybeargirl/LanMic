# LanMic — 个人网站发布文案模板（v1.2.0）

> 本文档可直接用于个人网站产品发布页。配图可直接复用 `assets/showcase/` 下的三张高清设计图。

---

## Hero 区域

* **标题**：LanMic
* **副标题**：把手机变成电脑最顺手的局域网无线麦克风
* **一句话介绍**：电脑开机静默常驻，手机一点即说。无需配对码、无需无线调试、零运行依赖，以稳定低延迟为第一准则打造的极简开源工具。
* **元信息标签**：`v1.2.0` · `Windows 10/11 (x64)` · `Android 11–17` · `MIT 开源免费` · `Developed by BiuBiu`
* **主视觉配图**：`assets/showcase/banner_hero.png`

---

## 核心特性（四宫格卡片）

1. **一点即连 · 双向在线感知**
   同一 Wi-Fi 下自动发现电脑主机，打开 App 自动推流，1 秒双向心跳准确显示电脑在线状态，并支持下拉控制中心快捷磁贴。
2. **极致轻量 · 零环境依赖**
   Windows 端纯 Rust 单文件 `< 750 KB`，Android 端纯原生 Kotlin `< 80 KB`，不带广告、不绑运行库、零遥测。
3. **稳定挂机 · 实用不臃肿**
   10ms 低延迟 UDP 裸流配合动态防延迟缓冲与多手机防串音锁定；支持不断连一键静音、可选近场防误收门控及外放通话回声消除。
4. **四套主题 · 统一极简视觉**
   提供曜石翠绿、午夜冰蓝、暖金录音棚、极简雾白 4 套主题，所有菜单、说明与关于页均采用统一自绘底部抽屉。

---

## 界面与架构展示

* **四套主题展示图**：`assets/showcase/themes_showcase.png`
* **反向常驻架构原理图**：`assets/showcase/workflow_diagram.png`

---

## 下载与安装指引

* **Windows 服务端**：`LanMic-Server-Windows-x64.exe`（Windows 10 / 11 64 位）
* **防火墙一键脚本**：`firewall_setup.bat`（首次使用时管理员运行一次）
* **Android 客户端**：`LanMic-Android.apk`（Android 11 – 17）
* **前置虚拟声卡驱动**：[VB-CABLE 官方免费下载](https://vb-audio.com/Cable/)
* **GitHub 开源仓库**：`https://github.com/Flybeargirl/LanMic`
