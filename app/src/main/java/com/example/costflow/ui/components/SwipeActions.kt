package com.example.costflow.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 左滑露出的一个操作按钮 */
data class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val color: Color,
    val onClick: () -> Unit
)

@Stable
class SwipeActionsState internal constructor() {
    internal val anim = Animatable(0f)
    val offsetPx: Float get() = anim.value
    var expanded by mutableStateOf(false)
        private set

    internal suspend fun settle(target: Float) {
        anim.animateTo(target, spring(dampingRatio = 0.86f, stiffness = 420f))
        expanded = target > 0f
    }

    internal suspend fun dragTo(value: Float) = anim.snapTo(value)

    suspend fun collapse() = settle(0f)
}

/** [resetSignal] 变化时收起（用于开始拖拽、切换分段等场景） */
@Composable
fun rememberSwipeActionsState(resetSignal: Int = 0): SwipeActionsState {
    val state = remember { SwipeActionsState() }
    LaunchedEffect(resetSignal) {
        if (state.offsetPx != 0f) state.collapse()
    }
    return state
}

/**
 * MIUI 风格左滑操作：内容层跟手左移，右侧露出若干彩色按钮。
 * 手势只消费水平方向，垂直长按拖拽由 ReorderHandle 接管，两者互不冲突。
 */
@Composable
fun SwipeActions(
    actions: List<SwipeAction>,
    state: SwipeActionsState,
    modifier: Modifier = Modifier,
    radius: Dp = UiTokens.CardRadius,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val actionWidth = 66.dp
    val maxOffset = with(density) { actionWidth.toPx() * actions.size }
    val scope = rememberCoroutineScope()
    val currentActions by rememberUpdatedState(actions)

    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(UiTokens.Card)
    ) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            currentActions.forEach { action ->
                Box(
                    Modifier
                        .width(actionWidth)
                        .fillMaxHeight()
                        .background(action.color)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch { state.collapse() }
                            action.onClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            action.icon,
                            contentDescription = action.label,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            action.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset((-state.offsetPx).roundToInt(), 0) }
                .pointerInput(maxOffset) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                state.settle(
                                    if (state.offsetPx > maxOffset * 0.35f) maxOffset else 0f
                                )
                            }
                        },
                        onDragCancel = { scope.launch { state.collapse() } },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            scope.launch {
                                state.dragTo((state.offsetPx - delta).coerceIn(0f, maxOffset))
                            }
                        }
                    )
                }
        ) { content() }
    }
}
