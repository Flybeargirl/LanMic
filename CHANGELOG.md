# Changelog

## v1.1.0 (2026-12-30)
### Android 客户端
* **多主题系统**：新增 4 套原生主题（曜石翠绿、午夜冰蓝、暖金录音棚、极简雾白），支持实时切换与浅色系统栏自适应。
* **极简隐藏菜单**：右上角新增低存在感菜单按钮，集成外观主题、基础设置（开屏自动连接开关、目标电脑选择、电池白名单状态）、内置使用说明与关于页面。
* **底部署名与版本标注**：界面底部新增克制英文署名 `Developed by BiuBiu` 及版本号、适用系统范围（`v1.1.0 · Android 11–17 · Win 10/11`）。
* **界面打磨**：`LevelRingView` 升级为内置矢量麦克风图标 + 动态声波呼吸环，新增底部实时状态提示行。
* **高版本磁贴兼容**：优化 `MicTileService`，兼容 Android 14–17 退后台启动麦克风前台服务的限制，自动拉起主界面无缝开启收音。

### Windows 服务端
* **关于子菜单**：托盘右键菜单新增 `关于 LanMic v1.1.0` 子菜单，包含作者署名、适用系统、MIT 协议及 GitHub 项目主页快捷入口。
* **防火墙兼容性**：`firewall_setup.bat` 放行范围由 `private,domain` 调整为 `any`，避免 Windows 将家庭 Wi-Fi 识别为公用网络时被拦截。

### 文档与开源素材
* 新增 3 张高清产品设计展示图（`assets/showcase/banner_hero.png`、`themes_showcase.png`、`workflow_diagram.png`）。
* 重写开源级 `README.md`，新增个人网站发布文案 `docs/WEBSITE_RELEASE_PAGE.md` 与 `CHANGELOG.md`。
* 固化 `.github/workflows/build.yml` 的 `env.HAS_KEYSTORE` 修复，并在 `.gitignore` 中排除 `.tools/`。

## v1.0.0 (2026-12-30)
* 初始版本：Rust 单文件 Windows 托盘服务端 + 纯原生 Kotlin Android 客户端 + GitHub Actions 双端云端编译流水线。
