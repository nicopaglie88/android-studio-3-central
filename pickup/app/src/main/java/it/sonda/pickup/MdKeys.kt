package it.sonda.pickup

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Via 5 — prova chiavi MobileData (canale diretto, protocollo 1028).
// L'utente incolla il token della sessione web Fitbit (il valore del cookie
// oauth_access_token, oppure il cookie intero): l'app chiama le API
// dispositivi Fitbit con quel token come Bearer, scarica l'elenco dei
// tracker e le chiavi MD di ciascuno (metodo pubblico scottrix/fitbit-md-keys,
// senza root). Le chiavi restano SOLO sul telefono (filesDir/md_keys.txt):
// non entrano in export ne' nelle istantanee del canale; nel canale viaggia
// solo la meta-informazione (id chiave, scadenza, tipo) in md_keys_meta.txt.
object MdKeys {

    fun savedToken(ctx: Context): String =
        ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE).getString("md_token", "") ?: ""

    fun extractToken(raw: String): String {
        val t = raw.trim()
        val marker = "oauth_access_token="
        val i = t.indexOf(marker)
        if (i >= 0) {
            val rest = t.substring(i + marker.length)
            return rest.split(';', ' ', '\n', '\t', '"', '\'')[0].trim()
        }
        return t.split(' ', '\n', '\t', '"', '\'')[0].trim()
    }

    private fun get(url: String, token: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 20_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Authorization", "Bearer $token")
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
        return code to body
    }

    private fun keyIdHex(v: Any?): String = when (v) {
        is Number -> "%08X".format(v.toLong())
        is String -> {
            val h = v.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
            if (h.isEmpty()) "????????" else h.padStart(8, '0')
        }
        else -> "????????"
    }

    private fun fmtScadenza(v: Any?): String = when (v) {
        is Number -> try {
            java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.ITALY).format(java.util.Date(v.toLong()))
        } catch (e: Exception) { v.toString() }
        is String -> v
        else -> "?"
    }

    suspend fun prova(ctx: Context, rawInput: String): String {
        val token = extractToken(rawInput)
        if (token.length < 20) return "Token troppo corto: incolla il valore del cookie oauth_access_token (o il cookie intero della sessione Fitbit)."
        ctx.getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putString("md_token", token).apply()
        val sb = StringBuilder()
        val lines = ArrayList<String>()
        val meta = ArrayList<String>()
        try {
            val (c1, b1) = withContext(Dispatchers.IO) { get("https://android-cdn-api.fitbit.com/1/user/-/devices.json", token) }
            sb.append("Elenco dispositivi: HTTP $c1\n")
            if (c1 !in 200..299) {
                sb.append("Risposta: ").append(b1.take(300)).append("\n")
                sb.append("Il token non e' stato accettato: ricopia il cookie da una sessione Fitbit fresca.")
                return sb.toString()
            }
            val devs = JSONArray(b1)
            sb.append("Dispositivi trovati: ").append(devs.length()).append("\n")
            for (i in 0 until devs.length()) {
                val d = devs.optJSONObject(i) ?: continue
                val id = d.optString("id")
                val nome = d.optString("deviceVersion").ifEmpty { d.optString("productName") }
                sb.append("• ").append(nome).append(" (id ").append(id.take(8)).append("…)\n")
                if (id.isEmpty()) continue
                val (c2, b2) = withContext(Dispatchers.IO) { get("https://android-cdn-api.fitbit.com/1/user/-/devices/device/$id/keys.json", token) }
                sb.append("  Chiavi: HTTP $c2\n")
                if (c2 !in 200..299) { sb.append("  ").append(b2.take(200)).append("\n"); continue }
                val kj = JSONObject(b2)
                val keyObjs = ArrayList<Pair<String, JSONObject>>()
                kj.optJSONObject("primaryKey")?.let { keyObjs.add("primaria" to it) }
                kj.optJSONObject("secondaryKey")?.let { keyObjs.add("secondaria" to it) }
                kj.optJSONArray("keys")?.let { arr -> for (k in 0 until arr.length()) arr.optJSONObject(k)?.let { keyObjs.add("chiave" to it) } }
                if (keyObjs.isEmpty()) { sb.append("  Struttura inattesa: ").append(b2.take(200)).append("\n"); continue }
                for ((etichetta, ko) in keyObjs) {
                    val b64 = ko.optString("key")
                    val kid = keyIdHex(ko.opt("keyId"))
                    val scad = fmtScadenza(ko.opt("expiration"))
                    val tipo = ko.optString("keyType", "?")
                    val hex = try {
                        Base64.decode(b64, Base64.DEFAULT).joinToString("") { "%02X".format(it) }
                    } catch (e: Exception) { "" }
                    if (hex.length == 32) {
                        lines.add("MD-$kid-00000000:$hex")
                        meta.add("dispositivo $nome · $etichetta · MD-$kid · scade $scad · tipo $tipo")
                        sb.append("  ✓ ").append(etichetta).append(": MD-").append(kid).append(", scade ").append(scad).append(", chiave ").append(hex.take(4)).append("… (salvata sul telefono)\n")
                    } else {
                        sb.append("  ✗ ").append(etichetta).append(": chiave non decodificata (").append(hex.length).append(" caratteri hex)\n")
                    }
                }
            }
        } catch (e: Exception) {
            sb.append("Errore: ").append(e.javaClass.simpleName).append(": ").append(e.message)
            return sb.toString()
        }
        if (lines.isNotEmpty()) {
            try {
                File(ctx.filesDir, "md_keys.txt").writeText(lines.joinToString("\n"))
                File(ctx.filesDir, "md_keys_meta.txt").writeText(meta.joinToString("\n"))
            } catch (e: Exception) { }
            sb.append("Fatto: ").append(lines.size).append(" chiavi salvate sul telefono. Ora manda un'istantanea dal Canale: Yoghi legge da li' id e scadenze (mai le chiavi).")
        } else {
            sb.append("Nessuna chiave valida ottenuta.")
        }
        return sb.toString()
    }
}
