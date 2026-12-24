package it.evoluzione.evo4.data.googlehealth

/**
 * Passo 432 (fronte 1): AVVISO DI RIPRESA grezzi visibile
 * ALL'APERTURA di Evoluzione, senza dover lanciare un giro.
 *
 * Anello residuo dei passi 419-421: il record di ripresa e'
 * persistito (419), ha eta' e scadenza (420) e il suo avviso e'
 * dichiarato (421), ma l'avviso si calcolava SOLO dentro un giro
 * (runRawRound): aprendo Evoluzione dopo un riavvio, Nicola non
 * vedeva che un parziale era in attesa di ripresa — l'esito
 * persistito invece si ripristina gia' all'apertura (passo 424).
 * Qui la scelta e' pura, con le stesse regole del passo 424:
 *
 * - se in QUESTA sessione un giro ha gia' toccato la ripresa
 *   (sessionTouched), vale l'avviso di sessione: qui si torna
 *   null e il persistito non resuscita mai un avviso superato;
 * - l'avviso di ciascuno slot e' quello del passo 421 calcolato
 *   sul record persistito rivalidato dal parse del passo 419
 *   (record guasto = nessun avviso per quello slot): stessa
 *   finestra = ripresa dichiarata con pagine ed eta'; altra
 *   finestra = scarto dichiarato; record stantio = stantio
 *   dichiarato (testo del passo 420), mai silenzio;
 * - con entrambi gli slot che portano un avviso vince lo slot
 *   STORICO (precedenza del passo 424): e' il giro lungo che
 *   popola Home e analisi del mattino;
 * - nessun record valido = nessun avviso, mai uno inventato.
 */
object GoogleHealthRawResumeNoticeRestore {

    fun noticeAtOpen(
        sessionTouched: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return null
        val shortNotice = slotNotice(shortRaw, shortDates, nowEpochMillis)
        val historyNotice = slotNotice(historyRaw, historyDates, nowEpochMillis)
        if (shortNotice != null && historyNotice != null) return historyNotice
        return historyNotice ?: shortNotice
    }

    /**
     * Passo 433 (fronte 1): avviso SECONDARIO all'apertura. Il passo
     * 432 sceglie UN avviso primario (precedenza allo storico): con
     * avvisi su entrambi gli slot l'avviso dello slot breve spariva
     * in silenzio, anche se dichiarava una ripresa azionabile o uno
     * scarto. Qui torna l'avviso dell'altro slot, etichettato come
     * slot breve, SOLO quando entrambi gli slot portano un avviso e
     * la sessione non e' stata toccata da un giro; negli altri casi
     * null — mai un secondo avviso duplicato o inventato.
     */
    fun secondaryNoticeAtOpen(
        sessionTouched: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return null
        val shortNotice = slotNotice(shortRaw, shortDates, nowEpochMillis) ?: return null
        slotNotice(historyRaw, historyDates, nowEpochMillis) ?: return null
        return "Avviso slot breve: $shortNotice"
    }

    private fun slotNotice(raw: String?, dates: List<String>, nowEpochMillis: Long): String? {
        val rec = GoogleHealthRawResumeStore.parse(raw) ?: return null
        return GoogleHealthRawResumeNotice.noticeFor(
            rec.toResult(), rec.dates, dates, rec.createdEpochMillis, nowEpochMillis,
        )
    }
}
