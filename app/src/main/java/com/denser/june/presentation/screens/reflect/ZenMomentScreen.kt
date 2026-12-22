package com.denser.june.presentation.screens.reflect

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.denser.june.core.R
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.core.domain.model.ZenStep
import com.denser.june.core.media.storage.MediaStorageManager
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import com.denser.june.presentation.screens.mood.MoodPickerSections
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import java.io.File
import java.time.LocalDate

/** A guided pause, one question at a time. Every step can be skipped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenMomentScreen(viewModel: ZenMomentVM) {
    val navigator = koinInject<AppNavigator>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askToLeave by remember { mutableStateOf(false) }

    val leave = {
        when {
            state.isSaving -> Unit
            state.isFinished -> navigator.navigateBack()
            state.draft.hasContent -> askToLeave = true
            else -> viewModel.discard { navigator.navigateBack() }
        }
    }
    BackHandler { if (state.isFinished || state.isSaving || !viewModel.back()) leave() }

    if (state.isFinished) {
        ZenFinished(
            state = state,
            onDone = { navigator.navigateBack() },
            onOpen = state.savedId?.let { id ->
                {
                    navigator.navigateBack()
                    navigator.navigateTo(Route.Editor(journalId = id), isSingleTop = true)
                }
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name.ifBlank { stringResource(R.string.zen_title) }) },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(painterResource(R.drawable.close_24px), contentDescription = stringResource(R.string.action_close))
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .safeHorizontalInsetsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.index > 0) {
                    FilledTonalButton(
                        onClick = { viewModel.back() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(56.dp)
                    ) { Text(stringResource(R.string.action_back)) }
                }
                Button(
                    onClick = viewModel::next,
                    enabled = !state.isSaving && !state.isImporting && !state.needsFeeling,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Text(
                        stringResource(
                            when {
                                state.needsFeeling -> R.string.mood_pick_feeling
                                state.isLast -> R.string.zen_finish
                                state.isStepEmpty() -> R.string.zen_skip
                                else -> R.string.next
                            }
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .safeHorizontalInsetsPadding()
        ) {
            val progress by animateFloatAsState((state.index + 1f) / state.steps.size, label = "zen_progress")
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            AnimatedContent(
                targetState = state.step,
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f),
                label = "zen_step"
            ) { step ->
                if (step == ZenStep.Breathe) {
                    BreatheStep()
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        when (step) {
                            ZenStep.Mood -> MoodPickerSections(
                                valence = state.draft.valence?.let(MoodValence::fromScore),
                                emotions = state.draft.emotions,
                                factors = state.draft.factors,
                                valenceQuestion = stringResource(R.string.mood_question_feeling),
                                onValence = viewModel::setValence,
                                onToggleEmotion = viewModel::toggleEmotion,
                                onToggleFactor = viewModel::toggleFactor
                            )
                            ZenStep.Day -> WritingStep(stringResource(state.dayQuestion), state.draft.day, viewModel::setDay)
                            ZenStep.Photo -> PhotoStep(state, viewModel)
                            ZenStep.Gratitude -> WritingStep(
                                stringResource(R.string.zen_gratitude_question), state.draft.gratitude, viewModel::setGratitude
                            )
                            ZenStep.Habits -> HabitsStep(viewModel)
                            ZenStep.Intentions -> IntentionsStep(state, viewModel)
                            ZenStep.Question -> {
                                WritingStep(state.draft.question, state.draft.answer, viewModel::setAnswer)
                                TextButton(onClick = viewModel::shuffleQuestion) {
                                    Icon(painterResource(R.drawable.shuffle_24px), null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.prompts_another))
                                }
                            }
                            ZenStep.Breathe -> Unit
                        }
                    }
                }
            }
        }
    }

    if (askToLeave) {
        AlertDialog(
            onDismissRequest = { askToLeave = false },
            title = { Text(stringResource(R.string.zen_leave_title)) },
            text = { Text(stringResource(R.string.zen_leave_text)) },
            confirmButton = {
                TextButton(onClick = {
                    askToLeave = false
                    viewModel.finish()
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    askToLeave = false
                    viewModel.discard { navigator.navigateBack() }
                }) { Text(stringResource(R.string.action_discard), color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

private fun ZenUiState.isStepEmpty(): Boolean = when (step) {
    ZenStep.Mood -> draft.valence == null
    ZenStep.Day -> draft.day.isBlank()
    ZenStep.Photo -> draft.photos.isEmpty()
    ZenStep.Gratitude -> draft.gratitude.isBlank()
    ZenStep.Intentions -> draft.intentions.isEmpty()
    ZenStep.Question -> draft.answer.isBlank()
    ZenStep.Breathe, ZenStep.Habits -> false
}

@Composable
private fun StepTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun WritingStep(question: String, text: String, onChange: (String) -> Unit) {
    StepTitle(question)
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.whats_on_your_mind)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 6,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

/** A circle to breathe along with: four seconds in, six out. */
@Composable
private fun BreatheStep() {
    val size = remember { Animatable(0.55f) }
    var isIn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            isIn = true
            size.animateTo(1f, tween(4000, easing = FastOutSlowInEasing))
            isIn = false
            size.animateTo(0.55f, tween(6000, easing = FastOutSlowInEasing))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
    ) {
        Text(
            stringResource(R.string.zen_breathe_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = size.value; scaleY = size.value }
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            )
            Crossfade(isIn, animationSpec = tween(600), label = "breath") { breathingIn ->
                Text(
                    stringResource(if (breathingIn) R.string.zen_breathe_in else R.string.zen_breathe_out),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            stringResource(R.string.zen_breathe_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoStep(state: ZenUiState, viewModel: ZenMomentVM) {
    val context = LocalContext.current
    // Survives the app being closed while the camera is open.
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { viewModel.addPhotos(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = cameraUri
        if (taken && uri != null) viewModel.addPhotos(listOf(Uri.parse(uri)))
    }

    StepTitle(stringResource(R.string.zen_photo_question))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = {
            val uri = MediaStorageManager.createTempPictureUri(context)
            cameraUri = uri.toString()
            runCatching { camera.launch(uri) }
        }) {
            Icon(painterResource(R.drawable.add_a_photo_24px), null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.take_photo))
        }
        FilledTonalButton(onClick = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) {
            Icon(painterResource(R.drawable.photo_24px), null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.zen_photo_gallery))
        }
    }
    if (state.isImporting) LinearProgressIndicator(Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.draft.photos.forEach { path ->
            Box {
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                FilledTonalIconButton(
                    onClick = { viewModel.removePhoto(path) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(36.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.action_remove),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitsStep(viewModel: ZenMomentVM) {
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    StepTitle(stringResource(R.string.zen_habits_question))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        habits.forEach { habit ->
            HabitTodayRow(habit, today, onToggle = { viewModel.toggleHabit(habit.id) })
        }
    }
}

/** The ones picked are listed in the entry, which is linked to them. */
@Composable
private fun IntentionsStep(state: ZenUiState, viewModel: ZenMomentVM) {
    val intentions by viewModel.intentions.collectAsStateWithLifecycle()
    StepTitle(stringResource(R.string.zen_intentions_question))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        intentions.forEach { intention ->
            CheckRow(
                emoji = intention.emoji,
                text = intention.name,
                checked = intention.id in state.draft.intentions,
                onToggle = { viewModel.toggleIntention(intention.id) }
            )
        }
    }
}

@Composable
private fun ZenFinished(state: ZenUiState, onDone: () -> Unit, onOpen: (() -> Unit)?) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .safeHorizontalInsetsPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
        ) {
            Text("🧘", style = MaterialTheme.typography.displayLarge)
            Text(
                state.closingPhrase ?: stringResource(R.string.zen_done_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (state.savedId != null) {
                Text(
                    stringResource(R.string.zen_done_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onDone, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.action_done))
            }
            if (onOpen != null) {
                TextButton(onClick = onOpen) { Text(stringResource(R.string.prompts_open_entry)) }
            }
        }
    }
}
