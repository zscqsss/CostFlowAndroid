package com.example.costflow.ui.charts

import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.costflow.data.CostFlowRepository
import com.example.costflow.data.TxDisplay
import com.example.costflow.data.local.Account
import com.example.costflow.data.local.Category
import com.example.costflow.data.local.TxType
import com.example.costflow.ui.components.AccountFilterMenu
import com.example.costflow.ui.components.CategoryIcon
import com.example.costflow.ui.components.UiTokens
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.hexToColor
import com.example.costflow.util.toLocalDate
import java.time.YearMonth

private data class Slice(
    val name: String,
    val amount: Long,
    val color: Color,
    val hex: String,
    val icon: String
)

/**
 * 对应 iOS ChartsView：月/年 × 收/支 × 账户 三维筛选、
 * 趋势折线面积图（点选竖线+圆点+气泡）、环形占比（按一级分类聚合）+ 排行。
 * 图形全部用 Compose Canvas 自绘，零第三方图表依赖。
 */
@Composable
fun ChartsScreen() {
    val repo = remember { CostFlowRepository(com.example.costflow.data.local.DatabaseProvider.get()) }
    val txns by repo.transactions.collectAsState(initial = emptyList<TxDisplay>())
    val categories by repo.categories.collectAsState(initial = emptyList<Category>())
    val accounts by repo.accounts.collectAsState(initial = emptyList<Account>())

    val now = remember { YearMonth.now() }
    var isYear by remember { mutableStateOf(false) }
    var periodYear by remember { mutableStateOf(now.year) }
    var periodMonth by remember { mutableStateOf(now.monthValue) }
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var filterAccounts by remember { mutableStateOf<Set<String>>(emptySet()) }

    val currentYm = YearMonth.of(periodYear, periodMonth)
    val canNext = if (isYear) periodYear < now.year else currentYm < now

    val inRange: (TxDisplay) -> Boolean = { tx ->
        val d = tx.date.toLocalDate()
        if (isYear) d.year == periodYear
        else d.year == periodYear && d.monthValue == periodMonth
    }
    val filtered = txns.filter {
        (if (type == TxType.EXPENSE) it.isExpense else !it.isExpense) &&
            (filterAccounts.isEmpty() || it.accountName in filterAccounts) &&
            inRange(it)
    }
    val total = filtered.sumOf { it.amountMinor }
    val accent = if (type == TxType.EXPENSE) ExpenseRed else IncomeGreen

    // 趋势数据：月视图按天，年视图按月
    val trend: List<Pair<String, Long>> = if (isYear) {
        (1..12).map { m ->
            "${m}月" to filtered.filter {
                it.date.toLocalDate().monthValue == m
            }.sumOf { it.amountMinor }
        }
    } else {
        (1..currentYm.lengthOfMonth()).map { d ->
            "$d" to filtered.filter {
                it.date.toLocalDate().dayOfMonth == d
            }.sumOf { it.amountMinor }
        }
    }

    // 占比按一级分类聚合（子分类已归入 rootName）
    val rootColor = categories.filter { it.isRoot }.associate { it.name to it.color }
    val rootIcon = categories.filter { it.isRoot }.associate { it.name to it.icon }
    val paletteHex = listOf(
        "#1677FF", "#FF6B6B", "#FFB347", "#4ECDC4", "#A37BF0",
        "#45B7D1", "#4CAF50", "#FF6FCF", "#5B9BD5", "#8D6E63"
    )
    val slices = filtered
        .groupBy { it.rootName }
        .map { (name, list) -> name to list.sumOf { it.amountMinor } }
        .sortedByDescending { it.second }
        .mapIndexed { i, (name, amount) ->
            val hex = rootColor[name] ?: paletteHex[i % paletteHex.size]
            Slice(
                name = name,
                amount = amount,
                color = hexToColor(hex),
                hex = hex,
                icon = rootIcon[name] ?: "ellipsis.circle.fill"
            )
        }

    Column(
        Modifier
            .fillMaxSize()
            .background(UiTokens.PageBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("图表", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))

        // 期间切换
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (isYear) periodYear-- else {
                    val p = currentYm.minusMonths(1)
                    periodYear = p.year; periodMonth = p.monthValue
                }
            }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "上一期") }

            TextButton(onClick = { isYear = !isYear }) {
                Text(
                    if (isYear) "${periodYear}年" else "${periodYear}年${periodMonth}月",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            IconButton(onClick = {
                if (canNext) {
                    if (isYear) periodYear++ else {
                        val p = currentYm.plusMonths(1)
                        periodYear = p.year; periodMonth = p.monthValue
                    }
                }
            }, enabled = canNext) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "下一期",
                    tint = if (canNext) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { isYear = !isYear }) {
                Text(if (isYear) "切到月" else "切到年",
                    style = MaterialTheme.typography.labelMedium)
            }
        }

        // 收支类型 + 账户筛选
        Row(verticalAlignment = Alignment.CenterVertically) {
            TxType.all.forEach { t ->
                TextButton(onClick = { type = t }) {
                    Text(
                        t,
                        fontWeight = if (type == t) FontWeight.Bold else FontWeight.Normal,
                        color = if (type == t) {
                            if (t == TxType.EXPENSE) ExpenseRed else IncomeGreen
                        } else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            AccountFilterMenu(
                selection = filterAccounts,
                accounts = accounts,
                onChange = { filterAccounts = it }
            )
        }

        Spacer(Modifier.height(8.dp))

        // 合计卡片
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
            colors = CardDefaults.cardColors(containerColor = UiTokens.Card)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    if (isYear) "全年${type}" else "本月${type}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "¥${formatAmountMinor(total)}",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    "${filtered.size} 笔账单",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 趋势图
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
            colors = CardDefaults.cardColors(containerColor = UiTokens.Card)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("趋势", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                TrendChart(values = trend, accent = accent, modifier = Modifier.fillMaxWidth())
                Text(
                    "点击图表可查看当日/当月金额",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 环形占比
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
            colors = CardDefaults.cardColors(containerColor = UiTokens.Card)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("分类占比", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                if (slices.isEmpty()) {
                    Text("本期没有${type}记录",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    DonutChart(
                        slices = slices,
                        total = total,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(12.dp))
                    slices.forEach { s ->
                        SliceRow(s, total)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendChart(
    values: List<Pair<String, Long>>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val maxValue = (values.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    TrendCanvas(
        values = values,
        maxValue = maxValue,
        accent = accent,
        selected = selected,
        onSelect = { selected = it },
        modifier = modifier.height(170.dp)
    )
}

@Composable
private fun TrendCanvas(
    values: List<Pair<String, Long>>,
    maxValue: Long,
    accent: Color,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier
) {
    androidx.compose.foundation.Canvas(
        modifier.pointerInput(values) {
            detectTapGestures { offset ->
                if (values.isEmpty()) return@detectTapGestures
                val pad = 8.dp.toPx()
                val usable = (size.width.toFloat() - pad * 2).coerceAtLeast(1f)
                val idx = (((offset.x - pad) / usable) * (values.size - 1))
                    .toInt().coerceIn(0, values.lastIndex)
                onSelect(idx)
            }
        }
    ) {
        val padL = 8.dp.toPx()
        val padR = 8.dp.toPx()
        val padT = 14.dp.toPx()
        val padB = 22.dp.toPx()
        val chartW = (size.width - padL - padR).coerceAtLeast(1f)
        val chartH = (size.height - padT - padB).coerceAtLeast(1f)
        val stepX = if (values.size > 1) chartW / (values.size - 1) else 0f

        fun xOf(i: Int) = padL + stepX * i
        fun yOf(v: Long) = padT + chartH * (1f - v.toFloat() / maxValue.toFloat())

        // 横向网格线
        for (k in 0..3) {
            val y = padT + chartH * k / 3f
            drawLine(
                color = Color(0xFFE8EAED),
                start = Offset(padL, y),
                end = Offset(padL + chartW, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // 面积
        val area = Path().apply {
            moveTo(xOf(0), padT + chartH)
            values.forEachIndexed { i, (_, v) -> lineTo(xOf(i), yOf(v)) }
            lineTo(xOf(values.lastIndex), padT + chartH)
            close()
        }
        drawPath(area, accent.copy(alpha = 0.16f))

        // 折线
        val line = Path().apply {
            values.forEachIndexed { i, (_, v) ->
                if (i == 0) moveTo(xOf(i), yOf(v)) else lineTo(xOf(i), yOf(v))
            }
        }
        drawPath(line, accent, style = Stroke(width = 2.dp.toPx()))

        // X 轴标签（稀疏显示）
        val labelPaint = Paint().apply {
            color = android.graphics.Color.rgb(0x5F, 0x63, 0x68)
            textSize = 10.sp.toPx()
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val labelStep = if (values.size > 15) 5 else if (values.size > 8) 2 else 1
        drawIntoCanvas { canvas ->
            values.forEachIndexed { i, (label, _) ->
                if (i % labelStep == 0 || i == values.lastIndex) {
                    canvas.nativeCanvas.drawText(label, xOf(i), size.height - 4.dp.toPx(), labelPaint)
                }
            }
        }

        // 点选：竖线 + 圆点 + 气泡
        selected?.let { idx ->
            val (label, v) = values[idx]
            val x = xOf(idx)
            val y = yOf(v)
            drawLine(
                color = Color(0xFF9AA0A6),
                start = Offset(x, padT),
                end = Offset(x, padT + chartH),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(accent, radius = 5.dp.toPx(), center = Offset(x, y))
            drawCircle(Color.White, radius = 2.4.dp.toPx(), center = Offset(x, y))

            val bubbleW = 88.dp.toPx()
            val bubbleH = 24.dp.toPx()
            val left = (x - bubbleW / 2).coerceIn(padL, size.width - padR - bubbleW)
            val top = (y - bubbleH - 10.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(
                color = Color(0xFF303134),
                topLeft = Offset(left, top),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
            val bubblePaint = Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 11.sp.toPx()
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
            val text = "$label  ¥${formatAmountMinor(v)}"
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(
                    text,
                    left + bubbleW / 2,
                    top + bubbleH * 0.68f,
                    bubblePaint
                )
            }
        }
    }
}

@Composable
private fun DonutChart(slices: List<Slice>, total: Long, modifier: Modifier) {
    val sum = slices.sumOf { it.amount }.coerceAtLeast(1L)
    Box(modifier, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = 30.dp.toPx()
            val inset = stroke / 2f + 6.dp.toPx()
            val diameter = (minOf(size.width, size.height) - inset * 2).coerceAtLeast(1f)
            val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val arcSize = Size(diameter, diameter)
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * s.amount.toFloat() / sum.toFloat()
                drawArc(
                    color = s.color,
                    startAngle = start,
                    sweepAngle = sweep - 1.2f,   // 扇区间留细缝
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("合计", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "¥${formatAmountMinor(total)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SliceRow(slice: Slice, total: Long) {
    val ratio = if (total > 0) slice.amount.toFloat() / total else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CategoryIcon(slice.icon, slice.hex, 28.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(slice.color, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.width(6.dp))
                Text(slice.name, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    formatAmountMinor(slice.amount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${(ratio * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(UiTokens.TrackBackground, RoundedCornerShape(5.dp))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(ratio.coerceIn(0f, 1f))
                        .height(5.dp)
                        .background(slice.color, RoundedCornerShape(3.dp))
                )
            }
        }
    }
}
