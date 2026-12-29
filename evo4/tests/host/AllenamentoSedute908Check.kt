import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.sessioni.*
import it.evoluzione.evo4.data.model.*

/** Lotto 908 (E93, scheda n. 15): le sedute Cardio/Camminata del canale
 *  sessioni entrano in «Ultime sedute» come righe distinte; la
 *  derivazione Pesi (Room) resta invariata; niente doppioni PESI. */
fun merged(type: ManualSessionType, start: Long, end: Long) = MergedSession(
    type = type, startSec = start, endSec = end, sources = setOf("MANUALE"),
    verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
    effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun main() {
    // 2026-12-29 07:20–08:31 Europe/Rome (CET, UTC+1) = 06:20–07:31 UTC.
    val cardio = merged(ManualSessionType.CARDIO, 1798525200, 1798529460)
    val walk = merged(ManualSessionType.CAMMINATA, 1798436000, 1798437800)
    val pesiMerged = merged(ManualSessionType.PESI, 1798535000, 1798538600)
    val rows = recentActivityRows(listOf(walk, cardio, pesiMerged))
    check(rows.size == 2) { "solo Cardio/Camminata, PESI del registro escluso: ${rows.size}" }
    check(rows[0].title == "Cardio" && rows[1].title == "Camminata") { "ordine per inizio decrescente: ${rows.map { it.title }}" }
    check(rows[0].detailText == "71′ · 07:20–08:31") { "durata e orari Rome: ${rows[0].detailText}" }
    check(rows[0].dateText == "2026-12-29") { "data Rome: ${rows[0].dateText}" }
    check(rows[0].merged === cardio) { "la riga porta la MergedSession vera (tap -> sua analisi)" }
    // Limite: al massimo 5 righe, le piu' recenti.
    val many = (1..7).map { merged(ManualSessionType.CARDIO, 1798436000L + it * 10000, 1798436000L + it * 10000 + 1800) }
    check(recentActivityRows(many).size == 5 && recentActivityRows(many).first().merged.startSec == many.last().startSec) {
        "limite 5 con le piu' recenti" }
    check(recentActivityRows(emptyList()).isEmpty()) { "registro vuoto = nessuna riga inventata" }
    // buildAllenamento: lista mista — Pesi invariati, attivita' a fianco.
    val plan = WorkoutPlanRecord("p1", "Scheda A", null, true, "2026-12-01T00:00:00Z", "2026-12-01T00:00:00Z", emptyList())
    val pesiSession = WorkoutSessionRecord(
        id = "s1", planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
        sessionDate = "2026-12-28", startedAt = "2026-12-28T07:00:00Z",
        endedAt = "2026-12-28T08:00:00Z", status = SessionStatus.COMPLETED, notes = null)
    val st = buildAllenamento(AllenamentoInput(listOf(plan), listOf(pesiSession), "2026-12-29",
        closedMerged = listOf(walk, cardio, pesiMerged)))
    check(st.recentCompleted.size == 1 && st.recentCompleted[0].session.id == "s1") { "derivazione Pesi invariata" }
    check(st.recentActivity.size == 2 && st.recentActivity[0].title == "Cardio") { "attivita' nel modello: ${st.recentActivity.map { it.title }}" }
    // Stato vuoto onesto: con SOLA attivita' non dichiara il vuoto; senza nulla lo dichiara.
    val onlyActivity = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-29", closedMerged = listOf(cardio)))
    check(onlyActivity.emptyText == null && onlyActivity.recentActivity.size == 1) { "vuoto non dichiarato con attivita' presenti" }
    val nothing = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-29"))
    check(nothing.emptyText != null && nothing.recentActivity.isEmpty()) { "vuoto onesto senza dati" }
    println("AllenamentoSedute908Check OK: Cardio/Camminata in Ultime sedute, Pesi invariati, niente doppioni")
}
