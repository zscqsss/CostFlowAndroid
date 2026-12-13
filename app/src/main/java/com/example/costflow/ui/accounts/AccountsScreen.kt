package com.example.costflow.ui.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.costflow.data.AccountDisplay
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.PersonSummary
import com.example.costflow.data.local.DatabaseProvider
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.CategoryIcon
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.loan.LoanScreen
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.util.formatAmountMinor

/** 对应 iOS AccountsView：净资产 + 借还入口 + 账户余额卡片 */
@Composable
fun AccountsScreen() {
    val repo = remember { CostFlowRepository(DatabaseProvider.get()) }
    val accounts by repo.accountDisplays.collectAsState(initial = emptyList<AccountDisplay>())
    val summaries by repo.personSummaries.collectAsState(initial = emptyList<PersonSummary>())
    val total = accounts.sumOf { it.balanceMinor }
    var loanOpen by remember { mutableStateOf(false) }

    if (loanOpen) {
        LoanScreen(repo) { loanOpen = false }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(UiTokens.PageBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("净资产", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                formatAmountMinor(total),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = if (total >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
            )
        }

        Spacer(Modifier.height(8.dp))

        LoanEntryCard(summaries) { loanOpen = true }

        Spacer(Modifier.height(14.dp))
        Text(
            "账户余额",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = UiTokens.SecondaryText,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )

        accounts.forEach { account ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                colors = CardDefaults.cardColors(
                    containerColor = UiTokens.Card
                )
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIcon(account.icon, account.color, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(account.name, fontWeight = FontWeight.Medium)
                        Text(
                            "${account.count} 笔记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        formatAmountMinor(account.balanceMinor),
                        fontWeight = FontWeight.Bold,
                        color = if (account.balanceMinor >= 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            ExpenseRed
                        }
                    )
                }
            }
        }

        if (accounts.isEmpty()) {
            Text("暂无账户", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 借还入口：独立统计，不进入账户余额与日常收支 */
@Composable
private fun LoanEntryCard(summaries: List<PersonSummary>, onClick: () -> Unit) {
    val receivable = summaries.sumOf { it.receivableMinor }
    val payable = summaries.sumOf { it.payableMinor }
    val feedback = pressFeedback()

    CardGroup(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .pressable(feedback, onClick)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(UiTokens.BrandSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    tint = BrandBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "借款还款",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (summaries.isEmpty()) "单独记录与统计，不计入日常收支"
                    else "${summaries.size} 位往来对象 · 待收回 ${formatAmountMinor(receivable)} · 待偿还 ${formatAmountMinor(payable)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = UiTokens.SecondaryText,
                    maxLines = 1
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = UiTokens.SecondaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
