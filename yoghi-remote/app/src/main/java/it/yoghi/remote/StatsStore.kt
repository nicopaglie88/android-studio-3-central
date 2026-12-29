package it.yoghi.remote

import android.content.Context
import org.json.JSONArray

/**
 * Registro eventi ultime 24 ore per la dashboard in app (Remote 3.5,
 * richiesta di Nicola 2026-12-29): quante attivazioni automatiche di
 * Yoghi (comandi wake / unlock_attempt), quante attivazioni di Nicola
 * (pressioni del tasto ACCENDI) e quanti minuti di attivita' remota.
 *
 * Gli eventi sono coppie [timestamp, tipo] in un'unica preferenza JSON,
 * potati a 24 ore a ogni scrittura. I minuti di attivita' si calcolano
 * dai comandi eseguiti (status2 ESCLUSO: e' la sonda di presenza della
 * guardia, non lavoro sul telefono): comandi vicini entro 10 minuti
 * formano una sessione; ogni sessione vale la sua durata + 1 minuto.
 */
object StatsStore {

    private const val FILE = "yoghi_remote_stats"
    private const val KEY_EVENTS = "events"
    private const val DAY_MS = 24 * 3600_000L
    private const val SESSION_GAP_MS = 10 * 60_000L
    private const val MAX_EVENTS = 4000

    @Synchronized
    private fun append(ctx: Context, kind: String) {
        val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val arr = try {
            JSONArray(prefs.getString(KEY_EVENTS, "[]"))
        } catch (t: Throwable) {
            JSONArray()
        }
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONArray(i) ?: continue
            if (now - e.optLong(0) <= DAY_MS) kept.put(e)
        }
        kept.put(JSONArray().put(now).put(kind))
        while (kept.length() > MAX_EVENTS) kept.remove(0)
        prefs.edit().putString(KEY_EVENTS, kept.toString()).apply()
    }

    fun logCommand(ctx: Context, type: String) = append(ctx, "cmd:$type")

    fun logNicolaActivation(ctx: Context) = append(ctx, "accendi")

    data class Summary(
        val yoghiActivations: Int,
        val nicolaActivations: Int,
        val remoteMinutes: Int
    )

    fun summary(ctx: Context): Summary {
        val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val arr = try {
            JSONArray(prefs.getString(KEY_EVENTS, "[]"))
        } catch (t: Throwable) {
            JSONArray()
        }
        var yoghi = 0
        var nicola = 0
        val cmdTimes = mutableListOf<Long>()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONArray(i) ?: continue
            val ts = e.optLong(0)
            if (now - ts > DAY_MS) continue
            when (val kind = e.optString(1)) {
                "accendi" -> nicola++
                "cmd:wake", "cmd:unlock_attempt" -> {
                    yoghi++
                    cmdTimes.add(ts)
                }
                else -> if (kind.startsWith("cmd:") && kind != "cmd:status2") cmdTimes.add(ts)
            }
        }
        cmdTimes.sort()
        var minutes = 0.0
        var sessionStart: Long? = null
        var prev: Long = 0
        for (ts in cmdTimes) {
            val start = sessionStart
            if (start == null || ts - prev > SESSION_GAP_MS) {
                if (start != null) minutes += (prev - start) / 60_000.0 + 1
                sessionStart = ts
            }
            prev = ts
        }
        if (sessionStart != null) minutes += (prev - sessionStart!!) / 60_000.0 + 1
        return Summary(yoghi, nicola, minutes.toInt())
    }
}
