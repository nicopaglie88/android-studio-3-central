package it.evoluzione.evo4.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel Import preflight/anteprima/conflitti/conferma (P1-26,
 * passo 149): il documento e' SOLO DICHIARATO in schermata Backup /
 * Export e persistito in locale (ImportPreflightStore, in app
 * SharedPreferences) insieme a risoluzioni e conferma esplicita;
 * l'archivio locale di confronto e' letto da Room (stesse letture
 * di BackupViewModel, piu' le date dei pasti presenti solo nel
 * documento dichiarato).
 *
 * ONESTA': questa sezione NON applica nulla — la decisione
 * produce solo le liste finali secondo le risoluzioni (applied
 * sempre false); l'applicazione reale resta il pulsante «Applica
 * import» esistente. Lettore XLSX e conversione Excel dichiarati
 * non collegati: l'import Excel non e' mai confermabile qui.
 * Ogni azione passa dalla logica pura: rifiuto dichiarato =
 * nessun salvataggio e motivo mostrato.
 */
class ImportPreflightViewModel(
    private val store: ImportPreflightStore,
    private val repository: EvoRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<ImportPreflightUiState?>(null)
    val state: StateFlow<ImportPreflightUiState?> = _state

    private var declaredDocument: String = ""
    private var resolutions: Map<String, ImportConflictResolution> = emptyMap()
    private var explicitlyConfirmed: Boolean = false
    private var existingDaily: List<DailyValueRecord> = emptyList()
    private var existingMeals: List<FoodMealRecord> = emptyList()
    private var existingPlans: List<WorkoutPlanRecord> = emptyList()
    private var existingSessions: List<WorkoutSessionRecord> = emptyList()

    private fun current(message: String? = null): ImportPreflightUiState {
        val s = buildImportPreflightUiState(
            declaredDocument, existingDaily, existingMeals, existingPlans, existingSessions,
            resolutions, explicitlyConfirmed)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistImportPreflightData(
            store, declaredDocument, resolutions, explicitlyConfirmed,
            existingDaily, existingMeals, existingPlans, existingSessions, message)
    }

    fun load() {
        declaredDocument = parseImportDeclaredDocument(store.readDocumentRaw())
        resolutions = parseImportResolutions(store.readResolutionsRaw())
        explicitlyConfirmed = parseImportConfirmation(store.readConfirmationRaw())
        _state.value = current()
        refreshExisting()
    }

    /** Rilegge l'archivio locale da Room (incluse le date dei pasti presenti solo nel documento dichiarato) e aggiorna preflight/anteprima. */
    private fun refreshExisting() {
        viewModelScope.launch {
            val snapshots = repository.snapshotsBetween("2000-01-01", LocalDate.now().toString())
            existingDaily = snapshots.flatMap { it.values.values }
            val parsed = if (declaredDocument.isBlank()) null else parseBackup(declaredDocument).parsed
            val dates = (snapshots.map { it.recordDate } + (parsed?.meals?.map { it.mealDate } ?: emptyList())).distinct()
            existingMeals = dates.flatMap { repository.diary(it).meals }.distinctBy { it.backendId }
            existingPlans = repository.allPlans()
            existingSessions = repository.allSessions()
            _state.value = current(_state.value?.savedMessage)
        }
    }

    /** Dichiara il documento, conservato esatto: vuoto = rifiuto; manomesso = salvato e preflight fallito dichiarato. Cambiare documento azzera risoluzioni e conferma, che valevano per il documento precedente. */
    fun setDocument(text: String) {
        val result = setImportDeclaredDocument(declaredDocument, text)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredDocument = result.document
        resolutions = emptyMap()
        explicitlyConfirmed = false
        persist("Documento import dichiarato e salvato esatto: preflight e anteprima qui sotto; risoluzioni e conferma azzerate per il nuovo documento")
        refreshExisting()
    }

    /** Rimuove documento, risoluzioni e conferma dichiarati: nessun documento = rifiuto dichiarato. */
    fun clearDocument() {
        val result = clearImportDeclaredDocument(declaredDocument)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredDocument = result.document
        resolutions = emptyMap()
        explicitlyConfirmed = false
        persist("Documento import dichiarato rimosso: nessun preflight attivo")
    }

    /** Risolve un conflitto per chiave con la scelta dichiarata: chiave non in conflitto = rifiuto, nessun salvataggio. */
    fun setResolution(key: String, resolution: ImportConflictResolution) {
        val result = setImportResolution(resolutions, current().preflight, key.trim(), resolution)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        resolutions = result.resolutions
        persist("Conflitto «${key.trim()}» risolto in modo dichiarato: ${resolution.name}")
    }

    /** Rimuove la risoluzione di una chiave: assente = rifiuto dichiarato. */
    fun removeResolution(key: String) {
        val result = removeImportResolution(resolutions, key.trim())
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        resolutions = result.resolutions
        persist("Risoluzione per «${key.trim()}» rimossa: il conflitto torna irrisolto e blocca la conferma")
    }

    /** Imposta o revoca la conferma esplicita dichiarata: senza documento dichiarato la conferma non viene salvata come presente. */
    fun setConfirmed(confirmed: Boolean) {
        if (confirmed && declaredDocument.isBlank()) {
            _state.value = current("Conferma rifiutata: nessun documento dichiarato da confermare")
            return
        }
        explicitlyConfirmed = confirmed
        persist(
            if (confirmed) "Conferma esplicita dichiarata: la decisione qui sotto dice se l'import e' applicabile o cosa lo blocca (questa sezione non applica nulla)"
            else "Conferma esplicita revocata: import non applicabile finche' non viene dichiarata di nuovo")
    }
}
