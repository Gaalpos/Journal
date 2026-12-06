package com.denser.june.presentation.components.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
fun JournalMosaicCard(
    modifier: Modifier = Modifier,
    mediaList: List<String>,
    enablePlayback: Boolean = false, // TODO: Resolve concurrent playback crash
    operations: MediaOperations,
    roundedCornerShape: RoundedCornerShape = RoundedCornerShape(24.dp),
    processingMediaPaths: Set<String> = emptySet(),
    enableContextMenu: Boolean = true,
    reorderState: MediaReorderState? = null,
    dragCallbacks: MediaDragCallbacks? = null,
    /** Position of this card's first tile in the overall display order. */
    slotOffset: Int = 0,
) {
    // Tiles are positional (not keyed by path) so a tile being long-press dragged keeps
    // its gesture while the live reorder changes which media it shows.
    @Composable
    fun Tile(index: Int, tileModifier: Modifier, isLargeItem: Boolean) {
        val path = mediaList[index]
        JournalMediaItem(
            path = path,
            modifier = tileModifier.reorderSlot(reorderState, slotOffset + index, path),
            isLargeItem = isLargeItem,
            enablePlayback = enablePlayback,
            enableContextMenu = enableContextMenu,
            operations = operations,
            isProcessing = processingMediaPaths.contains(path),
            dragCallbacks = dragCallbacks,
        )
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(roundedCornerShape)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            when (mediaList.size) {
                1 -> {
                    Tile(0, Modifier.fillMaxSize(), isLargeItem = true)
                }
                2 -> {
                    Tile(0, Modifier.weight(1f).fillMaxHeight(), isLargeItem = false)
                    Spacer(modifier = Modifier.width(4.dp))
                    Tile(1, Modifier.weight(1f).fillMaxHeight(), isLargeItem = false)
                }
                3 -> {
                    Tile(0, Modifier.weight(0.66f).fillMaxHeight(), isLargeItem = true)
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(0.34f).fillMaxHeight()) {
                        Tile(1, Modifier.weight(1f).fillMaxWidth(), isLargeItem = false)
                        Spacer(modifier = Modifier.height(4.dp))
                        Tile(2, Modifier.weight(1f).fillMaxWidth(), isLargeItem = false)
                    }
                }
            }
        }
    }
}
