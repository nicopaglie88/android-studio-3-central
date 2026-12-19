package it.evoluzione.evo4.ui.evoluzione

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel sezione Evoluzione: legge da Room solo fatti locali verificabili
 * (watermark sync persistito e numero di giorni con dati). Le fonti restano
 * «Non collegata» finché un collegamento reale non esiste: nessuno stato finto.
 */
class EvoluzioneViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<EvoluzioneUiState?>(null)
    val state: StateFlow<EvoluzioneUiState?> = _state

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val watermark = repository.watermark()
            val localDays = repository.snapshotsBetween("2000-01-01", today.toString()).size
            _state.value = currentEvoluzioneState(
                localDays = localDays,
                syncWatermarkId = if (watermark.lastId > 0) watermark.lastId else null,
            )
        }
    }
}
