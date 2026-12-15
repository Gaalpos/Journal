package com.denser.june.presentation.screens.mood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.data.repository.MoodRepository
import com.denser.june.core.domain.model.MoodOption
import com.denser.june.core.domain.model.MoodOptions
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.utils.toLocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class MoodDay(val date: LocalDate, val checkIns: List<MoodCheckIn>)

/** A day in the last-7-days strip; [score] is null when there was no check-in. */
data class MoodDayScore(val date: LocalDate, val score: Double?)

data class MoodInsights(
    val lastSevenDays: List<MoodDayScore>,
    val topEmotions: List<Pair<MoodOption, Int>>,
    val topFactors: List<Pair<MoodOption, Int>>,
    /** Factors whose check-ins are, on average, clearly pleasant / unpleasant. */
    val liftingFactors: List<MoodOption>,
    val weighingFactors: List<MoodOption>,
)

data class MoodUiState(
    val isLoading: Boolean = true,
    val days: List<MoodDay> = emptyList(),
    val insights: MoodInsights? = null,
)

class MoodVM(
    repository: MoodRepository,
    optionsRepo: com.denser.june.core.data.repository.MoodOptionsRepository,
) : ViewModel() {

    val state: StateFlow<MoodUiState> = kotlinx.coroutines.flow.combine(repository.observeCheckIns(), optionsRepo.options) { c, o -> c to o }
        .map { (checkIns, options) ->
            MoodUiState(
                isLoading = false,
                days = checkIns.groupBy { it.dateTime.toLocalDate() }
                    .map { (date, list) -> MoodDay(date, list) },
                insights = if (checkIns.isEmpty()) null else buildInsights(checkIns, options),
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MoodUiState())

    private fun buildInsights(checkIns: List<MoodCheckIn>, options: MoodOptions): MoodInsights {
        val today = LocalDate.now()
        val byDay = checkIns.groupBy { it.dateTime.toLocalDate() }
        val lastSevenDays = (6 downTo 0).map { ago ->
            val date = today.minusDays(ago.toLong())
            val dayCheckIns = byDay[date].orEmpty()
            // A day recap is the person's own verdict on the day; otherwise average the moments.
            val recap = dayCheckIns.firstOrNull { it.kind == MoodKind.Day }
            val score = recap?.valence?.score?.toDouble()
                ?: dayCheckIns.takeIf { it.isNotEmpty() }?.map { it.valence.score }?.average()
            MoodDayScore(date, score)
        }

        val recent = checkIns.filter { !it.dateTime.toLocalDate().isBefore(today.minusDays(29)) }
        val topEmotions = recent.flatMap { it.emotions }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6).map { options.emotion(it.key) to it.value }
        val topFactors = recent.flatMap { it.factors }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6).map { options.factor(it.key) to it.value }

        val factorAverages = checkIns
            .flatMap { checkIn -> checkIn.factors.map { it to checkIn.valence.score } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }
            .mapValues { it.value.average() }
        val lifting = factorAverages.filterValues { it >= 0.75 }
            .entries.sortedByDescending { it.value }.take(3).map { options.factor(it.key) }
        val weighing = factorAverages.filterValues { it <= -0.75 }
            .entries.sortedBy { it.value }.take(3).map { options.factor(it.key) }

        return MoodInsights(lastSevenDays, topEmotions, topFactors, lifting, weighing)
    }
}
