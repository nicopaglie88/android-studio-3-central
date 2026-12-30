package it.yoghi.control.core

import org.json.JSONObject

// L4 (prep. in L1/L2) · Parser di GET /presidi (SPECIFICHE-v1.md §3).
// Forma vera riscontrata lato chat 2 (giro 2026-12-30 09:27–09:33):
//   payload.canali.remote_guardia = { stato, fascia, ultimo_contatto_at,
//     eta_secondi, phone_socket, relay_http, relay_errore }
// dove stato == "fonte_non_raggiungibile" è il QUARTO stato obbligatorio,
// distinto da "telefono muto" (età >60 min). Parsing difensivo: una voce
// malformata viene scartata, mai fatta esplodere l'intera sezione; la fascia
// della Guardia viene comunque riverificata con CoreLogic.fasciaGuardiaRemote,
// mai fidata ciecamente dal payload.

object PresidiParser {

    fun parse(json: String, lettoAtEpochMs: Long): List<Presidio>? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val out = mutableListOf<Presidio>()

        // Voci di registro, se il Worker le espone come array "presidi".
        root.optJSONArray("presidi")?.let { arr ->
            for (i in 0 until arr.length()) {
                val v = arr.optJSONObject(i) ?: continue
                val chiave = v.optString("chiave").takeIf { it.isNotBlank() } ?: continue
                out += Presidio(
                    chiave = chiave,
                    titolo = v.optString("titolo").ifBlank { chiave },
                    dettaglio = v.optString("dettaglio"),
                    fascia = parseFascia(v.optString("fascia")),
                    scadenzaAtEpochMs = v.optLong("scadenza_at_epoch_ms")
                        .takeIf { v.has("scadenza_at_epoch_ms") },
                    etaFonteSecondi = v.optLong("eta_secondi")
                        .takeIf { v.has("eta_secondi") },
                    fonteNonRaggiungibile = v.optString("stato") == "fonte_non_raggiungibile",
                    lettoAtEpochMs = lettoAtEpochMs,
                )
            }
        }

        // Guardia Remote: voce viva dai canali, con quarto stato esplicito.
        root.optJSONObject("canali")?.optJSONObject("remote_guardia")?.let { g ->
            val fonteGiù = g.optString("stato") == "fonte_non_raggiungibile"
            val eta = g.optLong("eta_secondi").takeIf { g.has("eta_secondi") && !g.isNull("eta_secondi") }
            out += Presidio(
                chiave = "remote_guardia",
                titolo = "Guardia Remote",
                dettaglio = when {
                    fonteGiù -> "Fonte non raggiungibile"
                    eta == null -> "Mai contattato"
                    else -> "Ultimo contatto ${eta}s fa"
                },
                // Fascia ricalcolata in app dalle soglie di specifica, non copiata.
                fascia = CoreLogic.fasciaGuardiaRemote(eta, fonteGiù),
                scadenzaAtEpochMs = null,
                etaFonteSecondi = eta,
                fonteNonRaggiungibile = fonteGiù,
                lettoAtEpochMs = lettoAtEpochMs,
            )
        }

        return out
    }

    fun parseFascia(s: String): Fascia = when (s.lowercase()) {
        "verde" -> Fascia.VERDE
        "ambra" -> Fascia.AMBRA
        "rosso" -> Fascia.ROSSO
        else -> Fascia.GRIGIO // ignoto/non leggibile = grigio, mai rosso (SPECIFICHE §3)
    }
}
