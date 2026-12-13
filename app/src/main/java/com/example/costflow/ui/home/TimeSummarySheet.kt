package com.example.costflow.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.costflow.data.TxDisplay
import com.example.costflow.ui.components.TransactionRow
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.toLocalDate
import java.time.LocalDate
import java.time.YearMonth

private enum class SummaryLevel { DAY, MONTH, YEAR, ALL }

/**
 * 对应 iOS TimeSummarySheet：日 ⇄ 月 ⇄ 年 ⇄ 历年四层下钻。
 * 点标题上卷一层，点网格格子下钻一层；所有切换禁止进入未来。
 */
@Composable
fun TimeSummarySheet(
    txns: List<TxDisplay>,
    initialDate: LocalDate,
    onDismiss: () -> Unit
) {
    val nowMonth = remember { YearMonth.now() }
    var level by remember { mutableStateOf(SummaryLevel.DAY) }
    var anchorMonth by remember { mutableStateOf(YearMonth.from(initialDate)) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(initialDate) }

    val canNext = anchorMonth < nowMonth

    val expenseByDate = remember(txns) {
        txns.filter { it.isExpense }.groupBy { it.date.toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    }
    val incomeByDate = remember(txns) {
        txns.filter { !it.isExpense }.groupBy { it.date.toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    }
    val expenseByMonth = remember(txns) {
        txns.filter { it.isExpense }.groupBy {
            YearMonth.from(it.date.toLocalDate())
        }.mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    }
    val expenseByYear = remember(txns) {
        txns.filter { it.isExpense }.groupBy { it.date.toLocalDate().year }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    }
    val incomeByYear = remember(txns) {
        txns.filter { !it.isExpense }.groupBy { it.date.toLocalDate().year }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)
        ) {
            Column(Modifier.padding(16.dp)) {
                // 标题栏：点标题上卷一层
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            when (level) {
                                SummaryLevel.DAY -> {
                                    anchorMonth = anchorMonth.minusMonths(1)
                                    selectedDay = null
                                }
                                SummaryLevel.MONTH -> anchorMonth = anchorMonth.minusYears(1)
                                else -> {}
                            }
                        },
                        enabled = level == SummaryLevel.DAY || level == SummaryLevel.MONTH
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "上一段")
                    }
                    TextButton(
                        onClick = {
                            level = when (level) {
                                SummaryLevel.DAY -> SummaryLevel.MONTH
                                SummaryLevel.MONTH -> SummaryLevel.YEAR
                                SummaryLevel.YEAR -> SummaryLevel.ALL
                                SummaryLevel.ALL -> SummaryLevel.YEAR
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            when (level) {
                                SummaryLevel.DAY -> "${anchorMonth.year}年${anchorMonth.monthValue}月"
                                SummaryLevel.MONTH -> "${anchorMonth.year}年"
                                SummaryLevel.YEAR -> "年份"
                                SummaryLevel.ALL -> "历年总览"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(
                        onClick = {
                            when (level) {
                                SummaryLevel.DAY ->
                                    if (canNext) {
                                        anchorMonth = anchorMonth.plusMonths(1)
                                        selectedDay = null
                                    }
                                SummaryLevel.MONTH -> {
                                    val next = anchorMonth.plusYears(1)
                                    if (next.year <= nowMonth.year) anchorMonth = next
                                }
                                else -> {}
                            }
                        },
                        enabled = (level == SummaryLevel.DAY || level == SummaryLevel.MONTH) && canNext
                    ) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "下一段",
                            tint = if (canNext) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("完成") }
                }

                Text(
                    when (level) {
                        SummaryLevel.DAY -> "点标题查看月度 → 年度 → 历年"
                        SummaryLevel.MONTH -> "点月份下钻到日历"
                        SummaryLevel.YEAR -> "点年份下钻到月份"
                        SummaryLevel.ALL -> "点年份下钻"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                val totalExpense = when (level) {
                    SummaryLevel.DAY -> expenseByDate.filter {
                        YearMonth.from(it.key) == anchorMonth
                    }.values.sum()
                    SummaryLevel.MONTH -> expenseByMonth.filter {
                        it.key.year == anchorMonth.year
                    }.values.sum()
                    else -> expenseByYear.values.sum()
                }
                val totalIncome = when (level) {
                    SummaryLevel.DAY -> incomeByDate.filter {
                        YearMonth.from(it.key) == anchorMonth
                    }.values.sum()
                    SummaryLevel.MONTH -> txns.filter {
                        !it.isExpense && it.date.toLocalDate().year == anchorMonth.year
                    }.sumOf { it.amountMinor }
                    else -> incomeByYear.values.sum()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Text("收入 ${formatAmountMinor(totalIncome)}", color = IncomeGreen,
                        style = MaterialTheme.typography.bodyMedium)
                    Text("支出 ${formatAmountMinor(totalExpense)}", color = ExpenseRed,
                        style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(10.dp))

                LazyColumn(Modifier.weight(1f)) {
                    when (level) {
                        SummaryLevel.DAY -> item {
                            DayCalendar(
                                month = anchorMonth,
                                expenseByDate = expenseByDate,
                                selectedDay = selectedDay,
                                onSelect = { selectedDay = it }
                            )
                        }
                        SummaryLevel.MONTH -> item {
                            MonthGrid(
                                year = anchorMonth.year,
                                expenseByMonth = expenseByMonth,
                                onSelect = {
                                    anchorMonth = it
                                    level = SummaryLevel.DAY
                                }
                            )
                        }
                        SummaryLevel.YEAR -> item {
                            YearGrid(
                                years = (expenseByYear.keys + incomeByYear.keys + nowMonth.year)
                                    .distinct().sortedDescending(),
                                expenseByYear = expenseByYear,
                                incomeByYear = incomeByYear,
                                onSelect = {
                                    anchorMonth = YearMonth.of(it, 1)
                                    level = SummaryLevel.MONTH
                                }
                            )
                        }
                        SummaryLevel.ALL -> item {
                            AllYearsList(
                                years = (expenseByYear.keys + incomeByYear.keys + nowMonth.year)
                                    .distinct().sortedDescending(),
                                expenseByYear = expenseByYear,
                                incomeByYear = incomeByYear,
                                onSelect = {
                                    anchorMonth = YearMonth.of(it, 1)
                                    level = SummaryLevel.MONTH
                                }
                            )
                        }
                    }

                    if (level == SummaryLevel.DAY) {
                        val day = selectedDay
                        if (day != null) {
                            val dayTxns = txns.filter { it.date.toLocalDate() == day }
                            item {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "${day.monthValue}月${day.dayOfMonth}日 明细",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (dayTxns.isEmpty()) {
                                item {
                                    Text("这一天没有账单",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp))
                                }
                            } else {
                                items(dayTxns, key = { it.id }) { TransactionRow(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCalendar(
    month: YearMonth,
    expenseByDate: Map<LocalDate, Long>,
    selectedDay: LocalDate?,
    onSelect: (LocalDate) -> Unit
) {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1   // 周一为第一列
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells: List<LocalDate?> = List<LocalDate?>(leading) { null } + days
    val rows = cells.chunked(7)

    Row(Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
            Text(
                w,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    rows.forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { date ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .padding(2.dp)
                        .background(
                            if (date != null && date == selectedDay)
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .border(
                            width = if (date != null && date == LocalDate.now()) 1.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable(enabled = date != null) { date?.let(onSelect) },
                    contentAlignment = Alignment.Center
                ) {
                    if (date != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (date > LocalDate.now())
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.onSurface
                            )
                            val e = expenseByDate[date] ?: 0L
                            if (e > 0) {
                                Text(
                                    formatAmountMinor(e),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ExpenseRed,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    expenseByMonth: Map<YearMonth, Long>,
    onSelect: (YearMonth) -> Unit
) {
    (1..12).chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { m ->
                val e = expenseByMonth[YearMonth.of(year, m)] ?: 0L
                GridCell(
                    modifier = Modifier.weight(1f),
                    title = "${m}月",
                    value = e,
                    onClick = { onSelect(YearMonth.of(year, m)) }
                )
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun YearGrid(
    years: List<Int>,
    expenseByYear: Map<Int, Long>,
    incomeByYear: Map<Int, Long>,
    onSelect: (Int) -> Unit
) {
    years.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { y ->
                GridCell(
                    modifier = Modifier.weight(1f),
                    title = "${y}年",
                    value = expenseByYear[y] ?: 0L,
                    subValue = incomeByYear[y] ?: 0L,
                    onClick = { onSelect(y) }
                )
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun AllYearsList(
    years: List<Int>,
    expenseByYear: Map<Int, Long>,
    incomeByYear: Map<Int, Long>,
    onSelect: (Int) -> Unit
) {
    if (years.isEmpty()) {
        Text("暂无账单", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    years.forEach { y ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onSelect(y) }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${y}年", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("支出 ${formatAmountMinor(expenseByYear[y] ?: 0L)}",
                    color = ExpenseRed, style = MaterialTheme.typography.bodyMedium)
                Text("收入 ${formatAmountMinor(incomeByYear[y] ?: 0L)}",
                    color = IncomeGreen, style = MaterialTheme.typography.bodySmall)
            }
        }
        Box(Modifier.fillMaxWidth().height(0.6.dp).background(UiTokens.SoftDivider))
    }
}

@Composable
private fun GridCell(
    modifier: Modifier,
    title: String,
    value: Long,
    subValue: Long? = null,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(76.dp)
            .padding(4.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                formatAmountMinor(value),
                style = MaterialTheme.typography.labelMedium,
                color = ExpenseRed
            )
            if (subValue != null && subValue > 0) {
                Text(
                    "收 ${formatAmountMinor(subValue)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = IncomeGreen
                )
            }
        }
    }
}
