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

    private fun doubleONull(v: JSONObject, chiave: String): Double? =
        if (v.has(chiave) && !v.isNull(chiave)) v.optDouble(chiave, Double.NaN)
            .takeIf { !it.isNaN() } else null

    /** Blocco `pagato` della sezione (forma della fonte sede 95). */
    private fun parsePagato(v: JSONObject, notte: JSONObject?): PagatoSalute? {
        val p = v.optJSONObject("pagato")
        // Risparmiati pagati possono stare anche dentro `notte`.
        val rispNotte = p?.let { longONull(it, "token_risparmiati_pagati_notte") }
            ?: notte?.let { longONull(it, "token_risparmiati_pagati_notte") }
        if (p == null) {
            val rispGiorno = longONull(v, "token_risparmiati_pagati_giorno")
            if (rispGiorno == null && rispNotte == null) return null
            return PagatoSalute(
                quotaPct = null, puntiSettimana = null, equivMin = null, equivMax = null,
                addRimanentiMld = null, finestraCoperta = null, conversione = null,
                metodo = testoONull(v, "pagati_metodo"), notteNota = null, risparmiatiNota = null,
                risparmiatiPuntiMin = null, risparmiatiPuntiMax = null,
                risparmiatiNottePuntiMin = null, risparmiatiNottePuntiMax = null,
                pagatiGiorno = longONull(v, "token_pagati_giorno"),
                risparmiatiPagatiGiorno = rispGiorno,
                pagatiNotte = longONull(v, "token_pagati_notte"),
                risparmiatiPagatiNotte = rispNotte,
            )
        }
        return PagatoSalute(
            quotaPct = intONull(p, "quota_pct"),
            puntiSettimana = intONull(p, "punti_da_inizio_settimana"),
            equivMin = longONull(p, "contati_equiv_min"),
            equivMax = longONull(p, "contati_equiv_max"),
            addRimanentiMld = doubleONull(p, "add_rimanenti_mld"),
            finestraCoperta = testoONull(p, "finestra_coperta"),
            conversione = testoONull(p, "conversione"),
            metodo = testoONull(p, "pagati_metodo"),
            notteNota = testoONull(p, "notte_nota"),
            risparmiatiNota = testoONull(p, "risparmiati_nota"),
            risparmiatiPuntiMin = doubleONull(p, "risparmiati_punti_min"),
            risparmiatiPuntiMax = doubleONull(p, "risparmiati_punti_max"),
            risparmiatiNottePuntiMin = doubleONull(p, "risparmiati_notte_punti_min"),
            risparmiatiNottePuntiMax = doubleONull(p, "risparmiati_notte_punti_max"),
            pagatiGiorno = longONull(p, "token_pagati_giorno"),
            risparmiatiPagatiGiorno = longONull(p, "token_risparmiati_pagati_giorno"),
            pagatiNotte = longONull(p, "token_pagati_notte"),
            risparmiatiPagatiNotte = rispNotte,
            fornitorePerPuntoMin = longONull(p, "fornitore_per_punto_min"),
            fornitorePerPuntoMax = longONull(p, "fornitore_per_punto_max"),
            fornitoreQuotaTotaleMin = longONull(p, "fornitore_quota_totale_min"),
            fornitoreQuotaTotaleMax = longONull(p, "fornitore_quota_totale_max"),
            fornitoreUsatiMin = longONull(p, "fornitore_usati_min"),
            fornitoreUsatiMax = longONull(p, "fornitore_usati_max"),
            fornitoreFonte = testoONull(p, "fornitore_fonte"),
            rapportoContatiFornitore = testoONull(p, "rapporto_contati_fornitore"),
        )
    }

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
        val ora = v.optJSONObject("ora")
        val oEst = ora?.optJSONObject("token_esterni_ora")
        val oSvolti = ora?.optJSONObject("incarichi_svolti_ora")
        val oRisp = ora?.optJSONObject("token_risparmiati_ora")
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
            pagato = parsePagato(v, notte),
            oraFinestra = ora?.let { testoONull(it, "finestra") },
            interniOra = ora?.let { longONull(it, "token_interni_ora") },
            interniOraChiamate = ora?.let { intONull(it, "token_interni_ora_chiamate") },
            interniOraCompilatoAtEpochMs = ora?.let { testoONull(it, "interni_compilato_at") }
                ?.let { SediParser.parseIso(it) },
            esterniOraRun = oEst?.let { intONull(it, "run") },
            esterniOraRunOk = oEst?.let { intONull(it, "run_ok") },
            esterniOraToken = oEst?.let { longONull(it, "token_riportati") },
            esterniOraSenza = oEst?.let { intONull(it, "run_senza_conteggio") },
            spostatiOra = ora?.let { intONull(it, "incarichi_spostati_esterno_ora") },
            svoltiOra = oSvolti?.let { intONull(it, "chiusure") }
                ?: ora?.let { intONull(it, "incarichi_svolti_ora") },
            risparmiatiOra = oRisp?.let { longONull(it, "token") },
            risparmiatiOraMetodo = oRisp?.let { testoONull(it, "metodo") },
            pagatiOra = ora?.let { longONull(it, "token_pagati_ora") },
            risparmiatiPagatiOra = ora?.let { longONull(it, "token_risparmiati_pagati_ora") },
        )
    }
}
