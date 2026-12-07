package com.denser.june.presentation.screens.editor.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.denser.june.core.R
import com.denser.june.core.domain.model.JournalAudio
import com.denser.june.core.domain.model.JournalLocation
import com.denser.june.core.domain.model.SongDetails
import com.denser.june.presentation.components.JuneConnectedButtonGroup
import com.denser.june.presentation.components.journal.JournalMediaItem
import com.denser.june.presentation.components.journal.JournalMosaicCard
import com.denser.june.presentation.components.journal.rememberMediaReorderState
import kotlinx.coroutines.launch

sealed interface JournalPreviewItem {
    data class Images(val paths: List<String>) : JournalPreviewItem
    data class Audios(val audios: List<JournalAudio>) : JournalPreviewItem
    data class Song(val details: SongDetails) : JournalPreviewItem
    data class Map(val location: JournalLocation) : JournalPreviewItem
    data class Mood(val mood: com.denser.june.core.domain.model.JournalMood) : JournalPreviewItem
}

typealias MediaOperations = com.denser.june.presentation.components.journal.MediaOperations

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun JournalItemsPreview(
    mediaPaths: List<String>,
    audios: List<JournalAudio> = emptyList(),
    songDetails: SongDetails?,
    location: JournalLocation?,
    mood: com.denser.june.core.domain.model.JournalMood? = null,
    mediaOperations: MediaOperations,
    processingMediaPaths: Set<String> = emptySet(),
    processingAudioIds: Set<String> = emptySet(),
    readOnly: Boolean = false,
    selectedSlideIndex: Int? = null,
    onSlideIndexChange: ((Int) -> Unit)? = null,
    onAudioClick: ((String?) -> Unit)? = null,
    onShowAllClick: () -> Unit = {},
    theme: com.denser.june.core.domain.model.JournalTheme? = null
) {
    val scope = rememberCoroutineScope()

    // Images are stored oldest-first with the front image last; the strip shows them front-first.
    val reorderState = rememberMediaReorderState { order ->
        mediaOperations.onReorderMedia?.invoke(order)
    }
    val sourceImages = remember(mediaPaths) { mediaPaths.reversed() }
    val displayImages = reorderState.displayOrder(sourceImages)
    val currentDisplayImages by rememberUpdatedState(displayImages)
    val dragCallbacks = remember(reorderState) { reorderState.callbacks { currentDisplayImages } }
    val reorderEnabled = !readOnly && mediaOperations.onReorderMedia != null && mediaPaths.size > 1
    val stripScrollState = rememberScrollState()
    var stripBounds by remember { mutableStateOf(Rect.Zero) }
    val edgeZonePx = with(LocalDensity.current) { 48.dp.toPx() }
    val isDraggingMedia = reorderState.draggingPath != null

    // Scroll the strip while the finger rests near either edge, re-checking the slot under it.
    LaunchedEffect(isDraggingMedia) {
        while (isDraggingMedia) {
            withFrameNanos { }
            val x = reorderState.pointer.x
            val speed = when {
                x < stripBounds.left + edgeZonePx -> -12f
                x > stripBounds.right - edgeZonePx -> 12f
                else -> 0f
            }
            if (speed != 0f && stripScrollState.scrollBy(speed) != 0f) {
                reorderState.evaluate()
            }
        }
    }

    val verticalSlides = remember(mediaPaths, audios, songDetails, location, mood) {
        val list = mutableListOf<JournalPreviewItem>()
        if (mediaPaths.isNotEmpty()) list.add(JournalPreviewItem.Images(mediaPaths))
        if (audios.isNotEmpty()) list.add(JournalPreviewItem.Audios(audios))
        if (songDetails != null) list.add(JournalPreviewItem.Song(songDetails))
        if (location != null) list.add(JournalPreviewItem.Map(location))
        if (mood != null) list.add(JournalPreviewItem.Mood(mood))
        list
    }

    var localSlideIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentTargetIndex = (selectedSlideIndex ?: localSlideIndex).coerceIn(0, (verticalSlides.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = currentTargetIndex, pageCount = { verticalSlides.size })

    LaunchedEffect(currentTargetIndex, verticalSlides.size) {
        if (verticalSlides.isNotEmpty() && pagerState.currentPage != currentTargetIndex) {
            pagerState.scrollToPage(currentTargetIndex)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        localSlideIndex = pagerState.currentPage
        onSlideIndexChange?.invoke(pagerState.currentPage)
    }

    val currentSlide = if (verticalSlides.isNotEmpty()) verticalSlides.getOrNull(pagerState.currentPage) else null

    data class ButtonConfig(
        val type: String,
        val iconRes: Int,
        val filledIconRes: Int,
        val isSelected: Boolean,
        val exists: Boolean,
        val onClick: () -> Unit
    )

    val buttons = listOf(
        ButtonConfig(
            type = "Images",
            iconRes = R.drawable.art_track_24px,
            filledIconRes = R.drawable.art_track_24px_fill,
            isSelected = currentSlide is JournalPreviewItem.Images,
            exists = mediaPaths.isNotEmpty(),
            onClick = {
                val idx = verticalSlides.indexOfFirst { it is JournalPreviewItem.Images }
                if (idx != -1) scope.launch { pagerState.animateScrollToPage(idx) }
                else if (!readOnly) mediaOperations.onItemSheetToggle(true)
            }
        ),
        ButtonConfig(
            type = "Audios",
            iconRes = R.drawable.perm_camera_mic,
            filledIconRes = R.drawable.perm_camera_mic_fill,
            isSelected = currentSlide is JournalPreviewItem.Audios,
            exists = audios.isNotEmpty(),
            onClick = {
                val idx = verticalSlides.indexOfFirst { it is JournalPreviewItem.Audios }
                if (idx != -1) scope.launch { pagerState.animateScrollToPage(idx) }
                else if (!readOnly) (onAudioClick ?: mediaOperations.onAudioClick)?.invoke(null)
            }
        ),
        ButtonConfig(
            type = "Song",
            iconRes = R.drawable.music_video_24px,
            filledIconRes = R.drawable.music_video_24px_fill,
            isSelected = currentSlide is JournalPreviewItem.Song,
            exists = songDetails != null,
            onClick = {
                val idx = verticalSlides.indexOfFirst { it is JournalPreviewItem.Song }
                if (idx != -1) scope.launch { pagerState.animateScrollToPage(idx) }
                else if (!readOnly) mediaOperations.onSongSheetToggle(true)
            }
        ),
        ButtonConfig(
            type = "Map",
            iconRes = R.drawable.location_chip_24px,
            filledIconRes = R.drawable.location_chip_24px_fill,
            isSelected = currentSlide is JournalPreviewItem.Map,
            exists = location != null,
            onClick = {
                val idx = verticalSlides.indexOfFirst { it is JournalPreviewItem.Map }
                if (idx != -1) scope.launch { pagerState.animateScrollToPage(idx) }
                else if (!readOnly) mediaOperations.onLocationDialogToggle(true)
            }
        ),
        ButtonConfig(
            type = "Mood",
            iconRes = R.drawable.mood_24px,
            filledIconRes = R.drawable.mood_24px_fill,
            isSelected = currentSlide is JournalPreviewItem.Mood,
            exists = mood != null,
            onClick = {
                val idx = verticalSlides.indexOfFirst { it is JournalPreviewItem.Mood }
                if (idx != -1) scope.launch { pagerState.animateScrollToPage(idx) }
                else if (!readOnly) mediaOperations.onMoodSheetToggle(true)
            }
        )
    )

    Column {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { stripBounds = it.boundsInRoot() }
        ) {
            val pagerHeight = maxWidth / 1.7f
            VerticalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pagerHeight),
                pageSpacing = 8.dp,
                beyondViewportPageCount = 2,
                key = { pageIndex ->
                    when (val slide = verticalSlides.getOrNull(pageIndex)) {
                        is JournalPreviewItem.Song -> "song_${slide.details.title}_${slide.details.artistName}"
                        is JournalPreviewItem.Map -> "map_${slide.location.latitude}_${slide.location.longitude}"
                        is JournalPreviewItem.Images -> "images"
                        is JournalPreviewItem.Mood -> "mood"
                        is JournalPreviewItem.Audios -> "audios_${slide.audios.hashCode()}"
                        null -> pageIndex
                    }
                }
            ) { pageIndex ->
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val slide = verticalSlides.getOrNull(pageIndex) ?: return@Box
                    when (slide) {
                        is JournalPreviewItem.Audios -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                JournalAudioItem(
                                    audios = slide.audios,
                                    onOpenStudio = if (!readOnly) (onAudioClick ?: mediaOperations.onAudioClick) else null,
                                    onRemove = if (!readOnly) mediaOperations.onRemoveAudio else null,
                                    theme = theme,
                                    processingAudioIds = processingAudioIds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        is JournalPreviewItem.Song -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                JournalSongItem(
                                    details = slide.details,
                                    isFetching = false,
                                    onRemove = if (!readOnly) mediaOperations.onRemoveSong else null,
                                    onEditJournal = if (!readOnly) mediaOperations.onEditJournalSong else null,
                                    onOpenLibrary = if (!readOnly) { { mediaOperations.onSongSheetToggle(true) } } else null,
                                    onTrim = if (!readOnly) mediaOperations.onTrimSong else null,
                                    theme = theme,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        is JournalPreviewItem.Map -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                JournalMapItem(
                                    location = slide.location,
                                    onMapClick = if (!readOnly) { { mediaOperations.onLocationDialogToggle(true) } } else null,
                                    onRemove = if (!readOnly) mediaOperations.onRemoveLocation else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        is JournalPreviewItem.Mood -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                com.denser.june.presentation.components.journal.JournalMoodItem(
                                    mood = slide.mood,
                                    onClick = if (!readOnly) { { mediaOperations.onMoodSheetToggle(true) } } else null,
                                    onRemove = if (!readOnly) mediaOperations.onRemoveMood else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        is JournalPreviewItem.Images -> {
                            val chunks = remember(displayImages) { displayImages.chunked(3) }
                            val widthFraction = if (chunks.size > 1) 0.95f else 1f
                            val effectiveOperations = remember(mediaOperations, readOnly) {
                                if (readOnly) {
                                    mediaOperations.copy(
                                        onMediaClick = null,
                                        onItemSheetToggle = {},
                                        onRemoveMedia = {},
                                        onMoveToFront = {}
                                    )
                                } else {
                                    mediaOperations
                                }
                            }

                            // A plain scrolling Row rather than a LazyRow: cards are never
                            // disposed, so a tile keeps its drag gesture however far the strip
                            // scrolls. Journals hold few enough images for this to be cheap.
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val cardWidth = if (chunks.size > 1) {
                                    (maxWidth - 32.dp) * widthFraction
                                } else {
                                    maxWidth - 32.dp
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .horizontalScroll(stripScrollState, enabled = reorderState.draggingPath == null)
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    chunks.forEachIndexed { chunkIndex, chunk ->
                                        key(chunkIndex) {
                                            JournalMosaicCard(
                                                modifier = Modifier
                                                    .width(cardWidth)
                                                    .fillMaxHeight(),
                                                mediaList = chunk,
                                                operations = effectiveOperations,
                                                processingMediaPaths = processingMediaPaths,
                                                enableContextMenu = !readOnly,
                                                reorderState = if (reorderEnabled) reorderState else null,
                                                dragCallbacks = if (reorderEnabled) dragCallbacks else null,
                                                slotOffset = chunkIndex * 3,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // The lifted image, drawn above the pager so no card or page clips it.
            val liftedPath = reorderState.draggingPath
            if (liftedPath != null) {
                val density = LocalDensity.current
                val size = reorderState.liftedSize
                Box(
                    modifier = Modifier
                        .zIndex(1f)
                        .offset {
                            val topLeft = reorderState.pointer - reorderState.grabOffset - stripBounds.topLeft
                            IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt())
                        }
                        .size(with(density) { size.width.toDp() }, with(density) { size.height.toDp() })
                        .graphicsLayer {
                            scaleX = 1.06f
                            scaleY = 1.06f
                            shadowElevation = 12.dp.toPx()
                            shape = RoundedCornerShape(16.dp)
                            clip = true
                        }
                ) {
                    JournalMediaItem(
                        path = liftedPath,
                        modifier = Modifier.fillMaxSize(),
                        operations = mediaOperations,
                        isLargeItem = false,
                        enablePlayback = false,
                        enableContextMenu = false,
                        isProcessing = false,
                    )
                }
            }
        }

        if (mediaPaths.isNotEmpty() || audios.isNotEmpty() || songDetails != null || location != null || mood != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                JuneConnectedButtonGroup(
                    options = buttons,
                    selected = { it.isSelected },
                    onSelect = { it.onClick() },
                    itemEnabled = { it.exists || !readOnly },
                    buttonModifier = Modifier
                        .height(32.dp)
                        .width(48.dp),
                    contentPadding = PaddingValues(0.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    colors = ToggleButtonDefaults.toggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    )
                ) { config, isSelected ->
                    Icon(
                        painter = painterResource(if (isSelected) config.filledIconRes else config.iconRes),
                        contentDescription = config.type,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(
                    onClick = onShowAllClick,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                ) {
                    Text(text = "Show all", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}