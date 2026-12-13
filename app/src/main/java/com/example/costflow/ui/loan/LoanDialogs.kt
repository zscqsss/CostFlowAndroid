package com.example.costflow.ui.loan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.costflow.data.local.LoanRecord
import com.example.costflow.data.local.LoanType
import com.example.costflow.data.local.Person
import com.example.costflow.ui.components.DatePickerSheet
import com.example.costflow.ui.components.SegmentedTabs
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.util.CsvDateFormatter
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.parseAmountToMinor
import com.example.costflow.util.toEpochMillis
import com.example.costflow.util.toLocalDateTime
import java.time.LocalDate
import java.time.LocalDateTime

/** 新增/编辑借款人 */
@Composable
fun PersonEditDialog(
    initial: Person?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = UiTokens.Card) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    if (initial == null) "新增往来对象" else "编辑名称",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "借款人 / 出借人，按人单独统计往来净额",
                    style = MaterialTheme.typography.bodySmall,
                    color = UiTokens.SecondaryText
                )
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("姓名或称呼") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        onClick = { onConfirm(name.trim()) }
                    ) { Text("保存") }
                }
            }
        }
    }
}

/**
 * 记一笔往来。四种流水共用一张表，按类型聚合出「对方欠我 / 我欠对方」。
 * 发生时间禁止进入未来；约定还款日属于未来约定，允许选未来日期。
 */
@Composable
fun LoanRecordDialog(
    initial: LoanRecord?,
    personName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, Long, String, String) -> Unit
) {
    var type by remember { mutableStateOf(initial?.type ?: LoanType.LEND) }
    var amount by remember {
        mutableStateOf(initial?.let { formatAmountMinor(it.amountMinor) } ?: "")
    }
    var dateMillis by remember { mutableStateOf(initial?.date ?: System.currentTimeMillis()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var due by remember { mutableStateOf(initial?.dueDate ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    val amountMinor = parseAmountToMinor(amount)

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = UiTokens.Card) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 22.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    if (initial == null) "记一笔往来" else "编辑往来",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    personName,
                    style = MaterialTheme.typography.bodySmall,
                    color = UiTokens.SecondaryText
                )
                Spacer(Modifier.height(16.dp))

                SegmentedTabs(
                    items = LoanType.all.map { it to it },
                    selected = type,
                    onSelect = { type = it }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when (type) {
                        LoanType.LEND -> "我把钱借给对方，待收回增加"
                        LoanType.COLLECT -> "对方还我钱，待收回减少"
                        LoanType.BORROW -> "我向对方借钱，待偿还增加"
                        else -> "我还对方钱，待偿还减少"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = UiTokens.SecondaryText,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("金额") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                FormRow("发生时间", CsvDateFormatter.format(dateMillis.toLocalDateTime())) {
                    showDatePicker = true
                }
                Spacer(Modifier.height(10.dp))
                FormRow("约定还款日", due.ifEmpty { "选填" }) { showDuePicker = true }
                if (due.isNotEmpty()) {
                    TextButton(onClick = { due = "" }, modifier = Modifier.align(Alignment.End)) {
                        Text("清除约定还款日", color = UiTokens.SecondaryText)
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（选填）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        enabled = amountMinor != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        onClick = { onConfirm(type, amountMinor!!, dateMillis, note.trim(), due) }
                    ) { Text("保存") }
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerSheet(
            initial = dateMillis.toLocalDateTime().toLocalDate(),
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                val time = dateMillis.toLocalDateTime().toLocalTime()
                var next = LocalDateTime.of(picked, time).toEpochMillis()
                if (next > System.currentTimeMillis()) next = System.currentTimeMillis()
                dateMillis = next
                showDatePicker = false
            }
        )
    }

    if (showDuePicker) {
        DatePickerSheet(
            initial = runCatching { LocalDate.parse(due) }.getOrDefault(LocalDate.now()),
            maxDate = null,
            onDismiss = { showDuePicker = false },
            onConfirm = { picked ->
                due = picked.toString()
                showDuePicker = false
            }
        )
    }
}

@Composable
private fun FormRow(label: String, value: String, onClick: () -> Unit) {
    val feedback = pressFeedback()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(UiTokens.PageBackground)
            .pressable(feedback, onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.CalendarToday,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = UiTokens.SecondaryText)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
