package com.denser.june.presentation.screens.prompts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate

/** Opens a new entry that answers [question]. */
fun AppNavigator.writeAbout(question: String) {
    navigateTo(Route.Editor(initialPrompt = question, sessionNonce = System.nanoTime()))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptsScreen(viewModel: PromptsVM = koinViewModel()) {
    val navigator = koinInject<AppNavigator>()
    val answered by viewModel.answered.collectAsStateWithLifecycle()
    val random by viewModel.random.collectAsStateWithLifecycle()
    val showQuestions by viewModel.showQuestions.collectAsStateWithLifecycle()
    val reflect by koinInject<ReflectRepository>().data.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.prompts_title)) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .safeHorizontalInsetsPadding(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "zen", span = { GridItemSpan(maxLineSpan) }) {
                ZenCard(
                    onStart = { navigator.navigateTo(Route.ZenMoment(nonce = System.nanoTime()), isSingleTop = true) },
                    onTimes = { navigator.navigateTo(Route.ZenSchedule, isSingleTop = true) }
                )
            }
            item(key = "habits") {
                val today = LocalDate.now()
                val due = reflect.habits.filter { it.isScheduled(today) }
                ShortcutCard(
                    emoji = "🌱",
                    title = stringResource(R.string.habits_title),
                    subtitle = if (due.isEmpty()) stringResource(R.string.habits_card)
                    else stringResource(R.string.habits_today, due.count { it.isDone(today) }, due.size),
                    onClick = { navigator.navigateTo(Route.Habits, isSingleTop = true) }
                )
            }
            item(key = "phrases") {
                ShortcutCard(
                    emoji = "💬",
                    title = stringResource(R.string.phrases_title),
                    subtitle = stringResource(R.string.phrases_card),
                    onClick = { navigator.navigateTo(Route.Phrases, isSingleTop = true) }
                )
            }
            item(key = "intentions") {
                val active = reflect.activeIntentions
                ShortcutCard(
                    emoji = "🎯",
                    title = stringResource(R.string.intentions_title),
                    subtitle = if (active.isEmpty()) stringResource(R.string.intentions_card) else active.joinToString(" · ") { it.name },
                    onClick = { navigator.navigateTo(Route.Intentions, isSingleTop = true) }
                )
            }
            item(key = "compass") {
                val isDue = reflect.nextCompassDate?.let { !it.isAfter(LocalDate.now()) } == true
                ShortcutCard(
                    emoji = "🧭",
                    title = stringResource(R.string.compass_title),
                    subtitle = stringResource(if (isDue) R.string.compass_due else R.string.compass_card),
                    onClick = { navigator.navigateTo(Route.Compass, isSingleTop = true) }
                )
            }
            if (showQuestions) {
                item(key = "random", span = { GridItemSpan(maxLineSpan) }) {
                    RandomPromptCard(
                        prompt = random,
                        onShuffle = { viewModel.shuffle() },
                        onWrite = { random?.let { navigator.writeAbout(it.text) } }
                    )
                }
                item(key = "topics_header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.prompts_topics),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                    )
                }
                items(viewModel.topics, key = { it.id }) { topic ->
                    val done = topic.questions.count { it.trim() in answered }
                    TopicCard(
                        topic = topic,
                        answeredCount = done,
                        onClick = { navigator.navigateTo(Route.PromptTopic(topic.id), isSingleTop = true) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ZenCard(onStart: () -> Unit, onTimes: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        ),
        onClick = onStart
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "🧘 " + stringResource(R.string.zen_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.zen_card), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStart) { Text(stringResource(R.string.zen_start)) }
                FilledTonalButton(onClick = onTimes) {
                    Icon(painterResource(R.drawable.schedule_24px), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.zen_times_button))
                }
            }
        }
    }
}

@Composable
private fun ShortcutCard(emoji: String, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Text(emoji, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Two lines whatever the text, so both cards match.
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RandomPromptCard(prompt: Prompt?, onShuffle: () -> Unit, onWrite: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        onClick = onWrite
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.lightbulb_24px), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.prompts_random),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                prompt?.let {
                    Text("${it.topic.emoji} ${it.topic.name}", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
            AnimatedContent(
                targetState = prompt?.text.orEmpty(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "random_prompt"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onShuffle) {
                    Icon(painterResource(R.drawable.shuffle_24px), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.prompts_another))
                }
                Button(onClick = onWrite, enabled = prompt != null) {
                    Icon(painterResource(R.drawable.edit_24px), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.prompts_write))
                }
            }
        }
    }
}

@Composable
private fun TopicCard(topic: PromptTopic, answeredCount: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Text(topic.emoji, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            // Always two lines tall, and long words shrink instead of breaking, so every card
            // in the grid has the same height.
            BasicText(
                text = topic.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize)
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { if (topic.questions.isEmpty()) 0f else answeredCount / topic.questions.size.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = stringResource(R.string.prompts_progress, answeredCount, topic.questions.size),
                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize)
            )
        }
    }
}

private enum class PromptFilter { All, Open, Done }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptTopicScreen(topicId: String, viewModel: PromptsVM = koinViewModel()) {
    val navigator = koinInject<AppNavigator>()
    val answered by viewModel.answered.collectAsStateWithLifecycle()
    val topic = remember(topicId) { viewModel.topics.firstOrNull { it.id == topicId } }
    var filter by rememberSaveable { mutableStateOf(PromptFilter.All) }

    val questions = remember(topic, answered, filter) {
        topic?.questions.orEmpty().filter { q ->
            when (filter) {
                PromptFilter.All -> true
                PromptFilter.Open -> q.trim() !in answered
                PromptFilter.Done -> q.trim() in answered
            }
        }
    }
    val done = topic?.questions?.count { it.trim() in answered } ?: 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(topic?.let { "${it.emoji} ${it.name}" }.orEmpty())
                        if (topic != null) {
                            Text(
                                stringResource(R.string.prompts_progress, done, topic.questions.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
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
                    val pool = topic?.questions.orEmpty().filter { it.trim() !in answered }.ifEmpty { topic?.questions.orEmpty() }
                    pool.randomOrNull()?.let { navigator.writeAbout(it) }
                },
                icon = { Icon(painterResource(R.drawable.shuffle_24px), contentDescription = null) },
                text = { Text(stringResource(R.string.prompts_random)) }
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
            item(key = "filters") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                    PromptFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = {
                                Text(
                                    stringResource(
                                        when (option) {
                                            PromptFilter.All -> R.string.prompts_filter_all
                                            PromptFilter.Open -> R.string.prompts_filter_open
                                            PromptFilter.Done -> R.string.prompts_filter_done
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }
            if (questions.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.prompts_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            }
            items(questions, key = { it }) { question ->
                val entryId = answered[question.trim()]
                QuestionRow(
                    question = question,
                    answered = entryId != null,
                    onWrite = { navigator.writeAbout(question) },
                    onOpenEntry = entryId?.let { id -> { navigator.navigateTo(Route.Editor(journalId = id), isSingleTop = true) } }
                )
            }
        }
    }
}

@Composable
private fun QuestionRow(question: String, answered: Boolean, onWrite: () -> Unit, onOpenEntry: (() -> Unit)?) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (answered) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onWrite)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (answered) {
                Icon(
                    painterResource(R.drawable.check_circle_24px_fill),
                    contentDescription = stringResource(R.string.prompts_filter_done),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(question, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (onOpenEntry != null) {
                IconButton(onClick = onOpenEntry) {
                    Icon(painterResource(R.drawable.open_in_new_24px), contentDescription = stringResource(R.string.prompts_open_entry), modifier = Modifier.size(20.dp))
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}
