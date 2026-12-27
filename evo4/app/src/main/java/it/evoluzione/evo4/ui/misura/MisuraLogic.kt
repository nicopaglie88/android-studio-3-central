package it.evoluzione.evo4.ui.misura

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Logica pura di «Misura / Acqua» (foglio rapido «+», SPEC-HOME §2.8) —
 * nessuna dipendenza Compose/Android, verificabile su host. Regole:
 * - il peso si scrive come daily value reale con il codice backend invariato
 *   `weight_kg` (unit "kg", source "app"): chiave naturale (code, date),
 *   quindi una seconda pesata lo stesso giorno SOSTITUISCE la prima,
 *   mai un duplicato (stessa semantica idempotente di SyncEngine/Room);
 * - l'acqua si scrive come `water_liters` (unit "L", source "app"):
 *   l'inserimento e' un'AGGIUNTA in millilitri al totale gia' registrato
 *   oggi; senza un totale precedente, il totale di oggi e' la sola
 *   aggiunta (non si inventa acqua bevuta prima);
 * - validazioni: peso 30,0–300,0 kg (virgola IT ammessa); aggiunta acqua
 *   50–3.000 ml interi. Input fuori range/non numerico = rifiutato,
 *   nessuna scrittura;
 * - la NOTA libera resta onestamente non disponibile: nel backend non
 *   esiste un contenitore per note giornaliere autonome (daily_values
 *   ha solo valori; le note esistono solo sui pasti) — mai salvata in
 *   un posto sbagliato o finta.
 */
const val WEIGHT_CODE: String = "weight_kg"
const val WATER_CODE: String = "water_liters"
const val MEASURE_SOURCE: String = "app"
const val NOTE_UNAVAILABLE_TEXT: String =
    "Nota libera non ancora disponibile: nessun contenitore note nel backend"

data class MisuraState(
    val dateIso: String,
    val weightKg: Double?,
    val waterLiters: Double?,
    // Lotto 789 (E61, quadro C.11): ultima pesata PRIMA di oggi, se nota:
    // e' il valore che la Dashboard mostra come ripiego — va DICHIARATO
    // anche qui, altrimenti «nessuna pesata oggi» contraddice la Dashboard.
    val lastWeightKg: Double? = null,
    val lastWeightDateIso: String? = null,
) {
    val weightLabel: String get() = when {
        weightKg != null -> "${fmtDecIT(weightKg)} kg registrati oggi"
        lastWeightKg != null -> "Nessuna pesata oggi — ultima pesata " +
            "${fmtDecIT(lastWeightKg)} kg del ${italianDateLabel(lastWeightDateIso)}"
        else -> "Nessuna pesata registrata oggi"
    }
    val waterLabel: String get() = waterLiters?.let { "${fmtDecIT(it, 2)} L registrati oggi" }
        ?: "Nessuna acqua registrata oggi"
}

/** Data ISO -> «25 dic 2026»; input non valido = la stringa grezza (mai crash). */
fun italianDateLabel(iso: String?): String = iso?.let {
    runCatching {
        java.time.LocalDate.parse(it).format(
            java.time.format.DateTimeFormatter.ofPattern("d MMM uuuu", java.util.Locale.ITALIAN))
    }.getOrNull() ?: it
} ?: "—"

fun buildMisuraState(snapshot: DaySnapshot, lastWeight: Pair<String, Double>? = null): MisuraState = MisuraState(
    dateIso = snapshot.recordDate,
    weightKg = snapshot.value(WEIGHT_CODE),
    waterLiters = snapshot.value(WATER_CODE),
    lastWeightKg = lastWeight?.second,
    lastWeightDateIso = lastWeight?.first,
)

/**
 * Bozza LOCALE dei campi testo di Misura/Acqua (lotto 556 — propagazione
 * della regola del lotto 554, guasto provato sul campo il 2026-12-25
 * sulla build 852 in Impostazioni): i campi erano legati con
 * `remember(state.weightKg)` / `remember(state.waterLiters)`, cosi' una
 * ripubblicazione dello stato (es. il salvataggio dell'acqua ricarica lo
 * snapshot e cambia waterLiters) REINIZIALIZZAVA anche il campo peso e
 * cancellava il testo non salvato. Regola: la bozza nasce UNA volta
 * (campi vuoti, come da disegno della schermata: si scrive il nuovo
 * valore, non si modifica il salvato), vive in locale mentre Nicola
 * scrive e viene applicata SOLO dai pulsanti di salvataggio; una
 * ripubblicazione dello stato salvato non la sovrascrive MAI.
 */
data class MisuraFieldDrafts(
    val weight: String = "",
    val waterMl: String = "",
)

/** Bozza iniziale: campi vuoti (la schermata chiede il NUOVO valore). */
fun draftsFromMisuraState(state: MisuraState): MisuraFieldDrafts = MisuraFieldDrafts()

/**
 * Stato salvato ripubblicato mentre l'utente scrive: la bozza in corso
 * VINCE sempre, invariata. Solo un salvataggio esplicito la applica.
 */
fun misuraDraftsAfterSavedState(draft: MisuraFieldDrafts, saved: MisuraState): MisuraFieldDrafts = draft

private fun parseDecimalIT(text: String): Double? {
    val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return if (v.isNaN() || v.isInfinite()) null else v
}

/** Record peso da scrivere, o null se l'input non e' un peso valido (30–300 kg). */
fun weightRecord(dateIso: String, input: String): DailyValueRecord? {
    if (dateIso.isBlank()) return null
    val kg = parseDecimalIT(input) ?: return null
    if (kg < 30.0 || kg > 300.0) return null
    return DailyValueRecord(WEIGHT_CODE, dateIso, kg, "kg", MEASURE_SOURCE)
}

/**
 * Record acqua da scrivere: totale di oggi = esistente + aggiunta.
 * Null se l'aggiunta non e' un intero 50–3.000 ml.
 */
fun waterRecord(dateIso: String, existingLiters: Double?, inputMl: String): DailyValueRecord? {
    if (dateIso.isBlank()) return null
    val ml = inputMl.trim().toIntOrNull() ?: return null
    if (ml < 50 || ml > 3000) return null
    val total = (existingLiters ?: 0.0) + ml / 1000.0
    return DailyValueRecord(WATER_CODE, dateIso, total, "L", MEASURE_SOURCE)
}
