import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.PresunteCardioSamplesInput
import it.evoluzione.evo4.ui.seduta.presunteCardioFromSamples
import kotlin.math.abs

/**
 * Lotto 853 (E78 residuo — composizione pura campioni BLE -> chiusura
 * Cardio, metodo chat 5 2026-12-28). Test scritto PRIMA del codice.
 * - seduta COMPLETED 08:20-09:20Z + campioni BLE a 150 bpm per tutta
 *   la finestra + peso + BMR: serie per-minuto costruita dalla
 *   finestra vera della seduta e risultato Keytel SALVATO (~930 kcal,
 *   riscontro metodo del lotto 830/852);
 * - nessun campione / finestra invalida / date non parsabili /
 *   seduta non completata / gia' salvato / peso o BMR mancanti:
 *   seduta invariata (mai kcal inventate);
 * - campioni fuori finestra ignorati: campioni solo fuori dalla
 *   seduta = invariata; meta' finestra coperta = copertura 50%.
 */
private fun cardioSession(
    status: SessionStatus,
    startedAt: String? = "2026-12-28T08:20:00Z",
    endedAt: String? = "2026-12-28T09:20:00Z",
    presunteKcal: Double? = null,
    presunteTesto: String? = null,
): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-853", planId = null, planDayPosition = null, planDayLabel = "Cardio",
        sessionDate = "2026-12-28",
        startedAt = startedAt,
        endedAt = endedAt,
        status = status, notes = null,
        exercises = emptyList(),
        presunteKcal = presunteKcal, presunteTesto = presunteTesto,
    )

fun main() {
    val w = 88.8; val age = 38; val bmr = 1759.0
    val input = PresunteCardioSamplesInput(w, age, true, bmr, null)
    val startSec = java.time.Instant.parse("2026-12-28T08:20:00Z").epochSecond
    // Un campione ogni 30 s a 150 bpm per i 60 minuti della seduta.
    val campioniPieni = (0 until 120).map { (startSec + it * 30L) to 150 }

    // COMPOSIZIONE COMPLETA: campioni -> serie -> Keytel salvato.
    val closed = presunteCardioFromSamples(cardioSession(SessionStatus.COMPLETED), campioniPieni, input)
    check(closed.presunteKcal != null && abs(closed.presunteKcal!! - 929.8) < 3.0) {
        "composizione kcal: ${closed.presunteKcal}"
    }
    check(closed.presunteTesto != null && closed.presunteTesto!!.contains("Keytel")) {
        "composizione testo: ${closed.presunteTesto}"
    }

    // NESSUN CAMPIONE: invariata.
    check(
        presunteCardioFromSamples(cardioSession(SessionStatus.COMPLETED), emptyList(), input)
            .presunteKcal == null,
    ) { "senza campioni invariata" }

    // CAMPIONI SOLO FUORI FINESTRA: ignorati, invariata.
    val fuori = (0 until 120).map { (startSec - 7200L + it * 30L) to 150 }
    check(
        presunteCardioFromSamples(cardioSession(SessionStatus.COMPLETED), fuori, input)
            .presunteKcal == null,
    ) { "campioni fuori finestra invariata" }

    // META' FINESTRA COPERTA (30 min su 60): copertura 50%, Keytel
    // con minuti stimati dichiarati nel testo (copertura parziale).
    val meta = (0 until 60).map { (startSec + it * 30L) to 150 }
    val metaClosed = presunteCardioFromSamples(cardioSession(SessionStatus.COMPLETED), meta, input)
    check(metaClosed.presunteKcal != null && metaClosed.presunteTesto!!.contains("copertura FC parziale")) {
        "meta finestra: ${metaClosed.presunteTesto}"
    }

    // FINESTRA INVALIDA / DATE ASSENTI O NON PARSABILI: invariata.
    check(
        presunteCardioFromSamples(
            cardioSession(SessionStatus.COMPLETED, "2026-12-28T09:20:00Z", "2026-12-28T08:20:00Z"),
            campioniPieni, input,
        ).presunteKcal == null,
    ) { "finestra invertita invariata" }
    check(
        presunteCardioFromSamples(
            cardioSession(SessionStatus.COMPLETED, null, null), campioniPieni, input,
        ).presunteKcal == null,
    ) { "date assenti invariata" }
    check(
        presunteCardioFromSamples(
            cardioSession(SessionStatus.COMPLETED, "non-una-data", "2026-12-28T09:20:00Z"),
            campioniPieni, input,
        ).presunteKcal == null,
    ) { "data non parsabile invariata" }

    // NON COMPLETATA / GIA' SALVATO: invariata (guardie 852 via delega).
    check(
        presunteCardioFromSamples(cardioSession(SessionStatus.ACTIVE), campioniPieni, input)
            .presunteKcal == null,
    ) { "attiva invariata" }
    val gia = presunteCardioFromSamples(
        cardioSession(SessionStatus.COMPLETED, presunteKcal = 111.0, presunteTesto = "salvato prima"),
        campioniPieni, input,
    )
    check(gia.presunteKcal == 111.0 && gia.presunteTesto == "salvato prima") { "gia salvato: $gia" }

    // PESO/BMR MANCANTI: invariata.
    check(
        presunteCardioFromSamples(
            cardioSession(SessionStatus.COMPLETED), campioniPieni,
            PresunteCardioSamplesInput(null, age, true, bmr, null),
        ).presunteKcal == null,
    ) { "senza peso invariata" }
    check(
        presunteCardioFromSamples(
            cardioSession(SessionStatus.COMPLETED), campioniPieni,
            PresunteCardioSamplesInput(w, age, true, null, null),
        ).presunteKcal == null,
    ) { "senza BMR invariata" }

    println("SedutaPresunteCardioSamplesE78Check OK")
}
