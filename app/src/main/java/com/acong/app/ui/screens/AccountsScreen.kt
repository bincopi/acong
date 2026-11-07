package com.acong.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acong.app.data.AccountType
import com.acong.app.ui.model.AccountUiItem
import com.acong.app.ui.theme.AppColors
import com.acong.app.ui.theme.AppTheme
import com.acong.app.ui.theme.GlassPanel

/**
 * 账户页：合计余额 + 各账户余额 + 账户相关操作。
 *
 * 之前底栏这一格是「余额」，点开只是弹「校准总余额」——导航栏里放一个写操作，
 * 语义容易误解；而且账户管理/新建转账在 v0.8.0 之后彻底没有入口。
 * 现在这一格承担真正的目的地：看余额、管账户、转账。
 */
@Composable
fun AccountsScreen(
    accounts: List<AccountUiItem>,
    totalBalanceText: String,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit,
    onManageAccounts: () -> Unit,
    onNewTransfer: () -> Unit,
    onEditBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TotalBalanceCard(
                totalBalanceText = totalBalanceText,
                accountCount = accounts.size,
                amountsHidden = amountsHidden,
                onToggleAmounts = onToggleAmounts
            )
        }

        item {
            Text(
                text = "账户",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                if (accounts.isEmpty()) {
                    Text(
                        text = "还没有账户，点下面的「管理账户」添加一个",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp)
                    )
                } else {
                    accounts.forEachIndexed { index, account ->
                        AccountRow(
                            account = account,
                            amountsHidden = amountsHidden,
                            onClick = onManageAccounts
                        )
                        if (index != accounts.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                ActionRow(
                    title = "管理账户",
                    subtitle = "新增、改名、删除账户",
                    onClick = onManageAccounts
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                ActionRow(
                    title = "新建转账",
                    subtitle = if (accounts.size >= 2) {
                        "在两个账户之间转移，不计入收支"
                    } else {
                        "至少需要 2 个账户"
                    },
                    enabled = accounts.size >= 2,
                    onClick = onNewTransfer
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                ActionRow(
                    title = "校准合计余额",
                    subtitle = "把合计余额调整到实际金额，不计入收支",
                    onClick = onEditBalance
                )
            }
        }

        item {
            Text(
                text = "合计余额 = 各账户初始余额 + 收入 − 支出 + 余额调整",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TotalBalanceCard(
    totalBalanceText: String,
    accountCount: Int,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit
) {
    GlassPanel(
        // 整卡可点：只挂在金额文字上时点击区域太小
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleAmounts() },
        shape = RoundedCornerShape(30.dp),
        tint = AppColors.Leaf,
        tintEnd = AppColors.LeafJade,
        strongTint = true,
        contentColor = Color.White,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Text(
            text = "合计余额",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (amountsHidden) "¥ ****" else "¥ $totalBalanceText",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = buildString {
                append("$accountCount 个账户")
                append(" · ")
                append(if (amountsHidden) "点击显示" else "点击隐藏")
            },
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun AccountRow(
    account: AccountUiItem,
    amountsHidden: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = account.name.take(1).ifBlank { "账" },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.size(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = account.displayName,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "${account.recordCount} 笔",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = if (amountsHidden) "¥ ****" else "¥ ${account.balanceText}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                }
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

private val previewAccounts = listOf(
    AccountUiItem(
        id = 1,
        name = "工资卡",
        type = AccountType.BANK_CARD,
        balanceText = "8200.00",
        recordCount = 12
    ),
    AccountUiItem(
        id = 2,
        name = "日常卡",
        type = AccountType.BANK_CARD,
        balanceText = "1246.00",
        recordCount = 38
    ),
    AccountUiItem(
        id = 3,
        name = "现金",
        type = AccountType.CASH,
        balanceText = "400.00",
        recordCount = 5
    )
)

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun AccountsScreenPreview() {
    AppTheme {
        AccountsScreen(
            accounts = previewAccounts,
            totalBalanceText = "9846.00",
            amountsHidden = false,
            onToggleAmounts = {},
            onManageAccounts = {},
            onNewTransfer = {},
            onEditBalance = {}
        )
    }
}
