import it.evoluzione.evo4.ui.healthconnect.*

/**
 * Lotto 581 — audit A11 residuo, strato LOGICA di Storico
 * Health Connect: i testi di stato mostrati in schermata (piano,
 * storico per giorno, testo complessivo, ultimo aggiornamento)
 * e i motivi di rifiuto sono in linguaggio utente, senza le
 * formule interne «mai presunto / mai inventato / mai corretta»
 * e senza riferimenti a WorkManager. Conteggi, esiti e
 * completezza invariati.
 */
fun main() {
    val banned = listOf("mai presunto", "mai inventat", "mai corrett", "mai sincronizzato",
        "mai zero inventato", "mai importati", "WorkManager", "non calcolabile")
    val plan = buildHcSyncPlan()
    val hist = buildHcHistoryState(setOf("android.permission.health.READ_SLEEP"),
        listOf(HcSample(HcDataKind.SLEEP, "2026-12-20", 400.0),
            HcSample(HcDataKind.SLEEP, "2026-12-01", 390.0)), "2026-12-20")
    val bad = buildHcHistoryState(setOf("android.permission.health.READ_SLEEP"), emptyList(), "2026-02-30")
    val never = buildHcSyncStatusState(null)
    val done = buildHcSyncStatusState(HcLastSync("2026-12-20", 3))
    val texts = listOf(plan.statusText, hist.statusText, bad.statusText, never.statusText, done.statusText) +
        hist.days.map { it.statusText }
    texts.forEach { txt -> banned.forEach { b -> check(!txt.contains(b)) { "testo storico HC contiene ancora «$b»: $txt" } } }
    check(plan.statusText.contains("non e' ancora collegata")) { "limite attivazione automatica detto in chiaro" }
    check(never.statusText.contains("nessun aggiornamento registrato")) { "nessun aggiornamento detto in chiaro" }
    check(done.statusText.contains("ultimo aggiornamento il 2026-12-20")) { "ultimo aggiornamento detto in chiaro" }
    check(hist.days.first { it.records.isEmpty() }.statusText.contains("nessun dato Health Connect")) { "giorno senza dati detto in chiaro" }
    check(hist.importedRecords == 1 && hist.outsideWindowRecords == 1 && hist.daysWithoutData == 6) { "conteggi invariati dopo la pulizia testi" }
    val runBad = runHcDeclaredSync(setOf("android.permission.health.READ_SLEEP"), emptyList(), emptyList(), "2026-02-30", null)
    check(runBad.reason != null && !runBad.reason!!.contains("mai")) { "motivo rifiuto sync in linguaggio utente: ${runBad.reason}" }
    println("UserTexts581Check OK: testi di stato della logica Storico Health Connect in linguaggio utente, conteggi ed esiti invariati")
}
