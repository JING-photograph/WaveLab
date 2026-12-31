@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import com.freqgen.ui.AppLayout
import com.freqgen.ui.SettingsPage
import com.freqgen.ui.softCardShadow
import com.freqgen.ui.darkCardBorder

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.Locale

@Composable
internal fun LicensesScreen(layout: AppLayout, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val licenseText = remember {
        context.resources.openRawResource(R.raw.apache_license)
            .bufferedReader()
            .use { it.readText() }
    }
    val licenseBlocks = remember(licenseText) {
        licenseText.replace("\r\n", "\n")
            .split(Regex("\\n\\s*\\n"))
            .map { block ->
                block.lines().joinToString(" ") { it.trim() }
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            .filter { it.isNotEmpty() }
    }
    SettingsPage("开源许可", layout, onBack) {
        Text(
            text = "开源组件均以 Apache License 2.0 授权",
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            color = cs.surface,
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().softCardShadow(),
            border = darkCardBorder(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LicenseItem(
                    name = "Jetpack Compose",
                    detail = "ui · foundation · runtime · material3",
                )
                LicenseItem(
                    name = "AndroidX",
                    detail = "activity · core · lifecycle 等",
                )
                LicenseItem(
                    name = "Kotlin",
                    detail = "标准库与 kotlinx.coroutines",
                )
                Text(
                    text = "传递依赖同样适用 Apache 2.0",
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SectionTitle("Apache License 2.0")
        Surface(
            color = cs.surface,
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().softCardShadow(),
            border = darkCardBorder(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val sectionPattern = remember { Regex("^(\\d+\\.\\s[^.]+\\.)\\s*(.*)$") }
                licenseBlocks.forEachIndexed { index, block ->
                    val isDocTitle = index == 0
                    val isTermsTitle = block.startsWith("TERMS AND CONDITIONS")
                    val isAppendix = block.startsWith("END OF TERMS") ||
                        block.startsWith("APPENDIX")
                    val section = sectionPattern.matchEntire(block)
                    if (section != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = section.groupValues[1],
                                modifier = Modifier.fillMaxWidth(),
                                color = cs.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start,
                            )
                            if (section.groupValues[2].isNotEmpty()) {
                                Text(
                                    text = section.groupValues[2],
                                    modifier = Modifier.fillMaxWidth(),
                                    color = cs.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = block,
                            modifier = Modifier.fillMaxWidth(),
                            color = cs.onSurfaceVariant,
                            fontSize = if (isDocTitle) 15.sp else 12.sp,
                            lineHeight = if (isDocTitle) 20.sp else 18.sp,
                            fontWeight = if (isDocTitle || isTermsTitle || isAppendix) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            textAlign = if (isDocTitle || isTermsTitle) {
                                TextAlign.Center
                            } else {
                                TextAlign.Start
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun LicenseItem(name: String, detail: String) {
    val cs = MaterialTheme.colorScheme
    Column {
        Text(
            text = name,
            color = cs.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = detail,
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
