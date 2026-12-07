package com.denser.june.presentation.screens.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.JournalLocation
import com.denser.june.core.domain.repository.JournalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

/** Entries written at the same spot (to about 10 m), newest first. */
data class MapPlace(
    val key: String,
    val location: JournalLocation,
    val journals: List<Journal>,
)

data class JournalMapUiState(
    val isLoading: Boolean = true,
    val places: List<MapPlace> = emptyList(),
) {
    val entryCount: Int get() = places.sumOf { it.journals.size }
}

class JournalMapVM(journalRepo: JournalRepository) : ViewModel() {

    val uiState: StateFlow<JournalMapUiState> = journalRepo.getJournals(hasLocation = true)
        .map { journals -> JournalMapUiState(isLoading = false, places = groupByPlace(journals)) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JournalMapUiState())

    private fun groupByPlace(journals: List<Journal>): List<MapPlace> =
        journals
            .filter { journal ->
                journal.location?.let { it.latitude != 0.0 || it.longitude != 0.0 } == true
            }
            .groupBy { journal ->
                val loc = journal.location!!
                String.format(Locale.US, "%.4f,%.4f", loc.latitude, loc.longitude)
            }
            .map { (key, group) ->
                val newestFirst = group.sortedByDescending { it.dateTime }
                MapPlace(key = key, location = newestFirst.first().location!!, journals = newestFirst)
            }
}
