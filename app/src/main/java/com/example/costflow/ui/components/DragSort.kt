package com.example.costflow.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs

/**
 * 长按拖拽排序把手：长按后进入拖拽态，垂直位移按 [itemHeightPx] 换算成"上移/下移一格"，
 * 通过 [onShift] 实时通知外部重排，松手调用 [onEnd] 持久化。
 * 只消费垂直方向，水平滑动留给 SwipeActions。
 */
@Stable
class ReorderHandle internal constructor(
    private val itemHeightPx: Float,
    private val view: View,
    private val onStart: () -> Unit,
    private val onShift: (Int) -> Unit,
    private val onEnd: () -> Unit
) {
    var dragging by mutableStateOf(false)
        internal set
    var offsetY by mutableFloatStateOf(0f)
        internal set
    private var accumulated = 0f

    val modifier: Modifier = Modifier.pointerInput(itemHeightPx) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                dragging = true
                offsetY = 0f
                accumulated = 0f
                onStart()
            },
            onDragEnd = { finish() },
            onDragCancel = { finish() },
            onDrag = { change, amount ->
                // 偏水平的手势让给左滑操作
                if (abs(amount.x) > abs(amount.y) * 1.2f) return@detectDragGesturesAfterLongPress
                change.consume()
                accumulated += amount.y
                offsetY += amount.y
                val step = itemHeightPx.coerceAtLeast(1f)
                while (accumulated >= step) {
                    accumulated -= step
                    onShift(1)
                    offsetY -= step // 列表重排后抵消位置变化，卡片始终跟手
                }
                while (accumulated <= -step) {
                    accumulated += step
                    onShift(-1)
                    offsetY += step
                }
            }
        )
    }

    private fun finish() {
        if (!dragging) return
        dragging = false
        offsetY = 0f
        accumulated = 0f
        onEnd()
    }
}

@Composable
fun rememberReorderHandle(
    itemHeightPx: Float,
    onStart: () -> Unit,
    onShift: (Int) -> Unit,
    onEnd: () -> Unit
): ReorderHandle {
    val view = LocalView.current
    val start by rememberUpdatedState(onStart)
    val shift by rememberUpdatedState(onShift)
    val end by rememberUpdatedState(onEnd)
    return remember(itemHeightPx, view) {
        ReorderHandle(itemHeightPx, view, { start() }, { shift(it) }, { end() })
    }
}
