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

    /**
     * L-FIX5.3 · L'array di registro `presidi` e presente nel payload?
     * Assente -> la sintesi NON puo dichiarare «Tutto in regola» (precedente
     * YOGHI-1: verde con la sola Guardia mentre Sessione Neon era rossa).
     */
    /**
     * L-FASCE · Legge `sintesi_fasce` dal payload (conteggio ufficiale del
     * canale sulle fasce finali). Campo additivo: assente, incompleto o con
     * valori negativi → null, e la sintesi torna al conteggio sulle righe.
     */
    fun sintesiFasce(json: String): SintesiFasce? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val s = root.optJSONObject("sintesi_fasce") ?: return null
        val chiavi = listOf("verde", "ambra", "rosso", "senza_fascia")
        if (chiavi.any { !s.has(it) || s.isNull(it) }) return null
        val valori = chiavi.map { s.optInt(it, -1) }
        if (valori.any { it < 0 }) return null
        return SintesiFasce(
            verdi = valori[0],
            ambra = valori[1],
            rossi = valori[2],
            senzaFascia = valori[3],
        )
    }

    fun registroPresente(json: String): Boolean {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return false
        return !root.isNull("presidi") && root.optJSONArray("presidi") != null
    }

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
                    // L-PRESIDI-NULL: JSON null NON e una scadenza: optLong su
                    // null vale 0 (epoca 1970) e has() resta vero -> le righe
                    // senza scadenza mostravano «da 20817 giorni» (collaudo
                    // YOGHI-8, chat 6). Guardia isNull come per la Guardia.
                    scadenzaAtEpochMs = v.optLong("scadenza_at_epoch_ms")
                        .takeIf { v.has("scadenza_at_epoch_ms") && !v.isNull("scadenza_at_epoch_ms") },
                    etaFonteSecondi = v.optLong("eta_secondi")
                        .takeIf { v.has("eta_secondi") && !v.isNull("eta_secondi") },
                    fonteNonRaggiungibile = v.optString("stato") == "fonte_non_raggiungibile",
                    lettoAtEpochMs = lettoAtEpochMs,
                    // L-ATTESO-REALE: campi R6/R7, tutti stringa tranne
                    // scadenza_fatto_at_epoch_ms (numero). Vuoti/null -> null.
                    proprietario = v.optString("proprietario").takeIf { it.isNotBlank() },
                    meccanismo = v.optString("meccanismo").takeIf { it.isNotBlank() },
                    prossimoFattoAtteso = v.optString("prossimo_fatto_atteso").takeIf { it.isNotBlank() },
                    scadenzaFattoAtEpochMs = v.optLong("scadenza_fatto_at_epoch_ms")
                        .takeIf { v.has("scadenza_fatto_at_epoch_ms") && !v.isNull("scadenza_fatto_at_epoch_ms") },
                    prossimaVerifica = v.optString("prossima_verifica").takeIf { it.isNotBlank() },
                    dettaglioMeccanismo = v.optString("dettaglio_meccanismo").takeIf { it.isNotBlank() },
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

    /**
     * L-NOTIF · Timestamp di cambio stato della guardia (dipendenza risolta
     * da chat 2 il 2026-12-30 13:14): `canali.remote_guardia.cambiato_at`
     * (ISO 8601 UTC, Worker ab46eb66) = prima lettura che ha osservato la
     * coppia (stato, fascia) corrente; persistito lato Worker, NON
     * ricalcolato a ogni lettura. Assente o illeggibile → null, e la parte
     * allarme di L-NOTIF resta muta (nessuna notifica inventata, §11).
     */
    fun guardiaCambiatoAtMs(json: String): Long? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val g = root.optJSONObject("canali")?.optJSONObject("remote_guardia") ?: return null
        if (!g.has("cambiato_at") || g.isNull("cambiato_at")) return null
        return SediParser.parseIso(g.optString("cambiato_at"))
    }

    /**
     * L-NOTIF · La guardia è in allarme? Vero se la voce viva remote_guardia
     * è ROSSO o fonte non raggiungibile (SPECIFICHE §11, tipo 2).
     * Payload illeggibile → null (il chiamante non notifica nulla).
     */
    fun guardiaInAllarme(json: String, lettoAtEpochMs: Long): Boolean? {
        val voci = parse(json, lettoAtEpochMs) ?: return null
        val g = voci.firstOrNull { it.chiave == "remote_guardia" } ?: return null
        return g.fascia == Fascia.ROSSO || g.fonteNonRaggiungibile
    }

    fun parseFascia(s: String): Fascia = when (s.lowercase()) {
        "verde" -> Fascia.VERDE
        "ambra" -> Fascia.AMBRA
        "rosso" -> Fascia.ROSSO
        else -> Fascia.GRIGIO // ignoto/non leggibile = grigio, mai rosso (SPECIFICHE §3)
    }
}
