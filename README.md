# 波形实验室 · WaveLab

在 Android 手机上生成双声道测试信号，用麦克风实时观察波形、频谱和电平，也可以录下声音，拖动进度条回看某一时刻的分析结果。

[下载最新版 APK](https://github.com/JING-photograph/WaveLab/releases/latest) · [v0.11.0 更新说明](https://github.com/JING-photograph/WaveLab/releases/tag/v0.11.0) · [音频架构](docs/AUDIO-ARCHITECTURE.md)

| 信号发生器 | 扫频参数 | 实时分析与录音 | 回放与定位 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/generator.png" width="220" alt="双声道 1 kHz 正弦波"> | <img src="docs/screenshots/sweep.png" width="220" alt="扫频参数与输出电平之间的分隔线"> | <img src="docs/screenshots/analyzer.png" width="220" alt="分析仪右上角的停止输出和停止录制按钮"> | <img src="docs/screenshots/playback.png" width="220" alt="回放环境声并定位到录音中的某一时刻"> |

前两张图展示发生器的数字波形。后两张图展示手机媒体音量为零时录制的环境声和回放结果。

## 试一次 1 kHz 测试

1. 在「发生器」选择正弦波，点 **1 kHz**。先调低音量，再点「开始输出」。
2. 切到「分析仪」，点「开始采集」并允许使用麦克风。上方显示电平和频谱，下方显示最近 5 秒的波形（可在设置里调整时长）。
3. 点右上角的录音键开始录制，再点一次结束这一段。停止采集也会保存当前录音。点分析仪右上角的**喇叭带叉号**按钮即可停止信号输出。
4. 从右上角进入录音列表，选择刚才的录音并点播放。拖动波形下方的进度条，查看对应位置的频谱和电平。

**为什么 1 kHz 测试音的峰值可能显示为 996 Hz？** 当分析仪使用 48 kHz 采样率和 4096 点 FFT 时，相邻频点相距约 11.72 Hz。最接近 1 kHz 的频点是 996.09 Hz，界面取整显示为 996 Hz。这个读数不能直接用来判断输出频率误差。电平以 dBFS 表示，未经校准不能换算为声压级。

## 功能

### 信号发生器

- 支持正弦波、方波、三角波、锯齿波、白噪声、粉红噪声和扫频。频率范围 1 Hz–20 kHz，输出电平范围 −90 至 0 dBFS。
- 支持 44.1 / 48 kHz 双声道输出，优先使用 Float PCM，兼容 16 位 PCM。示波区实时显示左右声道的数字波形。
- 用对数滑杆、四档快捷键或点按数字调频。在「更多参数」中选择双路联动、仅左、仅右、左右反相、相位差或左右独立编辑。
- 支持线性和对数扫频，可设置方向、往返、重复和间隔。
- 将左右声道、波形、频率、电平、扫频和采样率一起保存为预设。播放中可保存，停止输出后可加载。

### 分析仪与录音

- 单声道实时采集，显示时域波形、对数或线性频谱、峰值频率、RMS 和峰值电平。时域窗口默认 5 秒，可在设置中调整为 50 ms–5 s，实时采集和回放共用同一设置。停止采集后保留最后一帧。
- 支持分段录音、重命名、删除和导出单声道 16 位 PCM WAV。录音保存在应用私有目录，卸载前请先导出需要保留的文件。
- 发生器可以和实时采集同时运行。开始回放录音时会先停止发生器，回放结束后需手动重启输出。
- 打开录音列表时，应用会尝试恢复意外中断后留在本机的录音。尚未写入文件的样本无法恢复。

### 显示与系统集成

- 支持浅色、深色和跟随系统，适配窄屏与宽屏。可选择记住上次的信号参数、播放时保持屏幕常亮或通过前台服务在后台播放。
- 支持 ColorOS / OPPO 桌面图标明暗适配、应用内检查更新和查看开源许可。

## 构建

要求：

- JDK 17
- Android SDK（compileSdk 37.1 / targetSdk 37 / minSdk 26）
- Gradle 9.9.4（仓库自带 wrapper）

工程分为应用、UI、音频、DSP 和 WAV 五个模块。详见[当前音频架构](docs/AUDIO-ARCHITECTURE.md)。

```bash
./gradlew :app:assembleDebug
# 单元测试
./gradlew :app:testDebugUnitTest :core:audio:testDebugUnitTest :core:dsp:test :core:wav:test
```

Release 包需要自行配置签名；`build.ps1` 是本机发布用的签名脚本，依赖本机路径与本机密钥，不参与仓库构建。

## 权限

- `INTERNET`：检查更新、下载 APK
- `RECORD_AUDIO`：麦克风实时分析与录音
- `POST_NOTIFICATIONS`：后台播放的前台通知
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`：后台播放
- `REQUEST_INSTALL_PACKAGES`：下载完成后安装新版本
- `RECEIVE_BOOT_COMPLETED`：开机同步桌面图标模式

应用仅在检查更新和下载安装包时联网，不上传录音，不含第三方统计或广告 SDK。

## 更新源

更新检查指向本仓库的 GitHub Releases 最新版本，发布的 release 需要附带 `.apk` 资产。版本号从 `app/build.gradle.kts` 的 `versionName` 读取。

## ColorOS 图标说明

ColorOS 16 的「亮暗色显示」保存在 `Settings.System` 的 `key_ux_icon_config`。应用读取其中的位来判断「始终亮色 / 暗色模式下调暗 / 始终暗色」，通过三个启动别名分别使用固定亮色图标、固定暗色图标、带夜间资源的自动图标。设置变化时通过 ContentObserver 同步；ColorOS 冻结后台进程时，会在下次打开应用、开机或配置变化时同步。详见 `IconModeManager.kt`。

## 许可证

本项目以 Apache License 2.0 授权，详见 [LICENSE](LICENSE)。使用的 Jetpack Compose、AndroidX、Kotlin 等组件同样以 Apache License 2.0 授权，应用内「开源许可」页有说明。
