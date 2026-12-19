package it.evoluzione.evo4.ui.sicurezza

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Sicurezza: preferenze persistite in locale (SicurezzaStore,
 * in app SharedPreferences) tramite la logica host-verificata.
 * Il salt del PIN e' generato dal chiamante (MainActivity, SecureRandom)
 * e qui arriva solo come esadecimale: il PIN in chiaro non viene mai
 * conservato, solo il suo hash con salt (vedi SicurezzaLogic).
 * Biometria: la disponibilita' arriva dal provider reale del chiamante;
 * finche' nessun provider e' collegato vale false e la schermata
 * dichiara il blocco biometrico non attivo — mai «attivo» finto.
 * Il gate di apertura in MainActivity e il prompt biometrico di sistema
 * NON sono ancora collegati: la schermata lo dichiara.
 */
class SicurezzaViewModel(
    private val store: SicurezzaStore,
    private val biometricProvider: () -> Boolean = { false },
    private val saltProvider: () -> String = { "" },
) : ViewModel() {

    private val _state = MutableStateFlow<SicurezzaUiState?>(null)
    val state: StateFlow<SicurezzaUiState?> = _state

    fun load() {
        _state.value = buildSicurezzaState(parsePrefs(store.readRaw()), biometricProvider())
    }

    private fun current(): SicurezzaPrefs = _state.value?.prefs ?: parsePrefs(store.readRaw())

    private fun showMessage(message: String) {
        _state.value = buildSicurezzaState(current(), biometricProvider()).copy(savedMessage = message)
    }

    /** Imposta/cambia il PIN: rifiuto dichiarato = nulla scritto. */
    fun setupPin(pin: String, confirm: String) {
        val result = setupPin(current(), pin, confirm, saltProvider())
        if (result.reason != null) {
            showMessage("${result.reason}: non ho salvato nulla")
            return
        }
        _state.value = saveSicurezzaPrefs(store, result.prefs, biometricProvider(),
            "PIN impostato: da ora e' conservato solo il suo hash con salt, mai il PIN in chiaro")
    }

    /** Sceglie la biometria: attiva solo se il dispositivo la dichiara disponibile. */
    fun selectBiometria() {
        val prefs = current().copy(method = LockMethod.BIOMETRIA)
        _state.value = saveSicurezzaPrefs(store, prefs, biometricProvider(),
            if (biometricProvider()) "Metodo biometria salvato"
            else "Metodo biometria salvato ma non disponibile su questo dispositivo: blocco non attivo")
    }

    /** Disattiva il blocco: col metodo PIN serve il PIN corretto. */
    fun disableLock(pin: String?) {
        val result = disableLock(current(), pin = pin)
        if (result.reason != null) {
            showMessage("${result.reason}: non ho salvato nulla")
            return
        }
        _state.value = saveSicurezzaPrefs(store, result.prefs, biometricProvider(),
            "Blocco disattivato: sessione e cache restano intatte")
    }

    fun setAutoLock(autoLock: AutoLock) {
        _state.value = saveSicurezzaPrefs(store, current().copy(autoLock = autoLock), biometricProvider())
    }
}
