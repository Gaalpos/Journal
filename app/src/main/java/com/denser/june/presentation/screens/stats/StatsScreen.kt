package com.denser.june.presentation.screens.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(viewModel: StatsVM = koinViewModel()) {
    val navigator = koinInject<AppNavigator>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .safeHorizontalInsetsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PeriodSelector(selected = selectedPeriod, onSelect = viewModel::selectPeriod)

            if (state.isLoading) {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }
            val stats = state.stats
            if (stats.isEmpty) {
                Text(
                    text = stringResource(R.string.stats_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
                )
            }

            SummaryGrid(stats)
            StreakCard(stats)
            if (stats.entryCount > 0) {
                MonthlyCard(stats, state.period)
                RhythmCard(stats)
                TopListsCard(stats)
            }
            if (stats.moodTotal > 0) MoodCard(stats)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSelector(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        StatsPeriod.entries.forEachIndexed { index, period ->
            SegmentedButton(
                selected = selected == period,
                onClick = { onSelect(period) },
                shape = SegmentedButtonDefaults.itemShape(index, StatsPeriod.entries.size)
            ) {
                Text(
                    text = stringResource(
                        when (period) {
                            StatsPeriod.Last30Days -> R.string.stats_period_30_days
                            StatsPeriod.ThisYear -> R.string.stats_period_year
                            StatsPeriod.AllTime -> R.string.stats_period_all
                        }
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StatsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

private fun formatNumber(value: Int): String = NumberFormat.getIntegerInstance().format(value)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryGrid(stats: JournalStats) {
    val tiles = listOf(
        Triple(R.drawable.edit_note_24px, formatNumber(stats.entryCount), stringResource(R.string.stats_entries)),
        Triple(R.drawable.article_24px, formatNumber(stats.wordCount), stringResource(R.string.stats_words)),
        Triple(R.drawable.today_24px, formatNumber(stats.daysWritten), stringResource(R.string.stats_days_written)),
        Triple(R.drawable.format_size_24px, formatNumber(stats.averageWords), stringResource(R.string.stats_avg_words)),
        Triple(R.drawable.photo_24px, formatNumber(stats.photoCount), stringResource(R.string.stats_photos)),
        Triple(R.drawable.location_on_24px, formatNumber(stats.placeCount), stringResource(R.string.stats_places)),
        Triple(R.drawable.mic_24px, formatNumber(stats.audioCount), stringResource(R.string.stats_voice_notes)),
        Triple(R.drawable.music_note_24px, formatNumber(stats.songCount), stringResource(R.string.stats_songs)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (icon, value, label) ->
                    SummaryTile(icon, value, label, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(icon: Int, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun StreakCard(stats: JournalStats) {
    StatsCard(title = stringResource(R.string.stats_streaks)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StreakNumber(
                value = stats.currentStreak,
                label = stringResource(R.string.stats_current_streak),
                highlight = true,
                modifier = Modifier.weight(1f)
            )
            StreakNumber(
                value = stats.longestStreak,
                label = stringResource(R.string.stats_longest_streak),
                highlight = false,
                modifier = Modifier.weight(1f)
            )
        }
        ActivityHeatmap(stats)
        Text(
            text = stringResource(R.string.stats_activity_caption),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StreakNumber(value: Int, label: String, highlight: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = formatNumber(value),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = pluralStringResource(R.plurals.stats_days, value),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Last weeks as a grid: a column per week, Monday at the top, darker for more entries. */
@Composable
private fun ActivityHeatmap(stats: JournalStats) {
    val days = stats.dailyActivity
    if (days.isEmpty()) return
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val full = MaterialTheme.colorScheme.primary
    val maxCount = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    // Align so the last column ends on the current weekday; leading cells pad the first week.
    val leading = stats.activityEnd.minusDays((days.size - 1).toLong()).dayOfWeek.value - 1
    val cells = List(leading) { -1 } + days
    val columns = (cells.size + 6) / 7
    val description = stringResource(R.string.stats_activity_caption)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(columns / 7f)
            .semantics { contentDescription = description }
    ) {
        val gap = 3.dp.toPx()
        val cell = minOf((size.width - gap * (columns - 1)) / columns, (size.height - gap * 6) / 7)
        val radius = CornerRadius(cell * 0.25f)
        cells.forEachIndexed { index, count ->
            if (count < 0) return@forEachIndexed
            val col = index / 7
            val row = index % 7
            val color = if (count == 0) empty else lerpColor(empty, full, 0.35f + 0.65f * count / maxCount)
            drawRoundRect(
                color = color,
                topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                size = Size(cell, cell),
                cornerRadius = radius
            )
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

@Composable
private fun MonthlyCard(stats: JournalStats, period: StatsPeriod) {
    if (period == StatsPeriod.Last30Days) return
    StatsCard(title = stringResource(R.string.stats_entries_per_month)) {
        val locale = Locale.getDefault()
        BarChart(
            values = stats.monthly.map { it.count },
            labels = stats.monthly.map { it.month.month.getDisplayName(TextStyle.NARROW, locale) },
            barColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun RhythmCard(stats: JournalStats) {
    StatsCard(title = stringResource(R.string.stats_when_you_write)) {
        val locale = Locale.getDefault()
        val week = DayOfWeek.entries
        Text(stringResource(R.string.stats_by_weekday), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BarChart(
            values = week.map { stats.byWeekday[it] ?: 0 },
            labels = week.map { it.getDisplayName(TextStyle.SHORT, locale) },
            barColor = MaterialTheme.colorScheme.tertiary
        )
        Text(stringResource(R.string.stats_by_time_of_day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val slots = TimeOfDay.entries
        val total = slots.sumOf { stats.byTimeOfDay[it] ?: 0 }.coerceAtLeast(1)
        slots.forEach { slot ->
            val count = stats.byTimeOfDay[slot] ?: 0
            ProportionRow(
                label = stringResource(
                    when (slot) {
                        TimeOfDay.Morning -> R.string.stats_morning
                        TimeOfDay.Afternoon -> R.string.stats_afternoon
                        TimeOfDay.Evening -> R.string.stats_evening
                        TimeOfDay.Night -> R.string.stats_night
                    }
                ),
                count = count,
                fraction = count.toFloat() / total,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun BarChart(values: List<Int>, labels: List<String>, barColor: Color) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = Modifier.fillMaxWidth().height(140.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { index, value ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (value > 0) {
                    Text(
                        text = formatNumber(value),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .fillMaxHeight(if (value == 0) 0.03f else (value.toFloat() / max).coerceAtLeast(0.05f))
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(if (value == 0) track else barColor)
                )
                Text(
                    text = labels.getOrElse(index) { "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ProportionRow(label: String, count: Int, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatNumber(count), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun TopListsCard(stats: JournalStats) {
    val lists = listOf(
        stringResource(R.string.stats_people) to stats.topPeople,
        stringResource(R.string.stats_topics) to stats.topTopics,
        stringResource(R.string.stats_spaces) to stats.topSpaces,
        stringResource(R.string.stats_top_places) to stats.topPlaces,
    ).filter { it.second.isNotEmpty() }
    if (lists.isEmpty()) return
    StatsCard(title = stringResource(R.string.stats_most_written_about)) {
        lists.forEach { (title, items) ->
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val max = items.first().count.coerceAtLeast(1)
            items.forEach { item ->
                ProportionRow(
                    label = item.label,
                    count = item.count,
                    fraction = item.count.toFloat() / max,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MoodCard(stats: JournalStats) {
    StatsCard(title = stringResource(R.string.stats_mood)) {
        val total = stats.moodTotal.coerceAtLeast(1)
        // One stacked bar of how you felt, most pleasant on the right.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(CircleShape)
        ) {
            MoodValence.entries.forEach { valence ->
                val count = stats.moodCounts[valence] ?: 0
                if (count > 0) {
                    Box(
                        Modifier
                            .weight(count.toFloat())
                            .fillMaxHeight()
                            .background(Color(valence.color))
                    )
                }
            }
        }
        MoodValence.entries.reversed().forEach { valence ->
            val count = stats.moodCounts[valence] ?: 0
            ProportionRow(
                label = "${valence.emoji}  ${stringResource(valence.label)}",
                count = count,
                fraction = count.toFloat() / total,
                color = Color(valence.color)
            )
        }
        if (stats.topEmotions.isNotEmpty()) {
            Text(stringResource(R.string.stats_top_emotions), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val max = stats.topEmotions.first().second.coerceAtLeast(1)
            val moodOptions = com.denser.june.presentation.screens.mood.rememberMoodOptions()
            stats.topEmotions.forEach { (emotionId, count) ->
                val emotion = moodOptions.emotion(emotionId)
                ProportionRow(
                    label = "${emotion.emoji}  ${emotion.label(androidx.compose.ui.platform.LocalContext.current)}",
                    count = count,
                    fraction = count.toFloat() / max,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
