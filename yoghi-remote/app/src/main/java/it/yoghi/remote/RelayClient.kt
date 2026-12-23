package it.yoghi.remote

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Client HTTPS minimale verso il relay Cloudflare (header x-relay-secret). */
class RelayClient(private val baseUrl: String, private val secret: String) {

    data class Command(val id: String, val type: String, val params: JSONObject)

    private fun open(path: String, method: String): HttpURLConnection {
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("x-relay-secret", secret)
        return conn
    }

    /** Ritorna il prossimo comando in coda, o null se la coda e' vuota (204). */
    fun poll(): Command? {
        val conn = open("/poll", "GET")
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
        val conn = open("/result", "POST")
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code != 200) throw IllegalStateException("result HTTP $code")
        conn.inputStream.bufferedReader().readText() // consuma la risposta
    }
}
