package com.denser.june.presentation.screens.reflect

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.CompassCheck
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import com.denser.june.presentation.screens.prompts.PromptBank
import com.denser.june.presentation.screens.prompts.PromptTopic
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The rated areas share their name and emoji with the guided-writing topics about them. */
@Composable
private fun rememberCompassAreas(): List<PromptTopic> {
    val context = LocalContext.current
    return remember(context) { CompassCheck.areas.mapNotNull { PromptBank.topic(context, it) } }
}

/** How life is going, area by area, and how that has changed. */
@Composable
fun CompassScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val data by repository.data.collectAsStateWithLifecycle()
    val areas = rememberCompassAreas()
    val checks = data.compass
    // Null follows the newest.
    var pickedDate by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        repository.setCompassReminder(it)
    }

    val index = checks.indexOfFirst { it.date == pickedDate }.takeIf { it >= 0 } ?: checks.lastIndex
    val check = checks.getOrNull(index)
    val previous = checks.getOrNull(index - 1)
    val startCheck = { navigator.navigateTo(Route.CompassCheckIn, isSingleTop = true) }

    Scaffold(
        topBar = {
            ReflectTopBar(
                title = stringResource(R.string.compass_title),
                actions = {
                    if (check != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(painterResource(R.drawable.delete_24px), contentDescription = stringResource(R.string.compass_delete))
                        }
                    }
                }
            ) { navigator.navigateBack() }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = startCheck,
                icon = { Icon(painterResource(R.drawable.explore_24px), contentDescription = null) },
                text = { Text(stringResource(if (check == null) R.string.compass_first else R.string.compass_new)) }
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
            if (check == null) {
                item(key = "intro") {
                    Text(
                        stringResource(R.string.compass_desc),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                    )
                }
                return@LazyColumn
            }
            if (checks.size > 1) {
                item(key = "dates") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(checks.reversed(), key = { it.date }) {
                            FilterChip(
                                selected = it.date == check.date,
                                onClick = { pickedDate = it.date },
                                label = { Text(isoDateText(it.date)) }
                            )
                        }
                    }
                }
            }
            item(key = "chart") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CompassChart(areas, check, previous)
                    Text(
                        if (previous == null) isoDateText(check.date)
                        else stringResource(R.string.compass_compared, isoDateText(check.date), isoDateText(previous.date)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (check.note.isNotBlank()) {
                item(key = "note") {
                    Text(
                        check.note,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                    )
                }
            }
            items(areas, key = { "area_${it.id}" }) { area -> AreaRow(area, check, previous) }

            val low = check.lowest().mapNotNull { id -> areas.firstOrNull { it.id == id } }
            if (low.isNotEmpty()) {
                item(key = "low_title") { SectionTitle(stringResource(R.string.compass_attention)) }
                items(low, key = { "low_${it.id}" }) { area ->
                    Card(
                        onClick = { navigator.navigateTo(Route.PromptTopic(area.id), isSingleTop = true) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("${area.emoji} ${area.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.compass_questions), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item(key = "intention") {
                    TextButton(onClick = { navigator.navigateTo(Route.Intentions, isSingleTop = true) }) {
                        Text(stringResource(R.string.compass_intention))
                    }
                }
            }
            item(key = "reminder") {
                Row(Modifier.padding(horizontal = 4.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.compass_reminder), style = MaterialTheme.typography.titleMedium)
                        data.nextCompassDate?.let {
                            Text(
                                stringResource(R.string.compass_next, isoDateText(it.toString())),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = data.compassReminder,
                        onCheckedChange = { on ->
                            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                repository.setCompassReminder(on)
                            }
                        }
                    )
                }
            }
        }
    }

    if (confirmDelete && check != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.compass_delete)) },
            text = { Text(isoDateText(check.date)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    pickedDate = null
                    repository.deleteCompassCheck(check.date)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun AreaRow(area: PromptTopic, check: CompassCheck, previous: CompassCheck?) {
    val score = check.scores[area.id] ?: return
    val change = check.change(area.id, previous)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(area.emoji, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(12.dp))
        Text(area.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (change != null && change != 0) {
            Text(
                if (change > 0) "↑ $change" else "↓ ${-change}",
                style = MaterialTheme.typography.labelLarge,
                color = if (change > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(12.dp))
        }
        Text("$score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** Filled shape for [check], dashed outline for [previous]. The rows below it say the same in text. */
@Composable
private fun CompassChart(areas: List<PromptTopic>, check: CompassCheck, previous: CompassCheck?) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.titleLarge
    Canvas(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clearAndSetSemantics { }
    ) {
        val labelSpace = 28.dp.toPx()
        val radius = min(size.width, size.height) / 2 - labelSpace
        fun point(index: Int, distance: Float): Offset {
            val angle = 2 * PI * index / areas.size - PI / 2
            return center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat())
        }
        fun shape(value: (String) -> Int?): Path = Path().apply {
            areas.forEachIndexed { i, area ->
                val p = point(i, radius * (value(area.id) ?: 0) / 10f)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }

        listOf(2, 4, 6, 8, 10).forEach { ring ->
            drawPath(shape { ring }, scheme.outlineVariant.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        }
        areas.forEachIndexed { i, area ->
            drawLine(scheme.outlineVariant.copy(alpha = 0.6f), center, point(i, radius), 1.dp.toPx())
            val label = measurer.measure(area.emoji, labelStyle)
            drawText(label, topLeft = point(i, radius + labelSpace / 2) - Offset(label.size.width / 2f, label.size.height / 2f))
        }
        previous?.let { before ->
            drawPath(
                shape { before.scores[it] }, scheme.tertiary,
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
            )
        }
        val current = shape { check.scores[it] }
        drawPath(current, scheme.primary.copy(alpha = 0.3f), style = Fill)
        drawPath(current, scheme.primary, style = Stroke(3.dp.toPx()))
    }
}

/** Rates each area. The last scores are not shown, so they don't sway the new ones. */
@Composable
fun CompassCheckInScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val areas = rememberCompassAreas()
    var scores by rememberSaveable { mutableStateOf(emptyMap<String, Int>()) }
    var note by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = { ReflectTopBar(stringResource(R.string.compass_title)) { navigator.navigateBack() } },
        bottomBar = {
            Button(
                onClick = {
                    repository.saveCompassCheck(CompassCheck(LocalDate.now().toString(), scores, note.trim()))
                    navigator.navigateBack()
                },
                enabled = areas.isNotEmpty() && areas.all { it.id in scores },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .safeHorizontalInsetsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .height(56.dp)
            ) {
                Text(
                    if (scores.size < areas.size) stringResource(R.string.compass_progress, scores.size, areas.size)
                    else stringResource(R.string.action_save)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .safeHorizontalInsetsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                stringResource(R.string.compass_question),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            areas.forEach { area ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${area.emoji} ${area.name}", style = MaterialTheme.typography.titleMedium)
                    ScorePicker(scores[area.id]) { scores = scores + (area.id to it) }
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.compass_note)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScorePicker(selected: Int?, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..10).forEach { score ->
            val filled = selected != null && score <= selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (filled) scheme.primary else scheme.surfaceContainerHighest)
                    .selectable(selected = score == selected, role = Role.RadioButton) { onSelect(score) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$score",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (filled) scheme.onPrimary else scheme.onSurfaceVariant
                )
            }
        }
    }
}
