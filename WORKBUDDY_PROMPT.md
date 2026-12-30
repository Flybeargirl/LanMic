# WorkBuddy 执行指令：LanMic v1.2.0 增量更新、云端编译与产物拉取

本包为 `LanMic v1.2.0` 完整工程包（修复极简雾白反色、全量替换原生弹窗为统一主题自绘抽屉、美化说明/关于页、新增双向心跳、一键静音、可选近场门控/回声消除、Windows 端防串音与录音设备快捷入口）。目标仓库：`https://github.com/Flybeargirl/LanMic`。

## 执行步骤

### 1. 全量覆盖同步至本地项目目录
- 将压缩包 `LanMic/` 内全部文件覆盖同步到本地工作区（保留本地 `.tools/`，但严禁提交 `.tools/` 和 `dist/` 到仓库）。
- 重点核对新增文件 `android-client/app/src/main/java/com/lanmic/app/ThemedSheet.kt` 以及更新后的 3 张 `assets/showcase/*.png` 已正确同步。

### 2. 推送到 GitHub `main` 分支
- 提交信息建议：`feat: release LanMic v1.2.0 with themed bottom sheets, light theme fix, heartbeat and mute`
- 优先 `git push origin main`；若受本地代理限制，复用 `.tools/push_via_api.py` 完整提交全部文件（包含新增 Kotlin 文件和二进制 PNG）。

### 3. 监控 GitHub Actions 双端编译
- 监控 `Build Android APK` 与 `Build Windows Server EXE` 两个 Job：
  - 若有任何编译报错（如 Android API / Kotlin 语法或 Rust 签名），拉取失败日志直接修复并重新推送，直至双端全部绿色通过。
- 下载最新云端产物覆盖本地 `dist/`：
  - `dist/LanMic-Android.apk`
  - `dist/LanMic-Server-Windows-x64.exe`
  - `dist/firewall_setup.bat`

### 4. 输出验收汇报（暂不打 tag）
汇报内容：
1. 新 commit hash 与 GitHub Actions 成功运行 ID。
2. `dist/` 下三个最新产物的精确字节与 KiB 大小。
3. 编译过程中如有源码改动，列出文件与原因（无改动则写“无”）。
4. **暂不推送 `v1.2.0` tag**，等待用户真机实测与评估后再发 GitHub Release。
