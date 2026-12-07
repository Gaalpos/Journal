package com.denser.june.presentation.screens.mood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.data.repository.MoodRepository
import com.denser.june.core.domain.model.Emotion
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodFactor
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.domain.model.MoodValence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

data class MoodCheckInUiState(
    val isLoading: Boolean = false,
    val isEditing: Boolean = false,
    val kind: MoodKind = MoodKind.Moment,
    /** Only used for [MoodKind.Day]: 0 = today, 1 = yesterday. */
    val daysAgo: Int = 0,
    val valence: MoodValence? = null,
    val emotions: List<Emotion> = emptyList(),
    val factors: List<MoodFactor> = emptyList(),
    val note: String = "",
) {
    val canSave: Boolean get() = valence != null && !isLoading
}

class MoodCheckInVM(
    private val checkInId: String?,
    initialKind: MoodKind,
    private val repository: MoodRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        MoodCheckInUiState(isLoading = checkInId != null, isEditing = checkInId != null, kind = initialKind)
    )
    val state = _state.asStateFlow()

    private var original: MoodCheckIn? = null

    init {
        if (checkInId != null) {
            viewModelScope.launch {
                val existing = repository.getCheckIn(checkInId)
                original = existing
                _state.value = if (existing == null) {
                    MoodCheckInUiState(kind = initialKind)
                } else {
                    val day = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(existing.dateTime), ZoneId.systemDefault())
                    MoodCheckInUiState(
                        isEditing = true,
                        kind = existing.kind,
                        daysAgo = if (day == LocalDate.now().minusDays(1)) 1 else 0,
                        valence = existing.valence,
                        emotions = existing.emotions,
                        factors = existing.factors,
                        note = existing.note.orEmpty(),
                    )
                }
            }
        }
    }

    fun setKind(kind: MoodKind) = _state.update { it.copy(kind = kind) }
    fun setDaysAgo(daysAgo: Int) = _state.update { it.copy(daysAgo = daysAgo) }
    fun setValence(valence: MoodValence) = _state.update { it.copy(valence = valence) }
    fun setNote(note: String) = _state.update { it.copy(note = note) }

    fun toggleEmotion(emotion: Emotion) = _state.update {
        it.copy(emotions = if (emotion in it.emotions) it.emotions - emotion else it.emotions + emotion)
    }

    fun toggleFactor(factor: MoodFactor) = _state.update {
        it.copy(factors = if (factor in it.factors) it.factors - factor else it.factors + factor)
    }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        val valence = s.valence ?: return
        val now = System.currentTimeMillis()
        val previous = original
        val dateTime = when {
            // Editing keeps the original moment unless the check-in changed kind or day.
            previous != null && previous.kind == s.kind && s.kind == MoodKind.Moment -> previous.dateTime
            s.kind == MoodKind.Moment -> now
            else -> {
                val day = LocalDate.now().minusDays(s.daysAgo.toLong())
                // A day recap sits at the end of its day, after that day's moments.
                day.atTime(LocalTime.of(23, 59)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    .coerceAtMost(if (s.daysAgo == 0) Long.MAX_VALUE else now)
            }
        }
        val checkIn = MoodCheckIn(
            id = previous?.id ?: UUID.randomUUID().toString(),
            dateTime = dateTime,
            kind = s.kind,
            valence = valence,
            emotions = s.emotions,
            factors = s.factors,
            note = s.note.trim().ifEmpty { null },
            createdAt = previous?.createdAt ?: now,
            updatedAt = now,
        )
        viewModelScope.launch {
            repository.save(checkIn)
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val id = checkInId ?: return
        viewModelScope.launch {
            repository.delete(id)
            onDone()
        }
    }
}
