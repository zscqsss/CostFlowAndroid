package com.example.costflow.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.costflow.ui.theme.BrandBlue

/**
 * 统一视觉 token：借鉴 MIUI 的浅色底 + 白色圆角卡片 + 柔和阴影 + 轻量按压反馈。
 * 只影响观感与交互手感，不改变任何业务行为。
 */
object UiTokens {
    val PageBackground = Color(0xFFF4F6F9)
    val Card = Color(0xFFFFFFFF)
    val TrackBackground = Color(0xFFEBEEF3)
    val SoftDivider = Color(0xFFEDF0F4)
    val SecondaryText = Color(0xFF8A9099)
    val BrandSoft = Color(0xFFE8F1FF)
    val DangerSoft = Color(0xFFFFEFEC)
    val CardRadius = 20.dp
    val SmallRadius = 12.dp
    val PagePadding = 16.dp
}

/** 卡片容器：轻阴影 + 大圆角 + 白底 */
@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = UiTokens.CardRadius,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .shadow(
                elevation = 1.5.dp,
                shape = RoundedCornerShape(radius),
                ambientColor = Color(0x12000000),
                spotColor = Color(0x12000000)
            )
            .clip(RoundedCornerShape(radius))
            .background(UiTokens.Card)
    ) { content() }
}

/** 单个可点击区域的缩放反馈（MIUI 风格按压，不用 ripple） */
data class PressFeedback(val source: MutableInteractionSource, val scale: Float)

@Composable
fun pressFeedback(): PressFeedback {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        label = "pressScale"
    )
    return PressFeedback(source, scale)
}

fun Modifier.pressable(feedback: PressFeedback, onClick: () -> Unit): Modifier = this
    .graphicsLayer {
        scaleX = feedback.scale
        scaleY = feedback.scale
    }
    .clickable(
        interactionSource = feedback.source,
        indication = null,
        onClick = onClick
    )

/** 胶囊分段选择器，选中项带白底与柔和阴影，颜色带过渡动画 */
@Composable
fun <T> SegmentedTabs(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(UiTokens.TrackBackground)
            .padding(4.dp)
    ) {
        items.forEach { (value, label) ->
            val active = value == selected
            val bg by animateColorAsState(
                targetValue = if (active) UiTokens.Card else Color.Transparent,
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = if (active) BrandBlue else UiTokens.SecondaryText,
                label = "segFg"
            )
            val feedback = pressFeedback()
            Box(
                Modifier
                    .weight(1f)
                    .shadow(
                        elevation = if (active) 2.dp else 0.dp,
                        shape = RoundedCornerShape(10.dp),
                        ambientColor = Color(0x10000000),
                        spotColor = Color(0x10000000)
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .pressable(feedback) { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = fg,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

/** 分组小标题，用于卡片之间的说明文字 */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        color = UiTokens.SecondaryText,
        modifier = modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
    )
}

/** 卡片内的细分割线，左右留白，不再通栏硬切 */
@Composable
fun SoftDivider(modifier: Modifier = Modifier, startIndent: androidx.compose.ui.unit.Dp = 16.dp) {
    Box(modifier.fillMaxWidth().padding(start = startIndent)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(UiTokens.SoftDivider)
        )
    }
}
