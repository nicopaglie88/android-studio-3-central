package it.sonda.pickup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/** Via API Google Health, portata dalla Sonda in Analisi Fitbit:
 *  consenso OAuth con ritorno locale + PKCE, token salvati solo in app,
 *  scarico campioni di tutti i tipi con conteggi e grezzi su file. */
object GoogleApi {
    private var log: (String) -> Unit = {}
    private var pkceVerifier = ""
    private var isListening = false
    private val flowLog = StringBuilder()

    fun init(logFn: (String) -> Unit) { log = logFn }

    private fun status(msg: String) {
        flowLog.append(msg).append("\n")
        log(flowLog.toString())
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("pickup_google", Context.MODE_PRIVATE)

    fun saveCredentials(ctx: Context, cid: String, csec: String) {
        prefs(ctx).edit().putString("cid", cid).putString("csec", csec).apply()
    }

    fun savedCid(ctx: Context): String = prefs(ctx).getString("cid", "") ?: ""
    fun savedCsec(ctx: Context): String = prefs(ctx).getString("csec", "") ?: ""

    fun connect(ctx: Context) {
        flowLog.clear()
        val p = prefs(ctx)
        val pending = p.getString("pending_code", "") ?: ""
        val pendingAge = System.currentTimeMillis() - p.getLong("pending_ts", 0L)
        if (pending.isNotEmpty() && pendingAge < 10 * 60 * 1000L) {
            status("Passo 1: ho un codice gia' ricevuto ${pendingAge / 1000} s fa e non ancora scambiato: riprovo lo scambio senza rifare il consenso.")
            Thread { exchangeCode(ctx, pending) }.start()
            return
        }
        val hasRefresh = !(p.getString("refresh", "") ?: "").isEmpty()
        if (hasRefresh) {
            status("Passo 1: trovato un collegamento salvato, provo a rinnovarlo senza consenso...")
            Thread {
                if (refreshAccessToken(ctx)) status("ESITO: collegato (rinnovo riuscito). Ora premi Scarica.")
                else { status("Rinnovo non riuscito: passo al consenso completo."); startOAuth(ctx) }
            }.start()
        } else {
            status("Passo 1: nessun collegamento salvato, serve il consenso completo.")
            startOAuth(ctx)
        }
    }

    private fun startOAuth(ctx: Context) {
        val cid = prefs(ctx).getString("cid", "") ?: ""
        if (cid.isEmpty()) { status("ERRORE al passo 1: manca il Client ID nel campo sopra."); return }
        val bytes = ByteArray(32); SecureRandom().nextBytes(bytes)
        pkceVerifier = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        prefs(ctx).edit().putString("verifier", pkceVerifier).putBoolean("awaiting", true).apply()
        val digest = MessageDigest.getInstance("SHA-256").digest(pkceVerifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val scopes = listOf(
            "https://www.googleapis.com/auth/googlehealth.activity_and_fitness.readonly",
            "https://www.googleapis.com/auth/googlehealth.health_metrics_and_measurements.readonly",
            "https://www.googleapis.com/auth/googlehealth.sleep.readonly",
            "https://www.googleapis.com/auth/googlehealth.nutrition.readonly",
            "https://www.googleapis.com/auth/googlehealth.irn.readonly",
            "https://www.googleapis.com/auth/googlehealth.ecg.readonly",
            "https://www.googleapis.com/auth/googlehealth.location.readonly"
        ).joinToString(" ")
        val redirect = "http://127.0.0.1:8765"
        val url = "https://accounts.google.com/o/oauth2/v2/auth" +
            "?client_id=${enc(cid)}&redirect_uri=${enc(redirect)}&response_type=code" +
            "&scope=${enc(scopes)}&access_type=offline&prompt=consent" +
            "&code_challenge=$challenge&code_challenge_method=S256"
        if (!isListening) Thread { waitLoopbackCode(ctx) }.start()
        status("Passo 2: ascolto del ritorno attivo sulla porta locale. Apro il consenso nel browser: accedi, consenti e torna qui.")
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            status("ERRORE al passo 2: nessun browser disponibile (${e.message}).")
        }
    }

    fun onResumeHook(ctx: Context) {
        val awaiting = prefs(ctx).getBoolean("awaiting", false)
        if (awaiting && !isListening) Thread { waitLoopbackCode(ctx) }.start()
    }

    private fun waitLoopbackCode(ctx: Context) {
        if (isListening) return
        isListening = true
        try {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 8765))
            srv.use { s ->
                s.soTimeout = 300_000
                val sock = s.accept()
                val line = sock.getInputStream().bufferedReader().readLine() ?: ""
                val code = Regex("code=([^& ]+)").find(line)?.groupValues?.get(1)
                val err = Regex("error=([^& ]+)").find(line)?.groupValues?.get(1)
                val body = "<html><body><h1>Consenso ricevuto. Torna alla app Analisi Fitbit.</h1></body></html>"
                sock.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n" + body).toByteArray())
                sock.close()
                when {
                    code != null -> {
                        val decoded = Uri.decode(code)
                        prefs(ctx).edit().putString("pending_code", decoded).putLong("pending_ts", System.currentTimeMillis()).apply()
                        status("Passo 3: codice di ritorno ricevuto dal browser e salvato.")
                        exchangeCode(ctx, decoded)
                    }
                    err != null -> status("ERRORE al passo 3: Google ha rifiutato il consenso (error=$err).")
                    else -> status("ERRORE al passo 3: ritorno senza codice: $line")
                }
            }
        } catch (e: Exception) {
            status("ERRORE al passo 2/3: ascolto del ritorno fallito (${e.javaClass.simpleName}: ${e.message}).")
        } finally { isListening = false }
    }

    private fun tokenPost(form: String): JSONObject {
        val conn = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.outputStream.write(form.toByteArray())
        val codeHttp = conn.responseCode
        val body = (if (codeHttp in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText() ?: ""
        val jo = JSONObject(body)
        if (codeHttp !in 200..299) {
            val err = jo.optString("error"); val desc = jo.optString("error_description")
            throw IllegalStateException("HTTP $codeHttp $err $desc")
        }
        return jo
    }

    private fun saveTokens(ctx: Context, tok: JSONObject) {
        val ed = prefs(ctx).edit()
            .putString("access", tok.optString("access_token"))
            .putLong("access_ts", System.currentTimeMillis())
            .putBoolean("awaiting", false)
        val r = tok.optString("refresh_token")
        if (r.isNotEmpty()) ed.putString("refresh", r)
        ed.apply()
    }

    private fun exchangeCode(ctx: Context, code: String) {
        status("Passo 4: scambio il codice con il token di accesso...")
        val p = prefs(ctx)
        val form = "client_id=${enc(p.getString("cid", "") ?: "")}" +
            "&client_secret=${enc(p.getString("csec", "") ?: "")}" +
            "&code=${enc(code)}&code_verifier=${enc(p.getString("verifier", pkceVerifier) ?: pkceVerifier)}" +
            "&grant_type=authorization_code&redirect_uri=${enc("http://127.0.0.1:8765")}"
        var lastErr = ""
        for (attempt in 1..4) {
            try {
                saveTokens(ctx, tokenPost(form))
                p.edit().remove("pending_code").remove("pending_ts").apply()
                status("ESITO: collegato (tentativo $attempt). Ora premi Scarica campioni.")
                return
            } catch (e: Exception) {
                lastErr = e.message ?: e.toString()
                status("Tentativo $attempt fallito: $lastErr")
                if (attempt < 4) { try { Thread.sleep(3000) } catch (ie: InterruptedException) { } }
            }
        }
        status("ERRORE al passo 4 (scambio token) dopo 4 tentativi: $lastErr\nIl codice ricevuto resta salvato: premi Collega entro 10 minuti e riprovo lo scambio senza rifare il consenso.")
    }

    private fun refreshAccessToken(ctx: Context): Boolean {
        val p = prefs(ctx)
        val refresh = p.getString("refresh", "") ?: ""
        if (refresh.isEmpty()) return false
        return try {
            val form = "client_id=${enc(p.getString("cid", "") ?: "")}" +
                "&client_secret=${enc(p.getString("csec", "") ?: "")}" +
                "&refresh_token=${enc(refresh)}&grant_type=refresh_token"
            saveTokens(ctx, tokenPost(form))
            true
        } catch (e: Exception) {
            status("Dettaglio rinnovo: ${e.message}")
            false
        }
    }

    private val apiTypes = mapOf(
        "steps" to "interval", "distance" to "interval", "active-minutes" to "interval",
        "active-zone-minutes" to "interval", "active-energy-burned" to "interval",
        "total-calories" to "interval", "floors" to "interval", "sedentary-period" to "interval",
        "time-in-heart-rate-zone" to "interval", "swim-lengths-data" to "interval",
        "altitude" to "interval", "basal-energy-burned" to "interval", "activity-level" to "interval",
        "heart-rate" to "sample", "heart-rate-variability" to "sample",
        "oxygen-saturation" to "sample", "vo2-max" to "sample", "run-vo2-max" to "sample",
        "respiratory-rate-sleep-summary" to "sample", "weight" to "sample", "body-fat" to "sample",
        "blood-glucose" to "sample", "core-body-temperature" to "sample",
        "height" to "sample", "bmi" to "sample", "nutrition-log" to "sample",
        "daily-resting-heart-rate" to "daily", "daily-heart-rate-variability" to "daily",
        "daily-oxygen-saturation" to "daily", "daily-respiratory-rate" to "daily",
        "daily-heart-rate-zones" to "daily", "daily-vo2-max" to "daily",
        "daily-sleep-temperature-derivations" to "daily",
        "sleep" to "session", "exercise" to "session",
        "irregular-rhythm-notification" to "session", "electrocardiogram" to "session",
        "hydration-log" to "session"
    )

    /** Scarica tutti i tipi; ritorna (testo per l'utente, sommario JSON). */
    // Tracce TCX degli allenamenti: percorso GPS + battito punto per punto.
    // Endpoint ufficiale: dataPoints/{id}:exportExerciseTcx?alt=media
    // (senza alt=media risponde un JSON con il TCX incapsulato).
    suspend fun exportTcx(ctx: Context): String = withContext(Dispatchers.IO) {
        if (!refreshAccessToken(ctx)) return@withContext "API non collegata: prima COLLEGA GOOGLE in questa pagina."
        val token = prefs(ctx).getString("access", "") ?: ""
        val dir = File(ctx.filesDir, "api_out").apply { mkdirs() }
        val exFile = File(dir, "exercise.json")
        if (!exFile.exists()) return@withContext "Nessun elenco allenamenti: prima premi SCARICA TUTTI I DATI API."
        val raw = try { exFile.readText() } catch (e: Exception) { "" }
        val ids = Regex("\"name\"\\s*:\\s*\"users/me/dataTypes/exercise/dataPoints/([^\"]+)\"").findAll(raw)
            .map { it.groupValues[1] }.distinct().take(5).toList()
        if (ids.isEmpty()) return@withContext "Nessun ID allenamento trovato nel download salvato."
        val tcxDir = File(dir, "tcx").apply { mkdirs() }
        val sb = StringBuilder("TRACCE TCX (ultimi ${ids.size} allenamenti)\n")
        var ok = 0
        for (id in ids) {
            try {
                val u = "https://health.googleapis.com/v4/users/me/dataTypes/exercise/dataPoints/${enc(id)}:exportExerciseTcx?alt=media"
                val conn = URL(u).openConnection() as HttpURLConnection
                conn.setRequestProperty("Authorization", "Bearer $token")
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
                if (code in 200..299 && body.contains("<Trackpoint>")) {
                    File(tcxDir, "$id.tcx").writeText(body)
                    val punti = Regex("<Trackpoint>").findAll(body).count()
                    val gps = Regex("<LatitudeDegrees>").findAll(body).count()
                    sb.append("· ${id.take(14)}…: $punti punti, GPS su $gps\n")
                    ok++
                } else {
                    val breve = body.replace("\n", " ").take(120)
                    sb.append("· ${id.take(14)}…: HTTP $code ${if (breve.contains("PERMISSION") || code == 403) "(manca lo scope posizione: ricollega Google)" else breve}\n")
                }
            } catch (e: Exception) { sb.append("· ${id.take(14)}…: errore ${e.message}\n") }
        }
        sb.append(if (ok > 0) "Tracce salvate nell'app (api_out/tcx)." else "Nessuna traccia scaricata.")
        try { File(dir, "tcx_report.txt").writeText(sb.toString()) } catch (e: Exception) { }
        sb.toString()
    }

    suspend fun fetchLight(ctx: Context): Pair<String, JSONObject> =
        fetchAll(ctx, setOf("steps", "heart-rate", "oxygen-saturation", "exercise", "sleep", "daily-sleep-temperature-derivations", "daily-resting-heart-rate"))

    suspend fun fetchAll(ctx: Context, only: Set<String>? = null): Pair<String, JSONObject> {
        val p = prefs(ctx)
        var token = p.getString("access", "") ?: ""
        if (token.isEmpty()) return "Prima collega Google (pulsante Collega)." to JSONObject()
        val age = System.currentTimeMillis() - p.getLong("access_ts", 0L)
        if (age > 50 * 60 * 1000L) {
            val ok = withContext(Dispatchers.IO) { refreshAccessToken(ctx) }
            if (ok) token = p.getString("access", "") ?: token
            else return "Rinnovo del token fallito: premi Collega e rifai il consenso." to JSONObject()
        }
        val dir = File(ctx.filesDir, "api_out").apply { mkdirs() }
        val summary = JSONObject()
        val sb = StringBuilder()
        withContext(Dispatchers.IO) {
            for ((type, _) in apiTypes) {
                if (only != null && type !in only) continue
                val pageSize = if (type == "sleep" || type == "exercise") 25 else 1000
                var pageToken: String? = null
                var total = 0
                var httpCode = 0
                var errMsg = ""
                val pages = JSONArray()
                try {
                    var page = 0
                    do {
                        val u = StringBuilder("https://health.googleapis.com/v4/users/me/dataTypes/$type/dataPoints?pageSize=$pageSize")
                        if (!pageToken.isNullOrEmpty()) u.append("&pageToken=").append(enc(pageToken!!))
                        val conn = URL(u.toString()).openConnection() as HttpURLConnection
                        conn.setRequestProperty("Authorization", "Bearer $token")
                        httpCode = conn.responseCode
                        val body = (if (httpCode in 200..299) conn.inputStream else conn.errorStream)
                            ?.bufferedReader()?.readText() ?: ""
                        if (page == 0) File(dir, "$type.json").writeText(body)
                        if (page == 0 && type == "oxygen-saturation" && httpCode in 200..299) salvaSpo2(dir, body)
                        if (page == 0 && type == "daily-sleep-temperature-derivations" && httpCode in 200..299) salvaTemp(dir, body)
                        if (httpCode !in 200..299) {
                            errMsg = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body.take(160) } catch (e: Exception) { body.take(160) }
                            break
                        }
                        val jo = JSONObject(body)
                        val arr = jo.optJSONArray("dataPoints")
                        total += arr?.length() ?: 0
                        pages.put(arr?.length() ?: 0)
                        pageToken = jo.optString("nextPageToken").ifEmpty { null }
                        page++
                    } while (pageToken != null && page < 5)
                    summary.put(type, JSONObject().put("http", httpCode).put("points", total).put("pages", pages).put("error", errMsg))
                    sb.append("$type: http $httpCode, punti $total${if (errMsg.isNotEmpty()) " - $errMsg" else ""}\n")
                } catch (e: Exception) {
                    summary.put(type, JSONObject().put("error", e.message))
                    sb.append("$type: ERRORE ${e.message}\n")
                }
            }
        }
        return (sb.toString() + "\nGrezzi salvati in ${dir.absolutePath}") to summary
    }

    // Estrae l'ultimo SpO2 dal grezzo API e lo salva per la dashboard:
    // in Health Connect Google non scrive l'ossigenazione, arriva solo da API.
    private fun salvaSpo2(dir: File, body: String) {
        try {
            val value = Regex("\"percentage\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").findAll(body)
                .map { it.groupValues[1].toDouble() }.lastOrNull()
                ?: Regex("\"oxygenSaturation\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").findAll(body)
                    .map { it.groupValues[1].toDouble() }.lastOrNull()
                ?: return
            val ts = Regex("\"physicalTime\"\\s*:\\s*\"([^\"]+)\"").findAll(body)
                .map { it.groupValues[1] }.maxOrNull() ?: ""
            File(dir, "spo2_last.txt").writeText("$value|$ts")
        } catch (e: Exception) { }
    }

    // Temperatura notturna ASSOLUTA dall'API (l'app Google mostra solo il
    // delta): valore, baseline e data della notte piu' recente nel grezzo.
    private fun salvaTemp(dir: File, body: String) {
        try {
            val v = Regex("\"nightlyTemperatureCelsius\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").findAll(body)
                .map { it.groupValues[1] }.lastOrNull() ?: return
            val b = Regex("\"[a-zA-Z]*[Bb]aseline[a-zA-Z]*\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").findAll(body)
                .map { it.groupValues[1] }.lastOrNull() ?: ""
            val dm = Regex("\"year\"\\s*:\\s*(\\d{4})\\D+\"month\"\\s*:\\s*(\\d{1,2})\\D+\"day\"\\s*:\\s*(\\d{1,2})").findAll(body).lastOrNull()
            val data = if (dm != null) "${dm.groupValues[3].padStart(2, '0')}/${dm.groupValues[2].padStart(2, '0')}/${dm.groupValues[1]}" else ""
            File(dir, "temp_last.txt").writeText("$v|$b|$data")
        } catch (e: Exception) { }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
