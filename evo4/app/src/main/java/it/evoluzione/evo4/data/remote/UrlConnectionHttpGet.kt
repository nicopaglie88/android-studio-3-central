package it.evoluzione.evo4.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * [HttpGet] reale basato su HttpURLConnection (nessuna dipendenza extra):
 * usato su Android dal trasporto PostgREST quando la chiave per-progetto
 * sara' configurata. Timeout espliciti; su risposta non-2xx solleva
 * un'eccezione con il SOLO codice HTTP — corpo e header (che contengono
 * la chiave) non finiscono mai in messaggi d'errore o log.
 */
class UrlConnectionHttpGet(
    private val connectTimeoutMs: Int = 10_000,
    // Lettura 20 s (passo 365): le pagine storico sono piccole (10 pasti),
    // il margine copre la rete telefonica instabile osservata sul campo
    // senza tornare allo scarico monolitico che andava in timeout.
    private val readTimeoutMs: Int = 20_000,
) : HttpGet {
    override suspend fun get(url: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) throw IllegalStateException("HTTP $code da PostgREST")
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
}
