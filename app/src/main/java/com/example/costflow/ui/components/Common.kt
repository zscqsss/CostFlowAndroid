package com.example.costflow.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.costflow.data.TxDisplay
import com.example.costflow.data.local.Account
import com.example.costflow.ui.theme.BrandBlue
import com.example.costflow.ui.theme.ExpenseRed
import com.example.costflow.ui.theme.IncomeGreen
import com.example.costflow.util.formatAmountMinor
import com.example.costflow.util.hexToColor
import com.example.costflow.util.iconFor
import kotlin.math.roundToInt

/** 分类/账户图标：彩色圆角方块 + 白色图标，对应 iOS 的 Image(systemName:) */
@Composable
fun CategoryIcon(
    sf: String,
    hexColor: String,
    size: Dp = 36.dp,
    circular: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(if (circular) CircleShape else RoundedCornerShape(if (size >= 40.dp) 14.dp else 11.dp))
            .background(hexToColor(hexColor)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconFor(sf),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.fillMaxSize(0.54f)
        )
    }
}

/** 对应 iOS TransactionRow */
@Composable
fun TransactionRow(tx: TxDisplay, onClick: () -> Unit = {}) {
    val feedback = pressFeedback()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(feedback, onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(tx.categoryIcon, tx.categoryColor, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = tx.categoryLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (tx.note.isNotEmpty()) {
                Text(
                    text = tx.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = UiTokens.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = formatAmountMinor(tx.amountMinor),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (tx.isExpense) ExpenseRed else IncomeGreen
        )
    }
}

/** 对应 iOS .swipeActions(edge: .trailing)：左滑露出删除按钮 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    var rawOffset by remember { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(targetValue = rawOffset, label = "swipe")

    Box(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(ExpenseRed),
            contentAlignment = Alignment.CenterEnd
        ) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "删除", tint = Color.White)
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .background(UiTokens.Card)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = { rawOffset = if (rawOffset < -140f) -140f else 0f },
                        onDragCancel = { rawOffset = 0f }
                    ) { _, dragAmount ->
                        rawOffset = (rawOffset + dragAmount).coerceIn(-200f, 0f)
                    }
                }
        ) {
            content()
        }
    }
}

/** 对应 iOS AccountFilterMenu：空集 = 全部账户，可连续多选 */
@Composable
fun AccountFilterMenu(
    selection: Set<String>,
    accounts: List<Account>,
    onChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when {
        selection.isEmpty() -> "全部"
        selection.size == 1 -> selection.first()
        else -> "${selection.size}个账户"
    }
    val active = selection.isNotEmpty()

    Box(modifier) {
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (active) UiTokens.BrandSoft else UiTokens.TrackBackground)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.FilterList,
                contentDescription = null,
                tint = if (active) BrandBlue else UiTokens.SecondaryText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = if (active) BrandBlue else UiTokens.SecondaryText
            )
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = if (active) BrandBlue else UiTokens.SecondaryText,
                modifier = Modifier.size(16.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(UiTokens.Card, RoundedCornerShape(14.dp))
        ) {
            DropdownMenuItem(
                text = { Text("全部账户") },
                leadingIcon = {
                    if (selection.isEmpty()) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = BrandBlue)
                    }
                },
                onClick = { onChange(emptySet()); expanded = false }
            )
            accounts.forEach { account ->
                val checked = account.name in selection
                DropdownMenuItem(
                    text = { Text(account.name) },
                    leadingIcon = {
                        if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = BrandBlue)
                    },
                    onClick = {
                        val next = selection.toMutableSet()
                        if (!next.add(account.name)) next.remove(account.name)
                        onChange(next)
                    }
                )
            }
        }
    }
}

/** 对应 iOS ContentUnavailableView */
@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(UiTokens.TrackBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = Color(0xFFB4BBC6),
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.size(14.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = UiTokens.SecondaryText
            )
        }
    }
}
