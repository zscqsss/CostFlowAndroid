package com.example.costflow.ui.transaction

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.costflow.data.TxDisplay
import com.example.costflow.data.local.Account
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.Transaction
import com.example.costflow.data.local.TxType
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.costflow.ui.components.CategoryIcon
import com.example.costflow.ui.components.DatePickerSheet
import com.example.costflow.ui.components.SegmentedTabs
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.parseAmountToMinor
import com.example.costflow.util.toEpochMillis
import com.example.costflow.util.toLocalDateTime
import java.time.LocalDateTime
import java.time.LocalTime

/** 对应 iOS AddTransactionView：新增 / 编辑一笔账 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    initial: TxDisplay?,
    categories: List<Category>,
    accounts: List<Account>,
    lastAccountName: String,
    onSave: (Transaction) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var amountText by remember {
        mutableStateOf(initial?.let { formatAmountMinor(it.amountMinor) } ?: "")
    }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var selectedAccount by remember { mutableStateOf<Account?>(null) }
    var dateTime by remember {
        mutableStateOf(initial?.date?.toLocalDateTime() ?: LocalDateTime.now())
    }
    var payee by remember { mutableStateOf(initial?.payee ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    // 编辑回填 / 新增时默认选中上次使用的账户，并自动聚焦金额
    LaunchedEffect(initial, categories, accounts) {
        if (initial != null && selectedCategory == null) {
            selectedCategory = categories.firstOrNull { it.id == initial.categoryId }
        }
        if (selectedAccount == null) {
            selectedAccount = if (initial != null) {
                accounts.firstOrNull { it.id == initial.accountId }
            } else {
                accounts.firstOrNull { it.name == lastAccountName } ?: accounts.firstOrNull()
            }
        }
        if (initial == null) runCatching { focusRequester.requestFocus() }
    }

    val amountMinor = parseAmountToMinor(amountText)
    val canSave = amountMinor != null &&
        selectedCategory != null &&
        selectedAccount != null &&
        dateTime.toEpochMillis() <= System.currentTimeMillis()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("取消") }
                Spacer(Modifier.weight(1f))
                Text(
                    if (initial == null) "记一笔" else "编辑",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    enabled = canSave,
                    onClick = {
                        val minor = amountMinor ?: return@TextButton
                        val cat = selectedCategory ?: return@TextButton
                        val acc = selectedAccount ?: return@TextButton
                        onSave(
                            Transaction(
                                id = initial?.id ?: 0L,
                                amountMinor = minor,
                                type = type,
                                date = dateTime.toEpochMillis(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                                note = note,
                                payee = payee,
                                categoryId = cat.id,
                                accountId = acc.id
                            )
                        )
                    }
                ) { Text("保存") }
            }

            // 收支类型
            SegmentedTabs(
                items = TxType.all.map { it to it },
                selected = type,
                onSelect = { t ->
                    type = t
                    if (selectedCategory?.type != t) selectedCategory = null
                },
                modifier = Modifier.padding(vertical = 10.dp)
            )

            // 金额
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                leadingIcon = {
                    Text(
                        "¥",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (type == TxType.EXPENSE) ExpenseRed else IncomeGreen
                    )
                },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )

            // 分类
            SectionLabel("分类")
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { showCategoryPicker = true }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cat = selectedCategory
                if (cat != null) {
                    CategoryIcon(cat.icon, cat.color, 28.dp, circular = true)
                    Spacer(Modifier.width(10.dp))
                    val parent = categories.firstOrNull { it.id == cat.parentId }
                    Text(parent?.let { "${it.name}·${cat.name}" } ?: cat.name)
                } else {
                    CategoryIcon("ellipsis.circle.fill", "#B0BEC5", 28.dp, circular = true)
                    Spacer(Modifier.width(10.dp))
                    Text("选择分类", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DividerLine()

            // 账户
            SectionLabel("账户")
            Box(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { showAccountMenu = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        selectedAccount?.name ?: "请选择",
                        color = if (selectedAccount == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(
                    expanded = showAccountMenu,
                    onDismissRequest = { showAccountMenu = false }
                ) {
                    accounts.forEach { account ->
                        DropdownMenuItem(
                            text = { Text(account.name) },
                            trailingIcon = {
                                if (selectedAccount?.id == account.id) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                selectedAccount = account
                                showAccountMenu = false
                            }
                        )
                    }
                }
            }
            DividerLine()

            // 日期与时间（禁止进入未来）
            SectionLabel("日期")
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { showDatePicker = true }) {
                    Text("${dateTime.year}-${pad(dateTime.monthValue)}-${pad(dateTime.dayOfMonth)}")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        pickTime(context, dateTime) { picked ->
                            val next = LocalDateTime.of(dateTime.toLocalDate(), picked)
                            dateTime = if (next.toEpochMillis() > System.currentTimeMillis()) {
                                LocalDateTime.now()
                            } else next
                        }
                    }
                ) {
                    Text("${pad(dateTime.hour)}:${pad(dateTime.minute)}")
                }
            }
            DividerLine()

            SectionLabel("收付款人与备注")
            OutlinedTextField(
                value = payee,
                onValueChange = { payee = it },
                label = {
                    Text(if (type == TxType.EXPENSE) "收款人（选填）" else "付款人（选填）")
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（选填）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (initial != null && onDelete != null) {
                Spacer(Modifier.height(16.dp))
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("删除这笔账单", color = ExpenseRed) }
            }
        }
    }

    if (showDatePicker) {
        DatePickerSheet(
            initial = dateTime.toLocalDate(),
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                val next = LocalDateTime.of(picked, dateTime.toLocalTime())
                dateTime = if (next.toEpochMillis() > System.currentTimeMillis()) {
                    LocalDateTime.now()
                } else next
                showDatePicker = false
            }
        )
    }

    if (showCategoryPicker) {
        CategoryPickerSheet(
            type = type,
            categories = categories,
            onSelect = {
                selectedCategory = it
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false }
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = UiTokens.Card,
            shape = RoundedCornerShape(24.dp),
            title = { Text("删除这笔账单？") },
            text = { Text("删除后不可恢复") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("删除", color = ExpenseRed) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = UiTokens.SecondaryText,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
    )
}

@Composable
private fun DividerLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(UiTokens.SoftDivider)
    )
}

private fun pad(value: Int): String = if (value < 10) "0$value" else value.toString()

private fun pickTime(context: Context, current: LocalDateTime, onPicked: (LocalTime) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
        current.hour,
        current.minute,
        true
    ).show()
}
