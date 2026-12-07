package com.denser.june.presentation.screens.mood

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.june.core.R
import com.denser.june.core.domain.model.Emotion
import com.denser.june.core.domain.model.JournalMood
import com.denser.june.core.domain.model.MoodFactor
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.presentation.components.overlay.JuneBottomSheet

/** Overall feeling, emotions and what is behind them: shared by check-ins and journal moods. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPickerSections(
    valence: MoodValence?,
    emotions: List<Emotion>,
    factors: List<MoodFactor>,
    valenceQuestion: String,
    onValence: (MoodValence) -> Unit,
    onToggleEmotion: (Emotion) -> Unit,
    onToggleFactor: (MoodFactor) -> Unit,
) {
    // Pleasant emotions first after a good feeling, unpleasant ones first after a bad one.
    val orderedEmotions = remember(valence) {
        val score = valence?.score ?: 0
        when {
            score > 0 -> Emotion.entries.sortedByDescending { it.pleasantness }
            score < 0 -> Emotion.entries.sortedBy { it.pleasantness }
            else -> Emotion.entries
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MoodSectionTitle(valenceQuestion)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MoodValence.entries.forEach { option ->
                    ValenceOption(
                        valence = option,
                        isSelected = valence == option,
                        onClick = { onValence(option) }
                    )
                }
            }
            Text(
                text = valence?.let { stringResource(it.label) } ?: " ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = valence?.let { Color(it.color) } ?: Color.Unspecified,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MoodSectionTitle(stringResource(R.string.mood_question_emotions))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                orderedEmotions.forEach { emotion ->
                    EmojiChip(
                        emoji = emotion.emoji,
                        label = stringResource(emotion.label),
                        selected = emotion in emotions,
                        onClick = { onToggleEmotion(emotion) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MoodSectionTitle(stringResource(R.string.mood_question_factors))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MoodFactor.entries.forEach { factor ->
                    EmojiChip(
                        emoji = factor.emoji,
                        label = stringResource(factor.label),
                        selected = factor in factors,
                        onClick = { onToggleFactor(factor) }
                    )
                }
            }
        }
    }
}

/** Picks the mood attached to a journal entry. */
@Composable
fun JournalMoodSheet(
    initialMood: JournalMood?,
    onSave: (JournalMood) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var valence by remember { mutableStateOf(initialMood?.valenceLevel) }
    var emotions by remember { mutableStateOf(initialMood?.emotionList.orEmpty()) }
    var factors by remember { mutableStateOf(initialMood?.factorList.orEmpty()) }
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.7f).dp

    JuneBottomSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = maxContentHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp)
            ) {
                MoodPickerSections(
                    valence = valence,
                    emotions = emotions,
                    factors = factors,
                    valenceQuestion = stringResource(R.string.mood_question_feeling),
                    onValence = { valence = it },
                    onToggleEmotion = { e -> emotions = if (e in emotions) emotions - e else emotions + e },
                    onToggleFactor = { f -> factors = if (f in factors) factors - f else factors + f }
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                if (onRemove != null) {
                    FilledIconButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(20.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(painterResource(R.drawable.delete_24px), contentDescription = stringResource(R.string.remove_mood))
                    }
                }
                Button(
                    onClick = {
                        valence?.let { onSave(JournalMood.of(it, emotions, factors)) }
                    },
                    enabled = valence != null,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Text(
                        stringResource(if (valence == null) R.string.mood_pick_feeling else R.string.action_save),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun MoodSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ValenceOption(
    valence: MoodValence,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val color = Color(valence.color)
    val container by animateColorAsState(
        if (isSelected) color.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "valence_container"
    )
    val scale by animateFloatAsState(if (isSelected) 1.12f else 1f, label = "valence_scale")
    val label = stringResource(valence.label)
    Surface(
        shape = CircleShape,
        color = container,
        border = if (isSelected) BorderStroke(2.5.dp, color) else null,
        modifier = Modifier
            .size(58.dp)
            .scale(scale)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Merged into the selectable option, so screen readers hear the feeling's name.
            Text(
                valence.emoji,
                fontSize = 28.sp,
                modifier = Modifier.semantics { contentDescription = label }
            )
        }
    }
}

@Composable
private fun EmojiChip(
    emoji: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Text(emoji, fontSize = 16.sp) },
        shape = RoundedCornerShape(12.dp)
    )
}
