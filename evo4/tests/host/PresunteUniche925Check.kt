import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.allenamento.SessionRow
import it.evoluzione.evo4.ui.allenamento.pesiDoneRows
import it.evoluzione.evo4.ui.seduta.presuntePesiAtClosure
import it.evoluzione.evo4.ui.seduta.presunteUnicaKcal
import it.evoluzione.evo4.ui.seduta.presunteUnicaTesto
import it.evoluzione.evo4.ui.seduta.sessionAnalysisLines
import kotlin.math.abs

/**
 * Lotto 925 (A6/T6-37, dossier unico) — test di regressione scritto
 * PRIMA della correzione. Sul campo (1118): stessa seduta Pesi,
 * presunte 391 kcal nell'hub e 385 nel dettaglio. Causa: il dettaglio
 * ricalcolava col peso CORRENTE (lotto 889), hub e Dashboard col
 * valore SALVATO alla chiusura (lotto 845). Regola A6: un solo
 * valore, dalla stessa istantanea (quella di chiusura).
 * - peso corrente diverso da quello di chiusura: hub = dettaglio =
 *   fornitore unico = valore di chiusura;
 * - classe MET cambiata dai set salvati (volume x2 singolo-manubrio):
 *   il ricalcolo 889 resta, ma col peso di CHIUSURA — uguale su hub
 *   e dettaglio;
 * - presunte Cardio (testo Keytel, non MET): invariate;
 * - seduta senza risultato salvato: fornitore nullo, nessuna riga.
 */
private fun session(volumeKgExercise: String, sets: List<ExerciseSetRecord>, single: Boolean = false): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-925", planId = null, planDayPosition = null, planDayLabel = "Petto",
        sessionDate = "2026-12-29",
        startedAt = "2026-12-29T07:00:00Z", endedAt = "2026-12-29T08:12:00Z",
        status = SessionStatus.COMPLETED, notes = null,
        exercises = listOf(
            SessionExerciseRecord(0, volumeKgExercise, null, null, sets, singleDumbbell = single),
        ),
    )

fun main() {
    // Seduta 72 min, volume basso (densita' sotto soglia, MET 3,5).
    val base = session("Panca piana", listOf(ExerciseSetRecord(0, 8, 100.0, true, null)))
    val closed = presuntePesiAtClosure(base, 89.7)
    check(closed.presunteKcal != null && closed.presunteTesto != null) { "chiusura: salvato atteso" }
    val savedKcal = closed.presunteKcal!!
    val savedTesto = closed.presunteTesto!!

    // FORNITORE UNICO = istantanea di chiusura.
    check(presunteUnicaTesto(closed) == savedTesto) { "fornitore testo = salvato: ${presunteUnicaTesto(closed)} vs $savedTesto" }
    check(abs((presunteUnicaKcal(closed) ?: -1.0) - savedKcal) < 0.6) { "fornitore kcal = salvato: ${presunteUnicaKcal(closed)} vs $savedKcal" }

    // DETTAGLIO con peso corrente DIVERSO (88,3): resta il valore di
    // chiusura (prima del 925 ricalcolava ~385 contro i ~391 dell'hub).
    val detail = sessionAnalysisLines(closed, 88.3)
    check(detail.any { it == savedTesto }) { "dettaglio = chiusura anche con peso diverso: $detail" }
    val recalcedNow = sessionAnalysisLines(closed, 89.7)
    check(recalcedNow.any { it == savedTesto }) { "dettaglio col peso di chiusura = salvato: $recalcedNow" }

    // HUB: stessa riga del dettaglio.
    val hub = pesiDoneRows(SessionRow(closed, "Petto", "1/1 serie", null))
    check(hub.any { it == savedTesto }) { "hub = dettaglio: $hub" }

    // CLASSE CAMBIATA DAI SET (889): seduta salvata con testo MET 3,5
    // ma set con flag singolo-manubrio e volume che col x2 supera la
    // densita' 250 kg/min -> ricalcolo a MET 5,8 col peso di chiusura
    // ricavato dal salvato, uguale su hub e dettaglio.
    // 72 min; volume salvato nei set: 20 serie x 12 x 80 kg = 19.200 kg
    // col x2 = 38.400 -> densita' 533 >= 250. Peso chiusura 89,7:
    // kcal attese = 5,8*3,5*89,7/200*72 = ~655,4.
    val manySets = (0 until 20).map { ExerciseSetRecord(it, 12, 80.0, true, null) }
    val stale = session("Curl su panca inclinata", manySets, single = true)
        .copy(presunteKcal = savedKcal, presunteTesto = savedTesto)
    val unicaStale = presunteUnicaTesto(stale)
    // Lotto 966 (E110): il testo ricalcolato NON espone piu' il codice
    // Compendium («02055») in etichetta: mostra «MET · 5,8».
    check(unicaStale != null && unicaStale.contains("MET · 5,8") && !unicaStale.contains("02055")) { "ricalcolo 889 con classe nuova, etichetta pulita: $unicaStale" }
    check(abs((presunteUnicaKcal(stale) ?: -1.0) - 655.4) < 3.0) { "ricalcolo col peso di chiusura 89,7: ${presunteUnicaKcal(stale)}" }
    check(sessionAnalysisLines(stale, 70.0).any { it == unicaStale }) { "dettaglio stale = fornitore unico" }
    check(pesiDoneRows(SessionRow(stale, "Petto", "20/20 serie", null)).any { it == unicaStale }) { "hub stale = fornitore unico" }

    // CARDIO (testo Keytel): il fornitore restituisce il salvato.
    val cardio = base.copy(
        exercises = emptyList(),
        presunteKcal = 410.0,
        presunteTesto = "Calorie presunte (Keytel): ~410 kcal · presunte ±30%",
    )
    check(presunteUnicaTesto(cardio) == cardio.presunteTesto) { "cardio invariato" }
    check(presunteUnicaKcal(cardio) == 410.0) { "cardio kcal invariata" }

    // SENZA SALVATO: fornitore nullo.
    check(presunteUnicaTesto(base) == null && presunteUnicaKcal(base) == null) { "senza salvato = null" }

    println("PresunteUniche925Check OK")
}
