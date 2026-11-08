package com.acong.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acong.app.BuildConfig
import com.acong.app.ui.theme.AppTheme
import com.acong.app.ui.theme.GlassPanel
import com.acong.app.ui.theme.MoneyText

@Composable
fun SettingsScreen(
    totalBalanceText: String,
    budgetText: String,
    manualBackupDirText: String,
    webDavConfigured: Boolean,
    onEditBalance: () -> Unit,
    onEditBudget: () -> Unit,
    onManageCategories: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onBackupNow: () -> Unit,
    onExportCsv: () -> Unit,
    onWebDav: () -> Unit,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }

        item { SectionLabel("总余额") }

        item {
            SettingsCard {
                SettingRow(
                    title = "当前总余额",
                    // 金额本身放到右侧 hint 里，副标题只说明这一行能干什么
                    subtitle = if (amountsHidden) "当前已隐藏金额" else "点击校准实际总额",
                    hint = if (amountsHidden) "¥ ****" else "¥ $totalBalanceText",
                    hintIsMoney = true,
                    onClick = if (amountsHidden) onToggleAmounts else onEditBalance
                )
            }
        }

        item { SectionLabel("记账") }

        item {
            SettingsCard {
                SettingRow(
                    title = "月度预算",
                    subtitle = if (budgetText == "未设置") "未设置，点击添加" else "本月上限",
                    hint = if (budgetText == "未设置") "设置" else "¥ $budgetText",
                    onClick = onEditBudget
                )
                RowDivider()
                SettingRow(
                    title = "分类管理",
                    subtitle = "添加或删除支出分类",
                    hint = "管理",
                    onClick = onManageCategories
                )
            }
        }

        item { SectionLabel("数据") }

        item {
            SettingsCard {
                SettingRow(
                    title = "立即备份",
                    subtitle = "保存到应用私有目录",
                    hint = "备份",
                    onClick = onBackupNow
                )
                if (manualBackupDirText.isNotBlank()) {
                    RowDivider()
                    SettingRow(
                        title = "本次备份目录",
                        subtitle = manualBackupDirText,
                        hint = "",
                        onClick = null
                    )
                }
                RowDivider()
                SettingRow(
                    title = "导出备份",
                    subtitle = "保存为 JSON 文件",
                    hint = "导出",
                    onClick = onBackup
                )
                RowDivider()
                SettingRow(
                    title = "恢复备份",
                    subtitle = "从 JSON 文件恢复",
                    hint = "恢复",
                    onClick = onRestore
                )
                RowDivider()
                SettingRow(
                    title = "导出 CSV",
                    subtitle = "Excel / Numbers 可直接打开",
                    hint = "导出",
                    onClick = onExportCsv
                )
            }
        }

        item {
            SettingsCard {
                SettingRow(
                    title = "WebDAV 网盘备份",
                    subtitle = if (webDavConfigured) {
                        "已配置 · 换机后可直接恢复"
                    } else {
                        "坚果云 / Nextcloud 等，建议使用 HTTPS"
                    },
                    hint = if (webDavConfigured) "已配置" else "配置",
                    onClick = onWebDav
                )
            }
        }

        item { SectionLabel("其他") }

        item {
            SettingsCard {
                SettingRow(
                    title = "关于",
                    subtitle = "啊葱 v${BuildConfig.VERSION_NAME}\n自豪的由葱油饼用AI开发完成！",
                    hint = "",
                    onClick = null
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingsCard(
    content: @Composable ColumnScope.() -> Unit
) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        content()
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun ColumnScope.SettingRow(
    title: String,
    subtitle: String,
    hint: String,
    hintIsMoney: Boolean = false,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (hint.isNotBlank()) {
            if (hintIsMoney) {
                // 余额是这一页最重要的数字，等宽 + 加粗，和其他「管理 / 导出」区分开
                MoneyText(
                    text = hint,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .height(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SettingsScreenPreview() {
    AppTheme {
        SettingsScreen(
            totalBalanceText = "9,846.00",
            budgetText = "未设置",
            manualBackupDirText = "",
            webDavConfigured = false,
            onEditBalance = {},
            onEditBudget = {},
            onManageCategories = {},
            onBackup = {},
            onRestore = {},
            onBackupNow = {},
            onExportCsv = {},
            onWebDav = {},
            amountsHidden = false,
            onToggleAmounts = {}
        )
    }
}
