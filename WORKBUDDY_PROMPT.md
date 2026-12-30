# WorkBuddy 执行指令：LanMic v1.1.0 增量更新、云端编译与产物拉取

本包为 `LanMic v1.1.0` 完整工程包（含多主题 UI、隐藏式菜单、关于/说明页、Windows 托盘升级、3 张产品设计展示图及网站/开源文档）。目标仓库已存在：`https://github.com/Flybeargirl/LanMic`。

## 执行步骤

### 1. 同步最新源码与素材到当前工作区
- 将压缩包 `LanMic/` 内全部文件覆盖同步到本地项目目录（保留本地 `.tools/` 目录但**严禁**提交 `.tools/` 和 `dist/` 到仓库）。
- 核对 `.github/workflows/build.yml` 中 `env.HAS_KEYSTORE` 语法保持正常，核对 `assets/showcase/` 下 3 张 PNG 设计图完整存在。

### 2. 推送到 GitHub `main` 分支
- 提交信息建议：`feat: release LanMic v1.1.0 with multi-theme UI, menu/docs and showcase assets`
- 优先尝试 `git push origin main`；若本地代理仍对 `github.com` CONNECT 报错，直接复用已有的 `.tools/push_via_api.py`（注意确保正确以 base64 上传二进制 PNG/ICO 文件，并将新增文件如 `ThemeManager.kt`、`CHANGELOG.md`、`docs/WEBSITE_RELEASE_PAGE.md`、`assets/showcase/*.png` 全部纳入 commit tree）。

### 3. 监控 GitHub Actions 双端云端编译
- 监控 `Build Android APK` 与 `Build Windows Server EXE` 两个 Job：
  - 若有任何编译报错（例如 Android API 签名或 Rust `tray_icon::menu::Submenu` 签名差异），使用 `gh run view --log-failed` 查看具体报错，直接修复源码并重新推送，直至双端均绿色通过。
- 编译通过后，将最新云端产物下载覆盖到本地 `dist/` 目录：
  - `dist/LanMic-Android.apk`
  - `dist/LanMic-Server-Windows-x64.exe`
  - `dist/firewall_setup.bat`

### 4. 输出汇报（暂不打 tag）
汇报内容包括：
1. 新 commit hash 与 GitHub Actions 成功运行 ID。
2. `dist/` 目录下三个最新产物的精确字节体积与 KiB 大小。
3. 编译过程中如有任何源码微调，列出具体文件与修改点。
4. 确认 `README.md` 中的三张产品设计图路径在 GitHub 仓库中可正常渲染。
5. **暂不推送 `v1.1.0` tag**，留待用户真机实测确认后再发 GitHub Release。
