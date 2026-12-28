import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.PresunteCardioInput
import it.evoluzione.evo4.ui.seduta.presunteCardioAtClosure
import kotlin.math.abs

/**
 * Lotto 852 (E78 residuo — presunte CARDIO alla chiusura, metodo
 * chat 5 2026-12-28). Test scritto PRIMA del codice.
 * - seduta COMPLETED + serie FC per-minuto (lotto 851) + peso + BMR:
 *   risultato Keytel calcolato e SALVATO sulla seduta;
 * - serie vuota / seduta non completata / risultato già salvato /
 *   peso o BMR mancanti: seduta invariata (mai kcal inventate);
 * - copertura FC <50% senza stima Fitbit: invariata; con la stima:
 *   ripiego dichiarato «stima Fitbit» salvato;
 * - riscontro metodo invariato: FC 150 x 60 min, 88,8 kg, 38 anni,
 *   BMR 1.759 → ~930 kcal Keytel.
 */
private fun cardioSession(
    status: SessionStatus,
    presunteKcal: Double? = null,
    presunteTesto: String? = null,
): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-852", planId = null, planDayPosition = null, planDayLabel = "Cardio",
        sessionDate = "2026-12-28",
        startedAt = "2026-12-28T08:20:00Z",
        endedAt = "2026-12-28T09:20:00Z",
        status = status, notes = null,
        exercises = emptyList(),
        presunteKcal = presunteKcal, presunteTesto = presunteTesto,
    )

fun main() {
    val w = 88.8; val age = 38; val bmr = 1759.0
    val seriePiena = List(60) { 150.0 }

    // CHIUSURA CARDIO: risultato Keytel salvato sulla seduta.
    val closed = presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(seriePiena,  w, age, true, bmr, null),
    )
    check(closed.presunteKcal != null && abs(closed.presunteKcal!! - 929.8) < 3.0) {
        "chiusura cardio kcal: ${closed.presunteKcal}"
    }
    check(closed.presunteTesto != null && closed.presunteTesto!!.contains("presunte ±30%")) {
        "chiusura cardio testo: ${closed.presunteTesto}"
    }
    check(closed.presunteTesto!!.contains("Keytel")) { "metodo dichiarato: ${closed.presunteTesto}" }

    // SERIE VUOTA (seduta senza canale FC, es. Pesi): invariata.
    val noSerie = presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(emptyList(),  w, age, true, bmr, null),
    )
    check(noSerie.presunteKcal == null && noSerie.presunteTesto == null) { "serie vuota: $noSerie" }

    // NON COMPLETATA: invariata.
    val aperta = presunteCardioAtClosure(
        cardioSession(SessionStatus.ACTIVE), PresunteCardioInput(seriePiena,  w, age, true, bmr, null),
    )
    check(aperta.presunteKcal == null) { "attiva invariata: $aperta" }

    // GIA' SALVATO: non si ricalcola (risultato congelato, come 845).
    val gia = presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED, 111.0, "salvato prima"),
        PresunteCardioInput(seriePiena, w, age, true, bmr, null),
    )
    check(gia.presunteKcal == 111.0 && gia.presunteTesto == "salvato prima") { "gia salvato: $gia" }

    // PESO/BMR MANCANTI: invariata.
    check(
        presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(seriePiena,  null, age, true, bmr, null),
        ).presunteKcal == null,
    ) { "senza peso invariata" }
    check(
        presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(seriePiena,  w, age, true, null, null),
        ).presunteKcal == null,
    ) { "senza BMR invariata" }

    // COPERTURA <50%: senza stima Fitbit invariata; con stima 357 il
    // ripiego dichiarato viene salvato.
    val serieScarsa = List(60) { if (it < 10) 150.0 else null }
    check(
        presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(serieScarsa,  w, age, true, bmr, null),
        ).presunteKcal == null,
    ) { "copertura scarsa senza ripiego invariata" }
    val ripiego = presunteCardioAtClosure(
        cardioSession(SessionStatus.COMPLETED), PresunteCardioInput(serieScarsa,  w, age, true, bmr, 357.0),
    )
    check(ripiego.presunteKcal == 357.0 && ripiego.presunteTesto!!.contains("stima Fitbit")) {
        "ripiego Fitbit salvato: $ripiego"
    }

    println("SedutaPresunteCardioE78Check OK")
}
