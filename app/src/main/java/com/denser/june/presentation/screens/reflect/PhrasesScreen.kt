package com.denser.june.presentation.screens.reflect

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.Phrase
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import com.denser.june.widget.PhraseWidgetProvider
import org.koin.compose.koinInject

/** The user's phrases to remember, shown by the phrases widget and at the end of a Zen moment. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhrasesScreen() {
    val navigator = koinInject<AppNavigator>()
    val repository = koinInject<ReflectRepository>()
    val context = LocalContext.current
    val data by repository.data.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Phrase?>(null) }
    val widgets = remember { AppWidgetManager.getInstance(context) }

    val used = data.phrases.map { it.text }.toSet()
    val ideas = stringArrayResource(R.array.phrase_ideas).filter { it !in used }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.phrases_title)) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Phrase(ReflectRepository.newId(), "") },
                icon = { Icon(painterResource(R.drawable.add_24px), contentDescription = null) },
                text = { Text(stringResource(R.string.phrases_add)) }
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
                Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.phrases_desc),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (data.phrases.isNotEmpty() && widgets.isRequestPinAppWidgetSupported) {
                        FilledTonalButton(onClick = {
                            widgets.requestPinAppWidget(ComponentName(context, PhraseWidgetProvider::class.java), null, null)
                        }) { Text(stringResource(R.string.phrases_add_widget)) }
                    }
                }
            }
            items(data.phrases, key = { it.id }) { phrase ->
                Card(
                    onClick = { editing = phrase },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(phrase.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(20.dp))
                }
            }
            if (ideas.isNotEmpty() && data.phrases.size < 5) {
                item(key = "ideas_title") {
                    Text(
                        stringResource(R.string.phrases_ideas),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, top = 16.dp)
                    )
                }
                items(ideas, key = { "idea_$it" }) { idea ->
                    OutlinedCard(
                        onClick = { repository.savePhrase(Phrase(ReflectRepository.newId(), idea)) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(idea, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(painterResource(R.drawable.add_24px), contentDescription = stringResource(R.string.phrases_add))
                        }
                    }
                }
            }
        }
    }

    editing?.let { phrase ->
        val isNew = data.phrases.none { it.id == phrase.id }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(if (isNew) R.string.phrases_add else R.string.action_edit)) },
            text = {
                OutlinedTextField(
                    value = phrase.text,
                    onValueChange = { editing = phrase.copy(text = it.take(200)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = phrase.text.isNotBlank(),
                    onClick = {
                        repository.savePhrase(phrase.copy(text = phrase.text.trim()))
                        editing = null
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (!isNew) repository.deletePhrase(phrase.id)
                    editing = null
                }) {
                    if (isNew) Text(stringResource(R.string.action_cancel))
                    else Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}
