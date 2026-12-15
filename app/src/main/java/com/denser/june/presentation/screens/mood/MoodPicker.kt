package com.denser.june.presentation.screens.mood

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.june.core.R
import com.denser.june.core.data.repository.MoodOptionsRepository
import com.denser.june.core.domain.model.JournalMood
import com.denser.june.core.domain.model.MoodOption
import com.denser.june.core.domain.model.MoodOptionType
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.presentation.components.overlay.JuneBottomSheet
import org.koin.compose.koinInject

/** Overall feeling, emotions and what is behind them: shared by check-ins and journal moods. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPickerSections(
    valence: MoodValence?,
    emotions: List<String>,
    factors: List<String>,
    valenceQuestion: String,
    onValence: (MoodValence) -> Unit,
    onToggleEmotion: (String) -> Unit,
    onToggleFactor: (String) -> Unit,
) {
    val options = rememberMoodOptions()
    val repo = koinInject<MoodOptionsRepository>()
    var editing by remember { mutableStateOf<MoodOptionEdit?>(null) }
    var managing by remember { mutableStateOf<MoodOptionType?>(null) }

    // Pleasant emotions first after a good feeling, unpleasant ones first after a bad one.
    // Hidden ones are left out, unless already picked.
    val orderedEmotions = remember(valence, options, emotions) {
        val shown = options.emotions.filter { !it.isHidden || it.id in emotions }
        val score = valence?.score ?: 0
        when {
            score > 0 -> shown.sortedByDescending { it.pleasantness }
            score < 0 -> shown.sortedBy { it.pleasantness }
            else -> shown
        }
    }
    val shownFactors = remember(options, factors) { options.factors.filter { !it.isHidden || it.id in factors } }

    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MoodSectionTitle(valenceQuestion)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoodValence.entries.forEach { option ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ValenceOption(
                            valence = option,
                            isSelected = valence == option,
                            onClick = { onValence(option) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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

        OptionSection(
            title = stringResource(R.string.mood_question_emotions),
            options = orderedEmotions,
            selected = emotions,
            onToggle = onToggleEmotion,
            onAdd = { editing = MoodOptionEdit(MoodOptionType.Emotion, null) },
            onEdit = { editing = MoodOptionEdit(MoodOptionType.Emotion, it) },
            onManage = { managing = MoodOptionType.Emotion }
        )
        OptionSection(
            title = stringResource(R.string.mood_question_factors),
            options = shownFactors,
            selected = factors,
            onToggle = onToggleFactor,
            onAdd = { editing = MoodOptionEdit(MoodOptionType.Factor, null) },
            onEdit = { editing = MoodOptionEdit(MoodOptionType.Factor, it) },
            onManage = { managing = MoodOptionType.Factor }
        )
    }

    managing?.let { type ->
        MoodOptionsManageSheet(
            type = type,
            options = options.of(type),
            onEdit = { editing = MoodOptionEdit(type, it) },
            onAdd = { editing = MoodOptionEdit(type, null) },
            onToggleHidden = { repo.setHidden(it, !it.isHidden) },
            onDismiss = { managing = null }
        )
    }
    editing?.let { edit ->
        MoodOptionEditDialog(
            type = edit.type,
            option = edit.option,
            onSave = { emoji, name, pleasantness ->
                val option = edit.option
                if (option == null) {
                    val id = repo.add(edit.type, emoji, name, pleasantness)
                    // A new one is picked right away.
                    if (edit.type == MoodOptionType.Emotion) onToggleEmotion(id) else onToggleFactor(id)
                } else {
                    repo.update(option, emoji, name, pleasantness)
                }
                editing = null
            },
            onHide = edit.option?.let { option ->
                {
                    repo.setHidden(option, !option.isHidden)
                    editing = null
                }
            },
            onReset = edit.option?.takeIf { it.isBuiltIn }?.let { option ->
                {
                    repo.reset(option)
                    editing = null
                }
            },
            onDismiss = { editing = null }
        )
    }
}

private data class MoodOptionEdit(val type: MoodOptionType, val option: MoodOption?)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionSection(
    title: String,
    options: List<MoodOption>,
    selected: List<String>,
    onToggle: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (MoodOption) -> Unit,
    onManage: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) { MoodSectionTitle(title) }
            TextButton(onClick = onManage) { Text(stringResource(R.string.mood_options_edit)) }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                EmojiChip(
                    emoji = option.emoji,
                    label = option.displayName(),
                    selected = option.id in selected,
                    onClick = { onToggle(option.id) },
                    onLongClick = { onEdit(option) }
                )
            }
            AssistChip(
                onClick = onAdd,
                label = { Text(stringResource(R.string.mood_option_add)) },
                leadingIcon = { Icon(painterResource(R.drawable.add_24px), null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(12.dp)
            )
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
    var emotions by remember { mutableStateOf(initialMood?.emotions.orEmpty()) }
    var factors by remember { mutableStateOf(initialMood?.factors.orEmpty()) }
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
    modifier: Modifier = Modifier,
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
        modifier = modifier
            .widthIn(max = 58.dp)
            .aspectRatio(1f)
            .scale(scale)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Merged into the selectable option, so screen readers hear the feeling's name.
            Text(
                valence.emoji,
                fontSize = 26.sp,
                modifier = Modifier.semantics { contentDescription = label }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmojiChip(
    emoji: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    // FilterChip has no long-press; the same look, built on a Surface with combinedClickable.
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = content,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(start = 8.dp, end = 16.dp)
        ) {
            if (selected) {
                Icon(painterResource(R.drawable.check_24px), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(emoji, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
