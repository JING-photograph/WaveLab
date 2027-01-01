# 波形实验室

Android 原生实现的音频信号发生器与分析仪，用来调试音频采集链路。支持 44.1 / 48 kHz 双声道输出，优先使用 Float PCM，并兼容 16 bit PCM。

![应用截图](docs/screenshot.png)

## 功能

- 正弦、方波、三角波、锯齿波、白噪声、粉红噪声与扫频；频率 1 Hz–20 kHz，峰值电平 −90–0 dBFS
- 对数频率滑杆、四档快捷频率、点数字精确输入（底部面板）
- 双路联动、仅左声道、仅右声道、左右反相、相位差、左右独立编辑；声道模式位于「更多参数」
- 信号预设：保存当前完整配置（左右声道、波形、频率、电平、扫频、采样率），支持加载、重命名和删除；播放中可保存，停止输出后可加载
- 线性和对数扫频，支持正向、反向、往返、重复和间隔
- 实时左右声道数字波形：上方 L、下方 R，自动缩放；停止输出时显示两路零电平线
- 麦克风实时分析：单声道波形、对数频谱、峰值频率、RMS 和峰值电平。停止采集后保留最后一帧
- 本地录音：采集中可分段录制，停止采集时结束当前录音。支持在分析仪中回放和定位，查看对应的波形、频谱和电平
- 录音管理：支持重命名、删除和导出 16 位单声道 PCM WAV
- 悬浮底栏切换发生器、分析仪和设置，统一渐变顶栏、圆角卡片和 Material 3 Expressive 分段按钮
- 播放时保持屏幕常亮
- 后台播放（前台服务 + 通知，熄屏继续输出）
- 浅色 / 深色 / 跟随系统主题
- 可选记住上次的信号、采样率和声道配置
- 响应式布局，窄屏单列、宽屏双栏，底部播放键固定
- ColorOS / OPPO「亮暗色显示」图标适配（读取系统设置切换亮/暗/跟随）
- 应用内检查更新：GitHub Releases API 检查、下载 APK、校验包名/版本/签名后调起安装
- 应用内开源许可页

## 构建

要求：

- JDK 17
- Android SDK（compileSdk 37.1 / targetSdk 37 / minSdk 26）
- Gradle 9.9.4（仓库自带 wrapper）

工程模块：`app`（应用与业务）、`ui`（Compose 组件）、`core/audio`（AudioTrack 引擎）、`core/dsp`（信号生成与渲染）。

```bash
./gradlew :app:assembleDebug
# 单元测试
./gradlew :app:testDebugUnitTest :core:audio:testDebugUnitTest :core:dsp:test
```

Release 包需要自行配置签名；`build.ps1` 是本机发布用的签名脚本，依赖本机路径与本机密钥，不参与仓库构建。

## 权限

- `INTERNET`：检查更新、下载 APK
- `RECORD_AUDIO`：麦克风实时分析与录音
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
