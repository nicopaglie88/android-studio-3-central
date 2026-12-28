import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.dashboardDaySessionRows

/**
 * Lotto 847 (E78 residuo — PRESENZA sedute in Dashboard). Test scritto
 * PRIMA del codice. Decisione anti-doppio-conteggio (manifesto
 * 847-848): righe di DETTAGLIO in ATTIVITA', mai nel Bilancio/motore.
 * - solo sedute COMPLETED del giorno in vista;
 * - riga conteggio+durata totale (durata da startedAt/endedAt);
 * - riga presunte SOLO dalla somma delle presunte SALVATE (lotto 845),
 *   etichettata «presunte» e «solo dettaglio»;
 * - giorno senza sedute concluse: nessuna riga (mai numeri inventati).
 */
private fun session(
    id: String, date: String, status: SessionStatus,
    start: String?, end: String?, presunte: Double? = null,
): WorkoutSessionRecord = WorkoutSessionRecord(
    id = id, planId = null, planDayPosition = null, planDayLabel = "Gambe",
    sessionDate = date, startedAt = start, endedAt = end,
    status = status, notes = null, presunteKcal = presunte,
)

fun main() {
    val day = "2026-12-28"
    val pesi = session("a", day, SessionStatus.COMPLETED,
        "2026-12-28T07:00:00Z", "2026-12-28T08:01:00Z", presunte = 332.0)
    val cardio = session("b", day, SessionStatus.COMPLETED,
        "2026-12-28T08:20:00Z", "2026-12-28T09:10:00Z")
    val attiva = session("c", day, SessionStatus.ACTIVE,
        "2026-12-28T10:00:00Z", null, presunte = 999.0)
    val ieri = session("d", "2026-12-27", SessionStatus.COMPLETED,
        "2026-12-27T07:00:00Z", "2026-12-27T08:00:00Z", presunte = 500.0)

    val rows = dashboardDaySessionRows(listOf(pesi, cardio, attiva, ieri), day)
    check(rows.size == 2) { "due righe attese (conteggio + presunte): $rows" }
    check(rows[0].label == "Sedute concluse") { "etichetta conteggio: ${rows[0]}" }
    check(rows[0].valueText.contains("2")) { "conteggio 2: ${rows[0].valueText}" }
    check(rows[0].valueText.contains("1h51")) { "durata totale 111 min: ${rows[0].valueText}" }
    check(rows[1].label.contains("presunte")) { "etichetta presunte: ${rows[1]}" }
    check(rows[1].valueText.contains("332")) { "solo le presunte salvate del giorno: ${rows[1].valueText}" }
    check(rows[1].valueText.contains("solo dettaglio")) { "anti-doppio-conteggio dichiarato: ${rows[1].valueText}" }

    // Giorno senza sedute concluse: nessuna riga.
    check(dashboardDaySessionRows(listOf(attiva, ieri), day).isEmpty()) { "nessuna riga senza concluse" }
    check(dashboardDaySessionRows(emptyList(), day).isEmpty()) { "nessuna riga a lista vuota" }

    // Seduta conclusa SENZA presunte salvate: solo la riga conteggio.
    val solo = dashboardDaySessionRows(listOf(cardio), day)
    check(solo.size == 1 && solo[0].label == "Sedute concluse") { "solo conteggio senza presunte: $solo" }

    println("DashboardSeduteE78Check OK")
}
