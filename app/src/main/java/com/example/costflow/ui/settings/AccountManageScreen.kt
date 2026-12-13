package com.example.costflow.ui.settings

import android.widget.Toast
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.costflow.data.AccountDisplay
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.local.Account
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.CategoryIcon
import com.example.costflow.ui.components.GroupLabel
import com.example.costflow.ui.components.ReorderHandle
import com.example.costflow.ui.components.SwipeAction
import com.example.costflow.ui.components.SwipeActions
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.components.pressFeedback
import com.example.costflow.ui.components.pressable
import com.example.costflow.ui.components.rememberReorderHandle
import com.example.costflow.ui.components.rememberSwipeActionsState
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import kotlinx.coroutines.launch

private sealed interface AccountEdit {
    data object New : AccountEdit
    data class Existing(val item: Account) : AccountEdit
}

private val EditActionColor = BrandBlue

/** 对应 iOS AccountManageView：账户增删改、排序、图标颜色、删除影响提示（交互与分类管理一致） */
@Composable
fun AccountManageScreen(repo: CostFlowRepository, onBack: () -> Unit) {
    val accounts by repo.accounts.collectAsState(initial = emptyList<Account>())
    val displays by repo.accountDisplays.collectAsState(initial = emptyList<AccountDisplay>())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val byDisplay = displays.associateBy { it.id }

    var edit by remember { mutableStateOf<AccountEdit?>(null) }
    var pendingDelete by remember { mutableStateOf<Account?>(null) }
    var usage by remember { mutableStateOf(0) }
    var swipeReset by remember { mutableIntStateOf(0) }

    // 与分类管理同款：本地乐观顺序承接拖拽，松手后写回 sortOrder
    val dbAccounts = accounts.sortedBy { it.sortOrder }
    val accountById = dbAccounts.associateBy { it.id }
    val order = remember { mutableStateListOf<Long>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(dbAccounts, draggingId) {
        if (draggingId == null) {
            val ids = dbAccounts.map { it.id }
            if (order.toList() != ids) {
                order.clear()
                order.addAll(ids)
            }
        }
    }
    val rows = order.mapNotNull { accountById[it] }.ifEmpty { dbAccounts }

    fun shift(delta: Int) {
        val id = draggingId ?: return
        val idx = order.indexOf(id)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, order.lastIndex)
        if (target != idx) {
            order.removeAt(idx)
            order.add(target, id)
        }
    }

    fun endDrag() {
        if (draggingId == null) return
        draggingId = null
        swipeReset++
        val ordered = order.mapNotNull { accountById[it] }
        if (ordered.size == dbAccounts.size) scope.launch { repo.reorderAccounts(ordered) }
    }

    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }

    Column(
        Modifier
            .fillMaxSize()
            .background(UiTokens.PageBackground)
    ) {
        ManageTopBar("账户管理", onBack)
        GroupLabel(
            "共 ${accounts.size} 个账户 · 长按拖拽排序 · 左滑出操作",
            Modifier.padding(horizontal = UiTokens.PagePadding)
        )

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(rows, key = { it.id }) { account ->
                var rowHeight by remember(account.id) { mutableFloatStateOf(0f) }
                val handle: ReorderHandle = rememberReorderHandle(
                    itemHeightPx = rowHeight + spacingPx,
                    onStart = {
                        if (order.isEmpty()) order.addAll(dbAccounts.map { it.id })
                        draggingId = account.id
                        swipeReset++
                    },
                    onShift = { shift(it) },
                    onEnd = { endDrag() }
                )
                val swipeState = rememberSwipeActionsState(swipeReset)
                val elevation by animateDpAsState(
                    if (handle.dragging) 10.dp else 0.dp, label = "accountDragElevation"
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
                            scaleX = s
                            scaleY = s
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
                            SwipeAction(Icons.Filled.Edit, "编辑", EditActionColor) {
                                edit = AccountEdit.Existing(account)
                            },
                            SwipeAction(Icons.Filled.Delete, "删除", ExpenseRed) {
                                pendingDelete = account; usage = 0
                            }
                        ),
                        state = swipeState
                    ) {
                        val d = byDisplay[account.id]
                        CardGroup(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIcon(account.icon, account.color, 44.dp)
                                Spacer(Modifier.width(13.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        account.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${d?.count ?: 0} 笔账单",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = UiTokens.SecondaryText
                                    )
                                }
                                Text(
                                    "¥${formatAmountMinor(d?.balanceMinor ?: 0L)}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if ((d?.balanceMinor ?: 0L) >= 0) IncomeGreen
                                    else ExpenseRed
                                )
                                Spacer(Modifier.width(9.dp))
                                Icon(
                                    Icons.Filled.Menu,
                                    contentDescription = "长按拖拽排序",
                                    tint = UiTokens.SecondaryText.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { edit = AccountEdit.New },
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
            Text("新增账户", fontWeight = FontWeight.Medium)
        }
    }

    edit?.let { e ->
        AccountEditDialog(
            edit = e,
            onDismiss = { edit = null },
            onConfirm = { name, icon, color ->
                scope.launch {
                    val item = when (e) {
                        is AccountEdit.New -> Account(name = name, icon = icon, color = color,
                            sortOrder = accounts.size + 1)
                        is AccountEdit.Existing ->
                            e.item.copy(name = name, icon = icon, color = color)
                    }
                    val ok = repo.saveAccount(item)
                    if (!ok) {
                        Toast.makeText(context, "已有同名账户", Toast.LENGTH_SHORT).show()
                    } else {
                        edit = null
                    }
                }
            }
        )
    }

    pendingDelete?.let { item ->
        LaunchedEffect(item.id) { usage = repo.accountUsage(item.id) }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = UiTokens.Card,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(UiTokens.DangerSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = ExpenseRed)
                }
            },
            title = { Text("删除账户「${item.name}」？") },
            text = {
                Text(
                    if (usage > 0)
                        "有 $usage 笔账单会变为「无账户」（账单本身保留）。此操作不可撤销。"
                    else "该账户下没有账单。此操作不可撤销。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.deleteAccount(item); pendingDelete = null }
                }) { Text("删除", color = ExpenseRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun AccountEditDialog(
    edit: AccountEdit,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    val initial = (edit as? AccountEdit.Existing)?.item
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "creditcard.fill") }
    var color by remember { mutableStateOf(initial?.color ?: "#1677FF") }
    var showPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = UiTokens.Card) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    if (edit is AccountEdit.New) "新增账户" else "编辑账户",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(UiTokens.PageBackground)
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CategoryIcon(icon, color, 56.dp)
                        Spacer(Modifier.height(9.dp))
                        Text(
                            name.ifBlank { "账户名称" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (name.isBlank()) UiTokens.SecondaryText
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("账户名称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val pickFeedback = pressFeedback()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(UiTokens.BrandSoft)
                        .pressable(pickFeedback) { showPicker = true }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        "选择图标与颜色",
                        color = BrandBlue,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        onClick = { onConfirm(name.trim(), icon, color) }
                    ) { Text("保存") }
                }
            }
        }
    }

    if (showPicker) {
        IconColorPickerDialog(
            initialIcon = icon,
            initialColor = color,
            onDismiss = { showPicker = false },
            onConfirm = { i, c -> icon = i; color = c; showPicker = false }
        )
    }
}
