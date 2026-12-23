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

    /** Invia l'istantanea. Ritorna l'esito leggibile. Va chiamata fuori dal thread UI. */
    fun send(): String {
        val p = ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val url = (p.getString("sb_url", "") ?: "").trim().trimEnd('/')
        val anon = (p.getString("sb_anon", "") ?: "").trim()
        val token = (p.getString("sb_token", "") ?: "").trim()
        if (url.isEmpty() || anon.isEmpty() || token.isEmpty())
            return "Canale non configurato: servono indirizzo, chiave anon e codice canale (pagina Canale)."
        // Tentativi multipli (2.12) + PONTE (2.13): dal telefono di Nicola le
        // connessioni delle app verso *.supabase.co vengono abortite su ogni
        // rete (Chrome invece lo raggiunge; le API Google dall'app vanno):
        // dopo 2 tentativi diretti falliti per errore di trasporto, l'invio
        // passa dal ponte su dominio vercel.app, che inoltra a Supabase
        // lato server (prova completa riuscita il 23/12: HTTP 201 e riga
        // in tabella). Gli errori HTTP del server invece vengono riportati
        // subito: col ponte non cambierebbero.
        val body = JSONObject().put("payload", buildSnapshot()).toString()
        var ultimoErrore = ""
        var erroreTrasporto = false
        for (tentativo in 1..2) {
            try {
                val conn = URL("$url/rest/v1/pickup_snapshots").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 20_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("apikey", anon)
                conn.setRequestProperty("Authorization", "Bearer $anon")
                conn.setRequestProperty("x-pickup-token", token)
                conn.setRequestProperty("Prefer", "return=minimal")
                conn.outputStream.write(body.toByteArray(Charsets.UTF_8))
                val code = conn.responseCode
                val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
                if (code in 200..299) {
                    p.edit().putLong("sb_last_ok", System.currentTimeMillis()).apply()
                    return "Inviata (HTTP $code, diretto tentativo $tentativo): Yoghi puo' leggerla dal canale."
                }
                return "Invio fallito: HTTP $code ${resp.take(200)}"
            } catch (e: Exception) {
                ultimoErrore = "${e.javaClass.simpleName}: ${e.message}"
                erroreTrasporto = true
            }
            if (tentativo < 2) try { Thread.sleep(3000L) } catch (e: Exception) { }
        }
        if (erroreTrasporto) {
            for (tentativo in 1..3) {
                try {
                    val conn = URL(RELAY_URL).openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.doOutput = true
                    conn.connectTimeout = 30_000
                    conn.readTimeout = 60_000
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("x-pickup-token", token)
                    conn.outputStream.write(body.toByteArray(Charsets.UTF_8))
                    val code = conn.responseCode
                    val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
                    if (code in 200..299) {
                        p.edit().putLong("sb_last_ok", System.currentTimeMillis()).apply()
                        return "Inviata VIA PONTE (HTTP $code, tentativo $tentativo): Yoghi puo' leggerla dal canale."
                    }
                    return "Invio fallito anche via ponte: HTTP $code ${resp.take(200)}"
                } catch (e: Exception) {
                    ultimoErrore = "${e.javaClass.simpleName}: ${e.message}"
                }
                if (tentativo < 3) try { Thread.sleep(tentativo * 3000L) } catch (e: Exception) { }
            }
        }
        return "Invio fallito: $ultimoErrore"
    }

    companion object {
        // Ponte del canale su Vercel (inoltro server-side verso Supabase).
        const val RELAY_URL = "https://pickup-relay-nicopaglie-2124.vercel.app/api/snapshot"
    }
}
