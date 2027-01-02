package it.yoghi.remote

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Remote 3.50 (SPEC-350 punto B, chiude R19): tempi di
 * esecuzione di OGNI comando, non solo dei passi del batch
 * (3.11). Archivio dedicato stile StatsStore: anello su file
 * in filesDir con voci (epoch, tipo, ms), tetto 500 voci.
 *
 * NIENTE eventi in scatola nera per questo: la scatola ha un
 * tetto di 200 eventi e i tempi la inondano — qui vive solo la
 * misura, letta da status2 nella chiave `cmd_timings` come
 * aggregato per tipo sulle ultime 24 ore {n, avg_ms, max_ms}.
 * Ogni registrazione e' best-effort: un errore di scrittura
 * non deve mai disturbare l'esecuzione del comando misurato.
 */
object TimingStore {

    private const val FILE_NAME = "cmd_timings.json"
    private const val MAX_ENTRIES = 500
    private const val DAY_MS = 24 * 3600_000L

    private fun file(ctx: Context) = File(ctx.filesDir, FILE_NAME)

    private fun read(ctx: Context): JSONArray = try {
        val f = file(ctx)
        if (f.exists()) JSONArray(f.readText()) else JSONArray()
    } catch (t: Throwable) {
        JSONArray()
    }

    @Synchronized
    fun record(ctx: Context, type: String, ms: Long) {
        try {
            val arr = read(ctx)
            val kept = JSONArray()
            // Anello: si tengono le ultime MAX_ENTRIES-1 voci
            // e si accoda la nuova (la piu' vecchia esce).
            val start = maxOf(0, arr.length() - (MAX_ENTRIES - 1))
            for (i in start until arr.length()) {
                val e = arr.optJSONArray(i) ?: continue
                kept.put(e)
            }
            kept.put(
                JSONArray()
                    .put(System.currentTimeMillis())
                    .put(type)
                    .put(ms)
            )
            file(ctx).writeText(kept.toString())
        } catch (t: Throwable) {
            // la misura non deve mai disturbare l'esecuzione
        }
    }

    /** Aggregato per tipo sulle ultime 24 ore: {n, avg_ms, max_ms}. */
    fun summary24h(ctx: Context): JSONObject {
        val out = JSONObject()
        try {
            val now = System.currentTimeMillis()
            val arr = read(ctx)
            // tipo -> [n, somma ms, max ms]
            val acc = mutableMapOf<String, LongArray>()
            for (i in 0 until arr.length()) {
                val e = arr.optJSONArray(i) ?: continue
                if (now - e.optLong(0) > DAY_MS) continue
                val a = acc.getOrPut(e.optString(1)) { longArrayOf(0, 0, 0) }
                val ms = e.optLong(2)
                a[0]++
                a[1] += ms
                if (ms > a[2]) a[2] = ms
            }
            for ((type, a) in acc) {
                out.put(
                    type,
                    JSONObject()
                        .put("n", a[0])
                        .put("avg_ms", if (a[0] > 0) a[1] / a[0] else 0)
                        .put("max_ms", a[2])
                )
            }
        } catch (t: Throwable) {
            // status2 resta intero anche se l'anello e' illeggibile
        }
        return out
    }
}
