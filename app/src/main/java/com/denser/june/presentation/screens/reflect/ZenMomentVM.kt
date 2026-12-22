package com.denser.june.presentation.screens.reflect

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.R
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.core.domain.model.*
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.core.domain.repository.JournalRepository
import com.denser.june.core.media.compress.CompressUtils
import com.denser.june.core.media.compress.model.CompressionPreset
import com.denser.june.core.media.storage.MediaStorageManager
import com.denser.june.presentation.screens.prompts.PromptBank
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What has been answered so far. Kept on disk until saved, so nothing is lost if the app is closed. */
@Serializable
data class ZenDraft(
    val startedAt: Long,
    val step: ZenStep? = null,
    /** A [MoodValence] score. */
    val valence: Int? = null,
    val emotions: List<String> = emptyList(),
    val factors: List<String> = emptyList(),
    val photos: List<String> = emptyList(),
    val day: String = "",
    val gratitude: String = "",
    /** Ids of the intentions lived today. */
    val intentions: Set<String> = emptySet(),
    val question: String = "",
    val answer: String = "",
) {
    val hasContent: Boolean
        get() = valence != null || photos.isNotEmpty() || intentions.isNotEmpty() || day.isNotBlank() || gratitude.isNotBlank() || answer.isNotBlank()
}

/** The entry's text: the guided question's answer first, as the entry shows that question above it. */
fun zenContent(answer: String, sections: List<Pair<String, String>>, markdown: Boolean): String =
    (listOf(answer.trim()) + sections.filter { it.second.isNotBlank() }.map { (title, text) ->
        val heading = if (markdown) "**$title**" else title
        "$heading\n\n${text.trim()}"
    }).filter { it.isNotBlank() }.joinToString("\n\n")

data class ZenUiState(
    val name: String,
    val steps: List<ZenStep>,
    val draft: ZenDraft,
    @param:StringRes val dayQuestion: Int,
    val isImporting: Boolean = false,
    val isSaving: Boolean = false,
    val isFinished: Boolean = false,
    /** The entry written, if anything was answered. */
    val savedId: String? = null,
    val closingPhrase: String? = null,
) {
    val step: ZenStep get() = draft.step?.takeIf { it in steps } ?: steps.first()
    val index: Int get() = steps.indexOf(step)
    /** Emotions or reasons picked without the overall feeling, which a mood can't be saved without. */
    val needsFeeling: Boolean
        get() = step == ZenStep.Mood && draft.valence == null && (draft.emotions.isNotEmpty() || draft.factors.isNotEmpty())
    val isLast: Boolean get() = index == steps.lastIndex
}

@OptIn(FlowPreview::class)
class ZenMomentVM(
    momentId: String?,
    private val context: Context,
    private val repository: ReflectRepository,
    private val journalRepo: JournalRepository,
    private val journalPrefs: JournalPreferences,
) : ViewModel() {

    private val folder = File(context.filesDir, "zen")
    private val draftFile = File(folder, "draft.json")
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(initialState(momentId))
    val state: StateFlow<ZenUiState> = _state.asStateFlow()

    val habits: StateFlow<List<Habit>> = repository.data
        .map { data -> data.habits.filter { it.isScheduled(LocalDate.now()) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val intentions: StateFlow<List<Intention>> = repository.data
        .map { it.activeIntentions }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val draftWriter = viewModelScope.launch(Dispatchers.IO) {
        _state.map { it.draft }.distinctUntilChanged().drop(1).debounce(300).collect { draft ->
            runCatching {
                folder.mkdirs()
                draftFile.writeText(json.encodeToString(ZenDraft.serializer(), draft))
            }
        }
    }

    init {
        if (_state.value.draft.question.isEmpty()) shuffleQuestion()
    }

    private fun initialState(momentId: String?): ZenUiState {
        val moment = repository.data.value.zenMoments.firstOrNull { it.id == momentId }
        val now = System.currentTimeMillis()
        val saved = runCatching { json.decodeFromString(ZenDraft.serializer(), draftFile.readText()) }.getOrNull()
            ?.takeIf { it.hasContent && now - it.startedAt in 0..DRAFT_LIFETIME_MS }
        if (saved == null) folder.deleteRecursively()
        val draft = saved ?: ZenDraft(startedAt = now)

        val wanted = ZenStep.entries.filter { moment?.has(it) ?: (it.name in ZenMoment.defaultSteps) }
        val hasHabits = repository.data.value.habits.any { it.isScheduled(LocalDate.now()) }
        val hasIntentions = repository.data.value.activeIntentions.isNotEmpty()
        val steps = wanted.filter { (it != ZenStep.Habits || hasHabits) && (it != ZenStep.Intentions || hasIntentions) }.ifEmpty { listOf(ZenStep.Breathe) }
        val hour = Instant.ofEpochMilli(draft.startedAt).atZone(ZoneId.systemDefault()).hour
        return ZenUiState(
            name = moment?.name?.trim().orEmpty(),
            steps = steps,
            draft = draft,
            dayQuestion = when (hour) {
                in 4..11 -> R.string.zen_day_morning
                in 12..18 -> R.string.zen_day_afternoon
                else -> R.string.zen_day_evening
            }
        )
    }

    private fun edit(change: (ZenDraft) -> ZenDraft) = _state.update { it.copy(draft = change(it.draft)) }

    fun setValence(valence: MoodValence) = edit { it.copy(valence = valence.score) }
    fun toggleEmotion(id: String) = edit { it.copy(emotions = if (id in it.emotions) it.emotions - id else it.emotions + id) }
    fun toggleFactor(id: String) = edit { it.copy(factors = if (id in it.factors) it.factors - id else it.factors + id) }
    fun setDay(text: String) = edit { it.copy(day = text) }
    fun setGratitude(text: String) = edit { it.copy(gratitude = text) }
    fun setAnswer(text: String) = edit { it.copy(answer = text) }
    fun toggleIntention(id: String) = edit { it.copy(intentions = if (id in it.intentions) it.intentions - id else it.intentions + id) }
    fun toggleHabit(id: String) = repository.toggleHabit(id, LocalDate.now())

    fun shuffleQuestion() {
        viewModelScope.launch {
            val previous = _state.value.draft.question
            val next = withContext(Dispatchers.IO) {
                val answered = runCatching { journalRepo.getAllJournals().mapNotNull { it.prompt?.trim() }.toSet() }
                    .getOrDefault(emptySet())
                PromptBank.random(context, exclude = answered + previous)
            }
            if (next != null) edit { it.copy(question = next.text) }
        }
    }

    fun next() {
        val s = _state.value
        if (s.isLast) finish() else edit { it.copy(step = s.steps[s.index + 1]) }
    }

    /** False when already at the first step. */
    fun back(): Boolean {
        val s = _state.value
        if (s.index == 0) return false
        edit { it.copy(step = s.steps[s.index - 1]) }
        return true
    }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isImporting = true) }
            val paths = withContext(Dispatchers.IO) { uris.mapNotNull(::copyToDraft) }
            edit { it.copy(photos = it.photos + paths) }
            _state.update { it.copy(isImporting = false) }
        }
    }

    fun removePhoto(path: String) {
        edit { it.copy(photos = it.photos - path) }
        viewModelScope.launch(Dispatchers.IO) { File(path).delete() }
    }

    // Outside the media folder until saved: files there that belong to no entry get cleaned up.
    private fun copyToDraft(uri: Uri): String? = runCatching {
        folder.mkdirs()
        val file = File.createTempFile("photo_", ".jpg", folder)
        context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        file.absolutePath
    }.getOrNull()

    fun discard(onDone: () -> Unit) {
        viewModelScope.launch {
            clearDraft()
            onDone()
        }
    }

    /** Writes the entry with whatever was answered. */
    fun finish() {
        val s = _state.value
        if (s.isSaving || s.isFinished || s.isImporting) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            withContext(NonCancellable) {
                val id = if (s.draft.hasContent) writeEntry(s) else null
                clearDraft()
                _state.update {
                    it.copy(
                        isSaving = false,
                        isFinished = true,
                        savedId = id,
                        closingPhrase = repository.data.value.phrases.randomOrNull()?.text
                    )
                }
            }
        }
    }

    private suspend fun writeEntry(s: ZenUiState): String {
        val d = s.draft
        val answer = d.answer.trim()
        val now = System.currentTimeMillis()
        val lived = repository.data.value.intentions.filter { it.id in d.intentions }
        val entryId = journalRepo.insertJournal(
            Journal(
                id = "",
                title = s.name.ifBlank { context.getString(R.string.zen_title) },
                content = zenContent(
                    answer = answer,
                    sections = listOf(
                        context.getString(s.dayQuestion) to d.day,
                        context.getString(R.string.zen_gratitude_question) to d.gratitude,
                        context.getString(R.string.zen_intentions_question) to
                            lived.joinToString("\n\n") { "${it.emoji} ${it.name}" }
                    ),
                    markdown = journalPrefs.isMarkdownEnabled().first()
                ),
                emoji = "🧘",
                images = d.photos.mapNotNull { storePhoto(it) },
                mood = d.valence?.let { JournalMood(it, d.emotions, d.factors) },
                prompt = d.question.takeIf { answer.isNotEmpty() && it.isNotBlank() },
                createdAt = now,
                updatedAt = now,
                dateTime = now,
                isDraft = false
            )
        )
        lived.forEach { repository.setEntryLinked(it.id, entryId, linked = true) }
        return entryId
    }

    private suspend fun storePhoto(draftPath: String): String? = withContext(Dispatchers.IO) {
        val path = MediaStorageManager.persistMedia(context, Uri.fromFile(File(draftPath))) ?: return@withContext null
        // Same compression setting as photos added in the editor.
        if (journalPrefs.isCompressPhotosEnabled().first() && CompressUtils.shouldCompressMedia(context, path)) {
            val quality = journalPrefs.getPhotoCompressionQuality().first()
            runCatching {
                CompressUtils.saveUncompressedOriginalFile(context, path)
                CompressUtils.compressPhoto(
                    context, path,
                    when {
                        quality <= 70 -> CompressionPreset.LOW
                        quality <= 80 -> CompressionPreset.MEDIUM
                        else -> CompressionPreset.HIGH
                    }
                )
            }
        }
        path
    }

    private suspend fun clearDraft() {
        draftWriter.cancelAndJoin()
        withContext(Dispatchers.IO) { folder.deleteRecursively() }
    }

    private companion object {
        /** An unfinished moment is picked up again within this time. */
        const val DRAFT_LIFETIME_MS = 6 * 60 * 60 * 1000L
    }
}
