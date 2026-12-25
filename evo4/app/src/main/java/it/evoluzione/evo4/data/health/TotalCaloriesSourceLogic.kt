package it.evoluzione.evo4.data.health

import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Preferenza di fonte per le kcal totali del giorno (lotto 602, richiesta
 * di Nicola 2026-12-25 08:58: «lo stesso sistema di 2.0»).
 *
 * In EVO 2.0 le «Kcal totali» erano il totale Fitbit del giorno letto da
 * Health Connect sul telefono (TotalCaloriesBurnedRecord, source
 * «health_connect») e archiviato cosi' com'era. Lo store locale tiene UN
 * record per (codice, data): la preferenza si applica quindi in scrittura —
 * un valore server di `total_calories_kcal` NON sovrascrive un record
 * Health Connect gia' presente per quel giorno; l'archivio server resta
 * la riserva per i giorni senza lettura Health Connect. Il percorso
 * Health Connect non e' filtrato: il suo valore sostituisce quello server.
 * Ogni altro codice e' intoccato: la regola vale SOLO per questo codice.
 */
object TotalCaloriesSourceLogic {
    const val CODE: String = "total_calories_kcal"
    const val PREFERRED_SOURCE: String = HealthConnectMapping.SOURCE

    /** True se [record] e' il totale kcal del giorno dalla fonte preferita. */
    fun isPreferred(record: DailyValueRecord): Boolean =
        record.parameterCode == CODE && record.source == PREFERRED_SOURCE && record.valueNumeric != null

    /**
     * Filtra un lotto in arrivo dal SERVER: scarta i `total_calories_kcal`
     * delle date per cui [existing] (record locali di quelle date) contiene
     * gia' il valore Health Connect. Tutto il resto passa invariato, in
     * ordine. [existing] vuoto o senza totale HC = lotto invariato.
     */
    fun filterServerIncoming(
        existing: List<DailyValueRecord>,
        incoming: List<DailyValueRecord>,
    ): List<DailyValueRecord> {
        val preferredDates = existing.filter { isPreferred(it) }.map { it.recordDate }.toSet()
        if (preferredDates.isEmpty()) return incoming
        return incoming.filter { rec ->
            !(rec.parameterCode == CODE && rec.recordDate in preferredDates)
        }
    }
}
