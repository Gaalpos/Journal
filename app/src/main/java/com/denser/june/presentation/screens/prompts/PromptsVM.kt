package com.denser.june.presentation.screens.prompts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.core.domain.repository.JournalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PromptsVM(
    private val context: Context,
    journalRepo: JournalRepository,
    journalPrefs: JournalPreferences,
) : ViewModel() {

    val topics: List<PromptTopic> = PromptBank.topics(context)

    /** Off until the setting is read, so hidden questions never flash on screen. */
    val showQuestions: StateFlow<Boolean> = journalPrefs.isReflectQuestionsEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Each answered question, with the id of its newest entry. */
    val answered: StateFlow<Map<String, String>> = journalRepo.getJournals()
        .map { journals ->
            journals
                .filter { !it.prompt.isNullOrBlank() && !it.isDeleted }
                .sortedBy { it.dateTime }
                .associate { it.prompt!!.trim() to it.id }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _random = MutableStateFlow(PromptBank.random(context))
    val random: StateFlow<Prompt?> = _random.asStateFlow()

    fun shuffle(topicId: String? = null) {
        val exclude = answered.value.keys + listOfNotNull(_random.value?.text)
        _random.value = PromptBank.random(context, topicId, exclude)
    }
}
