import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.sessioni.ManualSessionType

/** K3/K4 (pacchetto K): logica pura del selettore tipo e della scheda del tipo. */
fun main() {
    // Modi di avvio: non fatto = primario; fatto = secondario; seduta aperta = bloccato.
    check(tipoStartMode(doneToday = false, anyActive = false) == TipoCardMode.PRIMARIO) { "non fatto deve essere primario" }
    check(tipoStartMode(doneToday = true, anyActive = false) == TipoCardMode.SECONDARIO) { "fatto oggi deve essere secondario" }
    check(tipoStartMode(doneToday = false, anyActive = true) == TipoCardMode.BLOCCATO) { "seduta aperta deve bloccare" }
    check(tipoStartMode(doneToday = true, anyActive = true) == TipoCardMode.BLOCCATO) { "blocco vince sul fatto" }
    // Durata da istanti ISO; assenti/invalidi = null onesto.
    check(sessionDurationMinutes("2026-12-28T07:00:00Z", "2026-12-28T08:01:00Z") == 61) { "durata 61: ${sessionDurationMinutes("2026-12-28T07:00:00Z", "2026-12-28T08:01:00Z")}" }
    check(sessionDurationMinutes(null, "2026-12-28T08:01:00Z") == null) { "senza inizio niente durata" }
    check(sessionDurationMinutes("ieri", "oggi") == null) { "istanti invalidi = null" }
    // Fatto-oggi Pesi: solo COMPLETED di oggi, la piu' recente.
    fun rec(id: String, date: String, status: SessionStatus) = WorkoutSessionRecord(
        id = id, planId = null, planDayPosition = null, planDayLabel = "Lunedì - gambe a",
        sessionDate = date, startedAt = "2026-12-28T07:00:00Z", endedAt = "2026-12-28T08:01:00Z",
        status = status, notes = null)
    val st = buildAllenamento(AllenamentoInput(emptyList(), listOf(
        rec("old", "2026-12-27", SessionStatus.COMPLETED),
        rec("today", "2026-12-28", SessionStatus.COMPLETED)), "2026-12-28"))
    check(todayCompletedPesi(st, "2026-12-28")?.session?.id == "today") { "fatto oggi deve essere la seduta di oggi" }
    check(todayCompletedPesi(st, "2026-12-29") == null) { "domani niente fatto-oggi" }
    // Righe della scheda fatto-oggi: esercizi/serie, volume, durata, presunte se presenti.
    val rows = pesiDoneRows(todayCompletedPesi(st, "2026-12-28")!!)
    check(rows.any { it.contains("serie") }) { "riga serie: $rows" }
    check(rows.any { it.contains("Durata") && it.contains("61") }) { "riga durata: $rows" }
    // Ultima riga del tipo dalle righe SessionsView (manuali+auto fuse).
    val viewRows = listOf("PESI 07:00–08:01 (61 min) · x", "CARDIO 08:20–09:10 (50 min) · y", "CAMMINATA 10:00–10:30 (30 min) · z")
    check(lastManualRowFor(viewRows, ManualSessionType.CARDIO)?.startsWith("CARDIO") == true) { "ultima cardio" }
    check(lastManualRowFor(viewRows, ManualSessionType.PESI)?.startsWith("PESI") == true) { "ultima pesi" }
    check(lastManualRowFor(emptyList(), ManualSessionType.CARDIO) == null) { "nessuna riga = null onesto" }
    println("AllenamentoK871Check OK: modi avvio, durata, fatto-oggi, ultima riga per tipo")
}
