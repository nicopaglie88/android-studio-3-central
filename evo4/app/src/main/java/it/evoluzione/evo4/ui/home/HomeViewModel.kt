package it.evoluzione.evo4.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel Home: carica da Room (sola lettura locale) i dati reali e li
 * assembla con [assembleHome]. La sync remota NON parte da qui: il trasporto
 * client non è ancora collegato (NotConnectedRemoteDataSource), quindi la
 * striscia di stato lo dice esplicitamente invece di fingere una sync.
 */
class HomeViewModel(
    private val repository: EvoRepository,
    /** Obiettivi personali locali (Impostazioni); default se il provider non è collegato. */
    private val settingsProvider: () -> it.evoluzione.evo4.ui.impostazioni.EvoSettings =
        { it.evoluzione.evo4.ui.impostazioni.EvoSettings() },
) : ViewModel() {

    private val _state = MutableStateFlow<HomeState?>(null)
    val state: StateFlow<HomeState?> = _state

    /** Lotto 511: lo scarico automatico CORPO parte una sola volta per sessione. */
    private var bodyAutoSyncAttempted: Boolean = false

    /** Lotto 518: giorno per cui e' stato fatto l'ultimo caricamento e giorno selezionato. */
    private var loadedForTodayIso: String? = null
    private var currentSelectedIso: String? = null

    /**
     * Lotto 518: la Home torna visibile/in primo piano. Se il giorno
     * selezionato non e' oggi, o il giorno di calendario e' cambiato
     * dall'ultimo caricamento, si ricarica su OGGI. Dentro la stessa
     * sessione la navigazione per data resta libera (nessun reset).
     */
    fun onResume() {
        val today = LocalDate.now()
        if (HomeDateLogic.shouldResetToToday(currentSelectedIso, today.toString(), loadedForTodayIso)) {
            load(today, today)
        }
    }

    fun load(today: LocalDate = LocalDate.now(), selected: LocalDate = today) {
        loadedForTodayIso = today.toString()
        currentSelectedIso = (if (selected.isAfter(today)) today else selected).toString()
        viewModelScope.launch {
            // Lotto 511: la Home si pubblica SUBITO dai dati locali
            // (mai bloccata dallo scarico); poi, se il CORPO locale
            // e' vuoto o l'ultimo BIA e' vecchio e il remoto e'
            // collegato, parte lo scarico storico e al termine la
            // Home si ricarica da sola una sola volta.
            val latestBiaIso = assembleAndPublish(today, selected)
            if (HomeBodyAutoSyncLogic.shouldTrigger(
                    remoteConnected = repository.isRemoteConnected(),
                    alreadyAttemptedThisSession = bodyAutoSyncAttempted,
                    latestBiaIso = latestBiaIso,
                    todayIso = today.toString(),
                )
            ) {
                bodyAutoSyncAttempted = true
                runCatching {
                    repository.syncDailyHistory(
                        it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO,
                        today.toString(),
                    )
                }
                assembleAndPublish(today, selected)
            }
        }
    }

    /** Assembla e pubblica la Home dai dati locali; ritorna la data dell'ultimo BIA reale locale. */
    private suspend fun assembleAndPublish(today: LocalDate, selected: LocalDate): String? {
            val todayIso = today.toString()
            // Navigazione per data (passo 468): mai oltre oggi.
            val selectedDay = if (selected.isAfter(today)) today else selected
            val selectedIso = selectedDay.toString()
            val weekStartIso = today.minusDays(6).toString()
            val todaySnapshot = repository.snapshot(todayIso)
            val diary = repository.diary(todayIso)
            val weekSnapshots = repository.snapshotsBetween(weekStartIso, todayIso)
            val weekDiaries = weekSnapshots.associate { snap ->
                snap.recordDate to repository.diary(snap.recordDate)
            }
            // Storico analisi del mattino (passo 348): 35 giorni (baseline
            // 28 + settimana acuta), diari per gli stessi giorni presenti.
            val historyStartIso = today.minusDays(34).toString()
            val historySnapshots = repository.snapshotsBetween(historyStartIso, todayIso)
            // Lotto 508: sezione CORPO sull'intera finestra storica
            // reale scaricata dal lotto 507 (da ottobre 2026): l'ultimo
            // valore reale per metrica resta visibile anche oltre i
            // 35 giorni dello storico dell'analisi del mattino.
            val bodySnapshots = repository.snapshotsBetween(
                it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO, todayIso)
            val historyDiaries = historySnapshots.associate { snap ->
                snap.recordDate to repository.diary(snap.recordDate)
            }
            val hasLocalData = todaySnapshot.values.isNotEmpty() || diary.meals.isNotEmpty()
            val sync = if (hasLocalData) {
                SyncStripState(SyncKind.NOT_CONNECTED, "○ Sync non collegata · dati locali sul telefono")
            } else {
                SyncStripState(SyncKind.NOT_CONNECTED, "○ Fonti non collegate · Tocca per collegare")
            }
            _state.value = assembleHome(
                HomeWeekInput(
                    today = todaySnapshot,
                    diary = diary,
                    weekSnapshots = weekSnapshots,
                    weekDiaries = weekDiaries,
                    weightHistory = repository.weightHistory(),
                    hasAnyPlan = repository.hasAnyPlan(),
                    inProgressWorkout = repository.activeSessionLabel(),
                    sync = sync,
                    settings = settingsProvider(),
                    historySnapshots = historySnapshots,
                    historyDiaries = historyDiaries,
                    bodySnapshots = bodySnapshots,
                    selectedIso = selectedIso,
                    // Lotto 527: scheda attiva (isActive prima, poi la
                    // prima per nome come in Allenamento) e sedute per
                    // la proposta di giornata in «Prossima azione».
                    activePlan = repository.allPlans().let { plans ->
                        plans.firstOrNull { it.isActive } ?: plans.sortedBy { it.name }.firstOrNull()
                    },
                    planSessions = repository.allSessions(),
                    nowMinutesOfDay = java.time.LocalTime.now().let { it.hour * 60 + it.minute },
                    selectedSnapshot = if (selectedIso != todayIso) repository.snapshot(selectedIso) else null,
                    selectedDiary = if (selectedIso != todayIso) repository.diary(selectedIso) else null,
                ),
            )
            return HomeBodyAutoSyncLogic.latestBiaDate(bodySnapshots)
    }
}
