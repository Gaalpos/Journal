package com.denser.june.presentation.screens.reflect

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.ZenMoment
import com.denser.june.core.domain.model.ZenStep
import com.denser.june.core.domain.model.enums.TimeFormat
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.core.utils.combineDateAndTime
import com.denser.june.core.utils.toFullTime
import com.denser.june.core.utils.toLocalTime
import com.denser.june.notification.zen.ZenScheduler
import com.denser.june.presentation.components.JuneDateTimePicker
import com.denser.june.presentation.components.JuneDateTimePickerMode
import com.denser.june.presentation.components.overlay.JuneBottomSheet
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.screens.settings.screens.reminder.getRepeatSummary
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val HHMM = DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.ROOT)

/** The times of day the app invites you to a Zen moment: as many as wanted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenScheduleScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val prefs = koinInject<JournalPreferences>()
    val context = LocalContext.current
    val data by repository.data.collectAsStateWithLifecycle()
    val timeFormat by remember { prefs.timeFormat() }.collectAsStateWithLifecycle(TimeFormat.TWELVE_HOUR)
    val is24Hour = timeFormat == TimeFormat.TWENTY_FOUR_HOUR
    val moments = data.zenMoments.sortedBy { it.localTime }

    var editing by remember { mutableStateOf<ZenMoment?>(null) }
    var pickingTime by remember { mutableStateOf(false) }

    var canNotify by remember { mutableStateOf(true) }
    var isExact by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        // Checked again on return from system settings.
        canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled()
        isExact = ZenScheduler.canBeExact(context)
        ZenScheduler.schedule(context, repository.data.value.zenMoments)
        onPauseOrDispose { }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it }
    val save: (ZenMoment) -> Unit = { moment ->
        repository.saveZenMoment(moment)
        if (moment.enabled && !canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.zen_times)) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editing = ZenMoment(id = ReflectRepository.newId(), time = LocalTime.now().format(HHMM))
                    pickingTime = true
                },
                icon = { Icon(painterResource(R.drawable.add_24px), contentDescription = null) },
                text = { Text(stringResource(R.string.zen_add_time)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .safeHorizontalInsetsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "intro") {
                Text(
                    stringResource(R.string.zen_times_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
            if (moments.any { it.enabled } && !canNotify) {
                item(key = "notifications") {
                    PermissionHint(stringResource(R.string.zen_notifications_off)) {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                }
            } else if (moments.any { it.enabled } && !isExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item(key = "exact") {
                    PermissionHint(stringResource(R.string.zen_exact_off)) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    }
                }
            }
            items(moments, key = { it.id }) { moment ->
                Card(
                    onClick = { editing = moment },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                moment.localTime.toFullTime(is24Hour),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                listOf(moment.name, getRepeatSummary(moment.days)).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = moment.enabled, onCheckedChange = { save(moment.copy(enabled = it)) })
                    }
                }
            }
        }
    }

    editing?.let { moment ->
        // The picker replaces the sheet while open, rather than stacking on it.
        if (pickingTime) {
            JuneDateTimePicker(
                initialDateTimeMillis = remember(moment.time) { combineDateAndTime(LocalDate.now(), moment.localTime) },
                mode = JuneDateTimePickerMode.TIME_ONLY,
                is24Hour = is24Hour,
                onDateTimeSelected = { millis ->
                    editing = moment.copy(time = millis.toLocalTime().format(HHMM))
                    pickingTime = false
                },
                onDismiss = { pickingTime = false }
            )
        } else {
            ZenMomentSheet(
                moment = moment,
                timeText = moment.localTime.toFullTime(is24Hour),
                isNew = data.zenMoments.none { it.id == moment.id },
                onChange = { editing = it },
                onPickTime = { pickingTime = true },
                onSave = {
                    save(moment.copy(name = moment.name.trim(), enabled = true))
                    editing = null
                },
                onDelete = {
                    repository.deleteZenMoment(moment.id)
                    editing = null
                },
                onDismiss = { editing = null }
            )
        }
    }
}

@Composable
private fun PermissionHint(text: String, onFix: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onFix, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.zen_allow))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZenMomentSheet(
    moment: ZenMoment,
    timeText: String,
    isNew: Boolean,
    onChange: (ZenMoment) -> Unit,
    onPickTime: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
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
            FilledTonalButton(onClick = onPickTime, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.schedule_24px), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(timeText, style = MaterialTheme.typography.headlineMedium)
            }
            OutlinedTextField(
                value = moment.name,
                onValueChange = { onChange(moment.copy(name = it.take(40))) },
                label = { Text(stringResource(R.string.zen_name)) },
                placeholder = { Text(stringResource(R.string.zen_title)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            DaysPicker(moment.days) { onChange(moment.copy(days = it)) }
            Text(stringResource(R.string.zen_steps), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZenStep.entries.forEach { step ->
                    FilterChip(
                        selected = moment.has(step),
                        onClick = {
                            val steps = if (moment.has(step)) moment.steps - step.name else moment.steps + step.name
                            if (steps.isNotEmpty()) onChange(moment.copy(steps = steps))
                        },
                        label = { Text(stringResource(step.label())) }
                    )
                }
            }
            SheetButtons(canSave = moment.days.isNotEmpty(), onSave = onSave, onDelete = onDelete.takeIf { !isNew })
        }
    }
}

private fun ZenStep.label(): Int = when (this) {
    ZenStep.Breathe -> R.string.zen_step_breathe
    ZenStep.Mood -> R.string.mood_tab
    ZenStep.Day -> R.string.zen_step_day
    ZenStep.Photo -> R.string.zen_step_photo
    ZenStep.Gratitude -> R.string.zen_step_gratitude
    ZenStep.Habits -> R.string.habits_title
    ZenStep.Intentions -> R.string.intentions_title
    ZenStep.Question -> R.string.zen_step_question
}
