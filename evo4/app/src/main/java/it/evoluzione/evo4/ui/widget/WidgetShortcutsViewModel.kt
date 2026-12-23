package it.evoluzione.evo4.ui.widget

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Widget e scorciatoie (checklist P2-02): contenuti del
 * widget (delta, passi con fonte/ora, prossima azione) e rotte delle
 * scorciatoie sono DICHIARATI in questa schermata e persistiti in
 * locale (WidgetShortcutsStore, in app SharedPreferences). Il
 * provider widget Android reale e' collegato dal passo 343
 * (EvoWidgetProvider, che legge le stesse SharedPreferences):
 * questa vista prepara i contenuti dichiarati. Rifiuto = nessun
 * salvataggio e motivo mostrato.
 */
class WidgetShortcutsViewModel(
    private val store: WidgetShortcutsStore,
) : ViewModel() {

    private val _state = MutableStateFlow<WidgetShortcutsUiState?>(null)
    val state: StateFlow<WidgetShortcutsUiState?> = _state

    private var data: DeclaredWidgetData = DeclaredWidgetData()
    private var declaredRoutes: Set<String> = emptySet()

    private fun current(message: String? = null): WidgetShortcutsUiState {
        val s = buildWidgetShortcutsUiState(data, declaredRoutes)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistWidgetShortcutsData(store, data, declaredRoutes, message)
    }

    fun load() {
        data = parseWidgetData(store.readDataRaw())
        declaredRoutes = parseDeclaredRoutes(store.readRoutesRaw())
        _state.value = current()
    }

    fun setData(
        deltaText: String, totalText: String, cardioText: String, dailyText: String,
        source: String, timeLabel: String, actionTitle: String, actionRoute: String?,
    ) {
        fun dbl(raw: String): Double? = if (raw.isBlank()) null else parseWidgetDouble(raw)
        fun lng(raw: String): Long? = if (raw.isBlank()) null else parseWidgetLong(raw)
        val deltaBad = deltaText.isNotBlank() && parseWidgetDouble(deltaText) == null
        val totalBad = totalText.isNotBlank() && parseWidgetLong(totalText) == null
        val cardioBad = cardioText.isNotBlank() && parseWidgetLong(cardioText) == null
        val dailyBad = dailyText.isNotBlank() && parseWidgetLong(dailyText) == null
        if (deltaBad || totalBad || cardioBad || dailyBad) {
            _state.value = current("Valore numerico non valido: rifiutato senza salvataggio, mai corretto")
            return
        }
        val newData = DeclaredWidgetData(
            deltaKcal = dbl(deltaText), totalSteps = lng(totalText),
            cardioSteps = lng(cardioText), dailySteps = lng(dailyText),
            stepsSource = source.trim().ifBlank { null }, stepsTimeLabel = timeLabel.trim().ifBlank { null },
            nextActionTitle = actionTitle.trim().ifBlank { null }, nextActionRoute = actionRoute,
        )
        val r = setDeclaredWidgetData(data, newData)
        if (r.reason != null) { _state.value = current(r.reason); return }
        data = r.data
        persist("Contenuti widget dichiarati salvati")
    }

    fun clearData() {
        data = DeclaredWidgetData()
        persist("Contenuti widget dichiarati cancellati")
    }

    fun setRoute(route: String, present: Boolean) {
        val r = setDeclaredWidgetRoute(declaredRoutes, route, present)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredRoutes = r.routes
        persist(if (present) "Scorciatoia $route dichiarata presente" else "Scorciatoia $route rimossa dai dichiarati")
    }
}
