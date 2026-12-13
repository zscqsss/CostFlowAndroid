package com.example.costflow.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.costflow.data.TxDisplay
import com.example.costflow.ui.components.AccountFilterMenu
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.EmptyHint
import com.example.costflow.ui.components.SwipeToDeleteRow
import com.example.costflow.ui.components.TransactionRow
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.ui.transaction.AddTransactionSheet
import com.example.costflow.util.canGoNextDay
import com.example.costflow.util.dayLabel
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.sectionLabel
import com.example.costflow.util.toLocalDate
import java.time.LocalDate

@Composable
fun HomeScreen(vm: HomeViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var searchText by remember { mutableStateOf("") }
    var filterAccounts by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TxDisplay?>(null) }
    var pendingDelete by remember { mutableStateOf<TxDisplay?>(null) }
    var showSummary by remember { mutableStateOf(false) }

    // 对应 iOS：账户筛选作用于汇总和列表的基础数据
    val accountFiltered = state.transactions.filter {
        filterAccounts.isEmpty() || it.accountName in filterAccounts
    }
    val filtered = accountFiltered.filter { it.matches(searchText.trim()) }
    val grouped = filtered
        .groupBy { it.date.toLocalDate() }
        .toList()
        .sortedByDescending { it.first }

    // 顶部汇总只按 selectedDate 计算（iOS 原版行为）
    val dayTxns = accountFiltered.filter { it.date.toLocalDate() == selectedDate }
    val dayExpense = dayTxns.filter { it.isExpense }.sumOf { it.amountMinor }
    val dayIncome = dayTxns.filter { !it.isExpense }.sumOf { it.amountMinor }

    Scaffold(
        containerColor = UiTokens.PageBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = BrandBlue,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.size(58.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "记一笔", modifier = Modifier.size(26.dp))
            }
        },
        floatingActionButtonPosition = FabPosition.End
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(UiTokens.PageBackground)
        ) {
            // 顶部：日期切换 + 当日收支汇总，收进一张白色圆角卡片
            Box(Modifier.padding(horizontal = UiTokens.PagePadding, vertical = 12.dp)) {
                CardGroup(Modifier.fillMaxWidth()) {
                    // 一行内顺序排布，日期组靠左、筛选胶囊靠右，避免绝对定位重叠
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DayArrow(Icons.Filled.ChevronLeft, "前一天") {
                            selectedDate = selectedDate.minusDays(1)
                        }
                        val dateFeedback = pressFeedback()
                        Row(
                            Modifier
                                .widthIn(min = 106.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .pressable(dateFeedback) { showSummary = true }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                dayLabel(selectedDate),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                Icons.Filled.ArrowDropDown,
                                contentDescription = "查看汇总",
                                tint = UiTokens.SecondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DayArrow(
                            Icons.Filled.ChevronRight,
                            "后一天",
                            enabled = canGoNextDay(selectedDate)
                        ) { selectedDate = selectedDate.plusDays(1) }
                        Spacer(Modifier.weight(1f))
                        AccountFilterMenu(
                            selection = filterAccounts,
                            accounts = state.accounts,
                            onChange = { filterAccounts = it }
                        )
                    }

                    // 收支数额只做展示，不再承担进入汇总的点击
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dayExpense > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = ExpenseRed)
                                Text(
                                    formatAmountMinor(dayExpense),
                                    color = ExpenseRed,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp
                                )
                            }
                        }
                        if (dayIncome > 0) {
                            Spacer(Modifier.width(22.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ArrowDropUp, contentDescription = null, tint = IncomeGreen)
                                Text(
                                    formatAmountMinor(dayIncome),
                                    color = IncomeGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp
                                )
                            }
                        }
                        if (dayExpense == 0L && dayIncome == 0L) {
                            Text(
                                "今日暂无收支",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UiTokens.SecondaryText
                            )
                        }
                    }
                }
            }

            SearchBar(searchText) { searchText = it }

            if (grouped.isEmpty()) {
                EmptyHint("没有账单，点右下角 + 记一笔")
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = 4.dp, bottom = 96.dp
                    )
                ) {
                    grouped.forEach { (date, txns) ->
                        item {
                            CardGroup(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = UiTokens.PagePadding)
                            ) {
                                SectionHeader(date, txns)
                                txns.forEach { tx ->
                                    SwipeToDeleteRow(onDelete = { pendingDelete = tx }) {
                                        TransactionRow(tx) { editing = tx }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSummary) {
        TimeSummarySheet(
            txns = accountFiltered,
            initialDate = selectedDate,
            onDismiss = { showSummary = false }
        )
    }

    if (showAdd) {
        AddTransactionSheet(
            initial = null,
            categories = state.categories,
            accounts = state.accounts,
            lastAccountName = vm.lastAccountName,
            onSave = { vm.save(it, true); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }

    editing?.let { tx ->
        AddTransactionSheet(
            initial = tx,
            categories = state.categories,
            accounts = state.accounts,
            lastAccountName = vm.lastAccountName,
            onSave = { vm.save(it, false); editing = null },
            onDelete = { vm.delete(tx.id); editing = null },
            onDismiss = { editing = null }
        )
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = UiTokens.Card,
            shape = RoundedCornerShape(22.dp),
            title = { Text("删除这笔账单？") },
            text = { Text("${tx.categoryLabel} ¥${formatAmountMinor(tx.amountMinor)}，删除后不可恢复") },
            confirmButton = {
                TextButton(onClick = { vm.delete(tx.id); pendingDelete = null }) {
                    Text("删除", color = ExpenseRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun DayArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(UiTokens.TrackBackground)
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) UiTokens.SecondaryText else UiTokens.SoftDivider,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SearchBar(text: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = UiTokens.PagePadding, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(UiTokens.TrackBackground)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = UiTokens.SecondaryText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(9.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(
                    "搜索类型、备注、收付款人、金额",
                    fontSize = 14.sp,
                    color = UiTokens.SecondaryText
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (text.isNotEmpty()) {
            Box(
                Modifier.size(24.dp).clickable { onChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "清除",
                    tint = UiTokens.SecondaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(date: LocalDate, txns: List<TxDisplay>) {
    val expense = txns.filter { it.isExpense }.sumOf { it.amountMinor }
    val income = txns.filter { !it.isExpense }.sumOf { it.amountMinor }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 14.dp)
                .clip(CircleShape)
                .background(BrandBlue)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            sectionLabel(date),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        if (expense > 0) {
            Text(
                formatAmountMinor(expense),
                color = ExpenseRed,
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (income > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                formatAmountMinor(income),
                color = IncomeGreen,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
