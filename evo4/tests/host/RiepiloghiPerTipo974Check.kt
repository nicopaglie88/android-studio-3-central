import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.sessioni.*
import java.io.File

/**
 * Lotto 974 (scheda n. 33): «Ultime sedute» in Allenamento separato
 * per tipo — in Pesi solo Pesi, in Cardio solo Cardio, in Camminata
 * solo Camminata. Test scritto PRIMA della correzione (metodo N):
 * rosso sul codice pre-correzione (funzioni di filtro assenti, riga
 * senza tipo), verde dopo.
 */
fun merged974(type: ManualSessionType, start: Long, end: Long) = MergedSession(
    type = type, startSec = start, endSec = end, sources = setOf("MANUALE"),
    verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
    effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun pesiRow974(id: String) = SessionRow(
    WorkoutSessionRecord(id = id, planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
        sessionDate = "2026-12-30", startedAt = "2026-12-30T06:00:00Z", endedAt = "2026-12-30T07:00:00Z",
        status = SessionStatus.COMPLETED, notes = null),
    "Giorno A", "10/10 serie", null)

fun main() {
    val cardio = merged974(ManualSessionType.CARDIO, 1798530000, 1798532700)
    val walk = merged974(ManualSessionType.CAMMINATA, 1798540000, 1798541800)
    val activity = recentActivityRows(listOf(walk, cardio))
    check(activity.map { it.type } == listOf(ManualSessionType.CAMMINATA, ManualSessionType.CARDIO)) {
        "recentActivityRows deve portare il tipo di ogni riga: ${activity.map { it.type }}" }
    val pesi = listOf(pesiRow974("s1"))

    // Pesi: solo righe Pesi, nessuna attivita'.
    check(recentPesiForTipo(pesi, ManualSessionType.PESI).size == 1) { "in Pesi le sedute Pesi restano" }
    check(recentActivityForTipo(activity, ManualSessionType.PESI).isEmpty()) {
        "in Pesi il riepilogo Cardio/Camminata NON deve comparire (scheda n. 33)" }
    // Cardio: solo Cardio, niente Pesi ne' Camminata.
    check(recentPesiForTipo(pesi, ManualSessionType.CARDIO).isEmpty()) {
        "in Cardio il riepilogo Pesi NON deve comparire (scheda n. 33)" }
    check(recentActivityForTipo(activity, ManualSessionType.CARDIO).map { it.merged } == listOf(cardio)) {
        "in Cardio solo la riga Cardio" }
    // Camminata: solo Camminata.
    check(recentPesiForTipo(pesi, ManualSessionType.CAMMINATA).isEmpty()) { "in Camminata niente Pesi" }
    check(recentActivityForTipo(activity, ManualSessionType.CAMMINATA).map { it.merged } == listOf(walk)) {
        "in Camminata solo la riga Camminata" }
    // Liste vuote: nessun riepilogo inventato.
    check(recentActivityForTipo(emptyList(), ManualSessionType.CARDIO).isEmpty()) { "vuoto resta vuoto" }

    // Guardia sorgente: la sezione usa le liste filtrate per il tipo selezionato.
    val scr = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(scr.contains("recentPesiForTipo(state.recentCompleted, selectedTipo)")) {
        "la sezione Ultime sedute non filtra le righe Pesi per tipo" }
    check(scr.contains("recentActivityForTipo(state.recentActivity, selectedTipo)")) {
        "la sezione Ultime sedute non filtra le righe attivita' per tipo" }
    println("RiepiloghiPerTipo974Check OK: Ultime sedute separato per tipo (Pesi/Cardio/Camminata)")
}
