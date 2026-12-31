# WaveLab 界面组件

新增页面时，先在 :ui 查找现有控件。颜色从 FreqGenTheme 取，圆角从 AppShapes 取。

| 场景 | 现有入口 |
| --- | --- |
| 标题栏和普通页面 | WavePage、SettingsPage、WaveIconButton |
| 卡片、分组和设置开关 | WaveCard、WaveCardSurface、WaveSectionTitle、WaveSwitchRow、WaveNavigationRow、WaveDivider |
| 操作 | WaveButton、WaveTonalButton、WaveTextButton、WavePresetButtons |
| 单选和分段选择 | ChoiceSheet、OptionCard、WaveSegmentedControl |
| 参数输入 | ParameterSlider、FrequencySection、WaveNumberField |
| 进度 | WaveProgress |
| 弹层 | WaveSheet、WaveDialog |

主操作使用实心按钮，卡片内的次操作和频率预设共用低强调填充按钮。文字操作保持平面。二级底部面板调用 WaveSheet，自动复用带渐变的顶栏和关闭按钮。悬浮操作由页面内容放置。

新增的交互样式在组件库实现一次，页面传入状态和回调。

安装 Debug APK 后，可从 adb 打开控件预览，检查浅色、深色、按钮和弹层。

    adb shell am start -n com.wavelab.app/com.freqgen.app.ComponentGalleryActivity
