package com.example.costflow.ui.loan

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.PersonSummary
import com.example.costflow.data.local.LoanRecord
import com.example.costflow.data.local.LoanType
import com.example.costflow.data.local.Person
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.GroupLabel
import com.example.costflow.ui.components.ReorderHandle
import com.example.costflow.ui.components.SegmentedTabs
import com.example.costflow.ui.components.SwipeAction
import com.example.costflow.ui.components.SwipeActions
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.components.rememberReorderHandle
import com.example.costflow.ui.components.rememberSwipeActionsState
import com.example.costflow.ui.settings.ManageTopBar
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.CsvDateFormatter
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.toLocalDateTime
import kotlinx.coroutines.launch

private sealed interface PersonEdit {
    data object New : PersonEdit
    data class Existing(val item: Person) : PersonEdit
}

private sealed interface RecordEdit {
    data object New : RecordEdit
    data class Existing(val item: LoanRecord) : RecordEdit
}

private val EditActionColor = BrandBlue

private fun loanTypeColor(type: String): Color = when (type) {
    LoanType.LEND -> BrandBlue
    LoanType.COLLECT -> IncomeGreen
    LoanType.BORROW -> Color(0xFFFF9800)
    else -> Color(0xFF7C6BF2)
}

/**
 * 借款还款：独立 persons / loan_records 表，与 transactions 完全隔离，
 * 不参与首页收支、图表、预算和账户余额。按人聚合净额，不做逐笔结清状态机。
 */
@Composable
fun LoanScreen(repo: CostFlowRepository, onBack: () -> Unit) {
    val summaries by repo.personSummaries.collectAsState(initial = emptyList<PersonSummary>())
    val records by repo.loanRecords.collectAsState(initial = emptyList<LoanRecord>())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedId by remember { mutableStateOf<Long?>(null) }
    var personEdit by remember { mutableStateOf<PersonEdit?>(null) }
    var pendingPersonDelete by remember { mutableStateOf<Person?>(null) }
    var recordEdit by remember { mutableStateOf<RecordEdit?>(null) }
    var pendingRecordDelete by remember { mutableStateOf<LoanRecord?>(null) }
    var swipeReset by remember { mutableIntStateOf(0) }
    var personUsage by remember { mutableStateOf(0) }

    // 明细页返回人员列表；人员列表返回账户页（系统返回键 / MIUI 边缘手势）
    BackHandler(enabled = selectedId != null) { selectedId = null }
    BackHandler(enabled = selectedId == null) { onBack() }

    val selected = summaries.firstOrNull { it.person.id == selectedId }

    if (selected != null) {
        LoanDetail(
            summary = selected,
            records = records.filter { it.personId == selected.person.id },
            swipeReset = swipeReset,
            onBack = { selectedId = null },
            onAdd = { recordEdit = RecordEdit.New },
            onEdit = { recordEdit = RecordEdit.Existing(it) },
            onDelete = { pendingRecordDelete = it }
        )
    } else {
        LoanOverview(
            summaries = summaries,
            swipeReset = swipeReset,
            onBack = onBack,
            onOpen = { selectedId = it; swipeReset++ },
            onAdd = { personEdit = PersonEdit.New },
            onEdit = { personEdit = PersonEdit.Existing(it) },
            onDelete = { pendingPersonDelete = it; personUsage = 0 },
            onReorder = { ordered -> scope.launch { repo.reorderPersons(ordered) } },
            onDragStart = { swipeReset++ }
        )
    }

    personEdit?.let { e ->
        PersonEditDialog(
            initial = (e as? PersonEdit.Existing)?.item,
            onDismiss = { personEdit = null },
            onConfirm = { name ->
                scope.launch {
                    val item = when (e) {
                        is PersonEdit.New -> Person(name = name, sortOrder = 100)
                        is PersonEdit.Existing -> e.item.copy(name = name)
                    }
                    if (!repo.savePerson(item)) {
                        Toast.makeText(context, "已存在同名往来对象", Toast.LENGTH_SHORT).show()
                    } else personEdit = null
                }
            }
        )
    }

    pendingPersonDelete?.let { item ->
        LaunchedEffect(item.id) { personUsage = repo.personUsage(item.id) }
        AlertDialog(
            onDismissRequest = { pendingPersonDelete = null },
            containerColor = UiTokens.Card,
            shape = RoundedCornerShape(24.dp),
            title = { Text("删除「${item.name}」？") },
            text = {
                Text(
                    if (personUsage > 0) "将同时删除 $personUsage 笔往来记录，此操作不可撤销"
                    else "该对象下暂无往来记录",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.deletePerson(item)
                        pendingPersonDelete = null
                        selectedId = null
                    }
                }) { Text("删除", color = ExpenseRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPersonDelete = null }) { Text("取消") }
            }
        )
    }

    if (selected != null) {
        recordEdit?.let { e ->
            val initial = (e as? RecordEdit.Existing)?.item
            LoanRecordDialog(
                initial = initial,
                personName = selected.person.name,
                onDismiss = { recordEdit = null },
                onConfirm = { type, amountMinor, date, note, due ->
                    scope.launch {
                        repo.saveLoanRecord(
                            (initial ?: LoanRecord(
                                personId = selected.person.id,
                                type = type,
                                amountMinor = amountMinor,
                                date = date
                            )).copy(
                                type = type,
                                amountMinor = amountMinor,
                                date = date,
                                note = note,
                                dueDate = due
                            )
                        )
                        recordEdit = null
                    }
                }
            )
        }

        pendingRecordDelete?.let { item ->
            AlertDialog(
                onDismissRequest = { pendingRecordDelete = null },
                containerColor = UiTokens.Card,
                shape = RoundedCornerShape(24.dp),
                title = { Text("删除这笔往来？") },
                text = {
                    Text(
                        "${item.type} ${formatAmountMinor(item.amountMinor)} · 删除后统计会同步更新",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch { repo.deleteLoanRecord(item.id); pendingRecordDelete = null }
                    }) { Text("删除", color = ExpenseRed, fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRecordDelete = null }) { Text("取消") }
                }
            )
        }
    }
}

// ---------------------------------------------------------------- 人员列表

@Composable
private fun LoanOverview(
    summaries: List<PersonSummary>,
    swipeReset: Int,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Person) -> Unit,
    onDelete: (Person) -> Unit,
    onReorder: (List<Person>) -> Unit,
    onDragStart: () -> Unit
) {
    val receivable = summaries.sumOf { it.receivableMinor }
    val payable = summaries.sumOf { it.payableMinor }

    val dbPeople = summaries.map { it.person }.sortedBy { it.sortOrder }
    val byId = dbPeople.associateBy { it.id }
    val order = remember { mutableStateListOf<Long>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(dbPeople, draggingId) {
        if (draggingId == null) {
            val ids = dbPeople.map { it.id }
            if (order.toList() != ids) {
                order.clear(); order.addAll(ids)
            }
        }
    }
    val rows = order.mapNotNull { byId[it] }.ifEmpty { dbPeople }
    val summaryById = summaries.associateBy { it.person.id }

    fun shift(delta: Int) {
        val id = draggingId ?: return
        val idx = order.indexOf(id)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, order.lastIndex)
        if (target != idx) { order.removeAt(idx); order.add(target, id) }
    }

    fun end() {
        if (draggingId == null) return
        draggingId = null
        val ordered = order.mapNotNull { byId[it] }
        if (ordered.size == dbPeople.size) onReorder(ordered)
    }

    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }

    Column(Modifier.fillMaxSize().background(UiTokens.PageBackground)) {
        ManageTopBar("借款还款", onBack)

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(Modifier.padding(horizontal = UiTokens.PagePadding)) {
                    OverviewCards(receivable, payable)
                }
            }
            item {
                GroupLabel(
                    "共 ${summaries.size} 位往来对象 · 长按拖拽排序 · 左滑出操作",
                    Modifier.padding(horizontal = UiTokens.PagePadding)
                )
            }
            items(rows, key = { it.id }) { person ->
                var rowHeight by remember(person.id) { mutableFloatStateOf(0f) }
                val handle: ReorderHandle = rememberReorderHandle(
                    itemHeightPx = rowHeight + spacingPx,
                    onStart = {
                        if (order.isEmpty()) order.addAll(dbPeople.map { it.id })
                        draggingId = person.id
                        onDragStart()
                    },
                    onShift = { shift(it) },
                    onEnd = { end() }
                )
                val swipeState = rememberSwipeActionsState(swipeReset)
                val elevation by animateDpAsState(
                    if (handle.dragging) 10.dp else 0.dp, label = "personDragElevation"
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UiTokens.PagePadding)
                        .onGloballyPositioned { rowHeight = it.size.height.toFloat() }
                        .zIndex(if (handle.dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (handle.dragging) handle.offsetY else 0f
                            val s = if (handle.dragging) 1.02f else 1f
                            scaleX = s; scaleY = s
                        }
                        .shadow(
                            elevation = elevation,
                            shape = RoundedCornerShape(UiTokens.CardRadius),
                            ambientColor = Color(0x22000000),
                            spotColor = Color(0x22000000)
                        )
                        .then(handle.modifier)
                ) {
                    SwipeActions(
                        actions = listOf(
                            SwipeAction(Icons.Filled.Edit, "编辑", EditActionColor) { onEdit(person) },
                            SwipeAction(Icons.Filled.Delete, "删除", ExpenseRed) { onDelete(person) }
                        ),
                        state = swipeState
                    ) {
                        PersonRow(summaryById[person.id], person, onOpen)
                    }
                }
            }
            if (summaries.isEmpty()) {
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "还没有往来对象，先添加一个人吧",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UiTokens.SecondaryText
                        )
                    }
                }
            }
        }

        Button(
            onClick = onAdd,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UiTokens.PagePadding, vertical = 14.dp)
                .height(50.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text("新增往来对象", fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun OverviewCards(receivable: Long, payable: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard(
            modifier = Modifier.weight(1f),
            label = "待收回",
            amount = receivable,
            hint = "借出 − 收回",
            color = BrandBlue
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label = "待偿还",
            amount = payable,
            hint = "借入 − 偿还",
            color = ExpenseRed
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    label: String,
    amount: Long,
    hint: String,
    color: Color
) {
    CardGroup(modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = UiTokens.SecondaryText)
            Spacer(Modifier.height(7.dp))
            Text(
                formatAmountMinor(amount),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Spacer(Modifier.height(3.dp))
            Text(hint, style = MaterialTheme.typography.labelSmall, color = UiTokens.SecondaryText)
        }
    }
}

@Composable
private fun PersonRow(summary: PersonSummary?, person: Person, onOpen: (Long) -> Unit) {
    val feedback = pressFeedback()
    val net = summary?.netMinor ?: 0L
    val netColor = when {
        net > 0 -> BrandBlue
        net < 0 -> ExpenseRed
        else -> UiTokens.SecondaryText
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(UiTokens.Card)
            .pressable(feedback) { onOpen(person.id) }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(UiTokens.BrandSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                person.name.take(1),
                color = BrandBlue,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                person.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${summary?.count ?: 0} 笔往来 · 待收回 ${formatAmountMinor(summary?.receivableMinor ?: 0)}",
                style = MaterialTheme.typography.labelMedium,
                color = UiTokens.SecondaryText,
                maxLines = 1
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatAmountMinor(kotlin.math.abs(net)),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = netColor
            )
            Text(
                when {
                    net > 0 -> "对方欠我"
                    net < 0 -> "我欠对方"
                    else -> "已结清"
                },
                style = MaterialTheme.typography.labelSmall,
                color = netColor
            )
        }
        Spacer(Modifier.width(9.dp))
        Icon(
            Icons.Filled.Menu,
            contentDescription = "长按拖拽排序",
            tint = UiTokens.SecondaryText.copy(alpha = 0.45f),
            modifier = Modifier.size(17.dp)
        )
    }
}

// ---------------------------------------------------------------- 某人明细

private enum class LoanFilter(val label: String) {
    ALL("全部"), OUT("借出/收回"), IN("借入/偿还")
}

@Composable
private fun LoanDetail(
    summary: PersonSummary,
    records: List<LoanRecord>,
    swipeReset: Int,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (LoanRecord) -> Unit,
    onDelete: (LoanRecord) -> Unit
) {
    var filter by remember { mutableStateOf(LoanFilter.ALL) }
    val shown = when (filter) {
        LoanFilter.ALL -> records
        LoanFilter.OUT -> records.filter { it.type in LoanType.outgoing }
        LoanFilter.IN -> records.filter { it.type in LoanType.incoming }
    }

    Column(Modifier.fillMaxSize().background(UiTokens.PageBackground)) {
        ManageTopBar("${summary.person.name} · 往来明细", onBack)

        Column(Modifier.padding(horizontal = UiTokens.PagePadding)) {
            CardGroup(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("当前净额", style = MaterialTheme.typography.labelLarge,
                            color = UiTokens.SecondaryText)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when {
                                summary.netMinor > 0 -> "对方欠我"
                                summary.netMinor < 0 -> "我欠对方"
                                else -> "已结清"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = UiTokens.SecondaryText
                        )
                    }
                    Text(
                        formatAmountMinor(kotlin.math.abs(summary.netMinor)),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            summary.netMinor > 0 -> BrandBlue
                            summary.netMinor < 0 -> ExpenseRed
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth()) {
                        SummaryCell("借出", summary.lendMinor, BrandBlue, Modifier.weight(1f))
                        SummaryCell("收回", summary.collectMinor, IncomeGreen, Modifier.weight(1f))
                        SummaryCell("借入", summary.borrowMinor, Color(0xFFFF9800), Modifier.weight(1f))
                        SummaryCell("偿还", summary.repayMinor, Color(0xFF7C6BF2), Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SegmentedTabs(
                items = LoanFilter.entries.map { it to it.label },
                selected = filter,
                onSelect = { filter = it }
            )
            GroupLabel("共 ${shown.size} 笔往来 · 左滑出操作")
        }

        Box(Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { record ->
                    Box(Modifier.padding(horizontal = UiTokens.PagePadding)) {
                        val swipeState = rememberSwipeActionsState(swipeReset)
                        SwipeActions(
                            actions = listOf(
                                SwipeAction(Icons.Filled.Edit, "编辑", EditActionColor) { onEdit(record) },
                                SwipeAction(Icons.Filled.Delete, "删除", ExpenseRed) { onDelete(record) }
                            ),
                            state = swipeState,
                            radius = 16.dp
                        ) {
                            RecordRow(record, onEdit)
                        }
                    }
                }
                if (shown.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(top = 48.dp),
                            contentAlignment = Alignment.Center) {
                            Text(
                                "暂无往来记录，点右下角 + 记一笔",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UiTokens.SecondaryText
                            )
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = onAdd,
                containerColor = BrandBlue,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = UiTokens.PagePadding, bottom = 20.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "记一笔往来")
            }
        }
    }
}

@Composable
private fun SummaryCell(label: String, amount: Long, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = UiTokens.SecondaryText)
        Text(
            formatAmountMinor(amount),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun RecordRow(record: LoanRecord, onEdit: (LoanRecord) -> Unit) {
    val feedback = pressFeedback()
    val color = loanTypeColor(record.type)
    Row(
        Modifier
            .fillMaxWidth()
            .background(UiTokens.Card)
            .pressable(feedback) { onEdit(record) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(color.copy(alpha = 0.13f))
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(record.type, color = color, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                record.note.ifEmpty { record.type },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                CsvDateFormatter.format(record.date.toLocalDateTime()) +
                    if (record.dueDate.isNotEmpty()) " · 约定 ${record.dueDate}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = UiTokens.SecondaryText,
                maxLines = 1
            )
        }
        Text(
            formatAmountMinor(record.amountMinor),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
