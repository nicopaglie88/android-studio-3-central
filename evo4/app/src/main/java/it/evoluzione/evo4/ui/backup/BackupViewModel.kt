package it.evoluzione.evo4.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

/**
 * ViewModel Backup/Export: carica da Room tutti i dati locali (giorni,
 * diario di ciascun giorno, schede, sedute) e costruisce il documento
 * di export deterministico con checksum (BackupLogic, host-verificata).
 */
class BackupViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<BackupUiState?>(null)
    val state: StateFlow<BackupUiState?> = _state

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val snapshots = repository.snapshotsBetween("2000-01-01", today.toString())
            // Lotto 691 (gate E37): diari COMPLETI — anche i pasti di giorni
            // senza snapshot daily (prima fuori dall'export in silenzio).
            val diaries = completeDiaries(
                snapshots.map { repository.diary(it.recordDate) },
                repository.allLocalMeals())
            _state.value = buildExport(
                snapshots, diaries, repository.allPlans(), repository.allSessions(),
                Instant.now().toString())
        }
    }

    /** Verifica integrita' di un backup incollato; non applica nulla ai dati. */
    fun verify(text: String): BackupVerifyResult = verifyExport(text)

    /**
     * Applica l'import di un backup incollato: parse solo dopo verifica
     * checksum, piano di merge idempotente contro i dati locali esistenti
     * (pasti esistenti cercati anche sulle date presenti solo nel backup),
     * applicazione su Room, ricarica dello stato. Esito sempre riportato
     * via [onResult], anche in caso di rifiuto.
     */
    fun applyImport(text: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val parsedResult = parseBackup(text)
            val parsed = parsedResult.parsed
            if (!parsedResult.ok || parsed == null) {
                onResult(parsedResult.message)
                return@launch
            }
            val snapshots = repository.snapshotsBetween("2000-01-01", LocalDate.now().toString())
            val existingDaily = snapshots.flatMap { it.values.values }
            val dates = (snapshots.map { it.recordDate } + parsed.meals.map { it.mealDate }).distinct()
            val existingMeals = dates.flatMap { repository.diary(it).meals }.distinctBy { it.backendId }
            val plan = planImport(existingDaily, existingMeals, repository.allPlans(), repository.allSessions(), parsed)
            repository.applyImport(plan.dailyToWrite, plan.mealsToWrite, plan.mealIdsToDelete,
                plan.plansToWrite, plan.sessionsToWrite)
            load()
            onResult(plan.summaryText)
        }
    }
}
