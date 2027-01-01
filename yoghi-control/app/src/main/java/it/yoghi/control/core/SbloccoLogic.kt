package it.yoghi.control.core

import org.json.JSONObject

// Control 2.0 Tappa 2 · Logica PURA dello sblocco sviluppatore via ponte
// (contratto chat 98, DISEGNO-SBLOCCO-SVILUPPATORE-PONTE.md). L'app
// registra la richiesta e interroga lo stato; la concessione nasce solo
// dal canale operatore. La lettura che restituisce GRANTED la consuma:
// l'app interroga solo quando e pronta ad aprire la sezione.
object SbloccoLogic {

    enum class StatoConcessione { PENDING, GRANTED, EXPIRED, UNKNOWN, ILLEGGIBILE }

    data class Lettura(val stato: StatoConcessione, val scadeTraSecondi: Long?)

    fun leggiStato(json: String?): Lettura {
        if (json.isNullOrBlank()) return Lettura(StatoConcessione.ILLEGGIBILE, null)
        return runCatching {
            val o = JSONObject(json)
            val stato = when (o.optString("state").trim().uppercase()) {
                "PENDING" -> StatoConcessione.PENDING
                "GRANTED" -> StatoConcessione.GRANTED
                "EXPIRED" -> StatoConcessione.EXPIRED
                "UNKNOWN" -> StatoConcessione.UNKNOWN
                else -> StatoConcessione.ILLEGGIBILE
            }
            Lettura(stato, if (o.has("expires_in_s")) o.optLong("expires_in_s") else null)
        }.getOrDefault(Lettura(StatoConcessione.ILLEGGIBILE, null))
    }

    /** Riga di registro sblocchi (classe procedura: istante, metodo, esito). */
    fun rigaRegistro(epochMs: Long, metodo: String, esito: String): String =
        "$epochMs|$metodo|$esito"
}
