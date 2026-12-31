import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.sessioni.*

/**
 * Test di regressione E111/T6-46 (lotto 986, metodo N — scritto PRIMA
 * della correzione): «Ultime sedute» rendeva due liste indipendenti in
 * blocco (Pesi Room take 5, poi attivita' registro take 5), senza ordine
 * di recenza comune ne' tetto complessivo: sulla 1170 la sezione mostrava
 * 6 righe (1 Pesi 28/12 + 5 attivita') e NON la Pesi del 29/12, presente
 * nei dati (riprova chat 6, report 20261230-0251). Regola: derivazione
 * unica recentUnifiedRows — fusione, ordine per istante di fine reale
 * decrescente, UN tetto complessivo (6); la separazione per tipo
 * (scheda n. 33) resta come filtro recentUnifiedForTipo.
 */
fun pesiRow986(id: String, date: String, started: String?, ended: String?) = SessionRow(
    WorkoutSessionRecord(id = id, planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
        sessionDate = date, startedAt = started, endedAt = ended,
        status = SessionStatus.COMPLETED, notes = null),
    "Giorno A", "10/10 serie", null)

fun merged986(type: ManualSessionType, start: Long, end: Long) = MergedSession(
    type = type, startSec = start, endSec = end, sources = setOf("MANUALE"),
    verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
    effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // Caso reale del rilievo (orari Europe/Rome): Pesi 28/12 e Pesi
    // 29/12 (fine 18:00) + 5 attivita' 29-30/12.
    val pesiA = pesiRow986("pesi-2812", "2026-12-28", "2026-12-28T09:00:00Z", "2026-12-28T10:00:00Z")
    val pesiB = pesiRow986("pesi-2912", "2026-12-29", "2026-12-29T16:00:00Z", "2026-12-29T17:00:00Z")
    val acts = recentActivityRows(listOf(
        merged986(ManualSessionType.CARDIO, 1798527600, 1798530000),    // 29/12 08:00-08:40
        merged986(ManualSessionType.CAMMINATA, 1798570800, 1798573500), // 29/12 20:00-20:45
        merged986(ManualSessionType.CARDIO, 1798610400, 1798613400),    // 30/12 07:00-07:50
        merged986(ManualSessionType.CARDIO, 1798617600, 1798619400),    // 30/12 09:00-09:30
        merged986(ManualSessionType.CAMMINATA, 1798621200, 1798623600), // 30/12 10:00-10:40
    ))
    ck(acts.size == 5, "pool attivita' del caso reale: 5 righe, trovate ${acts.size}")

    val unified = recentUnifiedRows(listOf(pesiA, pesiB), acts)
    // 1) Tetto unico: 2 + 5 = 7 candidate, sezione = 6 righe (non 5+5).
    ck(unified.size == 6, "tetto unico 6: attese 6 righe, trovate ${unified.size}")
    // 2) La Pesi 29/12 C'E', intercalata per recenza tra le attivita'
    //    (posizione 5 su 6): e' il cuore della fuga T6-46.
    val ids = unified.map { it.pesi?.session?.id ?: "act-${it.activity!!.merged.endSec}" }
    ck(ids == listOf("act-1798623600", "act-1798619400", "act-1798613400", "act-1798573500", "pesi-2912", "act-1798530000"),
        "ordine unificato per istante di fine, Pesi 29/12 intercalata: $ids")
    // 3) Ordine strettamente decrescente per istante di fine.
    ck(unified.zipWithNext().all { (a, b) -> a.endSec > b.endSec }, "ordine decrescente per endSec")
    // 4) Ogni riga ha esattamente una sorgente valorizzata.
    ck(unified.all { (it.pesi == null) != (it.activity == null) }, "una sola sorgente per riga")

    // 5) Separazione per tipo (scheda n. 33) sulla derivazione unica.
    ck(recentUnifiedForTipo(unified, ManualSessionType.PESI).map { it.pesi?.session?.id } == listOf("pesi-2912"),
        "in Pesi solo la riga Pesi della derivazione unica")
    ck(recentUnifiedForTipo(unified, ManualSessionType.CARDIO).size == 3, "in Cardio solo le 3 Cardio")
    ck(recentUnifiedForTipo(unified, ManualSessionType.CAMMINATA).size == 2, "in Camminata solo le 2 Camminata")
    ck(unified.all { recentUnifiedForTipo(listOf(it), it.type).size == 1 }, "tipo coerente per riga")

    // 6) Istante Pesi: endedAt vince; ripiego startedAt; ripiego data
    //    a fine giornata Rome (dopo la Camminata 29/12 20:45, prima del 30/12).
    ck(pesiEndEpochSec(pesiB.session) == 1798563600L, "endedAt -> epoch: ${pesiEndEpochSec(pesiB.session)}")
    val soloStart = pesiRow986("x", "2026-12-29", "2026-12-29T16:00:00Z", null)
    ck(pesiEndEpochSec(soloStart.session) == 1798560000L, "ripiego startedAt")
    val soloData = pesiRow986("y", "2026-12-29", null, null)
    ck(pesiEndEpochSec(soloData.session) in 1798573501..1798606799, "ripiego data = fine giornata Rome: ${pesiEndEpochSec(soloData.session)}")

    // 7) Vuoto resta vuoto; tetto personalizzato rispettato.
    ck(recentUnifiedRows(emptyList(), emptyList()).isEmpty(), "vuoto resta vuoto")
    ck(recentUnifiedRows(listOf(pesiA, pesiB), acts, limit = 3).size == 3, "tetto esplicito rispettato")

    println("UltimeSeduteUnificate986Check OK: derivazione unica, ordine per istante di fine, tetto 6, Pesi 29/12 presente")
}
