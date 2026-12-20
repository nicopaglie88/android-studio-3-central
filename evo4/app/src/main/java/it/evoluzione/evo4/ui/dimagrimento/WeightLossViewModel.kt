package it.evoluzione.evo4.ui.dimagrimento

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Dimagrimento: pesi, peso obiettivo e riferimenti alle
 * foto progressi sono persistiti in locale (WeightLossStore /
 * WeightLossExtrasStore, in app SharedPreferences).
 *
 * ONESTA': i pesi qui sono quelli DICHIARATI dall'utente in
 * questa schermata e salvati in locale — la lettura automatica
 * dalla bilancia Zepp / Health Connect non e' ancora collegata
 * a questa schermata, e i delta kcal giornalieri del diario non
 * sono collegati: il delta medio resta dichiarato «non
 * calcolabile» invece di essere presunto. Le foto sono solo
 * riferimenti locali dichiarati, sempre privati: nessuna foto
 * viene copiata, caricata o condivisa. Ogni azione passa dalla
 * logica pura: rifiuto dichiarato = nessun salvataggio e motivo
 * mostrato.
 */
class WeightLossViewModel(
    private val store: WeightLossStore,
    private val extrasStore: WeightLossExtrasStore,
) : ViewModel() {

    private val _state = MutableStateFlow<WeightLossUiState?>(null)
    val state: StateFlow<WeightLossUiState?> = _state

    private var points: List<WeightPoint> = emptyList()
    private var targetWeightKg: Double? = null
    private var photos: List<ProgressPhoto> = emptyList()

    private fun current(message: String? = null): WeightLossUiState {
        val s = buildWeightLossUiState(points, targetWeightKg, photos)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistWeightLossData(store, extrasStore, points, targetWeightKg, photos, message)
    }

    fun load() {
        points = parseWeightPoints(store.readPointsRaw())
        targetWeightKg = parseTargetWeight(extrasStore.readTargetRaw())
        photos = parseProgressPhotos(extrasStore.readPhotosRaw())
        _state.value = current()
    }

    /** Aggiunge un peso dichiarato (data AAAA-MM-GG, kg con virgola o punto): rifiuto dichiarato = nessun salvataggio. */
    fun addWeight(dateText: String, weightText: String, sourceText: String) {
        val kg = weightText.trim().replace(',', '.').toDoubleOrNull()
        if (kg == null) {
            _state.value = current("Peso «$weightText» non numerico: peso rifiutato")
            return
        }
        val result = addWeightPoint(points, WeightPoint(dateText.trim(), kg, sourceText.trim().ifBlank { null }))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        points = result.points
        persist(
            if (result.replacedSameDay) "Peso del ${dateText.trim()} sostituito e salvato su questo dispositivo"
            else "Peso di ${formatWeightKg(kg)} kg del ${dateText.trim()} salvato su questo dispositivo")
    }

    /** Rimuove il peso di una data: rifiuto dichiarato = nessun salvataggio. */
    fun removeWeight(date: String) {
        val result = removeWeightPoint(points, date)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        points = result.points
        persist("Peso del $date rimosso")
    }

    /** Imposta il peso obiettivo dichiarato: fuori intervallo = rifiuto dichiarato, nessun default. */
    fun setTarget(weightText: String) {
        val kg = parseTargetWeight(weightText)
        if (kg == null) {
            _state.value = current("Obiettivo «$weightText» non valido (serve un peso finito tra 20 e 500 kg): obiettivo non cambiato")
            return
        }
        targetWeightKg = kg
        persist("Obiettivo ${formatWeightKg(kg)} kg salvato su questo dispositivo")
    }

    /** Rimuove il peso obiettivo: il traguardo torna «non calcolabile», dichiarato. */
    fun clearTarget() {
        targetWeightKg = null
        persist("Obiettivo rimosso: traguardo non calcolabile, nessun valore di default")
    }

    /**
     * Registra il riferimento locale dichiarato di una foto
     * progressi (id da istante reale di dispositivo): la foto
     * resta sul dispositivo, sempre privata; rifiuto dichiarato
     * = nessun salvataggio.
     */
    fun addPhoto(dateText: String, localRefText: String, noteText: String) {
        val photo = ProgressPhoto(
            id = "foto-${System.currentTimeMillis()}",
            date = dateText.trim(),
            localRef = localRefText.trim(),
            note = noteText.trim().ifBlank { null })
        val result = addProgressPhoto(photos, photo)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        photos = result.photos
        persist("Foto progressi del ${photo.date} registrata come riferimento locale privato")
    }

    /** Rimuove un riferimento foto per id: rifiuto dichiarato = nessun salvataggio. */
    fun removePhoto(id: String) {
        val result = removeProgressPhoto(photos, id)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        photos = result.photos
        persist("Riferimento foto rimosso (la foto sul dispositivo non viene toccata)")
    }
}
