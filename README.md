# 频率发生器

Android 原生实现的音频频率信号发生器，用来调试音频采集链路。输出 48 kHz / 16-bit 双声道信号，支持 10 Hz–20 kHz 正弦波和白噪声。

![应用截图](docs/screenshot.png)

## 功能

- 正弦波 / 白噪声，频率 10 Hz–20 kHz，电平 −60–0 dBFS
- 频率对数滑块、四档预设、点数字直接输入
- 实时波形（正弦按目标频率合成；白噪声显示实际采集波形）
- 播放时保持屏幕常亮
- 后台播放（前台服务 + 通知，熄屏继续输出）
- 浅色 / 深色 / 跟随系统主题
- 可选记住上次的频率、电平和波形
- 自适应布局：手机单列、横屏双栏、平板竖屏居中单列
- ColorOS / OPPO「亮暗色显示」图标适配（读取系统设置切换亮/暗/跟随）
- 应用内检查更新：GitHub Releases API 检查、下载 APK、校验包名/版本/签名后调起安装
- 应用内开源许可页

## 构建

要求：

- JDK 17
- Android SDK（compileSdk 37.1 / targetSdk 37 / minSdk 26）
- Gradle 9.9.4（仓库自带 wrapper）

```bash
./gradlew :app:assembleDebug
# 单元测试
./gradlew :app:testDebugUnitTest
```

Release 包需要自行配置签名；`build.ps1` 是本机发布用的签名脚本，依赖本机路径与本机密钥，不参与仓库构建。

## 权限

- `INTERNET`：检查更新、下载 APK
- `POST_NOTIFICATIONS`：后台播放的前台通知
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`：后台播放
- `REQUEST_INSTALL_PACKAGES`：下载完成后安装新版本
- `RECEIVE_BOOT_COMPLETED`：开机同步桌面图标模式

除更新检查外不联网，无第三方统计/广告 SDK。

## 更新源

更新检查指向本仓库的 GitHub Releases 最新版本，发布的 release 需要附带 `.apk` 资产。版本号从 `app/build.gradle.kts` 的 `versionName` 读取。

## ColorOS 图标说明

ColorOS 16 的「亮暗色显示」保存在 `Settings.System` 的 `key_ux_icon_config`。应用读取其中的位来判断「始终亮色 / 暗色模式下调暗 / 始终暗色」，通过三个启动别名分别使用固定亮色图标、固定暗色图标、带夜间资源的自动图标。设置变化时通过 ContentObserver 同步；ColorOS 冻结后台进程时，会在下次打开应用、开机或配置变化时同步。详见 `IconModeManager.kt`。

## 许可证

本项目以 Apache License 2.0 授权，详见 [LICENSE](LICENSE)。使用的 Jetpack Compose、AndroidX、Kotlin 等组件同样以 Apache License 2.0 授权，应用内「开源许可」页有说明。
