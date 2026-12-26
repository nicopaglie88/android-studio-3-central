package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.data.remote.RefreshRequestStatus
import java.time.Instant

/**
 * Attesa attiva dell'«Aggiorna» e aggiornamento all'apertura — lotto 598
 * (richiesta di Nicola 2026-12-25 19:10: «aggiornare i dati alla mia
 * apertura o appena premo il tasto»; il giro prima si chiudeva solo
 * alla riapertura dell'app, provato sul campo 13:01→13:12).
 *
 * Regole:
 * - al tap su «Aggiorna», dopo la registrazione della richiesta
 *   on-demand, l'app CONTROLLA lo stato su Neon ogni [POLL_INTERVAL_MS]
 *   finche' la richiesta risulta completata, con tetto [MAX_WAIT_MS]:
 *   a completamento rilegge i dati e aggiorna le schermate SUL POSTO;
 *   a tetto scaduto dichiara «in arrivo», mai «aggiornato»;
 * - all'APERTURA l'app rilegge Health Connect e i dati Neon sul posto
 *   e registra la richiesta on-demand SOLO se l'ultimo dato server e'
 *   fermo da oltre [OPEN_STALE_THRESHOLD_MS] (2 ore) — mai una
 *   richiesta a ogni apertura con dati freschi;
 * - lo stato di attesa vive nella riga/card «Aggiorna» (testo di stato
 *   del tasto), mai come scritta di freschezza sulle sezioni dati.
 * Logica pura su istanti/millisecondi, verificabile su host.
 */
object RefreshWaitLogic {

    /** Intervallo tra due controlli di stato della richiesta: ~25 s. */
    const val POLL_INTERVAL_MS: Long = 25_000L

    /**
     * Tetto dell'attesa attiva: 25 minuti, poi stato onesto «in
     * arrivo». Lotto 601 (campo, build 880): il tetto da 15 minuti
     * scadeva PRIMA che il giro server in coda finisse (tap→dati
     * ~19+ min con due richieste in coda), e l'app restava ferma.
     */
    const val MAX_WAIT_MS: Long = 25 * 60_000L

    /**
     * Ogni quanti controlli di stato l'attesa fa anche una rilettura
     * sul posto (lotto 601): se il giro di UN'ALTRA richiesta porta
     * dati nuovi sul server mentre questa e' ancora in coda, le
     * schermate si aggiornano senza aspettare la propria richiesta
     * (campo 880: passi fermi a 8.956 mentre il server aveva 9.008
     * dal giro precedente gia' chiuso).
     */
    const val INTERIM_RELOAD_EVERY_POLLS: Int = 4

    /** Rilettura intermedia al controllo n. [pollCount] (1-based). */
    fun shouldInterimReload(pollCount: Int): Boolean =
        pollCount > 0 && pollCount % INTERIM_RELOAD_EVERY_POLLS == 0

    /** Soglia dichiarata per la richiesta automatica all'apertura: 2 ore. */
    const val OPEN_STALE_THRESHOLD_MS: Long = 2 * 3_600_000L

    enum class WaitAction { KEEP_WAITING, RELOAD_IN_PLACE, STOP_FAILED, STOP_TIMEOUT, STOP_UNKNOWN_CLOSED, STOP_UNREADABLE }

    /**
     * Lotto 628 (audit ottimizzazioni 2026-12-26, voce 4): letture di
     * stato consecutive non riuscite (null = rete/RLS/sessione) oltre
     * le quali l'attesa si CHIUDE con dichiarazione onesta invece di
     * restare «in corso» fino al tetto: se il canale di lettura e'
     * rotto, il server puo' aver gia' chiuso il giro e l'app non deve
     * dichiarare un'attesa che non sta verificando. 6 letture a
     * intervallo di polling (~25 s) = ~2,5 minuti di buio totale.
     */
    const val MAX_CONSECUTIVE_UNREADABLE_READS: Int = 6

    /**
     * Prossima azione dell'attesa: DONE = rileggi sul posto; FAILED =
     * fermati con dichiarazione; tetto raggiunto = fermati «in arrivo»;
     * PENDING e UNKNOWN senza handled_at continuano entro il tetto;
     * lettura non riuscita (null) continua solo fino a
     * [MAX_CONSECUTIVE_UNREADABLE_READS] fallimenti consecutivi (lotto 628).
     */
    fun nextAction(
        status: RefreshRequestStatus?,
        elapsedMs: Long,
        consecutiveUnreadableReads: Int = 0,
        handledAtIso: String? = null,
    ): WaitAction = when {
        status == RefreshRequestStatus.DONE -> WaitAction.RELOAD_IN_PLACE
        status == RefreshRequestStatus.FAILED -> WaitAction.STOP_FAILED
        // Lotto 628: handled_at valorizzato = il poller ha GIA'
        // chiuso il giro lato server; uno stato non riconosciuto ma
        // evaso non si attende fino al tetto, si dichiara chiuso.
        status == RefreshRequestStatus.UNKNOWN && !handledAtIso.isNullOrBlank() ->
            WaitAction.STOP_UNKNOWN_CLOSED
        consecutiveUnreadableReads >= MAX_CONSECUTIVE_UNREADABLE_READS ->
            WaitAction.STOP_UNREADABLE
        elapsedMs >= MAX_WAIT_MS -> WaitAction.STOP_TIMEOUT
        else -> WaitAction.KEEP_WAITING
    }

    /** Lotto 628: azione dal record intero (stato + handled_at). */
    fun nextActionForRecord(
        record: it.evoluzione.evo4.data.remote.RefreshRequestRecord?,
        elapsedMs: Long,
        consecutiveUnreadableReads: Int = 0,
    ): WaitAction =
        if (record == null) nextAction(null, elapsedMs, consecutiveUnreadableReads, null)
        else nextAction(record.status, elapsedMs, consecutiveUnreadableReads, record.handledAt)

    /** Lotto 628: testo a lettura di stato persistentemente non riuscita. */
    const val UNREADABLE_TEXT: String =
        "Aggiornamento: stato del giro non verificabile sul server (lettura di stato non riuscita piu' volte). " +
            "L'attesa si chiude qui, senza dichiarare «aggiornato»: i dati nuovi appariranno appena letti in app; " +
            "resta la cadenza automatica."


    /** Testo a tetto scaduto: in arrivo, NON aggiornato. */
    const val TIMEOUT_TEXT: String =
        "Aggiornamento ancora in arrivo: i fetcher non hanno completato entro 25 minuti. " +
            "I dati nuovi appariranno appena letti in app; resta la cadenza automatica."

    /** Testo mentre l'attesa attiva e' in corso (solo riga «Aggiorna»). */
    fun waitingText(elapsedMs: Long): String {
        val minutes = (elapsedMs / 60_000L).toInt()
        return if (minutes <= 0) "Aggiornamento in corso: controllo l'arrivo dei dati nuovi…"
        else "Aggiornamento in corso da $minutes min: controllo l'arrivo dei dati nuovi…"
    }

    /**
     * All'apertura serve la richiesta on-demand? Solo se l'ultimo dato
     * server (istante ISO dell'ultimo giro grezzi letto in app) e'
     * anteriore alla soglia rispetto a [nowIso]. Istante assente o non
     * leggibile = nessuna richiesta automatica (mai sparare alla cieca);
     * la rilettura locale all'apertura avviene comunque.
     */
    fun shouldRequestOnOpen(latestServerIso: String?, nowIso: String): Boolean {
        val latest = latestServerIso?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return false
        val now = runCatching { Instant.parse(nowIso) }.getOrNull() ?: return false
        return java.time.Duration.between(latest, now).toMillis() > OPEN_STALE_THRESHOLD_MS
    }

    /**
     * I dati locali coprono gia' oggi? I daily_values non portano un
     * istante di arrivo: la copertura per DATA e' il segnale onesto
     * disponibile — se l'ultimo giorno presente e' prima di oggi, il
     * server non ha ancora portato dati di oggi in app e all'apertura
     * la richiesta on-demand parte (una volta per sessione, guardia
     * nel ViewModel). Confronto ISO yyyy-MM-dd come stringhe.
     */
    fun dataCoversToday(latestSnapshotDateIso: String?, todayIso: String): Boolean =
        latestSnapshotDateIso != null && latestSnapshotDateIso >= todayIso
}
