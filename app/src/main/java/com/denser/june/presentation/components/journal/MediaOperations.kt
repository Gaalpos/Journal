package com.denser.june.presentation.components.journal

data class MediaOperations(
    val onItemSheetToggle: (Boolean) -> Unit = {},
    val onRemoveMedia: (String) -> Unit = {},
    val onMoveToFront: (String) -> Unit = {},
    /** Receives the new media order, front image first; null disables reordering. */
    val onReorderMedia: ((frontFirstOrder: List<String>) -> Unit)? = null,
    val onMediaClick: ((String) -> Unit)? = {},
    val onMediaLongClick: ((String) -> Unit)? = null,
    val frontMediaPath: String? = null,
    val onRemoveSong: () -> Unit = {},
    val onSongSheetToggle: (Boolean) -> Unit = {},
    val onTrimSong: () -> Unit = {},
    val onEditJournalSong: () -> Unit = {},
    val onRemoveLocation: () -> Unit = {},
    val onLocationDialogToggle: (Boolean) -> Unit = {},
    val onRemoveMood: () -> Unit = {},
    val onMoodSheetToggle: (Boolean) -> Unit = {},
    val onAudioClick: (String?) -> Unit = {},
    val onRemoveAudio: ((String) -> Unit)? = null
)

/**
 * Long-press drag callbacks for a media tile. Positions are in root (window) coordinates.
 * A long press released without moving still opens the tile's context menu.
 */
class MediaDragCallbacks(
    val onDragStart: (path: String, pointer: androidx.compose.ui.geometry.Offset) -> Unit,
    val onDrag: (pointer: androidx.compose.ui.geometry.Offset) -> Unit,
    val onDragEnd: () -> Unit,
)
