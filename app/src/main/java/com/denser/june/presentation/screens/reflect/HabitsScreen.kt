package com.denser.june.presentation.screens.reflect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.Habit
import com.denser.june.presentation.components.JuneConnectedButtonGroup
import com.denser.june.presentation.components.overlay.JuneBottomSheet
import com.denser.june.presentation.components.pickers.emoji.EmojiPickerSheet
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private const val DEFAULT_EMOJI = "🌱"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitsScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val data by repository.data.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    var editing by remember { mutableStateOf<Habit?>(null) }
    var pickingEmoji by remember { mutableStateOf(false) }

    val dueToday = data.habits.filter { it.isScheduled(today) }
    val doneToday = dueToday.count { it.isDone(today) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.habits_title)) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Habit(ReflectRepository.newId(), DEFAULT_EMOJI, "") },
                icon = { Icon(painterResource(R.drawable.add_24px), contentDescription = null) },
                text = { Text(stringResource(R.string.habits_add)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .safeHorizontalInsetsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (dueToday.isNotEmpty()) {
                item(key = "today") {
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.habits_today, doneToday, dueToday.size), style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(progress = { doneToday / dueToday.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            items(data.habits, key = { it.id }) { habit ->
                HabitCard(
                    habit = habit,
                    today = today,
                    onToggle = { repository.toggleHabit(habit.id, it) },
                    onEdit = { editing = habit }
                )
            }
            if (data.habits.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.habits_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            stringArrayResource(R.array.habit_ideas).forEach { idea ->
                                AssistChip(
                                    onClick = {
                                        editing = Habit(ReflectRepository.newId(), idea.substringBefore(' '), idea.substringAfter(' '))
                                    },
                                    label = { Text(idea) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { habit ->
        if (pickingEmoji) {
            EmojiPickerSheet(
                initialEmoji = habit.emoji,
                onEmojiSelected = { picked ->
                    if (picked != null) editing = habit.copy(emoji = picked)
                    pickingEmoji = false
                },
                onDismiss = { pickingEmoji = false }
            )
        } else {
            HabitSheet(
                habit = habit,
                isNew = data.habits.none { it.id == habit.id },
                onChange = { editing = it },
                onPickEmoji = { pickingEmoji = true },
                onSave = {
                    repository.saveHabit(habit.copy(name = habit.name.trim()))
                    editing = null
                },
                onDelete = {
                    repository.deleteHabit(habit.id)
                    editing = null
                },
                onDismiss = { editing = null }
            )
        }
    }
}

@Composable
private fun HabitCard(habit: Habit, today: LocalDate, onToggle: (LocalDate) -> Unit, onEdit: () -> Unit) {
    val streak = habit.streak(today)
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(habit.emoji, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(12.dp))
                Text(
                    habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (streak > 0) Text("🔥 $streak", style = MaterialTheme.typography.titleSmall)
            }
            // The last seven days, today at the end. Any of them can still be ticked.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (6L downTo 0L).forEach { ago ->
                    val date = today.minusDays(ago)
                    DayDot(date, isToday = ago == 0L, isDone = habit.isDone(date), isScheduled = habit.isScheduled(date)) { onToggle(date) }
                }
            }
        }
    }
}

@Composable
private fun DayDot(date: LocalDate, isToday: Boolean, isDone: Boolean, isScheduled: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalLocale.current.platformLocale
    val description = remember(date, locale) { date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = isDone, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = description }
            .padding(4.dp)
    ) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) scheme.primary else scheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (isDone) scheme.primary else scheme.surfaceContainerHighest.copy(alpha = if (isScheduled) 1f else 0.35f))
                .then(if (isToday && !isDone) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (isDone) {
                Icon(painterResource(R.drawable.check_24px), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** One habit to tick for [today], as asked in a Zen moment. */
@Composable
fun HabitTodayRow(habit: Habit, today: LocalDate, onToggle: () -> Unit) =
    CheckRow(habit.emoji, habit.name, habit.isDone(today), onToggle)

@Composable
internal fun CheckRow(emoji: String, text: String, checked: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Checkbox(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun HabitSheet(
    habit: Habit,
    isNew: Boolean,
    onChange: (Habit) -> Unit,
    onPickEmoji: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    JuneBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable(onClickLabel = stringResource(R.string.add_emoji), onClick = onPickEmoji),
                    contentAlignment = Alignment.Center
                ) { Text(habit.emoji, style = MaterialTheme.typography.headlineSmall) }
                OutlinedTextField(
                    value = habit.name,
                    onValueChange = { onChange(habit.copy(name = it.take(60))) },
                    label = { Text(stringResource(R.string.habits_name)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            DaysPicker(habit.days) { onChange(habit.copy(days = it)) }
            SheetButtons(
                canSave = habit.name.isNotBlank() && habit.days.isNotEmpty(),
                onSave = onSave,
                onDelete = { confirmDelete = true }.takeIf { !isNew }
            )
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.habits_delete_title, habit.name)) },
            text = { Text(stringResource(R.string.habits_delete_text)) },
            confirmButton = {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DaysPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    JuneConnectedButtonGroup(
        options = DayOfWeek.entries,
        selected = { it in days },
        onSelect = { onChange(if (it in days) days - it else days + it) },
        label = { it.getDisplayName(TextStyle.NARROW, LocalLocale.current.platformLocale) },
        equalWeight = true,
        contentPadding = PaddingValues(4.dp),
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun SheetButtons(canSave: Boolean, onSave: () -> Unit, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onDelete != null) {
            OutlinedButton(onClick = onDelete) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        Button(onClick = onSave, enabled = canSave, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.action_save))
        }
    }
}
