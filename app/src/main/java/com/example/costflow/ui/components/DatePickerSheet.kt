package com.example.costflow.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.costflow.ui.theme.BrandBlue
import java.time.LocalDate
import java.time.YearMonth

private enum class DateLevel { DAY, MONTH, YEAR }

/**
 * 仿 iOS DatePicker 的层级日期选择：日 ⇄ 月 ⇄ 年。
 * 点标题上卷一层（2026年12月 → 2026年 → 年份列表），点网格下钻一层。
 * [maxDate] 为上界（默认今天，禁止进入未来）；传 null 表示允许选择未来日期（如约定还款日）。
 */
@Composable
fun DatePickerSheet(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    maxDate: LocalDate? = LocalDate.now()
) {
    val today = remember { LocalDate.now() }
    val upper = maxDate ?: today.plusYears(20)
    var level by remember { mutableStateOf(DateLevel.DAY) }
    var viewYear by remember { mutableIntStateOf(initial.year) }
    var viewMonth by remember { mutableIntStateOf(initial.monthValue) }
    var selected by remember {
        mutableStateOf(if (initial.isAfter(upper)) upper else initial)
    }

    val viewYm = YearMonth.of(viewYear, viewMonth)
    val canNext = when (level) {
        DateLevel.DAY -> viewYm < YearMonth.from(upper)
        DateLevel.MONTH -> viewYear < upper.year
        DateLevel.YEAR -> false
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = UiTokens.Card) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
                Text(
                    "选择日期",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${selected.year}年${selected.monthValue}月${selected.dayOfMonth}日",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandBlue
                )
                Spacer(Modifier.height(14.dp))

                // 标题栏：点标题上卷一层；左右箭头切月/切年
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            when (level) {
                                DateLevel.DAY -> {
                                    val p = viewYm.minusMonths(1)
                                    viewYear = p.year; viewMonth = p.monthValue
                                }
                                DateLevel.MONTH -> viewYear--
                                DateLevel.YEAR -> Unit
                            }
                        },
                        enabled = level != DateLevel.YEAR
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "上一段",
                            tint = if (level != DateLevel.YEAR) UiTokens.SecondaryText
                            else UiTokens.SoftDivider)
                    }
                    val titleFeedback = pressFeedback()
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .pressable(titleFeedback) {
                                if (level != DateLevel.YEAR) {
                                    level = if (level == DateLevel.DAY) DateLevel.MONTH else DateLevel.YEAR
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when (level) {
                                    DateLevel.DAY -> "${viewYear}年${viewMonth}月"
                                    DateLevel.MONTH -> "${viewYear}年"
                                    DateLevel.YEAR -> "选择年份"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (level != DateLevel.YEAR) {
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = "上卷到月份 / 年份",
                                    tint = UiTokens.SecondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            when (level) {
                                DateLevel.DAY -> {
                                    val p = viewYm.plusMonths(1)
                                    viewYear = p.year; viewMonth = p.monthValue
                                }
                                DateLevel.MONTH -> viewYear++
                                DateLevel.YEAR -> Unit
                            }
                        },
                        enabled = canNext
                    ) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "下一段",
                            tint = if (canNext) UiTokens.SecondaryText else UiTokens.SoftDivider
                        )
                    }
                }
                Text(
                    when (level) {
                        DateLevel.DAY -> "点上方「${viewYear}年${viewMonth}月」可切换到月份 / 年份"
                        DateLevel.MONTH -> "点上方「${viewYear}年」可切换年份"
                        DateLevel.YEAR -> "选择年份后回到月份"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = UiTokens.SecondaryText,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                )

                Crossfade(targetState = level, label = "dateLevel") { target ->
                    when (target) {
                        DateLevel.DAY -> DayGrid(
                            month = viewYm,
                            selected = selected,
                            today = today,
                            upper = upper,
                            onSelect = { selected = it }
                        )
                        DateLevel.MONTH -> MonthPickerGrid(
                            year = viewYear,
                            selected = selected,
                            upper = upper,
                            onSelect = { m ->
                                viewMonth = m
                                level = DateLevel.DAY
                            }
                        )
                        DateLevel.YEAR -> YearPickerGrid(
                            selectedYear = viewYear,
                            upperYear = upper.year,
                            onSelect = { y ->
                                viewYear = y
                                level = DateLevel.MONTH
                            }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        viewYear = today.year
                        viewMonth = today.monthValue
                        selected = if (today.isAfter(upper)) upper else today
                        level = DateLevel.DAY
                    }) { Text("今天", color = BrandBlue) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        onClick = { onConfirm(selected) }
                    ) { Text("确定") }
                }
            }
        }
    }
}

/** 周一起始的月历网格，未来日期灰显不可选 */
@Composable
private fun DayGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    upper: LocalDate,
    onSelect: (LocalDate) -> Unit
) {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells: List<LocalDate?> = List<LocalDate?>(leading) { null } + days

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                Text(
                    w,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = UiTokens.SecondaryText
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        cells.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { date ->
                    val enabled = date != null && date <= upper
                    val isSelected = date != null && date == selected
                    val isToday = date != null && date == today
                    val feedback = pressFeedback()
                    Box(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) BrandBlue else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = if (isToday && !isSelected) 1.dp else 0.dp,
                                color = BrandBlue,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .pressable(feedback) { if (enabled) date?.let(onSelect) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (date != null) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected -> Color.White
                                    enabled -> MaterialTheme.colorScheme.onSurface
                                    else -> UiTokens.SoftDivider
                                }
                            )
                        }
                    }
                }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 12 个月网格，选中月份下钻回日历 */
@Composable
private fun MonthPickerGrid(
    year: Int,
    selected: LocalDate,
    upper: LocalDate,
    onSelect: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..12).chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { m ->
                    val enabled = YearMonth.of(year, m) <= YearMonth.from(upper)
                    val active = year == selected.year && m == selected.monthValue
                    PickerCell(
                        modifier = Modifier.weight(1f),
                        text = "${m}月",
                        active = active,
                        enabled = enabled,
                        onClick = { onSelect(m) }
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 年份网格，可上下滚动；选年份后回到月份页 */
@Composable
private fun YearPickerGrid(
    selectedYear: Int,
    upperYear: Int,
    onSelect: (Int) -> Unit
) {
    val years = (2000..upperYear).toList().reversed()
    val rows = years.chunked(3)
    val initialRow = (rows.indexOfFirst { it.contains(selectedYear) }).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRow)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(280.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(rows) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { y ->
                    PickerCell(
                        modifier = Modifier.weight(1f),
                        text = "${y}年",
                        active = y == selectedYear,
                        enabled = true,
                        onClick = { onSelect(y) }
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PickerCell(
    modifier: Modifier,
    text: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val feedback = pressFeedback()
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) BrandBlue else UiTokens.PageBackground,
                RoundedCornerShape(14.dp)
            )
            .pressable(feedback) { if (enabled) onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = when {
                active -> Color.White
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> UiTokens.SoftDivider
            }
        )
    }
}
