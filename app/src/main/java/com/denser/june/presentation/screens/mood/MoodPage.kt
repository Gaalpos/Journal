package com.denser.june.presentation.screens.mood

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.core.domain.model.enums.TimeFormat
import com.denser.june.core.utils.toFullDate
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

/** The Mood home tab: start a check-in, see patterns, and browse past check-ins. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPage(viewModel: MoodVM = koinViewModel()) {
    val navigator = koinInject<AppNavigator>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val journalPrefs = koinInject<JournalPreferences>()
    val timeFormat by journalPrefs.timeFormat().collectAsStateWithLifecycle(initialValue = TimeFormat.TWELVE_HOUR)
    val is24Hour = timeFormat == TimeFormat.TWENTY_FOUR_HOUR

    fun open(kind: MoodKind, id: String? = null) =
        navigator.navigateTo(Route.MoodCheckIn(kind = kind.name, checkInId = id), isSingleTop = true)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            CheckInHeader(onCheckIn = { kind -> open(kind) })
        }

        state.insights?.let { insights ->
            item(key = "insights") { InsightsCard(insights) }
        }

        if (!state.isLoading && state.days.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.mood_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp)
                )
            }
        }

        state.days.forEach { day ->
            item(key = "day-${day.date}") {
                Text(
                    text = dayLabel(day.date),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                )
            }
            items(day.checkIns, key = { it.id }) { checkIn ->
                CheckInCard(
                    checkIn = checkIn,
                    is24Hour = is24Hour,
                    onClick = { open(checkIn.kind, checkIn.id) }
                )
            }
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate): String = when (date) {
    LocalDate.now() -> stringResource(R.string.mood_today)
    LocalDate.now().minusDays(1) -> stringResource(R.string.mood_yesterday)
    else -> date.toFullDate()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInHeader(onCheckIn: (MoodKind) -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.mood_header_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.mood_header_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(10.dp))
            // Side by side when both labels fit, otherwise one per line: labels are never cut.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onCheckIn(MoodKind.Moment) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painterResource(R.drawable.schedule_24px), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.mood_kind_moment), textAlign = TextAlign.Center)
                }
                FilledTonalButton(
                    onClick = { onCheckIn(MoodKind.Day) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painterResource(R.drawable.today_24px), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.mood_kind_day), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsightsCard(insights: MoodInsights) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InsightTitle(stringResource(R.string.mood_last_7_days))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    insights.lastSevenDays.forEach { day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val score = day.score
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (score != null) Modifier.background(scoreColor(score))
                                        else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    )
                            ) {
                                if (score != null) {
                                    Text(valenceFor(score).emoji, fontSize = 16.sp)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day.date == LocalDate.now()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (day.date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            if (insights.topEmotions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsightTitle(stringResource(R.string.mood_top_emotions))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        insights.topEmotions.forEach { (emotion, count) ->
                            CountPill("${emotion.emoji} ${emotion.displayName()}", count)
                        }
                    }
                }
            }

            if (insights.topFactors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsightTitle(stringResource(R.string.mood_top_factors))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        insights.topFactors.forEach { (factor, count) ->
                            CountPill("${factor.emoji} ${factor.displayName()}", count)
                        }
                    }
                }
            }

            if (insights.liftingFactors.isNotEmpty() || insights.weighingFactors.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    if (insights.liftingFactors.isNotEmpty()) {
                        PatternBox(
                            title = stringResource(R.string.mood_lifts_you),
                            items = insights.liftingFactors.map { "${it.emoji} ${it.displayName()}" },
                            color = Color(MoodValence.Pleasant.color),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (insights.weighingFactors.isNotEmpty()) {
                        PatternBox(
                            title = stringResource(R.string.mood_weighs_on_you),
                            items = insights.weighingFactors.map { "${it.emoji} ${it.displayName()}" },
                            color = Color(MoodValence.VeryUnpleasant.color),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun CountPill(label: String, count: Int) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(6.dp))
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                Text(
                    "$count",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PatternBox(title: String, items: List<String>, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = color.copy(alpha = 0.16f), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
            items.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInCard(checkIn: MoodCheckIn, is24Hour: Boolean, onClick: () -> Unit) {
    val color = Color(checkIn.valence.color)
    val time = remember(checkIn.dateTime, is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")
            .format(java.time.Instant.ofEpochMilli(checkIn.dateTime).atZone(java.time.ZoneId.systemDefault()))
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.25f))
            ) {
                Text(checkIn.valence.emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(checkIn.valence.label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = color
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (checkIn.kind == MoodKind.Day) stringResource(R.string.mood_kind_day)
                        else "${stringResource(R.string.mood_kind_moment)} · $time",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val moodOptions = rememberMoodOptions()
                val optionContext = androidx.compose.ui.platform.LocalContext.current
                if (checkIn.emotions.isNotEmpty()) {
                    Text(
                        text = moodOptions.emotions(checkIn.emotions).joinToString("  ") { "${it.emoji} ${it.label(optionContext)}" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (checkIn.factors.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        moodOptions.factors(checkIn.factors).forEach { factor ->
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                                Text(
                                    "${factor.emoji} ${factor.label(optionContext)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                checkIn.note?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private val MIN_SCORE = MoodValence.entries.first().score
private val MAX_SCORE = MoodValence.entries.last().score

/** Nearest feeling for an average score. */
private fun valenceFor(score: Double): MoodValence =
    MoodValence.fromScore(Math.round(score).toInt().coerceIn(MIN_SCORE, MAX_SCORE))

/** Blends between the feelings' colours for an average score. */
private fun scoreColor(score: Double): Color {
    val clamped = score.coerceIn(MIN_SCORE.toDouble(), MAX_SCORE.toDouble()) - MIN_SCORE
    val lower = floor(clamped).toInt().coerceAtMost(MoodValence.entries.size - 2)
    val from = Color(MoodValence.entries[lower].color)
    val to = Color(MoodValence.entries[lower + 1].color)
    return lerp(from, to, (clamped - lower).toFloat()).copy(alpha = 0.45f)
}
