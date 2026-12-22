package com.denser.june.presentation.screens.reflect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.Intention
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.repository.JournalRepository
import com.denser.june.core.media.storage.MediaStorageManager
import com.denser.june.core.media.exif.MediaMetadataReader
import com.denser.june.core.utils.toMediumDate
import com.denser.june.presentation.components.overlay.JuneBottomSheet
import com.denser.june.presentation.components.pickers.emoji.EmojiPickerSheet
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun isoDateText(date: String): String {
    val locale = LocalLocale.current.platformLocale
    return remember(date, locale) {
        runCatching {
            LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        }.getOrDefault(date)
    }
}

/** What the user wants to live by at the moment, and what they did before. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IntentionsScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val data by repository.data.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Intention?>(null) }

    val active = data.activeIntentions
    val past = data.intentions.filter { !it.isActive }.sortedByDescending { it.endedOn }
    val hasRoom = active.size < Intention.MAX_ACTIVE
    val open: (Intention) -> Unit = { navigator.navigateTo(Route.IntentionDetail(it.id), isSingleTop = true) }

    Scaffold(
        topBar = { ReflectTopBar(stringResource(R.string.intentions_title)) { navigator.navigateBack() } },
        floatingActionButton = {
            if (hasRoom) {
                ExtendedFloatingActionButton(
                    onClick = { editing = newIntention() },
                    icon = { Icon(painterResource(R.drawable.add_24px), contentDescription = null) },
                    text = { Text(stringResource(R.string.intentions_add)) }
                )
            }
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
            item(key = "intro") {
                Text(
                    stringResource(if (hasRoom) R.string.intentions_desc else R.string.intentions_full),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
            items(active, key = { it.id }) { IntentionCard(it) { open(it) } }
            if (data.intentions.isEmpty()) {
                item(key = "ideas") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stringArrayResource(R.array.intention_ideas).forEach { idea ->
                            AssistChip(
                                onClick = {
                                    editing = newIntention().copy(emoji = idea.substringBefore(' '), name = idea.substringAfter(' '))
                                },
                                label = { Text(idea) }
                            )
                        }
                    }
                }
            }
            if (past.isNotEmpty()) {
                item(key = "past") { SectionTitle(stringResource(R.string.intentions_past)) }
                items(past, key = { it.id }) { IntentionCard(it) { open(it) } }
            }
        }
    }

    editing?.let { intention ->
        IntentionEditor(
            intention = intention,
            onChange = { editing = it },
            onSave = {
                repository.saveIntention(it)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

private fun newIntention() = Intention(
    id = ReflectRepository.newId(), emoji = "🎯", name = "", startedOn = LocalDate.now().toString()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReflectTopBar(title: String, actions: @Composable RowScope.() -> Unit = {}, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
            }
        },
        actions = actions
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp)
    )
}

@Composable
private fun IntentionCard(intention: Intention, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (intention.isActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(intention.emoji, style = MaterialTheme.typography.headlineMedium)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(intention.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (intention.why.isNotBlank()) {
                    Text(
                        intention.why,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(intention.period(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Intention.period(): String {
    val start = isoDateText(startedOn)
    return endedOn?.let { "$start – ${isoDateText(it)}" } ?: stringResource(R.string.intentions_since, start)
}

/** One intention's story: why it matters and every entry linked to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntentionScreen(intentionId: String) {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val journalRepo = koinInject<JournalRepository>()
    val data by repository.data.collectAsStateWithLifecycle()
    val journals by remember { journalRepo.getJournals() }.collectAsStateWithLifecycle(emptyList())
    val intention = data.intentions.firstOrNull { it.id == intentionId } ?: return

    var editing by remember { mutableStateOf<Intention?>(null) }
    var linking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val entries = remember(journals, intention.entryIds) {
        journals.filter { it.id in intention.entryIds && !it.isDeleted }.sortedByDescending { it.dateTime }
    }

    Scaffold(
        topBar = {
            ReflectTopBar(
                title = "",
                actions = {
                    IconButton(onClick = { editing = intention }) {
                        Icon(painterResource(R.drawable.edit_24px), contentDescription = stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(painterResource(R.drawable.delete_24px), contentDescription = stringResource(R.string.action_delete))
                    }
                }
            ) { navigator.navigateBack() }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .safeHorizontalInsetsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(intention.emoji, style = MaterialTheme.typography.displayMedium)
                    Text(intention.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    if (intention.why.isNotBlank()) {
                        Text(intention.why, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
                    }
                    Text(
                        intention.period(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (intention.isActive) {
                            Button(onClick = {
                                navigator.navigateTo(Route.Editor(initialIntentionId = intention.id, sessionNonce = System.nanoTime()))
                            }) { Text(stringResource(R.string.intentions_write)) }
                        }
                        FilledTonalButton(onClick = { linking = true }) { Text(stringResource(R.string.intentions_link)) }
                        if (intention.isActive) {
                            OutlinedButton(onClick = {
                                repository.saveIntention(intention.copy(endedOn = LocalDate.now().toString()))
                            }) { Text(stringResource(R.string.intentions_finish)) }
                        } else if (data.activeIntentions.size < Intention.MAX_ACTIVE) {
                            OutlinedButton(onClick = { repository.saveIntention(intention.copy(endedOn = null)) }) {
                                Text(stringResource(R.string.intentions_resume))
                            }
                        }
                    }
                }
            }
            item(key = "story") { SectionTitle(stringResource(R.string.intentions_story)) }
            if (entries.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.intentions_story_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            items(entries, key = { it.id }) { journal ->
                EntryRow(journal) { navigator.navigateTo(Route.Editor(journalId = journal.id), isSingleTop = true) }
            }
        }
    }

    editing?.let { current ->
        IntentionEditor(
            intention = current,
            onChange = { editing = it },
            // Only the wording is edited here, so links made meanwhile are kept.
            onSave = {
                repository.saveIntention(intention.copy(emoji = it.emoji, name = it.name, why = it.why))
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
    if (linking) {
        LinkEntriesSheet(
            journals = journals,
            linked = intention.entryIds,
            onToggle = { id, linked -> repository.setEntryLinked(intention.id, id, linked) },
            onDismiss = { linking = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.habits_delete_title, intention.name)) },
            text = { Text(stringResource(R.string.intentions_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    navigator.navigateBack()
                    repository.deleteIntention(intention.id)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

private fun Journal.headline(): String = title.ifBlank { content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }

@Composable
private fun EntryRow(journal: Journal, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val photo = remember(journal.images) { journal.images.firstOrNull { !MediaMetadataReader.isVideoPath(it) } }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    listOfNotNull(journal.dateTime.toMediumDate(), journal.mood?.valenceLevel?.emoji).joinToString("  "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    journal.headline(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (journal.title.isNotBlank() && journal.content.isNotBlank()) {
                    Text(
                        journal.content.replace("**", "").trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (photo != null) {
                AsyncImage(
                    model = remember(photo) { MediaStorageManager.resolveMediaFile(context, photo) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp))
                )
            }
        }
    }
}

@Composable
private fun LinkEntriesSheet(
    journals: List<Journal>,
    linked: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(journals, query) {
        journals.asSequence()
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true) }
            .sortedByDescending { it.dateTime }
            .take(100)
            .toList()
    }
    JuneBottomSheet(onDismiss = onDismiss, isFullHeight = true) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.action_done)) }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 12.dp)) { linkRows(shown, linked, onToggle) }
        }
    }
}

private fun LazyListScope.linkRows(journals: List<Journal>, linked: Set<String>, onToggle: (String, Boolean) -> Unit) {
    items(journals, key = { it.id }) { journal ->
        val isLinked = journal.id in linked
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .toggleable(value = isLinked, role = Role.Checkbox, onValueChange = { onToggle(journal.id, it) })
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(checked = isLinked, onCheckedChange = null)
            Column {
                Text(journal.headline(), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    journal.dateTime.toMediumDate(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IntentionEditor(
    intention: Intention,
    onChange: (Intention) -> Unit,
    onSave: (Intention) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickingEmoji by remember { mutableStateOf(false) }
    if (pickingEmoji) {
        EmojiPickerSheet(
            initialEmoji = intention.emoji,
            onEmojiSelected = { picked ->
                if (picked != null) onChange(intention.copy(emoji = picked))
                pickingEmoji = false
            },
            onDismiss = { pickingEmoji = false }
        )
        return
    }
    JuneBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                        .clickable(onClickLabel = stringResource(R.string.add_emoji)) { pickingEmoji = true },
                    contentAlignment = Alignment.Center
                ) { Text(intention.emoji, style = MaterialTheme.typography.headlineSmall) }
                OutlinedTextField(
                    value = intention.name,
                    onValueChange = { onChange(intention.copy(name = it.take(80))) },
                    label = { Text(stringResource(R.string.intentions_name)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = intention.why,
                onValueChange = { onChange(intention.copy(why = it.take(500))) },
                label = { Text(stringResource(R.string.intentions_why)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            SheetButtons(
                canSave = intention.name.isNotBlank(),
                onSave = { onSave(intention.copy(name = intention.name.trim(), why = intention.why.trim())) },
                onDelete = null
            )
        }
    }
}
