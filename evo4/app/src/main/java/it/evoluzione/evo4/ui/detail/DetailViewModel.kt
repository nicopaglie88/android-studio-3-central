package it.evoluzione.evo4.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel dettagli: stessa sorgente della Home (Room via EvoRepository,
 * sola lettura locale) assemblata con [buildDetail]. Nessuna sync remota
 * da qui: il trasporto client non è ancora collegato.
 */
class DetailViewModel(
    private val repository: EvoRepository,
    /** Lotto 696 (E45): profilo per il presunto motore in Andamento, stessa fonte della Home/Diario. */
    private val settingsProvider: () -> it.evoluzione.evo4.ui.impostazioni.EvoSettings? = { null },
) : ViewModel() {

    private val _states = MutableStateFlow<Map<DetailKind, DetailState>>(emptyMap())
    val states: StateFlow<Map<DetailKind, DetailState>> = _states

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val todayIso = today.toString()
            val weekStartIso = today.minusDays(6).toString()
            val weekSnapshots = repository.snapshotsBetween(weekStartIso, todayIso)
            val input = DetailInput(
                today = repository.snapshot(todayIso),
                diary = repository.diary(todayIso),
                weekSnapshots = weekSnapshots,
                weekDiaries = weekSnapshots.associate { it.recordDate to repository.diary(it.recordDate) },
                weightHistory = repository.weightHistory(),
                profileHeightCm = settingsProvider()?.heightCm,
                profileBirthYear = settingsProvider()?.birthYear,
                profileSex = settingsProvider()?.sex,
            )
            _states.value = DetailKind.entries.associateWith { buildDetail(it, input) }
        }
    }
}
