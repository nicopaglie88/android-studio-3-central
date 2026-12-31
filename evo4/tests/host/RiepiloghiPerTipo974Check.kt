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
 *
 * AGGIORNAMENTO lotto 986 (E111/T6-46, dichiarato nel manifesto 986;
 * precedente: PresunteUniche925Check aggiornata dal lotto 966): la
 * separazione per tipo ora e' il filtro recentUnifiedForTipo sulla
 * derivazione unica recentUnifiedRows, che sostituisce le due
 * funzioni a blocchi del 974 (rimosse). L'intento del check e le sue
 * asserzioni di separazione restano identici, spostati sulle nuove
 * funzioni; la guardia sorgente segue la nuova cablatura.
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
    val unified = recentUnifiedRows(pesi, activity)

    // Pesi: solo righe Pesi, nessuna attivita'.
    check(recentUnifiedForTipo(unified, ManualSessionType.PESI).map { it.pesi?.session?.id } == listOf("s1")) {
        "in Pesi le sedute Pesi restano" }
    check(recentUnifiedForTipo(unified, ManualSessionType.PESI).none { it.activity != null }) {
        "in Pesi il riepilogo Cardio/Camminata NON deve comparire (scheda n. 33)" }
    // Cardio: solo Cardio, niente Pesi ne' Camminata.
    check(recentUnifiedForTipo(unified, ManualSessionType.CARDIO).map { it.activity?.merged } == listOf(cardio)) {
        "in Cardio solo la riga Cardio" }
    // Camminata: solo Camminata.
    check(recentUnifiedForTipo(unified, ManualSessionType.CAMMINATA).map { it.activity?.merged } == listOf(walk)) {
        "in Camminata solo la riga Camminata" }
    // Liste vuote: nessun riepilogo inventato.
    check(recentUnifiedForTipo(emptyList(), ManualSessionType.CARDIO).isEmpty()) { "vuoto resta vuoto" }

    // Guardia sorgente: la sezione deriva dalla derivazione unica e
    // filtra le righe unificate per il tipo selezionato.
    val scr = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(scr.contains("recentUnifiedRows(state.recentCompleted, state.recentActivity)")) {
        "la sezione Ultime sedute non deriva da recentUnifiedRows" }
    check(scr.contains("recentUnifiedForTipo(")) {
        "la sezione Ultime sedute non filtra le righe unificate per tipo" }
    println("RiepiloghiPerTipo974Check OK: Ultime sedute separato per tipo (Pesi/Cardio/Camminata)")
}
