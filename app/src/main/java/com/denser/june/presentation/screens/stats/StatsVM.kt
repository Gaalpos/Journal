package com.denser.june.presentation.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.data.repository.MoodRepository
import com.denser.june.core.domain.repository.JournalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class StatsUiState(
    val isLoading: Boolean = true,
    val period: StatsPeriod = StatsPeriod.AllTime,
    val stats: JournalStats = JournalStats(),
)

class StatsVM(
    journalRepo: JournalRepository,
    moodRepo: MoodRepository,
) : ViewModel() {

    private val period = MutableStateFlow(StatsPeriod.AllTime)
    val selectedPeriod: StateFlow<StatsPeriod> = period.asStateFlow()

    val uiState: StateFlow<StatsUiState> = combine(
        journalRepo.getJournals(),
        moodRepo.observeCheckIns(),
        period
    ) { journals, checkIns, selected ->
        StatsUiState(
            isLoading = false,
            period = selected,
            stats = JournalStats.compute(journals, checkIns, selected)
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    fun selectPeriod(next: StatsPeriod) {
        period.value = next
    }
}
