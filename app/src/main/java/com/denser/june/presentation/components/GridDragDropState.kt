package com.denser.june.presentation.components

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.toOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Drag-and-drop reordering for items of a [LazyGridState], addressed by their lazy keys.
 *
 * [canMove] limits which keys take part (so header items such as cards spanning the
 * whole row stay put), and [onMove] is called each time the dragged item passes over
 * another one, so the caller can swap them in its own list.
 */
class GridDragDropState internal constructor(
    private val gridState: LazyGridState,
    private val scope: CoroutineScope,
    private val canMove: (Any) -> Boolean,
    private val onMove: (fromKey: Any, toKey: Any) -> Unit,
    private val onDragEnd: () -> Unit,
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set

    private var dragDelta by mutableStateOf(Offset.Zero)
    private var initialOffset by mutableStateOf(Offset.Zero)

    internal val scrollChannel = Channel<Float>(Channel.CONFLATED)

    /** Translation to apply to the dragged item so it follows the finger. */
    val draggingItemOffset: Offset
        get() {
            val info = draggingItemInfo() ?: return Offset.Zero
            return initialOffset + dragDelta - info.offset.toOffset()
        }

    private fun draggingItemInfo(): LazyGridItemInfo? {
        val key = draggingKey ?: return null
        return gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
    }

    fun onDragStart(key: Any) {
        val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        draggingKey = key
        initialOffset = info.offset.toOffset()
        dragDelta = Offset.Zero
    }

    fun onDrag(delta: Offset) {
        if (draggingKey == null) return
        dragDelta += delta
        val dragging = draggingItemInfo() ?: return

        val topLeft = initialOffset + dragDelta
        val center = topLeft + Offset(dragging.size.width / 2f, dragging.size.height / 2f)

        val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            item.key != dragging.key &&
                canMove(item.key) &&
                center.x >= item.offset.x && center.x <= item.offset.x + item.size.width &&
                center.y >= item.offset.y && center.y <= item.offset.y + item.size.height
        }

        if (target != null) {
            // Keep the viewport anchored when the first visible item is involved,
            // otherwise the grid would jump to follow the moved item.
            val first = gridState.firstVisibleItemIndex
            if (dragging.index == first || target.index == first) {
                val offset = gridState.firstVisibleItemScrollOffset
                scope.launch { gridState.scrollToItem(first, offset) }
            }
            onMove(dragging.key, target.key)
        } else {
            val layout = gridState.layoutInfo
            val top = topLeft.y
            val bottom = top + dragging.size.height
            val overscroll = when {
                delta.y > 0 -> (bottom - layout.viewportEndOffset).coerceAtLeast(0f)
                delta.y < 0 -> (top - layout.viewportStartOffset).coerceAtMost(0f)
                else -> 0f
            }
            if (overscroll != 0f) scrollChannel.trySend(overscroll)
        }
    }

    fun onDragStop() {
        if (draggingKey == null) return
        draggingKey = null
        dragDelta = Offset.Zero
        initialOffset = Offset.Zero
        onDragEnd()
    }
}

@Composable
fun rememberGridDragDropState(
    gridState: LazyGridState,
    canMove: (Any) -> Boolean,
    onMove: (fromKey: Any, toKey: Any) -> Unit,
    onDragEnd: () -> Unit,
): GridDragDropState {
    val scope = rememberCoroutineScope()
    val currentCanMove by rememberUpdatedState(canMove)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val state = remember(gridState, scope) {
        GridDragDropState(
            gridState = gridState,
            scope = scope,
            canMove = { currentCanMove(it) },
            onMove = { from, to -> currentOnMove(from, to) },
            onDragEnd = { currentOnDragEnd() },
        )
    }
    LaunchedEffect(state) {
        for (diff in state.scrollChannel) {
            gridState.scrollBy(diff)
        }
    }
    return state
}
