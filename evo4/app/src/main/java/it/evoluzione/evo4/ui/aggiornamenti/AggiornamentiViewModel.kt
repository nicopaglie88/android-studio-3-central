package it.evoluzione.evo4.ui.aggiornamenti

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Aggiornamenti: la versione installata arriva da MainActivity
 * (PackageManager, unica fonte reale sul dispositivo); nessuna chiamata
 * di rete e nessun controllo finto — lo stato resta NOT_CONNECTED finché
 * il canale di distribuzione non e' collegato (AggiornamentiLogic).
 */
class AggiornamentiViewModel : ViewModel() {

    private val _state = MutableStateFlow<AggiornamentiUiState?>(null)
    val state: StateFlow<AggiornamentiUiState?> = _state

    fun load(versionName: String?, versionCode: Long) {
        _state.value = buildAggiornamenti(versionName, versionCode)
    }
}
