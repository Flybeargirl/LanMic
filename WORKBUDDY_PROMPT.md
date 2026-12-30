# WorkBuddy 执行指令：LanMic GitHub 云端自动编译与发布

本项目采用 **GitHub Actions 全云端编译架构**：Android APK 与 Windows 服务端 `.exe` 均由 GitHub 云端自动编译打包，**不需要在本地安装 Android SDK、JDK、Rust 或 MSVC**。

## 一、WorkBuddy 本地职责
你只需在本地完成仓库初始化、代码校验与推送，触发 GitHub Actions 并跟踪云端编译结果：

### 阶段 1：检查 Git / GitHub CLI 环境
1. 检查本地是否安装 `git --version` 以及 `gh --version`（GitHub CLI）。
2. 如果尚未登录或未绑定远程仓库，提示用户提供目标 GitHub 仓库地址（例如 `https://github.com/<用户名>/LanMic.git`），或通过 `gh repo create LanMic --public --source=. --remote=origin` 创建仓库。

### 阶段 2：代码规范与安全复核
推送前快速检查以下 3 项，确认无硬编码隐私或语法问题：
1. `.github/workflows/build.yml` 路径与文件名匹配。
2. `pc-server/src/*.rs` 中无非法转义字符或硬编码本机 IP。
3. `android-client/app/build.gradle.kts` 无多余重型依赖且开启 Release 混淆压缩。

### 阶段 3：推送并追踪云端编译
1. 执行 `git init` -> `git branch -M main` -> `git add .` -> `git commit -m "feat: initial LanMic v1.0.0 with GitHub Actions CI"` -> `git push -u origin main`。
2. 推送后触发 `.github/workflows/build.yml`（两个并行任务：`Build Android APK` 与 `Build Windows Server EXE`）：
   - 若本机已安装并登录 `gh`，直接执行 `gh run watch` 实时监控编译日志；
   - 若某个 Job 报错，拉取报错日志（`gh run view --log-failed`），在本地直接修复源码并 `git commit && git push` 重新触发，直至两个 Job 均为绿色通过。
   - 编译通过后，可执行 `gh run download` 直接将云端产物 `LanMic-Android.apk` 与 `LanMic-Server-Windows-x64.exe` 拉取到本地 `dist/` 目录。

### 阶段 4：发布开源版本（可选，待真机实测无误后执行）
当用户确认实测稳定、准备开源发布时：
```bash
git tag v1.0.0
git push origin v1.0.0
```
GitHub Actions 将自动创建 Release 页面并挂载 `.apk`、`.exe` 与防火墙脚本。
