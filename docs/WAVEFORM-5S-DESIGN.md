# 时域波形 5 秒窗口详细设计

状态：已实现。后续将窗口时长做成可配置的固定档位（50 ms–5 s，默认 5 s），并移除了横轴时间标签；本文保留原设计依据。  
适用基线：WaveLab 0.10.1（`410d9fa`）  
范围：音频分析仪的实时波形、录音回放的波形；频域保持不变

## 1. 目标与结论摘要

### 目标

1. 实时采集的时域波形窗口从 40 ms 改为 5 秒，最新样本在右，连续向左滚动。
2. 回放页的时域波形窗口同样为 5 秒，以当前播放位置为右边缘。
3. 频域图只使用**当前时刻的 4096 点窗口**；RMS、峰值、削波、峰值频率的计算方式不变，不保留频谱历史，也不计算 5 秒频谱。
4. 实时和回放都不出现每帧 5 秒大数组分配、主线程文件读取、采集线程阻塞或拖动进度条卡顿。

### 默认决策

| 项目 | 决策 |
| --- | --- |
| 时域窗口长度 | 5000 ms，固定 5 秒时间尺度 |
| 实时右边缘 | 当前最新样本 |
| 回放右边缘 | 当前播放位置；拖动时随目标位置刷新 |
| 数据不足 5 秒 | 固定 5 秒刻度，左余留空，数据靠右；不拉伸 |
| 时域表达方式 | 每列 min/max 包络，最多 1024 列 |
| 频域数据 | 当前时刻最近 4096 个样本；沿用现有 `InputSpectrum` |
| 实时历史容量 | 5 秒原始 PCM + 块级 min/max 摘要 |
| 回放历史容量 | 10 秒原始 PCM（5 秒显示 + 5 秒向后拖动缓存） |
| 包络列数 | 1024 列；两列 `FloatArray` 共约 8 KB |
| 波形刷新 | 沿用现有约 20 fps（50 ms 节流）；频域节奏不变 |
| 时间轴 | 相对刻度 `-5 s` 到 `0 s`，右侧是“现在 / 当前播放位置” |
| 停止采集 / 暂停播放 | 保留最后一帧；重新开始采集时清空历史 |
| 磁盘格式 | 不改变 WAV、预设或设置文件格式 |

### 非目标

- 不实现缩放、平移、全文件波形总览。
- 不改变 FFT 大小、窗函数、频率分辨率、频率轴或频谱配色。
- 不改变录音格式、WAV 写入和文件恢复逻辑。
- 不改变播放、录音、音频会话互斥和通知逻辑。

## 2. 当前实现与差距

### 2.1 当前数据流

- `AnalysisConfig.WAVEFORM_MS = 40`，`waveformSamples = sampleRate × 40 / 1000`。
- `InputSpectrum.analyze(pcm)` 使用 4096 个样本做 FFT，并取最后约 40 ms 切片为 `InputFrame.waveform: FloatArray`。
- 实时：`MicrophoneCapture.readInput()` 每次填满 4096 点窗口，约每 50 ms 触发一次 `CapturePipeline.analyze()`；分析协程计算 FFT 后把 `InputFrame` 交给主线程。
- 回放：`WavAnalysisReader.frameAt(ms)` 每次通过 `WavPcmReader.readEndingAt()` 读取当前位置结尾的 4096 个样本，再调用 `InputSpectrum.analyze()`。
- UI：`AnalyzerPanels` 传 `frame.waveform` 给 `WaveformTrace(FloatArray?)`；标题由 `AnalysisConfig.WAVEFORM_MS` 生成。
- 回放控制器 `RecordingPlaybackController.analyze()` 用 `snapshotFlow { seekPosition?.toInt() ?: position }.conflate()` 驱动分析。

### 2.2 为什么不能只改常量

`InputSpectrum.analyze(pcm)` 只有 4096 个样本（48 kHz 下约 85 ms），没有 5 秒历史。直接把 `WAVEFORM_MS` 改为 5000 只会：

- 实时每帧仍然只有最近 4096 个样本，无法向左显示 5 秒；
- 回放如果每帧读取 5 秒，会变成约 480 万样本/秒、约 9.6 MB/秒的文件读取；
- 如果给每帧传 5 秒 `FloatArray`，48 kHz 单声道就有 240,000 个样本，约 960 KB/帧；20 fps 约 19 MB/s 的分配和 GC 压力；
- 24 万点直接画折线既慢又不可读。

因此必须把**时域历史**、**频谱窗口**和**显示包络**拆开。

## 3. 数据模型

### 3.1 常量

建议放在 `:core:dsp`（命名可按实现微调）：

```text
WAVEFORM_WINDOW_MS = 5000
WAVEFORM_COLUMNS = 1024
WAVEFORM_BLOCK_SAMPLES = 64
```

- 48 kHz 的 5 秒：240,000 个样本；44.1 kHz：220,500 个样本。
- 64 个样本的块：48 kHz 约 1.33 ms，44.1 kHz 约 1.45 ms；小于 5 秒 / 1024 列对应的约 4.88 ms / 列，视觉上不会产生可见的时间量化。
- `AnalysisConfig` 保留 `sampleRate`、`fftSize`、`binHz`、`hopSize`，移除 `WAVEFORM_MS`、`waveformSamples`。FFT 继续固定 `fftSize = 4096`、`hopSize = 2048`。

### 3.2 `WaveformEnvelope`

新增不可变显示数据：

```kotlin
data class WaveformEnvelope(
    val min: FloatArray,
    val max: FloatArray,
    val validFrom: Int = 0,
    val windowMs: Int = WAVEFORM_WINDOW_MS,
)
```

约定：

- `min.size == max.size`，等于显示列数；默认 1024。
- 数值归一化到满刻度 `-1f..1f`，与当前 `pcm / 32768f` 一致；纵轴仍按满刻度绘制，不自动增益。
- 每列满足 `min[i] <= max[i]`。
- `validFrom` 之前的列是“没有数据”，绘制为空白；从 `validFrom` 到末尾的所有列都必须实际参与绘制，静音时也是零值（与空白不同）。
- 没有数据时 `validFrom == min.size`。
- 时间上最左的列对应窗口开始，最右的列对应右边缘；右边缘右对齐。
- 只包含显示数据，不包含原始 PCM；每帧只分配两个小数组，约 8 KB。

### 3.3 `WaveformHistory`

在 `:core:dsp` 新增纯 JVM 类，不依赖 Android、不持有线程，默认非线程安全（由调用方加锁或限定在单线程内）。

职责：

1. 保存最近 `capacitySamples` 个原始 `Short` 样本。
2. 维护按 64 样本划分的块级 `min` / `max` 摘要，追加样本时增量更新。
3. 按任意合法 `endSample` 生成向前 `windowSamples` 的包络。
4. 提供按绝对样本位置复制一段尾样本的接口，用于回放 FFT（以及起始位置补零逻辑由读取方处理）。

建议能力：

```kotlin
class WaveformHistory(
    private val sampleRate: Int,
    private val capacitySamples: Int,
    private val blockSamples: Int = WAVEFORM_BLOCK_SAMPLES,
) {
    val newestSample: Long      // exclusive
    val oldestSample: Long      // inclusive
    fun clear()
    fun append(pcm: ShortArray, offset: Int, count: Int)
    fun envelope(
        columns: Int,
        endSample: Long = newestSample,
        windowMs: Int = WAVEFORM_WINDOW_MS,
    ): WaveformEnvelope?        // 请求范围不足时返回 null 或由调用方预先检查
    fun copyRange(startSample: Long, count: Int, out: ShortArray, outOffset: Int): Int
    fun readEndingAt(endSample: Long, out: ShortArray) // 可选：内部做左侧补零
}
```

实现要点：

- 原始 PCM 使用 `ShortArray` 环形缓冲；不要存 5 秒 `FloatArray`。
- 块摘要按绝对块号索引，环形覆盖；追加每个样本时更新当前块的 min/max。
- 生成包络时：
  - 把请求窗口按列数切分，优先用完整的块摘要聚合；
  - 列边界最多扫描两个边界块内的样本，保证 min/max 精确；
  - 如果 `endSample` 等于最新样本，则从右向左取最近 5 秒；
  - 数据不足 5 秒时按有效样本数计算 `validFrom`，前部留空。
- 包络生成不分配 5 秒临时数组；只分配或复用 `min` / `max` 两列数组。
- 停止采集或 seek 重置时调用 `clear()`；容量不足时自动覆盖最旧块。

### 3.4 `InputFrame` 拆分

建议把 `InputSpectrum` 的结果和时域结果解耦：

```kotlin
data class SpectrumResult(
    val config: AnalysisConfig,
    val spectrum: FloatArray,
    val rms: Float,
    val peak: Float,
    val clipped: Boolean,
    val peakHz: Float?,
)

data class InputFrame(
    val config: AnalysisConfig,
    val waveform: WaveformEnvelope,
    val spectrum: FloatArray,
    val rms: Float,
    val peak: Float,
    val clipped: Boolean,
    val peakHz: Float?,
)
```

- `InputSpectrum.analyze(pcm)` 只返回 `SpectrumResult`；不再产生 waveform。
- 实时由 `CapturePipeline` 把 `SpectrumResult` 与 `WaveformHistory.envelope()` 合成 `InputFrame`。
- 回放由 `WavAnalysisReader.frameAt()` 合成 `InputFrame`。
- `MicrophoneFrame`、`AnalyzerScreen`、`RecordingPlaybackController` 的外部字段基本不变，只是 `frame.waveform` 类型改变。

## 4. 实时采集路径

### 4.1 数据流

```text
AudioRecord.read()
  ├─ 新样本 count 个
  │    ├─ pipeline.record(...)            // 原有录音写入路径，不变
  │    └─ pipeline.appendWaveform(...)    // 新增：追加到 5 秒历史
  ├─ 窗口满 4096 且距上次分析 >= 50 ms
  │    └─ pipeline.analyze(name, window)  // 原有 conflated FFT 窗口
  └─ 窗口滑动 hopSize

分析协程：
  ├─ InputSpectrum.analyze(window) → SpectrumResult（当前时刻频域）
  ├─ WaveformHistory.envelope(1024) → WaveformEnvelope（最近 5 秒）
  ├─ 合成 InputFrame → 主线程 CaptureController.latest
  └─ UI：WaveformTrace + SpectrumTrace
```

### 4.2 `MicrophoneCapture.readInput()` 改动

当前每次 `record.read(window, filled, count, ...)` 得到新样本 `count` 个；在 `pipeline.record(...)` 附近追加：

```kotlin
pipeline.appendWaveform(window, filled, count)
```

必须在每次读取成功后都追加，不能只在触发 FFT 的 50 ms 节流窗口追加，否则 5 秒历史会漏样本。追加操作只是小块内存复制和块 min/max 更新，不执行 FFT、磁盘 IO 或分配大数组。

`pipeline.analyze(name, window)` 的签名和 FFT 步长不变。

### 4.3 `CapturePipeline` 改动

- 私有持有 `WaveformHistory`，容量为 5 秒样本数（可额外留一个 FFT 窗口余量，便于复制尾部）。
- `appendWaveform()` 由采集协程调用；与 `envelope()` 的并发用短临界区保护：
  - 追加时锁内只更新原始环形缓冲和块摘要；
  - 分析时锁内只复制块摘要 / 必要元数据，随后在锁外聚合包络，避免长时间持锁。
- 分析协程每收到一个 `Window`：
  1. `InputSpectrum.analyze(window.pcm)` → `SpectrumResult`；
  2. 读取最新历史和 `envelope(WAVEFORM_COLUMNS)`；
  3. 合成 `InputFrame` 并调用 `onFrame`。
- 频域窗口可能比最新历史晚一帧（≤ 一帧）；这是现有 50 ms 分析节流下的正常延迟。若要严格对齐，可把窗口结束时的样本序号传给历史快照，但不作为首版必做项。
- 频域更新节奏保持现状；不因时域窗口变大而增加 FFT 计算次数。
- 采集停止时 `capture.latest` 保留最后一帧；重新开始采集时 `CaptureController.start()` 清空 `latest`，新 `CapturePipeline` 创建空历史。

### 4.4 生命周期与线程

- 原始 PCM 追加在采集协程；FFT 和包络聚合在 `Dispatchers.Default`；UI 更新在主线程。
- 不在采集线程做 5 秒扫描、FFT、文件 IO 或分配 240k 数组。
- 不改变 `AudioSessionCoordinator` 逻辑；不增加采集锁持有时间。
- `onFrame` 的调用频率仍是现有节流频率；历史包络每帧最多约 1024 列。

## 5. 回放路径

### 5.1 文件读取接口

在 `core/wav/.../WavPcmReader.kt` 增加范围读取（保留原有 `readEndingAt` 供兼容或删除，视调用点而定）：

```kotlin
fun readRange(
    startSample: Long,
    dest: ShortArray,
    destOffset: Int = 0,
    count: Int,
): Int
```

约定：

- `startSample` 是绝对样本下标（文件数据区起点为 0）。
- 读取数量 clamp 到剩余样本和 `dest` 容量，返回实际读取数量。
- **不**对数据区做多余零填充；起始不足由调用方决定。
- 复用 `ByteBuffer`；避免每帧分配与 `fill(0)` 整个 5 秒缓冲。
- 只在单线程（回放分析协程）访问；`RandomAccessFile` 仍不需要额外同步。

### 5.2 `WavAnalysisReader` 改造

新增/改造为一个带缓存的读取器：

- 持有 `WavPcmReader`、`InputSpectrum`、`WaveformHistory(rate, capacitySamples = 10 秒)`。
- 维护逻辑缓存区间 `[oldestSample, newestSample)`；缓存最多 10 秒：
  - 5 秒用于当前窗口显示；
  - 额外 5 秒作为向后拖动缓存，用户在当前播放位置附近前后拖动时尽量零文件 IO。
- `frameAt(milliseconds: Int, columns: Int = WAVEFORM_COLUMNS): InputFrame` 的算法：

```text
target = clamp(ms * rate / 1000, 0, sampleCount)

if target == currentFrameEnd 且已有缓存:
    直接复用缓存生成包络 + 尾部 4096 样本算频域（零 IO）

else if 请求的窗口 [max(0, target - 5s), target) 完全在缓存内:
    从缓存生成包络 + 从缓存复制尾部 4096 样本算频域（零 IO）

else if target > newestSample 且只是正常向前推进:
    追加读取 [newestSample, target)（分块读取；一次或多次 readRange）
    生成包络 + 从缓存尾部取 4096 样本算频域

else:
    清空缓存
    按从 max(0, target - 10s) 到 target 的范围分块加载
    生成包络 + 从缓存尾部取 4096 样本算频域
```

- 实际实现可把“向前推进”简化为：任意 `target > newestSample` 且距离不超过某个阈值（如 10 秒）时只读增量；超过阈值直接重置并加载最近 10 秒，避免一次大跳转读完整段中间音频。
- 起始时读取范围不足 5 秒：`WaveformHistory.envelope()` 返回左侧空白的 `validFrom`；频域仍取当前时刻向前 4096 个样本，文件开头不足 4096 时左侧补零，保持现有 RMS/峰值/频谱起始行为不变。
- 位置 0：没有任何样本时，时域包络为空（`validFrom == columns`），频域仍对 4096 个零样本计算（与现有行为一致，`peakHz = null`）。
- 正在播放时每 50 ms 通常只新增约 2400 个样本；`readRange` 只读取增量，避免每帧重读 5 秒。
- 读取块大小建议 `16,384` 个样本（约 32 KB）；重载 10 秒最多约 30 次顺序读取，正常播放推进通常每帧 1 次小读取。
- 所有文件读取在 IO 线程，`InputFrame` 构造完成后回主线程更新 UI。

### 5.3 `RecordingPlaybackController` 改动

- 保持 `snapshotFlow { seekPosition?.toInt() ?: position }.conflate()` 的节流框架；`frameAt()` 内部已做增量缓存，正常播放不再反复读 5 秒。
- 拖动进度条时 `seekPosition` 会频繁变化：
  - 首版依赖 `conflate()` 与缓存路径；连续拖动如果落在 10 秒缓存内，仅重算包络，无文件 IO。
  - 如果实测拖动仍有卡顿，增加拖动中的短去抖或 `collectLatest` + 约 50–80 ms 延迟；旧请求结果不得覆盖新位置。
- `finishSeek()` 后 `seekPosition` 置空、`position = target`，下一次流发送触发按新位置刷新；暂停时只有 seek 或位置变化才分析，不周期性重算。
- 继续在 IO 调度器运行 `WavAnalysisReader`，不把文件读取移到主线程。
- `close()` 时释放 reader 和 10 秒缓存；页面离开仍由现有生命周期销毁控制器。

## 6. 频域与统计量

- `InputSpectrum` 仍是 4096 点 FFT，`AnalysisConfig.binHz`、`hopSize` 不变。
- 实时：频域输入是当前 4096 点采集窗口。
- 回放：频域输入是当前播放位置向前 4096 个样本（文件开头不足时左侧补零，与现有实现一致）；可复用 10 秒缓存尾部样本，不再单独读一次文件。
- RMS、峰值、clipped、peakHz 继续基于这 4096 个样本计算；不引入 5 秒频谱、平均频谱或频谱历史。
- 频域标题、频谱图、频率轴、峰值标记逻辑不变。
- 时域波形和频域可以共享同一份当前时刻数据来源，但互不改变对方的窗口语义。

## 7. UI 设计

### 7.1 `WaveformTrace`

`ui/.../AnalysisCharts.kt` 中：

- 把 `WaveformTrace(samples: FloatArray?)` 改为接受 `WaveformEnvelope?`（可保留旧重载用于过渡，最终删除）。
- Canvas 仍有满宽、居中零基线；纵轴映射沿用当前满刻度：
  - `top = (1 - max) / 2 * height`
  - `bottom = (1 - min) / 2 * height`
- 对 `i in validFrom until columns` 绘制竖直 min/max 线；`i < validFrom` 跳过（左侧空白）。每列 x 位于列中心。
- 用一次批量绘制（例如复用 `FloatArray` 点集的 `drawRawPoints` 或单条 `Path`）代替逐段创建对象；不要每列创建 `Offset` 列表。
- 横向增加 1 秒网格线，使用现有 `outlineVariant` 等低对比度网格色；基线保持现有样式。
- 不改变 `wavePlotSurface`、卡片高度和布局权重；仅由 `AnalyzerPanels` 调整标题与新增时间轴一行。

### 7.2 时间轴

新增 `WaveformTimeAxis()`（参考 `SpectrumFrequencyAxis` 的 `Layout` 思路）：

- 固定显示 `-5 s`、`-4 s`、`-3 s`、`-2 s`、`-1 s`、`0 s`；右侧 `0 s` 表示当前时刻 / 当前播放位置。
- 标签使用 `bodySmall`，两端对齐以避免越界。
- 回放页右侧 `0 s` 是相对播放位置，绝对时间仍由现有进度文本（`0:12 / 1:30`）显示；时间轴与滑块保持一致。
- 明暗主题下使用主题色，不新增固定的浅色高亮色。

### 7.3 标题和页面接线

- `AnalyzerPanels` 默认标题改为 `输入波形 · 5 s`。
- `RecordingPlaybackScreen` 标题改为 `录音波形 · 5 s`。
- 删除对 `AnalysisConfig.WAVEFORM_MS` 的引用；必要时用共享常量 `WAVEFORM_WINDOW_MS`。
- 频谱卡片标题、RMS/峰值文字、回放控件和底栏按钮保持不变。
- 空状态/无数据时：包络为空，Canvas 只画基线和时间网格；不绘制零值杂波。
- 无障碍：`WaveformTrace` 可增加 `semantics { contentDescription = "最近 5 秒时域波形" }` 之类的描述（输入为单声道），与频谱现有语义约定保持一致；不改变交互控件。

## 8. 性能预算与优化

### 8.1 内存

| 项 | 数量 |
| --- | --- |
| 实时历史原始 PCM（48 kHz × 5 s） | 约 480 KB |
| 实时块摘要（64 样本/块） | 约 15 KB 量级 |
| 回放历史原始 PCM（48 kHz × 10 s） | 约 960 KB |
| 回放块摘要 | 约 30 KB 量级 |
| 单帧包络（1024 列，min + max） | 约 8 KB |
| 读取临时块（16,384 样本） | 约 32 KB |
| 小计（同一页面通常只活跃一个） | 实时约 0.5 MB / 回放约 1 MB |

不保存 5 秒 `FloatArray`（48 kHz 下约 960 KB/帧）。

### 8.2 计算

- 追加：每个新样本更新原始 ring 和当前块 min/max，O(count)，48 kHz 每秒约 4.8 万次更新。
- 包络：
  - 直接扫描 5 秒全部样本：约 24 万次比较/帧，20 fps 约 480 万次/秒；在 ARM 上数量级很小，但作为首版可运行基线。
  - 优化版：用 64 样本块摘要聚合，每帧只合并约 2,400–3,750 个块 + 最多两个边界块的样本扫描；显著低于全量扫描，适合长时间滚动和低功耗。
- 频域 FFT：4096 点、hop 2048 的节奏和开销不变。
- 绘制：每帧最多 1024 条竖直段，使用一次批量 draw 或一个 Path；避免在 Canvas 内创建对象。
- 流控：`CapturePipeline.windows` 继续 `CONFLATED`；回放 `conflate()`；页面不可见（`ON_STOP` / 非 RESUMED）或播放暂停时不重复计算。

### 8.3 回放 IO

- 正常播放：按 50 ms 推进，约 2400 样本/帧，48 kHz 单声道 PCM16 约 4.8 KB/帧（约 96 KB/秒），只读增量。
- 首版错误实现会每帧读取 5 秒：约 480 万样本/秒、9.6 MB/秒；本设计禁止这种路径。
- 10 秒缓存让 5 秒窗口内的向前、向后拖动无需文件 IO；只有离开缓存区间才重置并读取最近 10 秒（约 30 次 32 KB 顺序读取）。
- 读取不 `fill(0)` 240k 大小的目标缓冲；不使用每帧新 `ByteBuffer`/`ShortArray`。

### 8.4 进一步优化（可选，非首版必需）

- 回放拖动频繁时，`collectLatest` 延迟 50–80 ms，或记录每个请求的 generation 并丢弃过期结果。
- 如果以后加入全文件拖动预览，可后台生成低分辨率全文件包络；当前需求不要求。
- 如果波形刷新在低端设备影响帧率，优先保留 20 fps 时域、把频谱刷新降到 10–15 fps；两者数据独立性允许这样做，但不要改变频域窗口定义。
- 如 profiling 显示分配压力，可复用两块包络数组做双缓冲；`InputFrame` 作为状态快照需保证 UI 读到一致数据。

## 9. 边界条件与错误处理

- **采样率**：仅 44.1 / 48 kHz；每个 reader/history 按本次会话或文件采样率创建，不能跨采样率复用缓存。
- **样本不足 5 秒**：`validFrom` 左侧留空；不把短阵列拉伸到全宽。
- **位置 0 / 空文件**：时域空白；频域仍按现有零填充 4096 窗口计算；不新增除零/NaN。
- **文件短于 5 秒**：`newestSample`/`sampleCount` 限制读取范围；结束位置显示最后全部数据（左侧留空）。
- **渲染到文件末尾**：位置 clamp 到 `sampleCount`；不越过文件尾。
- **向后 seek / 快速拖动**：缓存范围检查必须覆盖 `[target - windowSamples, target)`；不在缓存内就重置加载；包络为空/旧帧不覆盖新位置。
- **向前跳跃**：小增量只追加；大跳跃重置到最近 10 秒，避免读过大区间。
- **采集停止与恢复**：停止保留最后 `InputFrame`；重新 `start()` 清空 `latest` 和新历史；页面销毁释放历史/reader。
- **线程**：`WaveformHistory` 本身非线程安全；实时只通过 `CapturePipeline` 的锁/快照访问，回放只在分析协程访问；FFT 工作区仍单协程独占。
- **异常**：回放 `readRange`/`frameAt` 的 `IOException` 继续映射为现有“无法分析此录音”；实时采集取消保持现有异常/停止流程。

## 10. 测试计划

### 10.1 单元测试

新增 `core/dsp` 的 `WaveformHistoryTest`（或等价）：

- 5 秒容量边界：48 kHz / 44.1 kHz 精确样本数；溢出后最旧样本被覆盖。
- 追加连续样本、分块追加、跨块追加后的 min/max 正确性；与暴力扫描结果逐列对比。
- 静音、满幅、`Short.MIN_VALUE` / `Short.MAX_VALUE`、随机数据的包络。
- 0 个样本、少于 5 秒、刚好 5 秒的 `validFrom` 和空白列；右侧对齐。
- 相同窗口多次调用结果一致；清除后从零开始。
- 块摘要路径与全量扫描路径在块边界、列边界一致（允许块量化误差时的精确断言方式需固化在测试中）。

更新 `core/dsp` 的 `InputSpectrumTest`：

- 不再断言 `frame.waveform.size`；验证 `SpectrumResult` 的频谱/峰值/RMS/削波与现有测试一致。
- 频率轴和 4096 FFT 行为不变。

新增 `core/audio` 的 `WavAnalysisReaderTest` / `WavPcmReaderTest`：

- `readRange` 的起点、偏移、超界、文件末尾、短文件读取。
- 44.1 / 48 kHz 临时 WAV：位置 0、<5 秒、5 秒、超过 5 秒、末尾。
- 正常播放推进（模拟 50 ms 步进）与一次性打开对比：包络/频域结果相同。
- 向后/向前拖动：缓存内零 IO 结果正确；缓存外重载结果正确；拖动后最右样本等于目标位置。
- 开头 RMS/峰值零填充行为保持与旧实现一致；时域空白与频域零填充区分正确。

### 10.2 UI / 真机检查

- 实时：开始采集从 0 填到 5 秒，右侧对齐、之后平滑向左滚动；停止保留最后一帧；重新开始清空；44.1 / 48 kHz 都检查。
- 实时：同时观察频谱峰值/RMS/峰值频率与改动前一致；不因时域变长产生卡顿或明显 CPU 升高。
- 回放：位置 0、开头不足 5 秒、跨 5 秒、结尾、短于 5 秒录音；播放推进、暂停、播完。
- 回放：向前/向后拖动；拖动到缓存内应快速，缓存外加载 10 秒不阻塞主线程；时间文本与波形右边缘一致。
- 明暗主题、窄屏、双栏布局（如果分析页支持）、字体放大下标题/时间轴不重叠。
- 观察内存是否稳定在约 1 MB 增量；不出现每帧 GC 抖动；确认文件读取不在主线程。

## 11. 实施拆分

建议按可独立验证的提交拆分：

1. **DSP 基础**
   - `core/dsp` 增加 `WaveformEnvelope`、`WaveformHistory` 及单元测试。
   - 引入 `WAVEFORM_WINDOW_MS`、`WAVEFORM_COLUMNS`、块常量。
2. **分析数据模型**
   - `InputSpectrum.analyze` 返回值拆分 / `InputFrame` 调整；更新 `InputSpectrumTest`。
3. **实时链路**
   - `MicrophoneCapture.readInput` 追加历史样本；
   - `CapturePipeline` 增加历史、锁/快照、合成 `InputFrame`；
   - 保持现有 FFT 与录像路径；构建并跑核心测试。
4. **回放链路**
   - `WavPcmReader.readRange`；
   - `WavAnalysisReader` 10 秒缓存、增量读取、任意位置包络/FFT 尾部；
   - `RecordingPlaybackController` 接线与拖动验证。
5. **UI**
   - `WaveformTrace` 改为 `WaveformEnvelope`；
   - `AnalyzerPanels` 时间轴、标题；`RecordingPlaybackScreen` 标题；
   - 删除 `AnalysisConfig.WAVEFORM_MS` 引用与旧 40 ms 路径。
6. **文档与验证**
   - 更新 `docs/AUDIO-ARCHITECTURE.md` 的 40 ms / 左侧补零描述；
   - README 功能列表补充 5 秒时域波形（实现后）；
   - 真机验证、性能记录和发布说明。

## 12. 文档与兼容性影响

- **磁盘格式**：不改变 WAV 文件头、PCM16 写入、录音恢复、播放文件读取格式；不改变预设 JSON、设置键名。
- **公开 API**：`InputFrame.waveform` 从 `FloatArray` 变为 `WaveformEnvelope`；移除 `AnalysisConfig.WAVEFORM_MS`/`waveformSamples`；`InputSpectrum.analyze()` 结果拆分；`WaveformTrace` 入参变更。所有调用点在 `:app`、`:ui` 和测试中同步更新。
- **文档**：`docs/AUDIO-ARCHITECTURE.md` 当前写着“波形只显示最近 40 ms”“开头不足时左侧补零”；实现后改为“时域显示最近 5 秒包络，开头不足左侧留空；频域/RMS 基于当前 4096 样本窗口，开头不足按现有逻辑零填充”。本设计文档作为实现依据，可加入该文档链接。
- **版本**：设计阶段不提升版本号；落地后再按发布流程更新 `versionName`/`versionCode` 和 README。

## 13. 待确认的细节

默认按以下选择实现，如无异议不再单独确认：

1. **回放时间轴也使用相对刻度 `-5 s..0 s`**（右侧为当前播放位置），绝对时间由现有 `当前 / 总时长` 文本提供；如果希望回放轴显示绝对时间刻度，可改为 `m:ss` 标签但仍保持右边缘为播放位置。
2. **不足 5 秒时域左侧留空**，不显示 0 振幅零线；频域开头 RMS 仍保持现有零填充行为，避免改变已有读数。
3. **回放缓存 10 秒**（约 1 MB）用于减少拖动 IO；如果后续内存预算更紧，可降为 5 秒，代价是向后拖动需要重新读文件。
4. **包络列数 1024**；如果高分辨率平板需要，可按实际画布宽度在 512–2048 间选择，但必须在性能测试中确认。
