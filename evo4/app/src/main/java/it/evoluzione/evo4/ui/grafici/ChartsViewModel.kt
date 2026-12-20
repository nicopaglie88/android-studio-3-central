package it.evoluzione.evo4.ui.grafici

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * ViewModel Grafici: punti, periodo e data finale sono persistiti
 * in locale (ChartsStore, in app SharedPreferences).
 *
 * ONESTA': i punti qui sono quelli DICHIARATI dall'utente in
 * questa schermata e salvati in locale — le fonti reali (diario,
 * pesi, misure) non sono ancora collegate a questa schermata,
 * quindi nessun valore viene letto o presunto da altre sezioni.
 * I giorni vuoti restano vuoti dichiarati e le anomalie restano
 * marcate, mai rimosse. Ogni azione passa dalla logica pura:
 * rifiuto dichiarato = nessun salvataggio e motivo mostrato.
 */
class ChartsViewModel(
    private val store: ChartsStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ChartsUiState?>(null)
    val state: StateFlow<ChartsUiState?> = _state

    private var points: List<ChartPoint> = emptyList()
    private var periodDays: Int = 30
    private var endDate: String = LocalDate.now().toString()

    private fun current(message: String? = null): ChartsUiState {
        val s = buildChartsUiState(points, periodDays, endDate)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistChartsData(store, points, periodDays, endDate, message)
    }

    fun load() {
        points = parseChartPoints(store.readPointsRaw())
        val settings = parseChartSettings(store.readSettingsRaw(), 30, LocalDate.now().toString())
        periodDays = settings.first
        endDate = settings.second
        _state.value = current()
    }

    /** Aggiunge un punto dichiarato (data AAAA-MM-GG, valore con virgola o punto; valore vuoto = giorno dichiarato senza dato): rifiuto dichiarato = nessun salvataggio. */
    fun addPoint(dateText: String, valueText: String) {
        val trimmed = valueText.trim()
        val value: Double? = if (trimmed.isEmpty()) null else {
            val v = trimmed.replace(',', '.').toDoubleOrNull()
            if (v == null) {
                _state.value = current("Valore «$valueText» non numerico: punto rifiutato")
                return
            }
            v
        }
        val result = addChartPoint(points, ChartPoint(dateText.trim(), value))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        points = result.points
        persist(
            if (result.replacedSameDay) "Punto del ${dateText.trim()} sostituito e salvato su questo dispositivo"
            else "Punto del ${dateText.trim()} salvato su questo dispositivo")
    }

    /** Rimuove il punto di una data: rifiuto dichiarato = nessun salvataggio. */
    fun removePoint(date: String) {
        val result = removeChartPoint(points, date)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        points = result.points
        persist("Punto del $date rimosso")
    }

    /** Imposta il periodo dichiarato: solo 7/30/90/365, altro = rifiuto dichiarato, mai corretto in silenzio. */
    fun setPeriod(days: Int) {
        if (days !in ChartPeriodsDays) {
            _state.value = current("Periodo di $days giorni non ammesso: periodi dichiarati solo 7, 30, 90 o 365 giorni")
            return
        }
        periodDays = days
        persist("Periodo grafico impostato a $days giorni")
    }

    /** Imposta la data finale dichiarata: data non reale = rifiuto dichiarato. */
    fun setEndDate(dateText: String) {
        val day = parseChartEndDate(dateText)
        if (day == null) {
            _state.value = current("Data finale «$dateText» non valida (serve AAAA-MM-GG, data di calendario reale): non cambiata")
            return
        }
        endDate = day
        persist("Data finale del grafico impostata al $day")
    }
}
