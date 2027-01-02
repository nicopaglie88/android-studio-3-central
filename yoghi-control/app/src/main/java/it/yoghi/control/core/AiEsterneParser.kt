package it.yoghi.control.core

import org.json.JSONObject

// L-AIEXT · Parser della sezione `ai_esterne` di GET /presidi.
// Chiavi = colonne di evoluzione.stato_ai (contratto analisi AI esterne
// 2026-12-31). Parsing difensivo come gli altri parser: sezione assente
// -> null (la voce non nasce); riga malformata scartata; tempi ISO-8601
// via SediParser.parseIso (illeegibile = null, mai un'ora inventata).

object AiEsterneParser {

    fun parse(json: String): List<AiEsterna>? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (!root.has("ai_esterne") || root.isNull("ai_esterne")) return null
        val arr = root.optJSONArray("ai_esterne") ?: return null
        val out = mutableListOf<AiEsterna>()
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val motore = v.optString("motore").takeIf { it.isNotBlank() } ?: continue
            out += AiEsterna(
                motore = motore,
                nome = v.optString("nome").ifBlank { motore },
                classe = v.optString("classe").ifBlank { "ordinario" },
                stato = v.optString("stato").takeIf { it.isNotBlank() },
                modello = v.optString("modello").takeIf { it.isNotBlank() },
                attivo = if (v.has("attivo") && !v.isNull("attivo")) v.optBoolean("attivo") else null,
                ultimoControlloAtEpochMs = SediParser.parseIso(v.optString("ultimo_controllo_at")),
                ultimoEsitoSonda = v.optString("ultimo_esito_sonda").takeIf { it.isNotBlank() },
                richieste24hOk = v.optInt("richieste_24h_ok", 0),
                token24h = if (v.has("token_24h") && !v.isNull("token_24h")) v.optLong("token_24h") else null,
                richieste24hFail = v.optInt("richieste_24h_fail", 0),
                ultimoRunAtEpochMs = SediParser.parseIso(v.optString("ultimo_run_at")),
                ultimoRunEsito = v.optString("ultimo_run_esito").takeIf { it.isNotBlank() },
                cadenzaSondaS = v.optLong("cadenza_sonda_s")
                    .takeIf { v.has("cadenza_sonda_s") && !v.isNull("cadenza_sonda_s") },
            )
        }
        return out
    }
}
