package it.sonda.pickup

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Il «canale» verso Yoghi: costruisce un'istantanea dei dati raccolti
 *  (stato, sessioni rilevate, diario del motore, eventi attivita') e la
 *  invia alla tabella pickup_snapshots su Supabase. Yoghi la legge da li'
 *  quando Nicola chiede un'analisi. Invio consentito solo con il codice
 *  canale personale (regola lato server); nessuna lettura dall'app. */
class ChannelUploader(private val ctx: Context) {

    fun buildSnapshot(): JSONObject {
        val root = JSONObject()
        root.put("app", "Analisi Fitbit")
        root.put("inviata_il", System.currentTimeMillis())
        try {
            val t = File(ctx.filesDir, "api_out/tcx_report.txt")
            if (t.exists()) root.put("report_tcx", t.readText())
        } catch (e: Exception) { }
        try {
            val s = File(ctx.filesDir, "api_out/spo2_last.txt")
            if (s.exists()) root.put("spo2_api", s.readText().trim())
            val tp = File(ctx.filesDir, "api_out/temp_last.txt")
            if (tp.exists()) root.put("temperatura_api", tp.readText().trim())
        } catch (e: Exception) { }
        try {
            // Via 5: solo metadati chiavi (id, scadenza) — mai il materiale.
            val m = File(ctx.filesDir, "md_keys_meta.txt")
            if (m.exists()) root.put("via5_chiavi_meta", m.readText().trim())
        } catch (e: Exception) { }
        try {
            val s = File(ctx.filesDir, "status.json")
            if (s.exists()) root.put("stato", JSONObject(s.readText()))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray()
            val f = File(ctx.filesDir, "sessions.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach { arr.put(JSONObject(it)) }
            root.put("sessioni", arr)
        } catch (e: Exception) { }
        try {
            val arr = JSONArray()
            val f = File(ctx.filesDir, "candidati.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach { arr.put(JSONObject(it)) }
            root.put("candidati_scartati", arr)
        } catch (e: Exception) { }
        try {
            val f = File(ctx.filesDir, "engine_log.txt")
            if (f.exists()) root.put("log_motore", f.readLines().takeLast(120).joinToString("\n"))
        } catch (e: Exception) { }
        try {
            val f = File(ctx.filesDir, "ar_events.txt")
            if (f.exists()) root.put("eventi_attivita", f.readLines().takeLast(300).joinToString("\n"))
        } catch (e: Exception) { }
        try {
            val f = File(ctx.filesDir, "hr_packets.txt")
            if (f.exists()) root.put("pacchetti_battito_totali", f.readLines().count { it.isNotBlank() })
        } catch (e: Exception) { }
        try {
            val arr = JSONArray()
            val f = File(ctx.filesDir, "controlli.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach { arr.put(JSONObject(it)) }
            root.put("controlli_manuali", arr)
        } catch (e: Exception) { }
        return root
    }

    private data class Esito(val ok: Boolean, val trasporto: Boolean, val msg: String)

    private fun postFull(urlStr: String, body: String, cT: Int, rT: Int, headers: Map<String, String>): Pair<Int, String> {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = cT
        conn.readTimeout = rT
        conn.setRequestProperty("Content-Type", "application/json")
        for ((k, v) in headers) conn.setRequestProperty(k, v)
        conn.outputStream.write(body.toByteArray(Charsets.UTF_8))
        val code = conn.responseCode
        val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
        return code to resp
    }

    /** Scala di tentativi: diretti, poi — solo per errori di trasporto — il
     *  PONTE (2.13): dal telefono di Nicola le connessioni delle app verso
     *  *.supabase.co vengono abortite su ogni rete (Chrome invece lo
     *  raggiunge; le API Google dall'app vanno); il ponte su vercel.app
     *  inoltra a Supabase lato server (prova completa il 23/12: HTTP 201 e
     *  riga in tabella). Gli errori HTTP del server tornano subito: non
     *  sono di trasporto e ritentare non li cambia. */
    /** Percorso ATTIVO (2.20): primario Cloudflare Workers+D1.
     *  Il canale si e' spostato da Supabase a Cloudflare (decisione di Nicola
     *  2026-12-23: Supabase gratuito si e' impallato sulle scritture 3 volte
     *  in 2 giorni). Il Worker verifica lo stesso codice canale (header
     *  x-pickup-token) e scrive in D1. 3 tentativi, timeout 20 s, attese
     *  3/6 s; gli errori HTTP tornano subito (non sono di trasporto),
     *  quelli di trasporto finiscono nella coda outbox come prima. */
    private fun tenta(body: String, diretti: Int, ponte: Int): Esito {
        val p = ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val token = (p.getString("sb_token", "") ?: "").trim()
        var ultimoErrore = ""
        for (t in 1..3) {
            try {
                val (code, resp) = postFull(CF_URL, body, 20_000, 20_000, mapOf("x-pickup-token" to token))
                if (code in 200..299) {
                    p.edit().putLong("sb_last_ok", System.currentTimeMillis()).apply()
                    return Esito(true, false, "Inviata (HTTP $code, Cloudflare, tentativo $t): Yoghi puo' leggerla dal canale.")
                }
                return Esito(false, false, "Invio fallito: HTTP $code ${resp.take(200)}")
            } catch (e: Exception) {
                ultimoErrore = "${e.javaClass.simpleName}: ${e.message}"
            }
            if (t < 3) try { Thread.sleep(t * 3000L) } catch (e: Exception) { }
        }
        return Esito(false, true, "Invio fallito: $ultimoErrore")
    }

    /** Percorso SPENTO (tenuto una versione per reversibilita', rimosso in
     *  2.21): diretti Supabase + ponte Vercel delle versioni <= 2.19. */
    @Suppress("unused")
    private fun tentaLegacy(body: String, diretti: Int, ponte: Int): Esito {
        val p = ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val url = (p.getString("sb_url", "") ?: "").trim().trimEnd('/')
        val anon = (p.getString("sb_anon", "") ?: "").trim()
        val token = (p.getString("sb_token", "") ?: "").trim()
        var ultimoErrore = ""
        var trasporto = false
        for (t in 1..diretti) {
            try {
                val (code, resp) = postFull("$url/rest/v1/pickup_snapshots", body, 20_000, 20_000,
                    mapOf("apikey" to anon, "Authorization" to "Bearer $anon", "x-pickup-token" to token, "Prefer" to "return=minimal"))
                if (code in 200..299) {
                    p.edit().putLong("sb_last_ok", System.currentTimeMillis()).apply()
                    return Esito(true, false, "Inviata (HTTP $code, diretto tentativo $t): Yoghi puo' leggerla dal canale.")
                }
                return Esito(false, false, "Invio fallito: HTTP $code ${resp.take(200)}")
            } catch (e: Exception) {
                ultimoErrore = "${e.javaClass.simpleName}: ${e.message}"
                trasporto = true
            }
            if (t < diretti) try { Thread.sleep(3000L) } catch (e: Exception) { }
        }
        if (trasporto) {
            for (t in 1..ponte) {
                try {
                    val (code, resp) = postFull(RELAY_URL, body, 30_000, 60_000, mapOf("x-pickup-token" to token))
                    if (code in 200..299) {
                        p.edit().putLong("sb_last_ok", System.currentTimeMillis()).apply()
                        return Esito(true, false, "Inviata VIA PONTE (HTTP $code, tentativo $t): Yoghi puo' leggerla dal canale.")
                    }
                    return Esito(false, false, "Invio fallito anche via ponte: HTTP $code ${resp.take(200)}")
                } catch (e: Exception) {
                    ultimoErrore = "${e.javaClass.simpleName}: ${e.message}"
                }
                if (t < ponte) try { Thread.sleep(t * 3000L) } catch (e: Exception) { }
            }
        }
        return Esito(false, trasporto, "Invio fallito: $ultimoErrore")
    }

    // ---------- Coda d'invio (2.16) ----------
    // Gli episodi DNS/trasporto del telefono possono durare piu' della
    // scala di tentativi: l'istantanea che fallisce per trasporto viene
    // salvata in outbox/ e ritentata dal servizio (ogni ~3 min) e a ogni
    // apertura dell'app, finche' non passa. Gli errori HTTP (config) non
    // si accodano: ritentare non li risolve.
    private fun outboxDir(): File {
        val d = File(ctx.filesDir, "outbox")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun outboxCount(): Int = try { outboxDir().listFiles()?.size ?: 0 } catch (e: Exception) { 0 }

    private fun accoda(body: String) {
        try { File(outboxDir(), "${System.currentTimeMillis()}.json").writeText(body) } catch (e: Exception) { }
    }

    /** Invia l'istantanea; se fallisce per trasporto la mette in coda.
     *  Ritorna l'esito leggibile. Va chiamata fuori dal thread UI. */
    fun send(): String {
        val p = ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val token = (p.getString("sb_token", "") ?: "").trim()
        if (token.isEmpty())
            return "Canale non configurato: serve il codice canale (pagina Canale)."
        val body = JSONObject().put("payload", buildSnapshot()).toString()
        val e = tenta(body, 2, 3)
        if (e.ok) return e.msg
        if (e.trasporto) {
            accoda(body)
            return "${e.msg} — istantanea messa in CODA (in coda: ${outboxCount()}): l'app riprovera' da sola finche' non passa."
        }
        return e.msg
    }

    /** Ritenta le istantanee in coda, in ordine di arrivo, con scala breve.
     *  Ritorna quante ne ha mandate. Va chiamata fuori dal thread UI. */
    fun flushOutbox(): Int {
        val files = try { outboxDir().listFiles()?.sortedBy { it.name } ?: emptyList() } catch (e: Exception) { emptyList() }
        var sent = 0
        for (f in files) {
            val body = try { f.readText() } catch (e: Exception) { null } ?: continue
            val e = tenta(body, 1, 1)
            if (e.ok) { try { f.delete() } catch (e: Exception) { }; sent++ } else break
        }
        return sent
    }

    companion object {
        // Ponte del canale su Vercel (inoltro server-side verso Supabase).
        const val RELAY_URL = "https://pickup-relay-nicopaglie-2124.vercel.app/api/snapshot"
        // Canale su Cloudflare Workers + D1 (primario da 2.20).
        const val CF_URL = "https://pickup-channel.nicopaglie.workers.dev/api/snapshot"
    }
}
