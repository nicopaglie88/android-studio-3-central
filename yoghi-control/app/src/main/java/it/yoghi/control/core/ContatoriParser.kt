package it.yoghi.control.core

import org.json.JSONObject

// L-SALUTE · Parser della sezione `contatori` di GET /presidi
// (dashboard di salute, sede 95; tabella evoluzione.stato_contatori,
// contratto 2027-01-02). Sezione assente -> null: la schermata rende
// i contatori ND, mai numeri inventati (S2).

object ContatoriParser {

    private fun longONull(v: JSONObject, chiave: String): Long? =
        if (v.has(chiave) && !v.isNull(chiave)) v.optLong(chiave) else null

    private fun intONull(v: JSONObject, chiave: String): Int? =
        if (v.has(chiave) && !v.isNull(chiave)) v.optInt(chiave) else null

    private fun testoONull(v: JSONObject, chiave: String): String? =
        v.optString(chiave).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

    fun parse(json: String): ContatoriSalute? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (!root.has("contatori") || root.isNull("contatori")) return null
        val v = root.optJSONObject("contatori") ?: return null
        val misure = mutableListOf<Pair<String, Long>>()
        val arr = v.optJSONArray("misure_adottate")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val id = m.optString("id").takeIf { it.isNotBlank() } ?: continue
                misure += id to m.optLong("tasso_token_giorno", 0L)
            }
        }
        val notte = v.optJSONObject("notte")
        val nEst = notte?.optJSONObject("token_esterni_notte")
        val nSvolti = notte?.optJSONObject("incarichi_svolti_notte")
        val nRisp = notte?.optJSONObject("token_risparmiati_notte")
        return ContatoriSalute(
            tokenInterniGiorno = longONull(v, "token_interni_giorno"),
            tokenInterniGiornoData = testoONull(v, "token_interni_giorno_data"),
            esterniRun = intONull(v, "esterni_24h_run"),
            esterniRunOk = intONull(v, "esterni_24h_run_ok"),
            esterniToken = longONull(v, "esterni_24h_token"),
            esterniSenzaConteggio = intONull(v, "esterni_24h_senza"),
            esterniPrecToken = longONull(v, "esterni_prec_token"),
            spostatiEsterno24h = intONull(v, "incarichi_spostati_24h"),
            svolti24h = intONull(v, "incarichi_svolti_24h"),
            svoltiFinestra = testoONull(v, "svolti_finestra"),
            svoltiFonte = testoONull(v, "svolti_fonte"),
            risparmiatiGiorno = longONull(v, "token_risparmiati_giorno"),
            misureAdottate = misure,
            baselineGiorno = longONull(v, "baseline_giorno"),
            baselineNota = testoONull(v, "baseline_nota"),
            aggiornatoAtEpochMs = SediParser.parseIso(v.optString("aggiornato_at")),
            notteFinestra = notte?.let { testoONull(it, "finestra") },
            interniNotte = notte?.let { longONull(it, "token_interni_notte") },
            interniNotteChiamate = notte?.let { intONull(it, "token_interni_notte_chiamate") },
            esterniNotteRun = nEst?.let { intONull(it, "run") },
            esterniNotteRunOk = nEst?.let { intONull(it, "run_ok") },
            esterniNotteToken = nEst?.let { longONull(it, "token_riportati") },
            esterniNotteSenza = nEst?.let { intONull(it, "run_senza_conteggio") },
            spostatiNotte = notte?.let { intONull(it, "incarichi_spostati_esterno_notte") },
            svoltiNotte = nSvolti?.let { intONull(it, "chiusure") },
            risparmiatiNotte = nRisp?.let { longONull(it, "token") },
            risparmiatiNotteMetodo = nRisp?.let { testoONull(it, "metodo") },
            pagatiGiorno = longONull(v, "token_pagati_giorno"),
            risparmiatiPagatiGiorno = longONull(v, "token_risparmiati_pagati_giorno"),
            pagatiMetodo = testoONull(v, "pagati_metodo"),
            nottePagati = notte?.let { longONull(it, "token_pagati_notte") },
            notteRisparmiatiPagati = notte?.let { longONull(it, "token_risparmiati_pagati_notte") },
        )
    }
}
