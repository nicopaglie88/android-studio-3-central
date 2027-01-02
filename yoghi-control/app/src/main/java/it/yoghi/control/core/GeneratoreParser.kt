package it.yoghi.control.core

import org.json.JSONObject

// L-ESTERNO · Parser della sezione `generatore` di GET /presidi
// (supervisione del generatore di pacchetti, sede 95; tabella
// evoluzione.stato_generatore pubblicata dal canale, contratto
// 2027-01-01). Sezione assente -> null: la scheda rende la forma
// «dati non ancora disponibili», mai numeri inventati (S2).

object GeneratoreParser {

    fun parse(json: String): GeneratoreStato? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (!root.has("generatore") || root.isNull("generatore")) return null
        val v = root.optJSONObject("generatore") ?: return null
        val stato = v.optString("stato").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
        return GeneratoreStato(
            stato = stato,
            attivo = if (v.has("attivo") && !v.isNull("attivo")) v.optBoolean("attivo") else stato == "attivo",
            pacchettiEmessi = v.optInt("pacchetti_emessi", 0),
            ritorniAccettati = v.optInt("ritorni_accettati", 0),
            ritorniRespinti = v.optInt("ritorni_respinti", 0),
            risparmioMisurato = v.optString("risparmio_misurato").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
            dettaglio = v.optString("dettaglio").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
            aggiornatoAtEpochMs = SediParser.parseIso(v.optString("aggiornato_at")),
        )
    }
}
