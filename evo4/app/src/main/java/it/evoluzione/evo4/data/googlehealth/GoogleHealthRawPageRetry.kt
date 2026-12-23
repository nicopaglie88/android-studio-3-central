package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.sync.PagedHistorySyncLogic

/**
 * Resilienza per-pagina della lettura grezzi (passo 415, fronte 1 —
 * dal guasto PROVATO SUL CAMPO il 2026-12-23 sulla EVO4-723: la
 * lettura dello storico dai grezzi e' fallita 2 volte di fila alla
 * pagina 1 con «Nessuna risposta dal server (rete)» mentre dalla VM
 * Supabase rispondeva in ~0,6 s: percorso rete lato app instabile,
 * stesso pattern gia' osservato con la sonda — connessioni
 * app->supabase.co abortite mentre Chrome funziona. La sync pasti
 * paginata del passo 365 aveva gia' la resilienza; il giro grezzi no).
 *
 * Regole dichiarate:
 * - si ritenta SOLO il fallimento transitorio: nessuna risposta
 *   (status nullo, rete) o errore server 5xx. Mai 2xx (pagina buona),
 *   mai 401 (lo gestisce il rinnovo del passo 414, un livello sopra),
 *   mai 403/404/altri 4xx (rifiuti definitivi: RLS, tabella assente —
 *   ritentarli non cambia l'esito e nasconderebbe il guasto);
 * - al massimo [MAX_ATTEMPTS] tentativi per pagina, con attesa
 *   crescente deterministica condivisa con la sync pasti
 *   ([PagedHistorySyncLogic.retryDelayMs]: 1 s, 2 s, tetto 8 s);
 * - il progresso e' CONSERVATO dentro il giro: si ritenta solo la
 *   pagina fallita, le pagine gia' lette non si rileggono;
 * - esauriti i tentativi, l'esito fallito arriva alla sessione che lo
 *   dichiara (pagina e motivo): mai un successo presunto, mai pagine
 *   inventate oltre il guasto.
 */
object GoogleHealthRawPageRetry {

    /** Tentativi massimi per pagina, stessa soglia della sync pasti (passo 365). */
    const val MAX_ATTEMPTS: Int = PagedHistorySyncLogic.MAX_ATTEMPTS

    /** Transitorio = rete senza risposta o 5xx: solo questi possono guarire ritentando. */
    fun isTransient(httpStatus: Int?): Boolean =
        httpStatus == null || httpStatus in 500..599

    /**
     * True se dopo [attemptsUsed] tentativi su una pagina con esito
     * [httpStatus] se ne deve fare un altro: esito transitorio e
     * tetto non raggiunto. [attemptsUsed] parte da 1 (primo tentativo
     * gia' fatto).
     */
    fun shouldRetry(httpStatus: Int?, attemptsUsed: Int): Boolean =
        attemptsUsed in 1 until MAX_ATTEMPTS && isTransient(httpStatus)

    /** Attesa prima del ritentativo numero [attempt] (1 = primo ritentativo). */
    fun retryDelayMs(attempt: Int): Long = PagedHistorySyncLogic.retryDelayMs(attempt)
}
