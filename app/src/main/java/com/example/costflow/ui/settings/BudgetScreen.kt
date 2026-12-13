package com.example.costflow.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.TxDisplay
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.CategoryBudget
import com.example.costflow.data.local.TxType
import com.example.costflow.ui.components.CategoryIcon
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.toLocalDate
import kotlinx.coroutines.launch
import java.time.YearMonth

/** 对应 iOS BudgetView：年度/月度总预算 + 分类预算 + 进度配色 + 复制上月 */
@Composable
fun BudgetScreen(repo: CostFlowRepository, onBack: () -> Unit) {
    val currentMonth = remember { YearMonth.now() }
    var ym by remember { mutableStateOf(currentMonth) }
    val canNext = ym < currentMonth
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val categories by repo.categories.collectAsState(initial = emptyList<Category>())
    val txns by repo.transactions.collectAsState(initial = emptyList<TxDisplay>())
    val monthBudgets by remember(ym.year, ym.monthValue) {
        repo.budgetsFor(ym.year, ym.monthValue)
    }.collectAsState(initial = emptyList<CategoryBudget>())
    val yearBudgets by remember(ym.year) {
        repo.budgetsFor(ym.year, 0)
    }.collectAsState(initial = emptyList<CategoryBudget>())

    val roots = categories.filter { it.isRoot && it.type == TxType.EXPENSE }
        .sortedBy { it.sortOrder }

    val monthTxns = txns.filter { tx ->
        tx.isExpense && tx.date.toLocalDate().let {
            it.year == ym.year && it.monthValue == ym.monthValue
        }
    }
    val monthExpense = monthTxns.sumOf { it.amountMinor }
    val monthByRoot = monthTxns.groupBy { it.rootName }
        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    val yearExpense = txns.filter {
        it.isExpense && it.date.toLocalDate().year == ym.year
    }.sumOf { it.amountMinor }

    val monthTotal = monthBudgets.firstOrNull { it.categoryId == null }?.amountMinor
    val yearTotal = yearBudgets.firstOrNull { it.categoryId == null }?.amountMinor
    val categoryBudgetOf = monthBudgets.filter { it.categoryId != null }
        .associateBy { it.categoryId }

    var editing by remember { mutableStateOf<BudgetTarget?>(null) }

    Column(Modifier.fillMaxSize().background(UiTokens.PageBackground)) {
        ManageTopBar("预算管理", onBack)

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = { ym = ym.minusMonths(1) }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月")
            }
            Text(
                "${ym.year}年${ym.monthValue}月",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.widthIn(min = 130.dp)
            )
            IconButton(onClick = { if (canNext) ym = ym.plusMonths(1) }, enabled = canNext) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "下个月",
                    tint = if (canNext) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }

        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                BudgetCard(
                    title = "${ym.year} 年度总预算",
                    limit = yearTotal,
                    spent = yearExpense,
                    onClick = { editing = BudgetTarget.YearTotal }
                )
                Spacer(Modifier.height(10.dp))
                BudgetCard(
                    title = "本月总预算",
                    limit = monthTotal,
                    spent = monthExpense,
                    onClick = { editing = BudgetTarget.MonthTotal }
                )
                Spacer(Modifier.height(16.dp))
                Text("分类预算", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
            }

            items(roots, key = { it.id }) { root ->
                val limit = categoryBudgetOf[root.id]?.amountMinor
                val spent = monthByRoot[root.name] ?: 0L
                CategoryBudgetRow(
                    category = root,
                    limit = limit,
                    spent = spent,
                    onEdit = { editing = BudgetTarget.Category(root.id, root.name) },
                    onRemove = {
                        scope.launch {
                            repo.removeBudget(ym.year, ym.monthValue, root.id)
                        }
                    }
                )
                Spacer(Modifier.height(6.dp))
            }

            item {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val n = repo.copyBudgetsFromPreviousMonth(ym.year, ym.monthValue)
                            Toast.makeText(
                                context,
                                if (n > 0) "已复制上月 $n 条预算" else "上月没有可复制的预算",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("复制上月预算") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    editing?.let { target ->
        val (title, current) = when (target) {
            is BudgetTarget.YearTotal -> "${ym.year} 年度总预算" to yearTotal
            is BudgetTarget.MonthTotal -> "本月总预算" to monthTotal
            is BudgetTarget.Category -> target.name to categoryBudgetOf[target.id]?.amountMinor
        }
        BudgetEditDialog(
            title = title,
            initialMinor = current,
            onDismiss = { editing = null },
            onConfirm = { minor ->
                scope.launch {
                    when (target) {
                        is BudgetTarget.YearTotal -> repo.setBudget(ym.year, 0, null, minor)
                        is BudgetTarget.MonthTotal ->
                            repo.setBudget(ym.year, ym.monthValue, null, minor)
                        is BudgetTarget.Category ->
                            repo.setBudget(ym.year, ym.monthValue, target.id, minor)
                    }
                    editing = null
                }
            },
            onDelete = if (target is BudgetTarget.Category && current != null) {
                {
                    scope.launch {
                        repo.removeBudget(ym.year, ym.monthValue, (target as BudgetTarget.Category).id)
                        editing = null
                    }
                }
            } else null
        )
    }
}

private sealed interface BudgetTarget {
    data object YearTotal : BudgetTarget
    data object MonthTotal : BudgetTarget
    data class Category(val id: Long, val name: String) : BudgetTarget
}

@Composable
private fun BudgetCard(
    title: String,
    limit: Long?,
    spent: Long,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        colors = CardDefaults.cardColors(containerColor = UiTokens.Card)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.bodyMedium,
                    color = UiTokens.SecondaryText)
                Spacer(Modifier.weight(1f))
                Text(
                    if (limit == null) "点击设置" else "预算 ¥${formatAmountMinor(limit)}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "已支出 ¥${formatAmountMinor(spent)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = progressColor(spent, limit)
            )
            Spacer(Modifier.height(8.dp))
            ProgressBar(spent, limit)
            if (limit != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "剩余 ¥${formatAmountMinor(limit - spent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CategoryBudgetRow(
    category: Category,
    limit: Long?,
    spent: Long,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        colors = CardDefaults.cardColors(containerColor = UiTokens.Card)
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIcon(category.icon, category.color, 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(category.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "已支出 ¥${formatAmountMinor(spent)}" +
                        if (limit != null) " / ¥${formatAmountMinor(limit)}" else " · 未设预算",
                    style = MaterialTheme.typography.labelSmall,
                    color = progressColor(spent, limit)
                )
                Spacer(Modifier.height(6.dp))
                ProgressBar(spent, limit)
            }
            if (limit != null) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onRemove) {
                    Text("清除", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(spent: Long, limit: Long?) {
    val ratio = if (limit == null || limit <= 0L) 0f
    else (spent.toFloat() / limit).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(UiTokens.TrackBackground)
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio)
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(progressColor(spent, limit))
        )
    }
}

@Composable
private fun progressColor(spent: Long, limit: Long?): Color = when {
    limit == null || limit <= 0L -> MaterialTheme.colorScheme.onSurfaceVariant
    spent > limit -> ExpenseRed
    spent.toFloat() >= limit * 0.8f -> Color(0xFFF9A825)
    else -> IncomeGreen
}

@Composable
private fun BudgetEditDialog(
    title: String,
    initialMinor: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    onDelete: (() -> Unit)?
) {
    var text by remember {
        mutableStateOf(initialMinor?.let { formatAmountMinor(it) } ?: "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = UiTokens.Card,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("预算金额（元）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (onDelete != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDelete) {
                        Text("清除该分类预算", color = ExpenseRed)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = (text.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val minor = ((text.toDoubleOrNull() ?: 0.0) * 100).toLong()
                    onConfirm(minor)
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
