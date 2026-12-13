package com.example.costflow.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.TxType
import com.example.costflow.ui.components.CardGroup
import com.example.costflow.ui.components.CategoryIcon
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
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import kotlinx.coroutines.launch

private sealed interface CategoryEdit {
    data class New(val parentId: Long?, val type: String) : CategoryEdit
    data class Existing(val item: Category) : CategoryEdit
}

private val EditActionColor = BrandBlue

/** 对应 iOS CategoryManageView：二级树、排序、图标颜色、删除影响提示（功能不变，仅交互形式） */
@Composable
fun CategoryManageScreen(repo: CostFlowRepository, onBack: () -> Unit) {
    val categories by repo.categories.collectAsState(initial = emptyList<Category>())
    val scope = rememberCoroutineScope()

    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var expanded by remember { mutableStateOf(setOf<Long>()) }
    var edit by remember { mutableStateOf<CategoryEdit?>(null) }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }
    var usage by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var swipeReset by remember { mutableIntStateOf(0) }

    // 一级分类：本地乐观顺序（拖拽时不被 Flow 回填打断），松手后持久化
    val dbRoots = categories.filter { it.isRoot && it.type == type }.sortedBy { it.sortOrder }
    val rootById = dbRoots.associateBy { it.id }
    val rootOrder = remember(type) { mutableStateListOf<Long>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(dbRoots, draggingId) {
        if (draggingId == null) {
            val ids = dbRoots.map { it.id }
            if (rootOrder.toList() != ids) {
                rootOrder.clear()
                rootOrder.addAll(ids)
            }
        }
    }
    val roots = rootOrder.mapNotNull { rootById[it] }.ifEmpty { dbRoots }
    val childrenOf = categories.filter { !it.isRoot }.groupBy { it.parentId }

    fun shiftRoot(delta: Int) {
        val id = draggingId ?: return
        val idx = rootOrder.indexOf(id)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, rootOrder.lastIndex)
        if (target != idx) {
            rootOrder.removeAt(idx)
            rootOrder.add(target, id)
        }
    }

    fun endRootDrag() {
        if (draggingId == null) return
        draggingId = null
        swipeReset++
        val ordered = rootOrder.mapNotNull { rootById[it] }
        if (ordered.size == dbRoots.size) scope.launch { repo.reorderCategories(ordered) }
    }

    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }

    Column(
        Modifier
            .fillMaxSize()
            .background(UiTokens.PageBackground)
    ) {
        ManageTopBar("分类管理", onBack)

        Column(Modifier.padding(horizontal = UiTokens.PagePadding)) {
            SegmentedTabs(
                items = listOf(TxType.EXPENSE to "支出分类", TxType.INCOME to "收入分类"),
                selected = type,
                onSelect = { type = it; swipeReset++ }
            )
            GroupLabel("共 ${dbRoots.size} 个一级分类 · 长按拖拽排序 · 左滑出操作")
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(roots, key = { it.id }) { root ->
                var rowHeight by remember(root.id) { mutableFloatStateOf(0f) }
                val handle = rememberReorderHandle(
                    itemHeightPx = rowHeight + spacingPx,
                    onStart = {
                        if (rootOrder.isEmpty()) rootOrder.addAll(dbRoots.map { it.id })
                        draggingId = root.id
                        swipeReset++
                    },
                    onShift = { shiftRoot(it) },
                    onEnd = { endRootDrag() }
                )
                val swipeState = rememberSwipeActionsState(swipeReset)
                val elevation by animateDpAsState(
                    if (handle.dragging) 10.dp else 0.dp, label = "dragElevation"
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
                                edit = CategoryEdit.Existing(root)
                            },
                            SwipeAction(Icons.Filled.Delete, "删除", ExpenseRed) {
                                pendingDelete = root; usage = null
                            }
                        ),
                        state = swipeState
                    ) {
                        val kids = (childrenOf[root.id] ?: emptyList()).sortedBy { it.sortOrder }
                        val isOpen = root.id in expanded
                        CategoryCard(
                            item = root,
                            kids = kids,
                            expanded = isOpen,
                            onToggle = {
                                expanded = if (isOpen) expanded - root.id else expanded + root.id
                                swipeReset++
                            },
                            onAddChild = { edit = CategoryEdit.New(root.id, type) },
                            onChildEdit = { edit = CategoryEdit.Existing(it) },
                            onChildDelete = { pendingDelete = it; usage = null },
                            onReorderKids = { ordered ->
                                scope.launch { repo.reorderCategories(ordered) }
                            },
                            onChildDragStart = { swipeReset++ },
                            swipeReset = swipeReset
                        )
                    }
                }
            }
        }

        Button(
            onClick = { edit = CategoryEdit.New(null, type) },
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
            Text("新增一级分类", fontWeight = FontWeight.Medium)
        }
    }

    edit?.let { e ->
        CategoryEditDialog(
            edit = e,
            onDismiss = { edit = null },
            onConfirm = { name, icon, color ->
                scope.launch {
                    when (e) {
                        is CategoryEdit.New -> repo.saveCategory(
                            Category(
                                name = name, icon = icon, color = color,
                                type = e.type, parentId = e.parentId,
                                sortOrder = 100
                            )
                        )
                        is CategoryEdit.Existing ->
                            repo.saveCategory(e.item.copy(name = name, icon = icon, color = color))
                    }
                    edit = null
                }
            }
        )
    }

    pendingDelete?.let { item ->
        LaunchedEffect(item.id) { usage = repo.categoryUsage(item.id) }
        val (txCount, childCount) = usage ?: (0 to 0)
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
            title = { Text("删除「${item.name}」？") },
            text = {
                Column {
                    if (childCount > 0) ImpactLine("将同时删除 $childCount 个子分类")
                    if (txCount > 0) {
                        ImpactLine("有 $txCount 笔账单会变为「未分类」，账单本身保留")
                    }
                    if (childCount == 0 && txCount == 0) ImpactLine("该分类下没有账单")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "此操作不可撤销",
                        style = MaterialTheme.typography.labelMedium,
                        color = UiTokens.SecondaryText
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.deleteCategory(item); pendingDelete = null }
                }) { Text("删除", color = ExpenseRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun ImpactLine(text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(ExpenseRed)
        )
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** 一个一级分类 = 一张可展开卡片；子分类内嵌显示，支持长按拖拽与左滑操作 */
@Composable
private fun CategoryCard(
    item: Category,
    kids: List<Category>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddChild: () -> Unit,
    onChildEdit: (Category) -> Unit,
    onChildDelete: (Category) -> Unit,
    onReorderKids: (List<Category>) -> Unit,
    onChildDragStart: () -> Unit,
    swipeReset: Int
) {
    CardGroup(Modifier.fillMaxWidth()) {
        val feedback = pressFeedback()
        val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "expandArrow")

        Row(
            Modifier
                .fillMaxWidth()
                .pressable(feedback, onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIcon(item.icon, item.color, 44.dp)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (kids.isEmpty()) "暂无子分类" else "${kids.size} 个子分类",
                    style = MaterialTheme.typography.labelMedium,
                    color = UiTokens.SecondaryText
                )
            }
            Icon(
                Icons.Filled.Menu,
                contentDescription = "长按拖拽排序",
                tint = UiTokens.SecondaryText.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = UiTokens.SecondaryText,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(Modifier.padding(start = 16.dp, end = 12.dp, bottom = 10.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(UiTokens.SoftDivider)
                )
                ChildSortList(
                    kids = kids,
                    onEdit = onChildEdit,
                    onDelete = onChildDelete,
                    onReorder = onReorderKids,
                    onDragStart = onChildDragStart,
                    swipeReset = swipeReset
                )
                val addFeedback = pressFeedback()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(UiTokens.BrandSoft)
                        .pressable(addFeedback, onAddChild)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = BrandBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "添加子分类",
                        color = BrandBlue,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** 子分类列表：长按拖拽排序 + 左滑出编辑/删除 */
@Composable
private fun ChildSortList(
    kids: List<Category>,
    onEdit: (Category) -> Unit,
    onDelete: (Category) -> Unit,
    onReorder: (List<Category>) -> Unit,
    onDragStart: () -> Unit,
    swipeReset: Int
) {
    val kidById = kids.associateBy { it.id }
    val order = remember { mutableStateListOf<Long>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(kids, draggingId) {
        if (draggingId == null) {
            val ids = kids.map { it.id }
            if (order.toList() != ids) {
                order.clear()
                order.addAll(ids)
            }
        }
    }
    val display = order.mapNotNull { kidById[it] }.ifEmpty { kids }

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

    fun end() {
        if (draggingId == null) return
        draggingId = null
        val ordered = order.mapNotNull { kidById[it] }
        if (ordered.size == kids.size) onReorder(ordered)
    }

    Column {
        display.forEach { child ->
            key(child.id) {
                var rowHeight by remember(child.id) { mutableFloatStateOf(0f) }
                val handle: ReorderHandle = rememberReorderHandle(
                    itemHeightPx = rowHeight.coerceAtLeast(1f),
                    onStart = {
                            if (order.isEmpty()) order.addAll(kids.map { it.id })
                            draggingId = child.id
                            onDragStart()
                        },
                    onShift = { shift(it) },
                    onEnd = { end() }
                )
                val swipeState = rememberSwipeActionsState(swipeReset)
                val elevation by animateDpAsState(
                    if (handle.dragging) 8.dp else 0.dp, label = "childDragElevation"
                )

                Box(
                    Modifier
                        .fillMaxWidth()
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
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = Color(0x1A000000),
                            spotColor = Color(0x1A000000)
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(UiTokens.Card)
                        .then(handle.modifier)
                ) {
                    SwipeActions(
                        actions = listOf(
                            SwipeAction(Icons.Filled.Edit, "编辑", EditActionColor) { onEdit(child) },
                            SwipeAction(Icons.Filled.Delete, "删除", ExpenseRed) { onDelete(child) }
                        ),
                        state = swipeState,
                        radius = 12.dp
                    ) {
                        ChildRowContent(item = child)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildRowContent(item: Category) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(UiTokens.Card)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(24.dp)
                .clip(CircleShape)
                .background(UiTokens.SoftDivider)
        )
        Spacer(Modifier.width(12.dp))
        CategoryIcon(item.icon, item.color, 30.dp)
        Spacer(Modifier.width(11.dp))
        Text(
            item.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Filled.Menu,
            contentDescription = "长按拖拽排序",
            tint = UiTokens.SecondaryText.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun CategoryEditDialog(
    edit: CategoryEdit,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    val initial = when (edit) {
        is CategoryEdit.Existing -> edit.item
        is CategoryEdit.New -> null
    }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "ellipsis.circle.fill") }
    var color by remember { mutableStateOf(initial?.color ?: "#1677FF") }
    var showPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = UiTokens.Card) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    when (edit) {
                        is CategoryEdit.New ->
                            if (edit.parentId == null) "新增一级分类" else "新增子分类"
                        is CategoryEdit.Existing -> "编辑分类"
                    },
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
                            name.ifBlank { "分类名称" },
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
                    label = { Text("名称") },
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
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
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
