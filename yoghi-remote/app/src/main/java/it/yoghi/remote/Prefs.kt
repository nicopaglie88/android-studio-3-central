package it.yoghi.remote

import android.content.Context
import org.json.JSONObject

/** Configurazione locale dell'app: URL del relay e segreto condiviso. */
object Prefs {
    private const val FILE = "yoghi_remote_prefs"
    private const val KEY_URL = "relay_url"
    private const val KEY_SECRET = "relay_secret"
    private const val KEY_STATUS = "status"
    private const val KEY_EXECUTED_IDS = "executed_ids" // ordine di esecuzione, uno per riga
    private const val KEY_EXECUTED_RESULTS = "executed_results" // JSON: id -> [ok, message]
    private const val MAX_EXECUTED = 300

    const val DEFAULT_URL = "https://yoghi-remote-relay.nicopaglie.workers.dev"

    fun relayUrl(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

    fun secret(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_SECRET, "") ?: ""

    fun save(ctx: Context, url: String, secret: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, url.trim().trimEnd('/'))
            .putString(KEY_SECRET, secret.trim())
            .apply()
    }

    fun setStatus(ctx: Context, status: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_STATUS, status).apply()
    }

    fun status(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_STATUS, "Mai avviato") ?: "Mai avviato"

    // --- Dedup persistente dei comandi eseguiti (Remote 2.0) ---
    // Il relay riconsegna un comando se l'esito non arriva entro la lease:
    // senza dedup un tap potrebbe partire due volte. Qui restano gli id gia'
    // eseguiti e il loro esito: a una riconsegna l'app conferma l'esito
    // memorizzato SENZA rieseguire il comando.

    private fun executedIds(ctx: Context): MutableList<String> {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_EXECUTED_IDS, "") ?: ""
        return raw.split('\n').filter { it.isNotEmpty() }.toMutableList()
    }

    fun wasExecuted(ctx: Context, id: String): Boolean = executedIds(ctx).contains(id)

    /** Esito memorizzato di un comando gia' eseguito: (ok, message) o null. */
    fun executedResult(ctx: Context, id: String): Pair<Boolean, String>? {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_EXECUTED_RESULTS, "") ?: ""
        if (raw.isEmpty()) return null
        return try {
            val map = JSONObject(raw)
            if (!map.has(id)) null
            else {
                val arr = map.getJSONArray(id)
                Pair(arr.getBoolean(0), arr.getString(1))
            }
        } catch (t: Throwable) {
            null
        }
    }

    fun markExecuted(ctx: Context, id: String, ok: Boolean, message: String) {
        val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val ids = executedIds(ctx)
        if (!ids.contains(id)) ids.add(id)
        while (ids.size > MAX_EXECUTED) ids.removeAt(0)
        val map = try {
            JSONObject(prefs.getString(KEY_EXECUTED_RESULTS, "") ?: "")
        } catch (t: Throwable) {
            JSONObject()
        }
        map.put(id, org.json.JSONArray().put(ok).put(message))
        // pota anche la mappa agli id conservati
        val pruned = JSONObject()
        for (kept in ids) if (map.has(kept)) pruned.put(kept, map.get(kept))
        prefs.edit()
            .putString(KEY_EXECUTED_IDS, ids.joinToString("\n"))
            .putString(KEY_EXECUTED_RESULTS, pruned.toString())
            .apply()
    }
}
