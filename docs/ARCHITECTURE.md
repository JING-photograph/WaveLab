# FreqGen 1.0 · Android 信号发生器架构设计

> 这是早期发生器设计。当前模块、录音恢复和回放策略见[音频架构](AUDIO-ARCHITECTURE.md)。

**状态**　R1 架构基线冻结，九项独立设计复审通过　·　**基线**　main / 8ac4b2d　·　**日期**　2026-12-30

首版交付一台可单手操作的双声道信号发生器。打开首页即可用上次保存的配置或默认正弦波开始输出。精确输入、独立通道、扫频、内部示波和 WAV 导出共享一套信号定义。WaveLab 是概念图暂用名，视觉暂定第一版极简原生风。工程名、应用 ID 和持久化键独立于展示名。

## 1. 设计边界

| 决策 | 解决的问题 | 代价与约束 |
|---|---|---|
| 四个 Gradle 模块，单向依赖 | 让 DSP 离开手机也能生成、测试、导出 | Android 设备相关类型止于 audio |
| 进程级单一播放控制器 | 页面切换、通知停止、后台服务共享同一播放会话 | 进程退出即结束，重启默认待机 |
| 同一渲染器实现，播放与导出各持有实例 | 离线输出可复现，导出不影响正在播放的相位 | 保存随机种子、配置版本及采样率 |
| 按帧推进、按块接收命令 | 波形、扫频、定时不受界面帧率影响 | 交互延迟包含块边界和设备缓冲 |
| 预览与内部示波分开 | 明确区分理想模型与写入设备的数据 | 示波需要独立缓存，界面允许丢帧 |
| 一个响应式工作区 | 小屏、横屏及不同视觉方案复用状态和命令 | 复杂参数按需展开，切换页面保留草稿 |

本期只申请发生器相关能力。麦克风、传感器、外接采集板、FFT、实验编排和历史记录留到对应版本落地。将来按数据源扩展，首版不引入空模块、插件宿主或通用设备框架。

## 2. 工程与依赖

```mermaid
flowchart TD
    APP[":app · Android 应用"] --> AUDIO[":core:audio · Android Library"]
    APP --> SCREEN[":ui · Compose Android Library"]
    APP --> DSP[":core:dsp · Kotlin/JVM"]
    AUDIO --> DSP
```

| 位置 | 代码职责 | 约束 |
|---|---|---|
| `:core:dsp / signal` | SignalSpec、ChannelPlan、SignalValidator、RenderPlan | 纯数值与类型，无 Context、文件、线程 |
| `:core:dsp / render` | StereoRenderer、Oscillator、SweepCursor、NoiseSource、GainRamp | 每个实例只由一个线程驱动 |
| `:core:audio / engine` | PlaybackController、RenderWorker、AudioSink、AudioTrackSink | 串行管理会话，独占系统音轨 |
| `:core:audio / device` | AudioFocus、RouteMonitor、OutputCapabilities | 负责设备请求、实测路由和失效事件 |
| `:core:audio / scope` | ScopeTap、ScopeReader | 只传递已被输出接口接受的数字帧 |
| `:app / feature/generator` | GeneratorRoute、GeneratorViewModel、状态映射与事件处理 | 仅通过控制器和仓库访问领域状态 |
| `:ui` | 页面、展示契约、触控组件、图表、主题与布局 | 参数及回调驱动，可独立预览 |
| `:app / data` | SettingsRepository、PresetRepository、配置序列化和迁移 | 负责持久化格式与领域类型的映射 |
| `:app / export` | ExportJob、WavWriter、文件选择与进度 | 复用 dsp，无需启动音轨 |
| `:app / platform` | PlaybackService、通知、图标、更新、文件授权 | Android 入口和资源归应用管理 |

由 FreqGenApplication 创建 AppContainer，构造控制器和仓库。Activity 与 Service 取用同一实例，ViewModel 按界面作用域创建。使用构造器注入，测试时替换 AudioSink、设备监视器和存储。禁止 Composable 直接取全局引擎。保留 Kotlin、Compose、JVM 17 和 minSdk 26，先沿用现有工具链。性能实测后再决定引入原生 DSP 的收益。

## 3. 配置与代码契约

频率持久化为整数 0.1 Hz，电平为整数 0.1 dBFS，时间为整数毫秒，渲染内部以 Double 计算相位、Float 传输样本。边界层负责单位转换。静音单独表示，避免无穷值流入界面或文件。以下 Kotlin 为接口草案。

```kotlin
sealed interface SignalSpec {
    data class Tone(
        val shape: Shape,
        val frequencyDeciHz: Int,
        val phaseDeg: Double
    ) : SignalSpec
    data class Noise(val color: NoiseColor, val seed: Long) : SignalSpec
    data class Sweep(
        val startDeciHz: Int, val endDeciHz: Int,
        val durationMs: Long, val curve: Curve, val direction: Direction,
        val repeats: Int?, val gapMs: Long
    ) : SignalSpec
}

data class Channel(val signal: SignalSpec, val levelDeciDb: Int, val muted: Boolean, val inverted: Boolean = false)

sealed interface ChannelPlan {
    data class Linked(val source: Channel, val routing: Routing) : ChannelPlan
    data class Independent(val left: Channel, val right: Channel) : ChannelPlan
}

data class RenderPlan(
    val sampleRateHz: Int,
    val channels: ChannelPlan,
    val stopAfterFrames: Long?
)

enum class Transition { GLIDE, STEP, CROSSFADE, RESTART_SWEEP }
data class RenderUpdate(val revision: Long, val plan: RenderPlan, val transition: Transition)

interface StereoRenderer {
    fun reset(plan: RenderPlan)
    fun applyAtBlockBoundary(update: RenderUpdate)
    fun render(interleaved: FloatArray, frameCount: Int): Int
}
```

- Shape 为正弦、方波、三角、锯齿四种封闭类型。方波独有占空比，锯齿独有方向。NoiseColor 取白或粉红。扫频使用正弦载波。保存稳定文本 ID，避免依赖枚举序号。
- Routing 包含同相、仅左、仅右、反相和相位偏移。联动共用一个信号源，反相直接取负，保证噪声也能逐点反相。周期信号按同一相位累加器加偏移生成右路，噪声不提供任意相位差。独立模式共享帧时钟、分别保存两路参数。联动转独立在块边界复制两路有效设置，克隆当前相位、增益包络、伪随机状态和粉红滤波历史，右路反相以 inverted 表达。以后两路状态分别推进，保存预设记录种子和极性，重新播放从头生成。联动转独立保留静音路由，独立转联动由用户选基准通道，保留另一通道草稿。
- 控制线程校验 1.0～20000.0 Hz、−90.0～0.0 dBFS、采样率 44100/48000 Hz、有限数值与正时长。相位归一至 [0,360)。方波占空比请求范围 1%～99%，高低电平各至少持续一个采样间隔，界面据频率缩窄范围并标注带限影响。超限输入显示原因，保留编辑内容。
- repeats 为完整路径次数，null 表示无限，往返一次包含两段。durationMs 为单程时间，间隔只在完整路径之间插入。独立通道先结束的一路补零，全部结束或总定时到达时结束会话。导出必须具有有限长度。
- render 返回有效帧数，容量至少 2 × frameCount，布局为 L0,R0,L1,R1。末块允许短块，返回 0 表示结束。每次新建会话 reset，普通热更新保留振荡器状态。

## 4. 控制面与实时数据流

```mermaid
flowchart LR
    UI[界面] -->|UiEvent| V[ViewModel]
    V -->|业务命令| C[串行命令队列]
    N[通知适配器] --> C
    C --> P[PlaybackController]
    P -->|StateFlow| V
    V -->|UiState 经 Route| UI
    P -->|不可变计划| W[音频线程]
    W --> R[实时渲染器]
    R --> T[AudioTrackSink]
    T -->|接受帧| S[示波环形缓存]
    S --> A[app 波形适配器]
    A -->|只读绘图数据| UI
    P -->|配置快照| E[独立离线渲染器]
    E --> F[WAV]
```

**状态归属**　控制器维护已接受的目标配置、会话号、配置修订号、实际输出格式与路由、播放状态和最后一次错误。ViewModel 只拥有输入草稿、编辑通道等临时状态。仓库保存用户偏好和预设。Route 按生命周期收集 StateFlow，PCM 数组不进入 Compose 状态。

**命令顺序**　Start、Stop、切换设备、后台策略变更逐条处理。仅合并同一编辑目标、同一手势内相邻拖动。确认、切换目标、停止与取快照均截断合并；确认后丢弃该手势的迟到更新。Start 验证并应用当前有效编辑后启动，非法输入阻止启动。保存、导出只将当前有效草稿叠加到控制器配置生成不可变快照，非法草稿提示修正。两者均不下发实时计划，不变更当前 revision、已应用参数或播放状态。控制器给计划递增 revision，音频线程报告 appliedRevision。设备缓冲中的声音仍可能晚于该边界。Route 绑定回调时捕获所展示的 sessionId，通知创建时绑定同一标识并用不同请求身份隔离各会话。业务命令入队时携带捕获值，禁止执行时补取当前 ID。控制器丢弃过期的会话命令和服务回调；旧线程释放回执仅清理对应资源。

| 事件 | 生效方式 |
|---|---|
| 拖动频率 GLIDE | 下个块边界接收，平滑调频，保留相位 |
| 数字确认、预设切频 STEP | 下一块直接更新相位增量；跨波形切换使用 CROSSFADE 短淡变 |
| 改电平、静音、改通道路由 | 逐样本增益斜坡，避免硬切 |
| 修改扫频路径 RESTART_SWEEP | 明示重新开始，确认后从首帧启动新路径 |
| 改采样率或设备 | 先淡出并释放旧音轨，重新协商后启动，失败进入错误态 |
| 拔出耳机、设备丢失、失去焦点 | 停止并清空待播数据，显示原因，等用户主动重启 |

### 4.1 播放状态机

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Starting: Start
    Starting --> Playing: 首块写入成功
    Starting --> Stopping: Stop
    Playing --> Stopping: Stop 或正常结束
    Starting --> Failed: 初始化失败
    Playing --> Failed: 写入失败
    Stopping --> Idle: 已释放
    Stopping --> Starting: 已释放且启动令牌有效且未锁止
    Stopping --> Stopping: 紧急停止撤销重启
    Failed --> Idle: 清理完成并确认错误
```

**紧急停止优先**　设备丢失、拔出耳机或失焦在 Starting、Playing、Stopping 和等待服务回调期间均优先处理。立即锁止启动、递增启动代次、清空待启动意图，终止并清空已缓存音频。异步申请、回退前台、重启和首次写入前核对代次与锁止位。迟到的成功结果仅释放资源。清理完回 Idle，路由或焦点恢复不能解锁；仅接受清理完成后新的手动 Start，重新核实设备与焦点后解锁。普通 Stop 也撤销先前的启动令牌。

1. 前台播放由控制器启动。后台模式由前台服务先建立通知，再将同一启动请求交给控制器；服务重复收到请求时按会话号去重。播放中打开后台模式只接管已有会话，关闭时撤销服务保活。拒绝通知权限时解释实际状态，服务启动失败时回退前台模式并提示。
2. 停止请求幂等。普通停止淡出，停止期间收到 Start 只记录待启动意图，再次 Stop 清除此意图。旧工作线程释放完毕后才允许建立新音轨。界面线程不 join。发生设备异常走紧急停止，工作线程在 finally 释放资源，控制器统一撤销通知、焦点与路由监听。
3. 关闭后台播放时，应用退到后台即停止；旋转、切换应用内部页面保留会话。系统文件选择器按外部页面处理，关闭后台播放且应用完全不可见时停止，选址前提示并先冻结导出快照。开启后台播放则由服务继续。按 Home 遵循相同规则，返回或取消均不自动重启。从通知停止、定时到点、页面停止均走同一入口。进程被系统回收后只恢复设置，不自动发声。
4. 默认优先 Float PCM，设备不支持时回退 PCM16 并暴露实际格式。输出设备请求后核对实际路由。初始化失败、权限问题、设备变化、写入错误均返回分类错误和可执行的恢复操作。对短写续写剩余数据，连续零写有界退避并超时，负返回值终止会话。阻塞写超时由控制路径请求中断，确认写线程退出后释放。

### 4.2 音频线程与示波

- 初始按 256 帧渲染，48 kHz 下每块约 5.33 ms。设备缓冲结合最小缓冲与欠载计数调整，记录实际延迟和欠载。块时长不能代替端到端延迟。
- 提前分配生成、格式转换、交叉淡变和示波缓存。热循环避免分配、写文件、阻塞 UI 锁和逐样本读取共享配置。以单调帧计数计算时间，状态进度限频刷新。
- 示波面板可见且处于实时模式时开启 ScopeTap。按实际写入长度提交，PCM16 路径使用量化后的样本。单写者发布帧序号，读者复制前后检查覆盖，读不完整就舍弃该显示帧。按显示时基读取所需样本，缩小时用每像素最小值与最大值保留尖峰。
- 模型预览可在停止时绘制，标出自动缩放。内部示波支持固定时基、幅度、过零触发、冻结最后一帧。标明数据来自数字输出端。所有页面隐藏后暂停绘制和示波写入。

## 5. DSP 与导出约定

| 项目 | 实现和边界 |
|---|---|
| 振荡器 | 相位按 f/Fs 递增并回绕。方波、锯齿初选 PolyBLEP，三角采用带限生成；高频时基于带内谐波评估失真，极端占空比与接近奈奎斯特处优先验证 |
| 电平 | 标记峰值 dBFS，线性增益 10^(dB/20)。噪声采用有界归一化并固定标度，粉红滤波保留跨块状态，另测 RMS。统计超界样本，最终输出限幅 |
| 扫频 | 单程 N = round(Fs × durationMs / 1000)，N ≥ 2。令 u = n/(N−1)，线性 f = f0 + (f1−f0)u，对数 f = f0 × (f1/f0)^u。逐样本积分相位，反向交换端点，往返按两段各 N 帧计 |
| 定时 | 总帧数按采样率换算一次，最后一块按剩余帧截断。有限输出淡出计入目标长度，进度区分生成完成与设备缓冲播放结束 |
| 随机源 | 明确种子和算法版本，独立双路分开维护状态。导出与实时对比时用同一种子和起始状态 |

**有效帧数**　单路自然终点为完整路径帧数 × 重复次数 + 间隔帧数 × (重复次数−1)，连续信号或无限重复记作无穷。双路取较晚的自然终点，先结束的一路补零。导出取自然终点、总定时与指定导出上限的最小值，缺省上限按无穷处理，只有结果无限时要求补填时长。所有乘加做溢出检查，导出前展示有效时长，进度、淡出、文件头和帧数校验共享同一个有效帧数。

**WAV 导出**　点击导出时冻结配置、种子、目标采样率、时长、声道和格式。离线渲染从第零帧开始，导出期间修改实时参数不影响结果。单声道明确选择左、右或 (L+R)/2，反相混合可能抵消。输出 PCM16 或 Float32，写入前用 Long 校验文件长度与标准 RIFF 容量。超限提示缩短时长。后台分块生成本地临时文件，完成后校验头和长度，再复制到用户选择的位置；失败或取消时清理临时文件，目标写入中断时标记未完成并允许重试。仅完整结果允许分享。

## 6. 独立 UI 层与小屏实现

### 6.1 可替换的展示层

暂用第一张效果图的极简原生风。浅色背景、青蓝主色、清晰的大数字和轻量波形网格，深色使用同一套语义色角色。首页保留波形和通道选择、紧凑预览、频率、电平与底部播放键。精确输入时数字键盘原位替换下部参数区，保留停止入口。

**依赖边界**　`:app` 依赖 `:ui`。后者是只依赖 Compose、Android UI 基础库和 Kotlin 的独立 Android Library，禁止引入其他工程模块。主题、布局、文案、图标和交互组件集中放在 `:ui`。应用入口、导航栈、权限、音频、文件、系统图标切换和数据存取由应用侧处理。

| 位置 | 责任 |
|---|---|
| `:ui / contract` | 定义不可变展示状态、用户意图和绘图数据类型。界面只接收显示所需字段 |
| `:ui / theme` | 定义颜色角色、字号、间距、圆角、动效和图标，支持明暗与大字体 |
| `:ui / components` | 通用读数、滑杆、键盘、波形图，封装触摸与无障碍操作 |
| `:ui / screens` | 组合发生器、通道、示波、预设、导出及设置页面，仅维护焦点、滚动、弹层等局部交互状态 |
| `:app / feature` | Route 连接页面与 ViewModel，映射展示状态、校验草稿、处理导航与系统请求，调用控制器或仓库 |

以下为频率区和播放键的最小接口示例。滑杆、逐位手势和精确输入共用这一契约。

```kotlin
data class GeneratorUiState(
    val target: EditTarget,
    val frequencyText: String,
    val sliderPosition: Float,
    val frequencyError: String?,
    val playing: Boolean,
    val canStart: Boolean
)

enum class EditChannel { LINKED, LEFT, RIGHT }
data class EditTarget(val channel: EditChannel, val parameterId: String)

sealed interface GeneratorUiEvent {
    data class CancelEdit(val target: EditTarget) : GeneratorUiEvent
    data class StepDigit(val target: EditTarget, val decimalPower: Int, val delta: Int) : GeneratorUiEvent
    data class DragFrequency(val target: EditTarget, val gestureId: Long, val position: Float) : GeneratorUiEvent
    data class EditFrequency(val target: EditTarget, val text: String) : GeneratorUiEvent
    data class ConfirmFrequency(val target: EditTarget) : GeneratorUiEvent
    data object Start : GeneratorUiEvent
    data object Stop : GeneratorUiEvent
}

@Composable
fun GeneratorScreen(
    state: GeneratorUiState,
    onEvent: (GeneratorUiEvent) -> Unit
) { /* 仅负责显示与转发用户操作 */ }
```

- 拖动控件发出归一化位置。应用侧统一处理对数映射及步进，领域层校验有效范围。预览、拖动与最终提交复用同一份规则。输入无效时保留草稿，停止操作始终可用。ViewModel 按 EditTarget 分开保存草稿，切换目标保留未确认文本，取消只清除对应草稿并回显已应用值。逐位调整按十进制位权更新对应草稿。
- 页面只传达用户意图。应用侧使用绑定时捕获的会话号、解析参数并派发业务命令，播放状态以控制器反馈为准。所有布局共用同一份状态，旋转或切换主题不会重新发送启动命令。
- 高频波形通过独立的绘图入口按帧消费。应用侧适配器读取 ScopeReader，按视口生成只读点列或极值包络。UI 仅绘制最近完整帧，生命周期退出时由 Route 解除订阅。禁止传入 AudioEngine、PCM 共享缓冲或设备句柄。
- 改色、替换控件、重新排版仅改 `:ui`。增加波形时，领域层增加生成算法，应用侧提供参数描述和可用范围。已有参数控件可复用，新增交互才扩展展示契约。

### 6.2 响应式布局

以 360 × 740 dp 为常规设计基准，同时验收 320 × 640 dp、横屏、平板、字体放大和分屏。尺寸按窗口可用空间判断。使用 Scaffold 固定底部播放区，内容区可滚动，弹出键盘或参数面板时保留停止入口。

| 场景 | 常驻内容 | 原位替换或展开 |
|---|---|---|
| 默认正弦 | 波形选择、通道、预览、频率、电平、播放 | 相位、定时、设备进更多参数 |
| 数字编辑 | 当前数值、单位、确认、播放状态 | 键盘复用下部控制区，空间不足先压缩预览，取消还原原值 |
| 独立双路 | L/R 编辑选择、两路状态、统一播放 | 共用一套编辑器，切换通道保留各自草稿 |
| 方波与噪声 | 保留波形选择、电平 | 方波增加占空比，噪声隐藏频率 |
| 扫频 | 起止频率、时长、电平、运行进度 | 曲线、方向、重复和间隔进二级面板 |
| 横屏或宽屏 | 左侧预览，右侧参数 | 双栏复用相同状态，避免复制两份业务逻辑 |

频率控制统一发出拖动、精确提交和逐位增减事件，刻度尺或旋钮只替换交互组件。小屏保留直接输入和可访问的增减操作。触控目标至少 48 dp，滑杆提供单位、朗读值和语义操作，通道同时用文字和颜色辨识。预设、文件导出、设置为独立入口。主题、桌面图标、启动图和通知图标共享图形规范，ColorOS 适配与页面风格独立，保留已有启动别名及默认回退。

## 7. 数据兼容与发布

- 延续 com.freqgen.app、原签名和 settings SharedPreferences。沿用 keep_screen_on、background_play、theme_mode、remember_params。首次读取旧参数 last_freq_hz、last_level_db、last_waveform 时仅在记忆开关开启时恢复，旧波形 0 映射正弦、1 映射白噪声，默认双路联动。损坏数据回退 1000 Hz、−24 dBFS 正弦并保持待机。
- 配置带 schemaVersion，转换成功并写入后再标记迁移完成，重试幂等。保留旧键供回退。拖动结束、输入确认和页面退出时提交最新有效参数，由仓库串行落盘，避免旧的 400 ms 页面协程被取消导致漏存。记忆关闭时不恢复旧值。
- 内置预设只读，可复制为用户预设。用户预设保存 UUID、名称、完整信号配置、排序与收藏。以应用私有版本化文件原子替换，未知枚举或未来版本保留原件并提示。保存预设不改变播放状态。
- 现有仓库版本号曾由 0.5.0 / 14 回退到 0.1.0 / 1。首个重构包 versionCode 至少 15，发布前核对历史最高值，展示版本按发行计划递增。保留更新包包名、证书和版本校验。开发构建使用 Gradle Wrapper，签名材料由本地发布环境提供。
- 保留原前台服务入口、FileProvider authority、通知停止动作和桌面 alias。旧组件迁移通过委托转发。更新、图标同步或导出失败各自独立，发生器仍可使用。

## 8. 迁移与验收

| 顺序 | 现有代码 → 新归属 | 合入条件 |
|---|---|---|
| 1 | AudioEngine.java 的生成循环 → core:dsp | 用固定输入记录现有正弦、白噪声特性；纯 JVM 独立测试通过 |
| 2 | AudioEngine 音轨、Playback.kt、PlaybackService.java → 控制器、输出层与服务适配 | 旧界面经兼容入口驱动新引擎；同一时刻只存在一个输出实现 |
| 3 | AppSettings、AppPrefs、FreqGenApp 与 MainScreen → 仓库、ViewModel、无状态控件 | 旧配置可重复迁移，导航和旋转不打断输出 |
| 4 | MainSections、FreqInputDialog、WaveformPanel → 参数编辑、预览与示波 | 小屏可完成输入和停止，预览与实际数据来源可区分 |
| 5 | 扩展其余波形、双路、扫频、预设、导出 | 下方专项验收通过后移除兼容入口，发布前核实签名与版本 |

### 最低测试集

1. **DSP**　两种采样率下测 1、1000、20000 Hz，比较连续渲染与不等长分块结果。1 kHz 整周期正弦稳态峰值误差目标 ≤0.05 dB；验证初相、90°、反相逐点相消和静音。对非正弦用带限参考对比混叠，白噪声及粉红噪声用固定种子检查均值与分带能量。
2. **扫频和定时**　验证两种曲线、反向、往返、间隔与提前停止，数字帧数与计划完全一致。随机分块与一次渲染的浮点差目标 ≤1e−6。无有限终点时拒绝导出。
3. **会话**　假音轨模拟初始化异常、短写、零写、设备丢失与迟到回调。连续 100 次启停、停止中启动、重复通知停止，检查状态收敛、资源释放、无旧会话覆盖新会话。真机覆盖耳机拔出、蓝牙断连、焦点丢失、熄屏、拒绝通知和旋转。
4. **界面**　单独运行 `:ui:assembleDebug`，检查编译依赖中没有其他工程模块。用固定展示状态预览所有页面，用事件记录器验证输入、取消、停止与重组，整个过程无需音频设备或仓库。　小屏与 1.5 倍字体下检查 20000.0 Hz、−90.0 dBFS、扫频和双路布局；编辑时能随时停止。浅色、深色、ColorOS 图标切换和升级后桌面入口回归。
5. **性能**　真机分别跑前台示波、普通预览、后台熄屏各 30 分钟，记录设备、实际采样率、欠载、CPU 和内存。稳态目标为无新增欠载、渲染循环无持续分配、后台零示波写入。未达标时先定位设备与块大小，再评估底层优化。
6. **数据与发布**　分别从 0.1.0 和 0.5.0 同签名覆盖验证。WAV 独立解码核对头字段、帧数、左右顺序、量化误差；播放同时导出、取消、空间不足和重试均要验证。

### R1 独立评审回归清单

| 编号 | 验收步骤与预期 |
|---|---|
| 01 | 停止淡出→排队启动→拔耳机→旧服务成功回调。不得新建音轨或发声，直到新手动启动 |
| 02 | A 的页面和通知回调在 B 启动后到达，B 继续播放；B 的停止命令有效 |
| 03 | 100 Hz 到 1 kHz 分别拖动和直接确认，前者平滑、后者下一块切换；迟到拖动无效 |
| 04 | 已开启后台播放，实时 1 kHz，草稿 2 kHz，分别保存和导出。快照为 2 kHz，实时频率和修订号不变 |
| 05 | 反相白噪声、粉红噪声分别中途切独立，未编辑前两路逐点相加为零，且左路与连续参考相同 |
| 06 | 左路输入→切右→回左→取消，两路已应用值不变，右路草稿保留 |
| 07 | 48 kHz 单次 10 秒扫频指定导出 30 秒，得到 480000 帧；再用 5 秒定时验证截断 |
| 08 | 后台开关两种状态分别验证全屏选址、取消、返回和按 Home，检查通知与停播策略 |
| 09 | 0.5.0 / 14（2be7ef8 更新源为空）手动覆盖，验旧 MainActivity 入口、主题、常亮、后台和默认参数。0.1.0 / 1 验应用内发现与安装、桌面别名及参数记忆。均核对实际发行包 |

以上为设计验收目标，待实现后记录实测结果。首版完成标准为发生、输出、观察、保存和重现同一配置的完整流程可用。后续采集端沿用帧序号、时间戳、采样率、通道布局与单位约定；麦克风和传感器独立时钟需另做同步与校准。
