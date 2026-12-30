package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutSessionRecord

/**
 * Lotto 980 (scheda n. 8 punto C + scheda n. 37): derivazioni pure dei
 * campi strutturati dei risultati E78 per il payload di sync verso
 * workout_sessions. Oggetto separato da WorkoutSyncLogic per la soglia
 * detekt sulle dichiarazioni (metodo lotti 970/975).
 *
 * In app sono salvati come campi SOLO presunteKcal/presunteTesto
 * (lotti 845/851-859): metodo e TRIMP sono dichiarati nel testo salvato
 * in forme stabili e qui vengono estratti; volume e densita' derivano
 * dai set salvati e dalla durata vera. La copertura FC numerica NON e'
 * nel testo (solo il flag «copertura FC parziale»): resta NULL onesto
 * lato sync, mai un numero inventato.
 */
object SessionResultsSyncLogic {

    /**
     * Metodo E78 dal testo presunte: «Calorie presunte (MET · …» -> MET;
     * «Calorie presunte (Keytel): …» -> Keytel; «… stima Fitbit …» ->
     * Fitbit. Testo assente o non riconosciuto = null onesto.
     */
    fun presunteMetodoFromTesto(testo: String?): String? {
        val t = testo ?: return null
        return when {
            t.startsWith("Calorie presunte (MET") -> "MET"
            t.startsWith("Calorie presunte (Keytel)") -> "Keytel"
            t.contains("stima Fitbit") -> "Fitbit"
            else -> null
        }
    }

    /** TRIMP dal testo presunte Cardio («· Sforzo TRIMP: N AU», lotto 857); assente = null. */
    fun trimpAuFromTesto(testo: String?): Double? {
        val t = testo ?: return null
        val match = Regex("""Sforzo TRIMP: (\d+(?:[.,]\d+)?) AU""").find(t) ?: return null
        return match.groupValues[1].replace(',', '.').toDoubleOrNull()
    }

    /** Durata vera in minuti da startedAt/endedAt ISO instant; null se non derivabile. */
    fun sessionDurationMinutesSync(session: WorkoutSessionRecord): Double? {
        val start = session.startedAt ?: return null
        val end = session.endedAt ?: return null
        val seconds = runCatching {
            java.time.Instant.parse(end).epochSecond - java.time.Instant.parse(start).epochSecond
        }.getOrNull() ?: return null
        if (seconds <= 0) return null
        return seconds / 60.0
    }

    /** Densita' Pesi (kg/min): volume/durata vera; null se volume o durata mancano. */
    fun densitaKgMin(session: WorkoutSessionRecord): Double? {
        val volume = session.totalVolumeKg
        if (volume <= 0.0) return null
        val duration = sessionDurationMinutesSync(session) ?: return null
        return volume / duration
    }
}
