package com.denser.june.presentation.components.journal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.denser.june.core.R
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.JournalLocation
import com.denser.june.core.domain.model.enums.TagCategory
import com.denser.june.core.utils.*
import com.denser.june.presentation.utils.TagUiUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JournalCard(
    journal: Journal,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    is24Hour: Boolean = false,
    showDate: Boolean = false,
    isHighlighted: Boolean = false,
    actionIcon: Int? = null,
    onActionClick: (() -> Unit)? = null,
    onToggleBookmark: (() -> Unit)? = null,
    onJournalClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    colors: JournalCardColors = rememberJournalCardColors(journal),
    extraBadgeText: String? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val displayTitle = rememberJournalDisplayTitle(journal)
    val titleMaxLines = journalTitleMaxLines(journal)
    val formattedDate = remember(journal.dateTime) { journal.dateTime.toFullDate() }
    var everHighlighted by remember { mutableStateOf(isHighlighted) }
    if (isHighlighted) everHighlighted = true

    val highlightBorderColor = if (everHighlighted) {
        animateColorAsState(
            targetValue = if (isHighlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
            } else {
                Color.Transparent
            },
            animationSpec = tween(durationMillis = 600),
            label = "journal_card_highlight"
        ).value
    } else {
        Color.Transparent
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (everHighlighted && highlightBorderColor.alpha > 0f) {
                    Modifier.border(width = 2.dp, color = highlightBorderColor, shape = shape)
                } else Modifier
            )
            .clip(shape)
            .combinedClickable(
                enabled = onJournalClick != null || onLongClick != null,
                onClick = { onJournalClick?.invoke() },
                onLongClick = onLongClick
            ),
        colors = CardDefaults.cardColors(
            containerColor = colors.containerColor
        ),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                JournalThumbnail(
                    journal = journal,
                    containerColor = colors.innerContainerColor,
                    mediaOperations = DefaultCardMediaOperations
                )
                Spacer(modifier = Modifier.width(14.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.dateColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    JuneBadge(
                        show = journal.isDraft,
                        icon = R.drawable.edit_24px_fill
                    )

                    JuneBadge(
                        show = !extraBadgeText.isNullOrBlank(),
                        icon = R.drawable.schedule_24px,
                        label = extraBadgeText
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )

                journal.prompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                    com.denser.june.presentation.screens.prompts.PromptBanner(
                        prompt = prompt,
                        compact = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                JournalCardPills(
                    journal = journal,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            JournalActionButton(
                isBookmarked = journal.isBookmarked,
                innerContainerColor = colors.innerContainerColor,
                actionIcon = actionIcon,
                onActionClick = onActionClick,
                onToggleBookmark = onToggleBookmark
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HighlightJournalCard(
    journal: Journal,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    is24Hour: Boolean = false,
    isHighlighted: Boolean = false,
    actionIcon: Int? = null,
    onActionClick: (() -> Unit)? = null,
    onToggleBookmark: (() -> Unit)? = null,
    onJournalClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    colors: JournalCardColors = rememberJournalCardColors(journal),
    forceLargeLayout: Boolean = false,
    extraBadgeText: String? = null
) {
    if (journal.images.isEmpty() && !forceLargeLayout) {
        JournalCard(
            journal = journal,
            modifier = modifier,
            shape = shape,
            is24Hour = is24Hour,
            isHighlighted = isHighlighted,
            actionIcon = actionIcon,
            onActionClick = onActionClick,
            onToggleBookmark = onToggleBookmark,
            onJournalClick = onJournalClick,
            onLongClick = onLongClick,
            colors = colors,
            extraBadgeText = extraBadgeText
        )
    } else {
        val displayImages = remember(journal.images) {
            journal.images.reversed().take(3)
        }
        val displayTitle = rememberJournalDisplayTitle(journal)
        val titleMaxLines = journalTitleMaxLines(journal)
        val dayText = remember(journal.dateTime) { journal.dateTime.toDayOfMonth() }
        val monthText = remember(journal.dateTime) { journal.dateTime.toShortMonth() }
        var everHighlighted by remember { mutableStateOf(isHighlighted) }
        if (isHighlighted) everHighlighted = true

        val highlightBorderColor = if (everHighlighted) {
            animateColorAsState(
                targetValue = if (isHighlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                } else {
                    Color.Transparent
                },
                animationSpec = tween(durationMillis = 600),
                label = "highlight_journal_card_border"
            ).value
        } else {
            Color.Transparent
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (everHighlighted && highlightBorderColor.alpha > 0f) {
                        Modifier.border(width = 2.dp, color = highlightBorderColor, shape = shape)
                    } else Modifier
                )
                .clip(shape)
                .combinedClickable(
                    enabled = onJournalClick != null || onLongClick != null,
                    onClick = { onJournalClick?.invoke() },
                    onLongClick = onLongClick
                ),
            colors = CardDefaults.cardColors(
                containerColor = colors.containerColor
            ),
            shape = shape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = dayText,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = monthText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.dateColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = titleMaxLines,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        JournalMetadataBadges(
                            journal = journal,
                            extraBadgeText = extraBadgeText
                        )
                    }
                    JournalActionButton(
                        isBookmarked = journal.isBookmarked,
                        innerContainerColor = colors.innerContainerColor,
                        actionIcon = actionIcon,
                        onActionClick = onActionClick,
                        onToggleBookmark = onToggleBookmark
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (displayImages.isNotEmpty()) {
                    JournalMosaicCard(
                        mediaList = displayImages,
                        enablePlayback = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.7f),
                        operations = DefaultCardMediaOperations,
                        roundedCornerShape = RoundedCornerShape(16.dp)
                    )
                }
                journal.location?.let { location ->
                    JournalCardLocation(location = location, color = colors.dateColor)
                }
                journal.prompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                    com.denser.june.presentation.screens.prompts.PromptBanner(
                        prompt = prompt,
                        compact = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                JournalCardPills(
                    journal = journal,
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun JournalCardLocation(location: JournalLocation, color: Color) {
    val name = location.name?.takeIf { it.isNotBlank() }
    val locality = location.locality?.takeIf { it.isNotBlank() && it != name }
    val label = when {
        name != null && locality != null -> "$name · $locality"
        name != null -> name
        locality != null -> locality
        else -> location.address?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.pinned_location)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.location_on_24px),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The entry's mood, people and topics, wrapping onto a new line when they do not fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalCardPills(journal: Journal, modifier: Modifier = Modifier) {
    val hasTagPills = remember(journal.tags) {
        journal.tags.any { TagCategory.fromTag(it) != TagCategory.Spaces }
    }
    if (journal.mood == null && !hasTagPills) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        JournalMoodPill(mood = journal.mood)
        JournalPeoplePill(tags = journal.tags)
        JournalTopicsPill(tags = journal.tags)
    }
}

/** The people tagged in an entry (`@name` tags), in one pill. Nothing if there are none. */
@Composable
fun JournalPeoplePill(tags: List<String>, modifier: Modifier = Modifier) {
    JournalTagCategoryPill(
        tags = tags,
        category = TagCategory.People,
        iconRes = { count -> if (count > 1) R.drawable.groups_24px else R.drawable.person_24px },
        modifier = modifier
    )
}

/** The topics of an entry (`#topic` tags), in one pill. Nothing if there are none. */
@Composable
fun JournalTopicsPill(tags: List<String>, modifier: Modifier = Modifier) {
    JournalTagCategoryPill(
        tags = tags,
        category = TagCategory.Topics,
        iconRes = { TagCategory.Topics.iconRes },
        modifier = modifier
    )
}

@Composable
private fun JournalTagCategoryPill(
    tags: List<String>,
    category: TagCategory,
    iconRes: (count: Int) -> Int,
    modifier: Modifier = Modifier
) {
    val names = remember(tags, category) {
        TagUtils.filterTagsByCategory(tags, category).map(TagUtils::getCleanTagName)
    }
    if (names.isEmpty()) return
    val spec = TagUiUtils.getCategoryUiSpec(category)
    Surface(
        shape = RoundedCornerShape(50),
        color = spec.containerColor,
        contentColor = spec.color,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(iconRes(names.size)),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = names.joinToString(", "),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// Show a real title in full; only cap the fallback taken from the entry's body text.
private fun journalTitleMaxLines(journal: Journal): Int =
    if (journal.title.isNotBlank()) Int.MAX_VALUE else 3
