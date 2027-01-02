package com.freqgen.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.VerticalDivider
import com.freqgen.audio.Stage
import com.freqgen.dsp.InputFrame
import com.freqgen.dsp.LevelReading
import com.freqgen.dsp.MAX_CALIBRATION_SPREAD_DB
import com.freqgen.dsp.MeterFault
import com.freqgen.ui.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private fun decimal(value: Double) = String.format(Locale.ROOT, "%.1f", value)

@Composable
internal fun MeterReadout(
    frame: InputFrame?,
    reading: LevelReading?,
    offset: Double?,
    status: String,
    compact: Boolean,
    open: (() -> Unit)? = null,
) {
    val value = reading?.slowDbfs?.let { decimal(it + (offset ?: 0.0)) } ?: "—"
    val unit = if (offset == null) "dBFS" else "dB SPL"
    val caption = when {
        reading == null -> "分贝仪 · 慢速"
        reading.fault == MeterFault.CLIPPING -> "削波 · 读数无效"
        reading.fault == MeterFault.SILENCE -> "无有效输入"
        offset == null -> "慢速 · 未校准"
        reading.warmingUp -> "估算 · 稳定中"
        else -> "慢速 · 估算"
    }
    AnalyzerReadout(status, frame, compact, value, unit, caption,
        clipping = reading?.fault == MeterFault.CLIPPING, open = open)
}

@Composable
private fun AnalyzerReadout(
    status: String,
    frame: InputFrame?,
    compact: Boolean,
    value: String,
    unit: String,
    caption: String,
    clipping: Boolean = false,
    open: (() -> Unit)? = null,
) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    WaveCard(verticalPadding = if (compact) 4.dp else 8.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                status, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = if (compact) typography.bodySmall else typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (open != null) {
                Spacer(Modifier.width(6.dp))
                WaveTonalButton(
                    onClick = open,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    SettingsGearGlyph(Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("校准", style = typography.labelLarge, maxLines = 1)
                }
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    value, Modifier.alignByBaseline(),
                    style = if (compact) typography.headlineSmall else typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(unit, Modifier.alignByBaseline(), style = typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Text(caption, color = if (clipping) colors.error else colors.onSurfaceVariant,
                style = typography.labelMedium)
        }
        WaveDivider(if (compact) 3.dp else 8.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LevelStat("RMS", frame?.rms, false)
            VerticalDivider(Modifier.height(16.dp))
            LevelStat("峰值", frame?.peak, frame?.clipped == true)
        }
    }
}

@Composable
private fun RowScope.LevelStat(label: String, db: Float?, clipped: Boolean) {
    val colors = MaterialTheme.colorScheme
    val value = db?.takeIf { it.isFinite() }?.let { decimal(it.toDouble()) } ?: "—"
    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        val narrow = maxWidth < 134.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale
        Text(
            "$label${if (narrow) "\n" else "  "}$value dBFS",
            modifier = if (clipped) Modifier.semantics { stateDescription = "疑似削波" } else Modifier,
            style = MaterialTheme.typography.bodySmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = if (clipped) colors.error else colors.onSurface,
        )
    }
}

@Composable
internal fun MeterSheet(capture: CaptureController, onDismiss: () -> Unit) {
    val calibration = capture.calibration
    val input = capture.latest?.input
    val session by LocalContext.current.engine.session.collectAsState()
    val output = session.stage != Stage.IDLE && session.stage != Stage.FAILED
    val canMeasure = input != null && !output
    var request by remember(input) { mutableStateOf(0L) }
    var reference by remember(input) { mutableStateOf("") }
    var calibrator by remember(input) { mutableStateOf(false) }
    val referenceDb = reference.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..180.0 }
    val reading = capture.latest?.level?.calibration?.takeIf { it.id == request }
    val stored = calibration.stored

    fun cancel() {
        calibration.cancel()
        request = 0L
    }
    DisposableEffect(calibration) { onDispose { calibration.cancel() } }
    LaunchedEffect(canMeasure) { if (!canMeasure) cancel() }

    WaveSheet(title = "分贝仪校准", onDismiss = onDismiss) {
        WaveCard(verticalPadding = 12.dp, spacing = 6.dp) {
            Text(input?.let { "${it.name} · ${it.rate} Hz · ${it.sourceLabel}" } ?: "等待麦克风输入",
                fontWeight = FontWeight.SemiBold)
            Text(
                "未加权 · 慢速 1 秒。校准前显示数字电平，校准后估算声压级。单点校准无法修正频响和自动增益。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        when {
            !canMeasure -> WaveCard {
                Text(when {
                    output -> "请先停止发生器输出，再使用独立声源校准。"
                    else -> "无法识别当前麦克风，请重新采集。"
                })
            }
            request == 0L -> {
                if (stored != null) {
                    ProfileCard(calibration, stored, onDismiss)
                }
                WaveCard(verticalPadding = 12.dp, spacing = 10.dp) {
                    if (input != null && !input.builtIn) {
                        WaveSegmentedControl(
                            options = listOf("参考声级计", "声校准器"),
                            selectedIndex = if (calibrator) 1 else 0,
                            onSelect = { calibrator = it == 1; reference = "" },
                        )
                    } else {
                        Text("参考声级计", fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        if (calibrator) "请确认外接测量麦克风匹配校准器腔体，按证书输入校准声级。"
                        else "手机麦克风与参考表靠近放置，使用稳定的 1 kHz 独立声源。参考表选择未加权或 Z 计权、慢速，输入实际读数。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    WaveNumberField(
                        value = reference,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() || c == '.' || c == ',' }) reference = it },
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = if (calibrator) "校准器声级（dB SPL）" else "参考表读数（dB SPL）",
                    )
                }
                WaveButton(
                    onClick = { request = calibration.start() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = referenceDb != null,
                ) { Text("测量 10 秒") }
            }
            else -> {
                val measured = reading?.measuredDbfs
                val fault = reading?.fault
                WaveCard(verticalPadding = 12.dp, spacing = 8.dp) {
                    when {
                        fault != null -> Text(when (fault) {
                            MeterFault.CLIPPING -> "输入削波，请降低声级后重新测量。"
                            MeterFault.SILENCE -> "没有有效输入，请检查麦克风。"
                            MeterFault.UNSTABLE -> "各秒读数相差超过 $MAX_CALIBRATION_SPREAD_DB dB，请保持声源稳定后重测。"
                        })
                        measured != null && referenceDb != null -> {
                            Text("参考声级  ${decimal(referenceDb)} dB SPL")
                            Text("实测电平  ${decimal(measured)} dBFS")
                            Text("校准偏移  ${decimal(reading.offsetFor(referenceDb))} dB", fontWeight = FontWeight.SemiBold)
                            Text("保存后请换一个声级复核。", style = MaterialTheme.typography.bodySmall)
                        }
                        else -> {
                            val progress = reading?.progress ?: 0f
                            Text("保持声源稳定，测量期间请勿移动麦克风。")
                            WaveProgress(progress, "${(progress * 10).toInt()} / 10 秒")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WaveSecondaryButton(onClick = { cancel() }, modifier = Modifier.weight(1f)) {
                        Text(if (measured == null && fault == null) "取消测量" else "重新测量")
                    }
                    if (measured != null && referenceDb != null) {
                        WaveButton(onClick = {
                            calibration.save(reading, referenceDb, calibrator)
                            onDismiss()
                        }, modifier = Modifier.weight(1f)) { Text("保存校准") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(calibration: MeterCalibration, profile: MeterProfile, onDismiss: () -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    WaveCard(verticalPadding = 12.dp, spacing = 6.dp) {
        val method = if (profile.calibrator) "声校准器" else "参考声级计"
        val date = DateFormat.getDateInstance().format(Date(profile.calibratedAt))
        Text("$method · $date", fontWeight = FontWeight.SemiBold)
        Text("参考 ${decimal(profile.reference)} dB SPL · 偏移 ${decimal(profile.offset)} dB")
        if (calibration.active == null && !deleting) {
            Text("请确认是同一支外接麦克风，且增益未变。", style = MaterialTheme.typography.bodySmall)
            WaveButton(onClick = { calibration.restore(); onDismiss() }) { Text("确认并沿用校准") }
        }
        if (deleting) Text("删除此输入的校准记录？")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WaveTonalButton(onClick = {
                if (deleting) calibration.remove() else deleting = true
            }) { Text(if (deleting) "确认删除" else "删除校准") }
            if (deleting) WaveButton(onClick = { deleting = false }) { Text("取消") }
        }
    }
}
