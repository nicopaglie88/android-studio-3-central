import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.sessioni.*
import java.io.File

/**
 * Lotto 954 (sezione C1, scheda n. 25): la scheda giornata Cardio in
 * Allenamento ha un tap proprio (staccato da «Avvia») che apre
 * l'analisi della seduta Cardio di oggi (stessa sede del lotto 908:
 * onOpenActivity -> showSummary), e le righe distinguono la SEDUTA
 * registrata (durata vera) dal TOTALE giornaliero Health.
 * Scritto PRIMA dell'implementazione (rosso atteso).
 */
fun merged954(type: ManualSessionType, start: Long, end: Long) = MergedSession(
    type = type, startSec = start, endSec = end, sources = setOf("MANUALE"),
    verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
    effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun main() {
    // Seduta Cardio di OGGI 2026-12-29 07:20-08:05 Rome (45') e una di ieri.
    val today = merged954(ManualSessionType.CARDIO, 1798525200, 1798527900)
    val yesterday = merged954(ManualSessionType.CARDIO, 1798438800, 1798442400)
    val walkToday = merged954(ManualSessionType.CAMMINATA, 1798530000, 1798531800)
    val st = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-29",
        todayCardioMin = 129.0, closedMerged = listOf(yesterday, walkToday, today)))
    val row = todayCardioActivity(st, "2026-12-29")
    check(row != null && row.merged === today) { "seduta Cardio di oggi attesa: $row" }
    check(todayCardioActivity(st, "2026-12-28")?.merged === yesterday) { "ieri deve dare la seduta di ieri" }
    check(todayCardioActivity(buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-29")), "2026-12-29") == null) {
        "senza sedute registrate nessun tap-analisi (mai inventato)" }
    // Righe: seduta registrata (durata vera 45') distinta dal totale (129').
    val lines = cardioDayLines(129.0, row)
    check(lines.size == 2) { "due righe attese (seduta + totale): $lines" }
    check(lines[0].contains("45") && lines[0].contains("analisi")) { "riga seduta con durata vera e invito analisi: ${lines[0]}" }
    check(lines[1].contains("129") && lines[1].contains("totale")) { "riga totale giornaliero distinta: ${lines[1]}" }
    // Solo totale Health (seduta non ancora nel registro): una riga, il totale.
    val onlyTotal = cardioDayLines(129.0, null)
    check(onlyTotal.size == 1 && onlyTotal[0].contains("totale")) { "solo totale: $onlyTotal" }
    // Solo seduta (Health in transito): una riga, la seduta.
    val onlySession = cardioDayLines(null, row)
    check(onlySession.size == 1 && onlySession[0].contains("45")) { "solo seduta: $onlySession" }
    check(cardioDayLines(null, null).isEmpty()) { "senza dati niente righe" }
    // Cablaggio Screen: tap proprio sulla scheda -> onOpenActivity, firma invariata.
    val scr = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(scr.contains("cardioDayLines(state.todayCardioMin, todayCardioRow)")) { "Screen non usa cardioDayLines" }
    check(scr.contains("todayCardioActivity(state, todayIso)")) { "Screen non deriva la seduta di oggi" }
    check(scr.contains("onOpenActivity?.invoke")) { "Screen non apre l'analisi dal tap scheda" }
    println("CardioOggi954Check OK: tap-analisi seduta Cardio di oggi, seduta vs totale distinti")
}
