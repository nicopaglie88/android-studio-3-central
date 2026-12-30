package it.yoghi.control.core

// L-NOTIF passo (a) · Repository condiviso per endpoint
// (SPECIFICHE-v1.md §11, verdetto chat 7 §8.3: sorgente dati condivisa,
// orologi indipendenti). Un unico punto di lettura per gli endpoint GET
// del Worker (/aggiornamenti, /presidi):
// - cache breve TTL ~30 s (la stessa finestra del sondaggio Sedi): dentro
//   la finestra, chiunque chieda (UI, sondaggio Sedi, giro notifiche)
//   riceve la risposta già letta — una sola chiamata per endpoint;
// - deduplicazione in volo: chiamate concorrenti sullo stesso endpoint
//   si accodano sul monitor e la seconda trova la cache appena riempita,
//   quindi parte UNA sola richiesta di rete per finestra;
// - si memorizzano SOLO risposte HTTP ricevute (anche di errore: sono un
//   fatto della finestra); gli errori di RETE non si memorizzano, così
//   un riprovo immediato può riuscire;
// - le chiamate di sessione (sign-in, token) NON passano di qui: non sono
//   dati condivisibili e non devono mai essere servite da cache.
// Gli scheduler restano separati (§8.3): questo repository non conosce
// né il sondaggio UI né WorkManager; fornisce solo la lettura condivisa.

/** Logica pura della cache: riuso solo dentro la finestra TTL. */
object RepositoryLogic {

    /** Finestra di riuso dichiarata in §11: ~30 secondi. */
    const val TTL_MS: Long = 30_000L

    /** true se una risposta letta a [lettaAtMs] è ancora riusabile a [nowMs]. */
    fun riusabile(lettaAtMs: Long, nowMs: Long): Boolean {
        val eta = nowMs - lettaAtMs
        return eta in 0..TTL_MS
    }
}

/**
 * Repository per endpoint GET autenticati. [esegui] è il trasporto
 * (di norma WorkerHttp.esegui); iniettabile per le prove su computer.
 * Thread-safe: il monitor serializza le letture dello stesso endpoint,
 * che è esattamente la deduplicazione in volo richiesta da §8.3.
 */
class RepositoryFonti(
    private val esegui: (RichiestaWorker) -> EsitoHttp = { WorkerHttp.esegui(it) },
) {

    private data class VoceCache(val esito: EsitoHttp, val lettaAtMs: Long)

    private val cache = mutableMapOf<String, VoceCache>()
    private val monitor = Any()

    /**
     * Legge [endpoint] (chiave logica, es. "aggiornamenti"/"presidi")
     * costruendo la richiesta con [costruisci] solo se serve davvero
     * una chiamata di rete. Restituisce null se la richiesta non è
     * costruibile (sessione non valida: decide il chiamante).
     */
    fun leggi(
        endpoint: String,
        nowMs: Long,
        costruisci: () -> RichiestaWorker?,
    ): EsitoHttp? {
        synchronized(monitor) {
            val voce = cache[endpoint]
            if (voce != null && RepositoryLogic.riusabile(voce.lettaAtMs, nowMs)) {
                return voce.esito
            }
            val richiesta = costruisci() ?: return null
            val esito = esegui(richiesta)
            if (esito is EsitoHttp.Risposta) {
                cache[endpoint] = VoceCache(esito, nowMs)
            } else {
                cache.remove(endpoint)
            }
            return esito
        }
    }

    /** Svuota la cache (es. dopo un nuovo accesso: sessione cambiata). */
    fun invalida() {
        synchronized(monitor) { cache.clear() }
    }
}
