package com.denser.june.presentation.components.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Live drag-to-reorder for media laid out in fixed slots (the editor strip's mosaic cards).
 *
 * Long-pressing a tile lifts its media into a floating copy that follows the finger
 * ([pointer], [grabOffset], [liftedSize]); as the finger passes over another slot, the
 * media moves into it straight away and the rest shift. The new order is handed to
 * [onCommit] (front-first, like [displayOrder]) when the finger lifts.
 */
class MediaReorderState internal constructor(
    private val onCommit: (List<String>) -> Unit,
) {
    /** Root bounds of each visible slot, by its position in the display order. */
    private val slotBounds = HashMap<Int, Rect>()

    private var order by mutableStateOf<List<String>>(emptyList())
    /** Order already committed but not yet reflected in the source list. */
    private var pendingOrder: List<String>? = null

    var draggingPath by mutableStateOf<String?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var grabOffset = Offset.Zero
        private set
    var liftedSize = Size.Zero
        private set

    /** The order to show: the live one while dragging, otherwise [source] (front-first). */
    fun displayOrder(source: List<String>): List<String> {
        if (draggingPath != null) return order
        val pending = pendingOrder
        if (pending != null) {
            if (pending != source && pending.size == source.size && pending.toSet() == source.toSet()) {
                return pending
            }
            pendingOrder = null
        }
        return source
    }

    internal fun updateSlot(index: Int, rect: Rect) {
        slotBounds[index] = rect
    }

    internal fun removeSlot(index: Int) {
        slotBounds.remove(index)
    }

    fun callbacks(currentOrder: () -> List<String>) = MediaDragCallbacks(
        onDragStart = { path, position ->
            val list = currentOrder()
            val index = list.indexOf(path)
            val rect = slotBounds[index]
            if (index != -1 && rect != null) {
                order = list
                pointer = position
                grabOffset = position - rect.topLeft
                liftedSize = rect.size
                draggingPath = path
            }
        },
        onDrag = { position ->
            pointer = position
            evaluate()
        },
        onDragEnd = {
            val dragged = draggingPath
            if (dragged != null) {
                val finalOrder = order
                draggingPath = null
                if (finalOrder != pendingOrder) {
                    pendingOrder = finalOrder
                    onCommit(finalOrder)
                }
            }
        },
    )

    /** Moves the dragged media into the slot under the finger, if it is a different one. */
    fun evaluate() {
        val dragged = draggingPath ?: return
        val from = order.indexOf(dragged)
        val to = slotBounds.entries
            .firstOrNull { (index, rect) -> index != from && rect.contains(pointer) }
            ?.key ?: return
        if (from == -1 || to !in order.indices) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
}

@Composable
fun rememberMediaReorderState(onCommit: (List<String>) -> Unit): MediaReorderState {
    val currentOnCommit by rememberUpdatedState(onCommit)
    return remember { MediaReorderState { currentOnCommit(it) } }
}

/** Registers the slot's bounds and hides the media being dragged (it floats instead). */
@Composable
internal fun Modifier.reorderSlot(state: MediaReorderState?, slotIndex: Int, path: String): Modifier {
    if (state == null) return this
    DisposableEffect(state, slotIndex) {
        onDispose { state.removeSlot(slotIndex) }
    }
    val isLifted = state.draggingPath == path
    return this
        .onGloballyPositioned { state.updateSlot(slotIndex, it.boundsInRoot()) }
        .graphicsLayer { alpha = if (isLifted) 0f else 1f }
}
