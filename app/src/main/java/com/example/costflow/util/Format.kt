package com.example.costflow.util

import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

val CsvDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)

/** 金额以「分」存储，展示时按 iOS 原版规则：整数不显示小数，否则保留 2 位 */
fun formatAmountMinor(minor: Long): String {
    if (minor % 100L == 0L) return (minor / 100L).toString()
    return String.format(Locale.CHINA, "%.2f", minor / 100.0)
}

fun parseAmountToMinor(text: String): Long? {
    val value = text.trim().toDoubleOrNull() ?: return null
    if (value <= 0.0) return null
    return (value * 100.0).roundToLong()
}

fun hexToColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: IllegalArgumentException) {
    Color(0xFFB0BEC5)
}

fun Long.toLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun Long.toLocalDateTime(): LocalDateTime =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDateTime()

fun LocalDateTime.toEpochMillis(): Long =
    atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun LocalDate.startEpochMillis(): Long =
    atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun LocalDate.isToday(): Boolean = this == LocalDate.now()

fun LocalDate.isYesterday(): Boolean = this == LocalDate.now().minusDays(1)

/** 对应 iOS 首页顶部日期标签 */
fun dayLabel(date: LocalDate): String = when {
    date.isToday() -> "今日"
    date.isYesterday() -> "昨日"
    else -> "${date.monthValue}月${date.dayOfMonth}日"
}

/** 对应 iOS 列表 Section 头：M月d日 星期X */
fun sectionLabel(date: LocalDate): String = when {
    date.isToday() -> "今天"
    date.isYesterday() -> "昨天"
    else -> {
        val week = when (date.dayOfWeek.value) {
            1 -> "一"; 2 -> "二"; 3 -> "三"; 4 -> "四"
            5 -> "五"; 6 -> "六"; else -> "日"
        }
        "${date.monthValue}月${date.dayOfMonth}日 星期$week"
    }
}

/** 所有时间选择禁止进入未来 */
fun canGoNextDay(selected: LocalDate): Boolean = selected < LocalDate.now()
