package it.yoghi.control.core

import org.json.JSONArray
import org.json.JSONObject

// L5 · Vista sviluppatore — logica PURA (SPECIFICHE §9): tab per sistema
// alimentati SOLO dalle fonti vere gia lette dall'app (manifesto, presidi,
// sedi), export `yoghi-stato v1` in MD e JSON. Nessun dato inventato: un
// campo assente alla fonte resta assente anche qui, dichiarato «—».
// R18: il tab Sedi porta il registro delle sedi con cadenze ed evidenze
// (il «registro ritorni attesi» del disegno 52).

object DevLogic {

    const val FORMATO_EXPORT = "yoghi-stato v1"

    /** Riga etichetta/valore di un tab: la UI disegna, non decide. */
    data class RigaDev(val etichetta: String, val valore: String)

    /** Istantanea dei dati veri disponibili in app, per tab ed export. */
    data class Istantanea(
        val appVersione: String,
        val generataAtEpochMs: Long,
        val manifesto: Manifesto?,
        val presidi: List<Presidio>?,
        val sedi: List<SedeStato>?,
        val presidiRegistroPresente: Boolean,
        val sintesiFasce: SintesiFasce?,
        val testoAggiornamenti: String,
        val testoPresidi: String,
        val testoSedi: String,
        /** Registro sblocchi sviluppatore, righe gia formate (Tappa 2). */
        val sblocchi: List<String> = emptyList(),
        /** Generatore di pacchetti (fonte e dettaglio tecnico, B4). */
        val generatore: GeneratoreStato? = null,
        /** Mockup 78: istanti di alimentazione per il blocco Editori. */
        val editoreSediAtEpochMs: Long? = null,
        val editoreAiAtEpochMs: Long? = null,
        val lineeAggiornateAtEpochMs: Long? = null,
        /** Mockup 78: ultimo esito del ponte per la riga YOGHI (Build e CI). */
        val ultimoEsitoPonte: String? = null,
        /** L-SALUTE: contatori grezzi per il blocco Salute (fonti e ND). */
        val contatori: ContatoriSalute? = null,
    )

    private fun istante(epochMs: Long?): String =
        epochMs?.takeIf { it > 0 }?.let {
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ITALY)
                .format(java.util.Date(it))
        } ?: "—"

    fun tabGenerale(s: Istantanea): List<RigaDev> = listOf(
        RigaDev("App", "YOGHI ${s.appVersione}"),
        RigaDev("Istantanea", istante(s.generataAtEpochMs)),
        RigaDev("Manifesto", s.manifesto?.let { "generato ${istante(it.generatedAtEpochMs)} · ${it.apps.size} app" } ?: "non letto"),
        RigaDev("Presidi", s.presidi?.let { "${it.size} voci · registro ${if (s.presidiRegistroPresente) "presente" else "ASSENTE"}" } ?: "non letti"),
        RigaDev("Sintesi fasce canale", s.sintesiFasce?.let { "verdi ${it.verdi} · ambra ${it.ambra} · rossi ${it.rossi} · senza fascia ${it.senzaFascia}" } ?: "assente (conteggio in app)"),
        RigaDev("Sedi", s.sedi?.let { "${it.size} righe" } ?: "non lette"),
        RigaDev("Lettura Aggiornamenti", s.testoAggiornamenti),
        RigaDev("Lettura Presidi", s.testoPresidi),
        RigaDev("Lettura Sedi", s.testoSedi),
    )

    fun tabEvo(s: Istantanea): List<RigaDev> {
        val evo = s.manifesto?.apps?.firstOrNull { it.packageName.contains("evoluzione") || it.displayName.contains("EVO", ignoreCase = true) }
            ?: return listOf(RigaDev("EVO", "voce assente dal manifesto letto"))
        val out = mutableListOf(
            RigaDev("App", "${evo.displayName} (${evo.packageName})"),
            RigaDev("Certificato atteso", evo.signerCertSha256.ifBlank { "—" }),
        )
        evo.latest?.let { l ->
            out += RigaDev("Ultima build", "${l.versionName} (vc ${l.versionCode}) · ${l.state}")
            out += RigaDev("URL", l.url)
            out += RigaDev("SHA-256", l.sha256)
            out += RigaDev("Pubblicata", istante(l.publishedAtEpochMs))
        } ?: run { out += RigaDev("Ultima build", "nessuna offerta nel manifesto") }
        return out
    }

    fun tabRemote(s: Istantanea): List<RigaDev> {
        val g = s.presidi?.firstOrNull { it.chiave == "remote_guardia" }
            ?: return listOf(RigaDev("Guardia Remote", "voce assente dai presidi letti"))
        return listOf(
            RigaDev("Stato", g.dettaglio.ifBlank { "—" }),
            RigaDev("Fascia", g.fascia.name),
            RigaDev("Età fonte", g.etaFonteSecondi?.let { "$it s" } ?: "—"),
            RigaDev("Fonte non raggiungibile", if (g.fonteNonRaggiungibile) "SÌ — quarto stato, distinto da telefono muto" else "no"),
            RigaDev("Letta", istante(g.lettoAtEpochMs)),
        )
    }

    fun tabCanale(s: Istantanea): List<RigaDev> = listOf(
        RigaDev("Worker", WorkerClient.WORKER_BASE_URL),
        RigaDev("Manifesto generato", istante(s.manifesto?.generatedAtEpochMs)),
        RigaDev("Registro presidi", if (s.presidiRegistroPresente) "presente nel payload" else "ASSENTE nel payload"),
        RigaDev("sintesi_fasce", s.sintesiFasce?.let { "presente (ufficiale)" } ?: "assente — ripiego dichiarato in app"),
        RigaDev("Voci presidi", s.presidi?.size?.toString() ?: "—"),
        RigaDev("Righe sedi", s.sedi?.size?.toString() ?: "—"),
    )

    fun tabPresidi(s: Istantanea): List<RigaDev> {
        val righe = s.presidi ?: return listOf(RigaDev("Presidi", "non letti"))
        return righe.flatMap { p ->
            listOfNotNull(
                RigaDev("— ${p.titolo} —", p.fascia.name),
                RigaDev("dettaglio", p.dettaglio.ifBlank { "—" }),
                p.proprietario?.let { RigaDev("proprietario", it) },
                p.meccanismo?.let { RigaDev("meccanismo", it) },
                p.dettaglioMeccanismo?.let { RigaDev("dettaglio meccanismo", it) },
                p.prossimoFattoAtteso?.let { RigaDev("fatto atteso", it) },
                p.scadenzaFattoAtEpochMs?.let { RigaDev("scadenza fatto", istante(it)) },
                p.prossimaVerifica?.let { RigaDev("prossima verifica", it) },
                p.scadenzaAtEpochMs?.let { RigaDev("scadenza", istante(it)) },
            )
        }
    }

    /** R18 · Tab Sedi: registro sedi con cadenza dichiarata ed evidenze. */
    fun tabSedi(s: Istantanea): List<RigaDev> {
        val righe = s.sedi ?: return listOf(RigaDev("Sedi", "non lette"))
        return righe.flatMap { r ->
            listOfNotNull(
                RigaDev("— ${r.sede} —", r.kind),
                RigaDev("interruttore", r.enabled?.let { if (it) "acceso" else "spento" } ?: "—"),
                r.cadence?.let { RigaDev("cadenza dichiarata", it) },
                r.cadenceSeconds?.let { RigaDev("cadenza (secondi)", it.toString()) },
                r.oltreDoppiaCadenza?.let { RigaDev("oltre doppia cadenza (canale)", it.toString()) },
                r.segnale?.let { RigaDev("segnale canale", it) },
                RigaDev("ultima evidenza", istante(r.lastEvidenceAtEpochMs)),
                RigaDev("fonte evidenza", r.lastEvidenceSource.ifBlank { "—" }),
                RigaDev("esito", r.lastOutcome.ifBlank { "—" }),
                RigaDev("riga aggiornata", istante(r.updatedAtEpochMs)),
            )
        }
    }

    // ── Export yoghi-stato v1 ──────────────────────────────────────────

    private fun sezioni(s: Istantanea): List<Pair<String, List<RigaDev>>> = listOf(
        "Generale" to tabGenerale(s),
        "EVO" to tabEvo(s),
        "Remote" to tabRemote(s),
        "Canale" to tabCanale(s),
        "Presidi" to tabPresidi(s),
        "Sedi" to tabSedi(s),
    )

    fun exportMd(s: Istantanea): String {
        val sb = StringBuilder()
        sb.append("# yoghi-stato v1\n\n")
        sb.append("Generata: ${istante(s.generataAtEpochMs)} · App: YOGHI ${s.appVersione}\n")
        for ((titolo, righe) in sezioni(s)) {
            sb.append("\n## $titolo\n\n")
            for (r in righe) sb.append("- **${r.etichetta}**: ${r.valore}\n")
        }
        return sb.toString()
    }

    fun exportJson(s: Istantanea): String {
        val root = JSONObject()
        root.put("formato", FORMATO_EXPORT)
        root.put("generata_at", istante(s.generataAtEpochMs))
        root.put("app_versione", s.appVersione)
        val sez = JSONObject()
        for ((titolo, righe) in sezioni(s)) {
            val arr = JSONArray()
            for (r in righe) {
                arr.put(JSONObject().put("etichetta", r.etichetta).put("valore", r.valore))
            }
            sez.put(titolo.lowercase(), arr)
        }
        root.put("sezioni", sez)
        return root.toString(2)
    }


    /** Eta leggibile di un'alimentazione («38 s», «5 min», «2 h»). */
    fun eta(atEpochMs: Long?, nowEpochMs: Long): String {
        if (atEpochMs == null) return "mai"
        val s = ((nowEpochMs - atEpochMs) / 1000).coerceAtLeast(0)
        return when {
            s < 90 -> "$s s"
            s < 5400 -> "${s / 60} min"
            else -> "${s / 3600} h"
        }
    }

    /** Mockup 78 · Blocco «Editori di stato»: eta e istante per editore. */
    fun bloccoEditori(s: Istantanea, nowEpochMs: Long): List<RigaDev> = listOf(
        RigaDev("stato-sedi", s.editoreSediAtEpochMs?.let { "scritto ${istante(it)} · età ${eta(it, nowEpochMs)}" } ?: "non leggibile"),
        RigaDev("stato-linee", s.lineeAggiornateAtEpochMs?.let { "scritto ${istante(it)} · età ${eta(it, nowEpochMs)}" } ?: "non leggibile"),
        RigaDev("stato-ai", s.editoreAiAtEpochMs?.let { "scritto ${istante(it)} · età ${eta(it, nowEpochMs)}" } ?: "non leggibile"),
        RigaDev("fonte dati", "righe VM (fonte dichiarata per riga); la via cloud entra con la Tappa 1, riconciliazione in corso"),
    )

    /** Mockup 78 · Blocco «Build e CI»: solo cio che le fonti espongono. */
    fun bloccoBuild(s: Istantanea): List<RigaDev> {
        val yoghi = s.manifesto?.apps?.firstOrNull { it.packageName == "it.yoghi.control" }
        return listOf(
            RigaDev("Installata", "YOGHI ${s.appVersione}"),
            RigaDev("Ultima offerta dal manifesto", yoghi?.latest?.let { "${it.versionName} (${it.versionCode}) · sha ${it.sha256.take(9)}…" } ?: "non letta"),
            RigaDev("CI", "stato dei run non leggibile dall'app (vive su GitHub): dichiarato, mai inventato"),
            RigaDev("Ultimo esito ponte", s.ultimoEsitoPonte ?: "nessuna installazione in questa sessione dell'app"),
        )
    }

    /** L-SALUTE · Blocco «Salute — contatori»: valori grezzi, fonti e ND. */
    fun bloccoSalute(s: Istantanea): List<RigaDev> {
        val c = s.contatori ?: return listOf(
            RigaDev("Sezione contatori", "assente in /presidi (deploy canale in coda): celle ND in vista"))
        fun n(v: Long?): String = v?.let {
            java.text.DecimalFormat("#,##0", java.text.DecimalFormatSymbols(java.util.Locale.ITALIAN)).format(it)
        } ?: "ND"
        return listOf(
            RigaDev("Token interni (giornata chiusa)", "${n(c.tokenInterniGiorno)} · data ${c.tokenInterniGiornoData ?: "ND"} · micro-compilazione giornaliera sede 95"),
            RigaDev("Token esterni 24 h (riportati)", "${n(c.esterniToken)} · run ${c.esterniRun ?: "ND"} di cui ok ${c.esterniRunOk ?: "ND"} · senza conteggio ${c.esterniSenzaConteggio ?: "ND"} (minimo dichiarato)"),
            RigaDev("Token esterni giorno precedente", n(c.esterniPrecToken)),
            RigaDev("Incarichi spostati esterno 24 h", c.spostatiEsterno24h?.toString() ?: "ND"),
            RigaDev("Incarichi svolti 24 h", "${c.svolti24h ?: "ND"} · fonte: ${c.svoltiFonte ?: "ND"}"),
            RigaDev("Risparmiati / giorno", "${n(c.risparmiatiGiorno)} · misure: " +
                if (c.misureAdottate.isEmpty()) "nessuna" else c.misureAdottate.joinToString { "${it.first} ${n(it.second)}" }),
            RigaDev("Baseline / giorno", c.baselineGiorno?.let { n(it) } ?: "ND — ${c.baselineNota ?: "finestra non congelata"}"),
            RigaDev("Contatori aggiornati alle", istante(c.aggiornatoAtEpochMs)),
            RigaDev("Pagato · quota settimana", c.pagato?.let { "${it.puntiSettimana ?: "ND"} punti · ${it.quotaPct ?: "ND"}% · ${it.finestraCoperta ?: "finestra ND"}" } ?: "ND"),
            RigaDev("Pagato · equivalente contati (banda)", c.pagato?.let { "${n(it.equivMin)} – ${n(it.equivMax)}" } ?: "ND"),
            RigaDev("Pagato · conversione", c.pagato?.conversione ?: "ND"),
            RigaDev("Pagato · metodo e limiti", c.pagato?.metodo ?: "ND"),
            RigaDev("Di cui a pagamento (giornata)", n(c.pagato?.pagatiGiorno)),
            RigaDev("Di cui risparmiati a pagamento (giornata)", "${n(c.pagato?.risparmiatiPagatiGiorno)} · punti ${c.pagato?.risparmiatiPuntiMin ?: "ND"}–${c.pagato?.risparmiatiPuntiMax ?: "ND"} · ${c.pagato?.risparmiatiNota ?: "nota ND"}"),
            RigaDev("Di cui a pagamento (notte)", "${n(c.pagato?.pagatiNotte)} · ${c.pagato?.notteNota ?: "nota ND"}"),
            RigaDev("Di cui risparmiati a pagamento (notte)", "${n(c.pagato?.risparmiatiPagatiNotte)} · punti ${c.pagato?.risparmiatiNottePuntiMin ?: "ND"}–${c.pagato?.risparmiatiNottePuntiMax ?: "ND"}"),
            RigaDev("Pagato · add-on rimanenti", c.pagato?.addRimanentiMld?.let { "$it mld" } ?: "ND"),
            RigaDev("Pagato · quota fornitore totale (banda)", c.pagato?.let { "${n(it.fornitoreQuotaTotaleMin)} – ${n(it.fornitoreQuotaTotaleMax)}" } ?: "ND"),
            RigaDev("Pagato · usati fornitore (banda)", c.pagato?.let { "${n(it.fornitoreUsatiMin)} – ${n(it.fornitoreUsatiMax)}" } ?: "ND"),
            RigaDev("Pagato · per punto fornitore", c.pagato?.let { "${n(it.fornitorePerPuntoMin)} – ${n(it.fornitorePerPuntoMax)}" } ?: "ND"),
            RigaDev("Pagato · rapporto contati/fornitore", c.pagato?.rapportoContatiFornitore ?: "ND"),
            RigaDev("Pagato · fonte fornitore", c.pagato?.fornitoreFonte ?: "ND"),
        )
    }

    /** Mockup 78 · Blocco «Endpoint»: esiti reali delle tre letture. */
    fun bloccoEndpoint(s: Istantanea): List<RigaDev> = listOf(
        RigaDev("GET /aggiornamenti", s.testoAggiornamenti),
        RigaDev("GET /presidi (+sedi, +ai_esterne)", s.testoPresidi),
        RigaDev("GET /stato-linee", s.testoSedi),
        RigaDev("Tempi di risposta", "non misurati in app: dichiarato"),
        RigaDev(
            "Generatore · fonte aggiornata",
            s.generatore?.aggiornatoAtEpochMs?.let {
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ITALY)
                    .format(java.util.Date(it))
            } ?: "—",
        ),
        RigaDev("Generatore · dettaglio tecnico", s.generatore?.dettaglio ?: "—"),
    )
}
