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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.model.Emotion
import com.denser.june.core.domain.model.MoodFactor
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoodCheckInScreen(viewModel: MoodCheckInVM) {
    val navigator = koinInject<AppNavigator>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Pleasant emotions first after a good feeling, unpleasant ones first after a bad one.
    val orderedEmotions = remember(state.valence) {
        val score = state.valence?.score ?: 0
        when {
            score > 0 -> Emotion.entries.sortedByDescending { it.pleasantness }
            score < 0 -> Emotion.entries.sortedBy { it.pleasantness }
            else -> Emotion.entries
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isEditing) R.string.mood_edit_check_in else R.string.mood_check_in))
                },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.close_24px), contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    if (state.isEditing) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                painterResource(R.drawable.delete_24px),
                                contentDescription = stringResource(R.string.mood_delete_check_in)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .safeHorizontalInsetsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.valence == null && !state.isLoading) {
                        Text(
                            text = stringResource(R.string.mood_pick_feeling),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Button(
                        onClick = { viewModel.save { navigator.navigateBack() } },
                        enabled = state.canSave,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(
                            stringResource(R.string.action_save),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .safeHorizontalInsetsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Moment or day recap.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MoodKind.entries.forEachIndexed { index, kind ->
                        SegmentedButton(
                            selected = state.kind == kind,
                            onClick = { viewModel.setKind(kind) },
                            shape = SegmentedButtonDefaults.itemShape(index, MoodKind.entries.size),
                            icon = {
                                Icon(
                                    painterResource(if (kind == MoodKind.Moment) R.drawable.schedule_24px else R.drawable.today_24px),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(stringResource(kind.label))
                        }
                    }
                }
                Text(
                    text = stringResource(
                        if (state.kind == MoodKind.Moment) R.string.mood_kind_moment_desc else R.string.mood_kind_day_desc
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.kind == MoodKind.Day) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(R.string.mood_today, R.string.mood_yesterday).forEachIndexed { daysAgo, label ->
                            FilterChip(
                                selected = state.daysAgo == daysAgo,
                                onClick = { viewModel.setDaysAgo(daysAgo) },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
            }

            // Overall feeling.
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle(
                    stringResource(
                        if (state.kind == MoodKind.Moment) R.string.mood_question_feeling else R.string.mood_question_feeling_day
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MoodValence.entries.forEach { valence ->
                        ValenceOption(
                            valence = valence,
                            isSelected = state.valence == valence,
                            onClick = { viewModel.setValence(valence) }
                        )
                    }
                }
                Text(
                    text = state.valence?.let { stringResource(it.label) } ?: " ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = state.valence?.let { Color(it.color) } ?: Color.Unspecified,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Emotions.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(stringResource(R.string.mood_question_emotions))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    orderedEmotions.forEach { emotion ->
                        EmojiChip(
                            emoji = emotion.emoji,
                            label = stringResource(emotion.label),
                            selected = emotion in state.emotions,
                            onClick = { viewModel.toggleEmotion(emotion) }
                        )
                    }
                }
            }

            // What is behind it.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(stringResource(R.string.mood_question_factors))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MoodFactor.entries.forEach { factor ->
                        EmojiChip(
                            emoji = factor.emoji,
                            label = stringResource(factor.label),
                            selected = factor in state.factors,
                            onClick = { viewModel.toggleFactor(factor) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::setNote,
                placeholder = { Text(stringResource(R.string.mood_note_hint)) },
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.mood_local_only),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.mood_delete_check_in)) },
            text = { Text(stringResource(R.string.mood_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete { navigator.navigateBack() }
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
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
