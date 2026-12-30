package it.yoghi.control.core

import java.net.HttpURLConnection
import java.net.URL

// L1 · Trasporto HTTP vero sopra WorkerClient (pattern EVO: Logic/HttpClient
// separati). Esegue una RichiestaWorker già pronta e restituisce stato, corpo
// e header grezzi: nessuna interpretazione qui (parser e logiche pure stanno
// in WorkerClient / ManifestoParser / PresidiParser).
// Regole: timeout brevi e dichiarati; redirect NON seguiti (una risposta 3xx
// è un fatto da riportare, non da inseguire in silenzio); il JWT vive solo
// nell'header della richiesta — mai in URL, mai in log, mai nel risultato.

/** Risposta grezza del trasporto. Gli header sono uniti per nome (vedi sotto). */
data class RispostaWorker(
    val httpStatus: Int,
    val body: String?,
    val headers: Map<String, String>,
)

/** Esito del trasporto: risposta ricevuta, oppure errore di rete dichiarato. */
sealed interface EsitoHttp {
    data class Risposta(val risposta: RispostaWorker) : EsitoHttp

    /** Nessuna risposta HTTP: motivo tecnico breve, senza dati di sessione. */
    data class ErroreRete(val motivo: String) : EsitoHttp
}

object WorkerHttp {

    private const val TIMEOUT_MS = 15_000

    fun esegui(richiesta: RichiestaWorker): EsitoHttp {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(richiesta.url).openConnection() as HttpURLConnection).apply {
                requestMethod = richiesta.method
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = false
                useCaches = false
                richiesta.headers.forEach { (nome, valore) -> setRequestProperty(nome, valore) }
                if (richiesta.body != null) {
                    doOutput = true
                    outputStream.use { it.write(richiesta.body.toByteArray(Charsets.UTF_8)) }
                }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            EsitoHttp.Risposta(RispostaWorker(status, body, unisciHeader(conn)))
        } catch (e: Exception) {
            // Solo classe+messaggio tecnico: mai header o URL con parametri.
            EsitoHttp.ErroreRete("${e.javaClass.simpleName}: ${e.message ?: "errore di rete"}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Header uniti per nome con valori separati da \n: i Set-Cookie multipli
     * restano tutti presenti nella stessa voce e WorkerClient sa ritrovarvi
     * il cookie di sessione (il suo valore firmato termina al primo «;»).
     */
    private fun unisciHeader(conn: HttpURLConnection): Map<String, String> {
        val out = linkedMapOf<String, String>()
        for ((nome, valori) in conn.headerFields) {
            if (nome == null || valori.isNullOrEmpty()) continue
            out[nome] = valori.joinToString("\n")
        }
        return out
    }
}
