package it.yoghi.remote

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Client HTTPS minimale verso il relay Cloudflare (header x-relay-secret). */
class RelayClient(private val baseUrl: String, private val secret: String) {

    data class Command(val id: String, val type: String, val params: JSONObject)

    private fun open(path: String, method: String, readTimeoutMs: Int): HttpURLConnection {
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 10_000
        conn.readTimeout = readTimeoutMs
        conn.setRequestProperty("x-relay-secret", secret)
        return conn
    }

    /**
     * Ritorna il prossimo comando in coda, o null se la coda e' vuota.
     * Relay 2.0: long-poll — chiede al server di trattenere la richiesta fino
     * a 20 s in attesa di un comando (consegna quasi istantanea, niente giri
     * a vuoto ogni 3 s). Timeout di lettura 35 s, sopra l'attesa massima.
     * Col vecchio relay il parametro wait viene ignorato e la risposta e'
     * immediata: il client resta compatibile.
     */
    /** Remote 3.15: ritiro immediato (wait=0) per il drain HTTP periodico. */
    fun pollNow(): Command? {
        val conn = open("/poll?wait=0", "GET", 8_000)
        val code = conn.responseCode
        if (code == 204) return null
        if (code != 200) throw IllegalStateException("pollNow HTTP $code")
        val text = conn.inputStream.bufferedReader().readText()
        val o = JSONObject(text)
        return Command(o.getString("id"), o.getString("type"), o.optJSONObject("params") ?: JSONObject())
    }

    fun poll(): Command? {
        val conn = open("/poll?wait=20", "GET", 35_000)
        val code = conn.responseCode
        if (code == 204) return null
        if (code != 200) throw IllegalStateException("poll HTTP $code")
        val text = conn.inputStream.bufferedReader().readText()
        val o = JSONObject(text)
        return Command(o.getString("id"), o.getString("type"), o.optJSONObject("params") ?: JSONObject())
    }

    fun postResult(id: String, ok: Boolean, message: String, screenshotB64: String?, uiTree: JSONObject?) {
        val body = JSONObject()
        body.put("id", id)
        body.put("ok", ok)
        body.put("message", message)
        if (screenshotB64 != null) body.put("screenshot_b64", screenshotB64)
        if (uiTree != null) body.put("ui_tree", uiTree)
        val conn = open("/result", "POST", 30_000)
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code != 200) throw IllegalStateException("result HTTP $code")
        conn.inputStream.bufferedReader().readText() // consuma la risposta
    }
}
