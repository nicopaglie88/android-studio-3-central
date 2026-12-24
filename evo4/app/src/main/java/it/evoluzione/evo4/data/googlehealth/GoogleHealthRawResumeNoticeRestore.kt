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

    /** Compagni avviso all'apertura indipendenti dal primario (passo 454). */
    data class AtOpenNoticeCompanions(
        val secondary: String?,
    )

    /**
     * Passo 454 (fronte 1): COMPAGNI AVVISO ALL'APERTURA
     * INDIPENDENTI DAL PRIMARIO. Speculare al passo 453 per gli
     * esiti, trovato rileggendo ensureRawResumeNoticeRestoredAtOpen
     * in EvoluzioneViewModel alla luce dei passi 433/453: il
     * ripristino avvisi all'apertura USCIVA SUBITO quando l'avviso
     * primario era gia' presente (`if (ghRawResumeNoticeText !=
     * null) return`), quindi l'avviso secondario dello slot breve
     * (passo 433) non veniva calcolato affatto in quella sessione —
     * mentre il ripristino ESITI all'apertura (passi 434/435) ha
     * guardie separate per ogni compagno e nessun ritorno anticipato
     * sul primario. Qui il compagno ha la sua funzione pura, con le
     * regole del passo 433 invariate (entrambi gli slot con avviso,
     * sessione non toccata, mai duplicati o inventati), calcolabile
     * a prescindere dal primario: il chiamante assegna il primario
     * solo se assente e il compagno solo se assente. Il check del
     * passo 454 prova l'equivalenza totale con secondaryNoticeAtOpen
     * su ogni combinazione di record/finestre/sessione, e che il
     * compagno esiste anche quando l'avviso primario (noticeAtOpen)
     * e' presente.
     */
    fun noticeCompanionsAtOpen(
        sessionTouched: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): AtOpenNoticeCompanions = AtOpenNoticeCompanions(
        secondary = secondaryNoticeAtOpen(
            sessionTouched = sessionTouched,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
        ),
    )

    /** Fascio avviso completo all'apertura in un'unica scelta pura (passo 457). */
    data class AtOpenNoticeBundle(
        val primary: String?,
        val secondary: String?,
    )

    /**
     * Passo 457 (fronte 1): FASCIO AVVISO ALL'APERTURA IN
     * UN'UNICA SCELTA PURA, CON UN UNICO ISTANTE. Speculare
     * al passo 456 per gli esiti, difetto trovato rileggendo
     * ensureRawResumeNoticeRestoredAtOpen alla luce del
     * passo 454: primario (noticeAtOpen, passo 432) e
     * compagno (noticeCompanionsAtOpen, passo 454) venivano
     * ancora calcolati con DUE chiamate separate, e il
     * ViewModel campionava System.currentTimeMillis() DUE
     * VOLTE — un istante per il primario e un altro per il
     * compagno. Sul confine di stantio del record (passo
     * 420) le due scelte potevano divergere: primario scelto
     * come attuale con un istante e compagno valutato
     * stantio con l'altro, o viceversa — due dichiarazioni
     * incoerenti nella stessa riga. Qui primario e compagno
     * nascono da UNA sola funzione pura con UN solo istante:
     * regole 432 (primario) e 433 (compagno) invariate. Il
     * chiamante assegna primario e compagno solo se assenti.
     * Il check del passo 457 prova l'equivalenza totale con
     * noticeAtOpen + noticeCompanionsAtOpen a parita' di
     * istante su ogni combinazione di record/finestre/
     * sessione — mai avvisi duplicati o inventati.
     */
    fun noticeBundleAtOpen(
        sessionTouched: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): AtOpenNoticeBundle = AtOpenNoticeBundle(
        primary = noticeAtOpen(
            sessionTouched = sessionTouched,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
        ),
        secondary = noticeCompanionsAtOpen(
            sessionTouched = sessionTouched,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
        ).secondary,
    )

    /**
     * Passo 438 (fronte 1): AVVISO PRIMARIO DENTRO IL GIRO.
     * Anello residuo dei passi 432/437: dentro un giro l'avviso
     * veniva dal SOLO custode dello slot del giro
     * (holder.noticeFor): se quel custode era vuoto, l'avviso
     * dell'ALTRO slot — un parziale persistito in attesa di
     * ripresa, o il suo scarto dichiarato — spariva dalla
     * schermata proprio durante il giro, mentre all'apertura
     * (passo 432) sarebbe stato dichiarato. Qui la scelta e' la
     * stessa dell'apertura senza sessione toccata
     * ([noticeAtOpen]): precedenza allo storico, scarto e
     * stantio dichiarati, mai un avviso inventato. Il chiamante
     * la usa SOLO come ripiego quando l'avviso del custode del
     * giro e' nullo: l'avviso di sessione resta primario.
     */
    fun noticeInRound(
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? = noticeAtOpen(
        sessionTouched = false,
        shortRaw = shortRaw,
        historyRaw = historyRaw,
        shortDates = shortDates,
        historyDates = historyDates,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 438 (fronte 1): AVVISO SECONDARIO DENTRO IL GIRO.
     * Stesso anello per l'avviso secondario del passo 433: con
     * avvisi su entrambi gli slot, dentro un giro si vedeva solo
     * quello dello slot del giro e l'avviso dello slot breve
     * spariva. Qui valgono le regole dell'apertura senza
     * sessione toccata ([secondaryNoticeAtOpen]): entrambi gli
     * slot con avviso = avviso breve etichettato; altrimenti
     * null, mai un duplicato o un avviso inventato. Il
     * chiamante la usa nei giri dello slot STORICO, dove
     * l'avviso primario e' quello storico.
     */
    fun secondaryNoticeInRound(
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? = secondaryNoticeAtOpen(
        sessionTouched = false,
        shortRaw = shortRaw,
        historyRaw = historyRaw,
        shortDates = shortDates,
        historyDates = historyDates,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 439 (fronte 1): AVVISO DELLO SLOT STORICO NEI GIRI
     * DELLO SLOT BREVE. Anello residuo del passo 438: il
     * secondario dentro il giro si calcolava SOLO nei giri dello
     * slot storico (dove il primario e' lo storico e il breve fa
     * da secondario, passo 433). In un giro dello slot BREVE,
     * invece, con avvisi su entrambi gli slot l'avviso dello
     * slot storico spariva: il primario era l'avviso del custode
     * breve (o il ripiego 438, che con entrambi gli slot sceglie
     * gia' lo storico) e nessuna voce dichiarava lo storico come
     * informazione a se'. Qui torna SOLO quando entrambi gli
     * slot portano un avviso, etichettato «Avviso slot storico»:
     * ripresa dichiarata con pagine ed eta', scarto per altra
     * finestra dichiarato, record stantio = stantio dichiarato
     * (mai l'avviso vecchio mostrato come attuale). Un solo slot
     * con avviso o nessun record valido = null, mai un avviso
     * duplicato o inventato. Il chiamante la usa nei giri dello
     * slot breve, dove il primario non e' per costruzione lo
     * storico del custode.
     */
    fun historyNoticeInRound(
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? {
        slotNotice(shortRaw, shortDates, nowEpochMillis) ?: return null
        val historyNotice = slotNotice(historyRaw, historyDates, nowEpochMillis) ?: return null
        return "Avviso slot storico: $historyNotice"
    }

    /**
     * Passo 440 (fronte 1): AVVISO SECONDARIO DELLO SLOT BREVE
     * NEI GIRI DELLO SLOT BREVE QUANDO IL PRIMARIO E' IL
     * RIPIEGO CROSS-SLOT. Anello residuo dei passi 438/439: in un giro
     * dello slot breve il secondario breve si calcolava SOLO
     * nei giri storici (438). Se in un giro breve il custode
     * dello slot non dichiara nulla e il primario arriva dal
     * ripiego cross-slot del passo 438 — che con avvisi su
     * entrambi gli slot sceglie lo STORICO per precedenza —
     * l'avviso dello slot breve (ripresa azionabile o scarto
     * dichiarato) spariva in silenzio, mentre all'apertura
     * (passo 433) sarebbe stato dichiarato come secondario.
     * Qui valgono le regole del passo 433 senza sessione
     * toccata ([secondaryNoticeAtOpen]): entrambi gli slot
     * con avviso = avviso breve etichettato «Avviso slot
     * breve»; altrimenti null, mai un duplicato o un avviso
     * inventato. Il chiamante la usa nei giri dello slot
     * breve SOLO quando l'avviso del custode breve e' nullo
     * (primario = ripiego storico): se il custode dichiara,
     * il suo avviso E' gia' il primario e un secondario breve
     * lo duplicherebbe.
     */
    fun secondaryNoticeInShortRound(
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): String? = secondaryNoticeAtOpen(
        sessionTouched = false,
        shortRaw = shortRaw,
        historyRaw = historyRaw,
        shortDates = shortDates,
        historyDates = historyDates,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 441 (fronte 1): AVVISO DELLO SLOT STORICO NEI GIRI
     * BREVI SENZA DUPLICATI. Difetto trovato rileggendo il
     * percorso dei passi 438-440: in un giro dello slot breve
     * col custode breve vuoto, l'avviso primario dentro il giro
     * arriva dal ripiego cross-slot del passo 438, che con
     * avvisi su entrambi gli slot sceglie gia' lo STORICO; il
     * passo 439 calcolava pero' ANCHE «Avviso slot storico»
     * con lo stesso testo, e la stessa informazione compariva
     * due volte nella riga grezzi. Qui l'avviso storico
     * etichettato torna SOLO quando il primario del giro e'
     * l'avviso del custode breve (shortHolderNoticePresent):
     * in quel caso lo storico e' informazione aggiuntiva, come
     * al passo 439. Se il custode breve non dichiara nulla, il
     * primario e' gia' lo storico del ripiego e qui torna null:
     * mai un avviso duplicato. Negli altri casi valgono le
     * regole del passo 439 ([historyNoticeInRound]).
     */
    fun historyNoticeInShortRound(
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
        shortHolderNoticePresent: Boolean,
    ): String? {
        if (!shortHolderNoticePresent) return null
        return historyNoticeInRound(shortRaw, historyRaw, shortDates, historyDates, nowEpochMillis)
    }

    /** Avvisi dentro un giro (passo 443): primario, secondario breve e storico, o tutti null. */
    data class InRoundNoticeBundle(
        val primary: String?,
        val secondary: String?,
        val history: String?,
    )

    /**
     * Passo 443 (fronte 1): AVVISI DENTRO IL GIRO CON GUARDIA
     * DI SESSIONE. Difetto trovato rileggendo il percorso dei
     * passi 438-441 alla luce del passo 442: gli esiti dentro il
     * giro hanno la guardia di sessione (442), gli AVVISI dentro
     * il giro no — i wrapper 438/439/440/441 passavano
     * sessionTouched = false fisso, mentre all'apertura la
     * guardia c'e' (passo 432, stessa bandiera di sessione usata
     * in EvoluzioneViewModel anche per gli avvisi). Scenario
     * reale: un primo giro tocca la sessione e supera gli avvisi
     * persistiti (ripresa completata o scartata nel giro); un
     * giro successivo dell'altro slot, col custode che non
     * dichiara nulla, ricalcolava primario, secondario e
     * storico dai record persistiti, resuscitando un avviso che
     * la sessione corrente aveva gia' superato. Qui la scelta
     * e' pura e completa: sessione toccata = fascio tutto null
     * (valgono gli avvisi di sessione, mai il persistito);
     * sessione non toccata = le regole dei passi 438-441
     * invariate — primario dal ripiego cross-slot, secondario
     * breve etichettato, storico etichettato SOLO col primario
     * del custode breve (dedup del passo 441) — mai avvisi
     * inventati o duplicati.
     */
    fun noticeBundleInRound(
        sessionTouched: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
        shortHolderNoticePresent: Boolean,
    ): InRoundNoticeBundle {
        if (sessionTouched) return InRoundNoticeBundle(null, null, null)
        return InRoundNoticeBundle(
            primary = noticeInRound(shortRaw, historyRaw, shortDates, historyDates, nowEpochMillis),
            secondary = secondaryNoticeInRound(shortRaw, historyRaw, shortDates, historyDates, nowEpochMillis),
            history = historyNoticeInShortRound(
                shortRaw, historyRaw, shortDates, historyDates, nowEpochMillis, shortHolderNoticePresent,
            ),
        )
    }

    /** Avvisi dentro un giro per lo slot del giro (passo 444): solo cio' che il giro deve assegnare. */
    data class SlotNoticeBundle(
        val primary: String?,
        val secondary: String?,
        val history: String?,
    )

    /**
     * Passo 444 (fronte 1): FASCIO AVVISI CONSAPEVOLE DELLO SLOT
     * DEL GIRO. Difetto trovato rileggendo il sito di chiamata
     * del passo 443 in EvoluzioneViewModel: il fascio 443
     * restituiva anche valori che il chiamante doveva ricordarsi
     * di IGNORARE a seconda dello slot e del custode (il
     * secondario breve in un giro breve col custode che dichiara
     * duplicherebbe il primario del custode; lo storico
     * etichettato in un giro storico duplicherebbe il primario
     * storico), e le condizioni di assegnazione 438-441 vivevano
     * sparse e non testate nel ViewModel. Qui la scelta e' pura
     * e completa per slot:
     * - sessione toccata = fascio tutto null (guardia 443);
     * - primario = ripiego cross-slot 438 SOLO se il custode
     *   dello slot non dichiara nulla (se dichiara, il suo
     *   avviso resta il primario e qui torna null);
     * - secondario breve etichettato (433): nei giri storici
     *   sempre (se entrambi gli slot portano un avviso); nei
     *   giri brevi SOLO col custode breve vuoto (passo 440) —
     *   col custode che dichiara, il breve e' gia' il primario
     *   e un secondario breve lo duplicherebbe;
     * - storico etichettato (439/441): SOLO nei giri brevi e
     *   SOLO col primario del custode breve; nei giri storici
     *   lo storico e' gia' primario o ripiego, mai duplicato;
     * - mai avvisi inventati: senza avvisi su entrambi gli slot
     *   secondario e storico restano null.
     */
    fun noticeBundleInRoundForSlot(
        sessionTouched: Boolean,
        isHistory: Boolean,
        shortHolderNoticePresent: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): SlotNoticeBundle {
        if (sessionTouched) return SlotNoticeBundle(null, null, null)
        val base = noticeBundleInRound(
            sessionTouched = false,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
            shortHolderNoticePresent = shortHolderNoticePresent,
        )
        return SlotNoticeBundle(
            primary = if (shortHolderNoticePresent) null else base.primary,
            secondary = if (isHistory || !shortHolderNoticePresent) base.secondary else null,
            history = if (isHistory) null else base.history,
        )
    }

    /**
     * Passo 450 (fronte 1): FASCIO AVVISI CONSAPEVOLE DI
     * ENTRAMBI I CUSTODI. Difetto di contratto trovato
     * rileggendo il sito di chiamata del passo 444 in
     * EvoluzioneViewModel: [noticeBundleInRoundForSlot]
     * dichiara il parametro come presenza dell'avviso del
     * custode BREVE, ma il ViewModel gli passava la presenza
     * dell'avviso del custode DEL GIRO (currentNotice) — nei
     * giri dello slot STORICO i due valori sono DIVERSI: il
     * primario veniva soppresso dalla presenza del custode
     * storico mentre la dedup dello storico (passo 441, dentro
     * il fascio base) veniva decisa dalla presenza sbagliata.
     * Oggi l'effetto a schermo e' mascherato (nei giri storici
     * lo storico etichettato e' scartato e il primario del
     * custode e' gia' in riga), ma il contratto della funzione
     * pura e' falso per il suo stesso parametro e ogni futuro
     * uso del fascio erediterebbe la confusione. Qui i due
     * fatti sono parametri distinti e ognuno decide la sua
     * regola:
     * - primario = ripiego cross-slot 438 SOLO se il custode
     *   DEL GIRO non dichiara nulla (roundHolderNoticePresent);
     * - dedup dello storico etichettato (441) e secondario
     *   breve nei giri brevi (440) dipendono dal custode BREVE
     *   (shortHolderNoticePresent), in qualunque giro;
     * - secondario breve nei giri storici = sempre (433);
     * - storico etichettato = mai nei giri storici;
     * - sessione toccata = fascio tutto null (guardia 443);
     * - mai avvisi inventati.
     * [noticeBundleInRoundForSlot] resta per compatibilita'
     * coi check dei passi precedenti: equivale a questa con
     * i due flag coincidenti (giri brevi).
     */
    fun noticeBundleInRoundForSlots(
        sessionTouched: Boolean,
        isHistory: Boolean,
        roundHolderNoticePresent: Boolean,
        shortHolderNoticePresent: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): SlotNoticeBundle {
        if (sessionTouched) return SlotNoticeBundle(null, null, null)
        val base = noticeBundleInRound(
            sessionTouched = false,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
            shortHolderNoticePresent = shortHolderNoticePresent,
        )
        return SlotNoticeBundle(
            primary = if (roundHolderNoticePresent) null else base.primary,
            secondary = if (isHistory || !shortHolderNoticePresent) base.secondary else null,
            history = if (isHistory) null else base.history,
        )
    }

    /**
     * Passo 451 (fronte 1): FASCIO AVVISI PER IL GIRO DELLO
     * SLOT STORICO SENZA FLAG BREVE. Fatto verificato
     * rileggendo [noticeBundleInRoundForSlots] e provato dal
     * check host del passo 451: nei giri dello slot STORICO
     * l'esito del fascio NON dipende dal flag del custode
     * breve — il secondario breve nei giri storici vale
     * sempre (regola 433), lo storico etichettato e' sempre
     * scartato, il primario dipende solo dal custode del
     * giro. Eppure il sito di chiamata del passo 450
     * calcolava quel flag interrogando il custode breve LIVE
     * sulla sua finestra: un'interrogazione inutile e
     * fuorviante, perche' quel custode e' ripristinato dal
     * suo record solo se un giro breve e' gia' partito in
     * questa sessione (ensureRawResumeRestored ripristina
     * solo il custode dello slot del giro) — in una sessione
     * che parte dal giro storico il flag sarebbe «custode
     * breve muto» anche con un record breve valido, e un
     * futuro uso del fascio potrebbe prenderlo per vero.
     * Qui il giro storico ha la sua funzione SENZA flag
     * breve: primario dal ripiego solo col custode storico
     * vuoto, secondario breve con le regole 433, storico
     * etichettato mai, guardia di sessione 443. Il check del
     * passo 451 prova che l'esito e' IDENTICO a
     * [noticeBundleInRoundForSlots] con flag breve vero e
     * con flag breve falso, su ogni combinazione di record:
     * il flag breve nei giri storici non decide nulla e non
     * va ne' calcolato ne' passato.
     */
    /**
     * Passo 459 (fronte 1): FASCIO AVVISI DENTRO IL GIRO DA
     * UN'UNICA SCELTA PURA CON UN UNICO ISTANTE, PER
     * ENTRAMBI GLI SLOT. Speculare al passo 458 per gli
     * esiti, difetto trovato rileggendo runRawRound: il
     * fascio avvisi dentro il giro era ancora DUE chiamate
     * separate scelte dal ViewModel con un if sullo slot
     * (noticeBundleInHistoryRound nei giri storici,
     * noticeBundleInRoundForSlots nei giri brevi), ognuna
     * col suo System.currentTimeMillis() campionato nel
     * ramo — la scelta di slot e i due flag vivevano fuori
     * dalla logica pura, non testati, e un futuro ramo
     * poteva campionare un istante diverso dall'altro.
     * Qui primario, secondario breve e storico etichettato
     * nascono da UNA sola funzione pura con UN solo istante
     * e la scelta di slot DENTRO la funzione: giri storici
     * = regole del passo 451 (nessun flag breve); giri brevi
     * = regole del passo 450, dove il custode del giro E'
     * quello breve e i due flag coincidono col custode del
     * giro. Il check del passo 459 prova l'equivalenza
     * totale con le due funzioni precedenti a parita' di
     * istante su ogni combinazione di record/slot/custode/
     * sessione — mai avvisi duplicati o inventati.
     */
    fun noticeRestoreBundleInRound(
        sessionTouched: Boolean,
        isHistory: Boolean,
        roundHolderNoticePresent: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): SlotNoticeBundle = if (isHistory) {
        noticeBundleInHistoryRound(
            sessionTouched = sessionTouched,
            roundHolderNoticePresent = roundHolderNoticePresent,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
        )
    } else {
        noticeBundleInRoundForSlots(
            sessionTouched = sessionTouched,
            isHistory = false,
            roundHolderNoticePresent = roundHolderNoticePresent,
            shortHolderNoticePresent = roundHolderNoticePresent,
            shortRaw = shortRaw,
            historyRaw = historyRaw,
            shortDates = shortDates,
            historyDates = historyDates,
            nowEpochMillis = nowEpochMillis,
        )
    }

    fun noticeBundleInHistoryRound(
        sessionTouched: Boolean,
        roundHolderNoticePresent: Boolean,
        shortRaw: String?,
        historyRaw: String?,
        shortDates: List<String>,
        historyDates: List<String>,
        nowEpochMillis: Long,
    ): SlotNoticeBundle = noticeBundleInRoundForSlots(
        sessionTouched = sessionTouched,
        isHistory = true,
        roundHolderNoticePresent = roundHolderNoticePresent,
        shortHolderNoticePresent = false,
        shortRaw = shortRaw,
        historyRaw = historyRaw,
        shortDates = shortDates,
        historyDates = historyDates,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 452 (fronte 1): AVVISO PRIMARIO DENTRO IL GIRO
     * SENZA CANCELLAZIONE SILENZIOSA. Difetto trovato
     * rileggendo runRawRound alla luce dei passi 443-451:
     * il ViewModel assegnava il primario del giro dal solo
     * custode dello slot (ghRawResumeNoticeText =
     * currentNotice) PRIMA di calcolare il fascio, e il
     * fascio — che col custode vuoto fornisce il ripiego
     * cross-slot (passo 438) — viene calcolato SOLO se
     * almeno uno tra primario/secondario/storico manca
     * (guardia sui compagni). Scenario reale: primario
     * ripristinato all'apertura (passo 432) con ENTRAMBI i
     * compagni gia' presenti (secondario 433 e storico
     * etichettato da un giro precedente) e custode del giro
     * muto per questa finestra (es. record dello slot
     * stantio al ripristino, rifiutato dal custode ma
     * dichiarato STANTIO dai record): la guardia salta il
     * fascio, il primario pre-giro e' gia' stato sovrascritto
     * con null e sparisce in silenzio per il resto della
     * sessione, mentre i suoi due compagni restano in riga —
     * compagni senza primario, dichiarazione incoerente.
     * Qui la scelta e' pura e completa:
     * - custode del giro che dichiara = il suo avviso e' il
     *   primario (passo 421), il pre-giro e' superato;
     * - custode muto + fascio calcolato = vale il primario
     *   del fascio (ripiego cross-slot 438; null = nessun
     *   avviso per le finestre di questo giro, assenza
     *   dichiarata dal fascio stesso, non un silenzio);
     * - custode muto + fascio NON calcolato (guardia sui
     *   compagni gia' completi o loader assente) = il
     *   primario pre-giro RESTA: nessun elemento di questo
     *   giro lo ha superato, mai cancellato in silenzio;
     * - primario pre-giro null resta null, mai inventato.
     */
    fun primaryNoticeInRound(
        preRoundNotice: String?,
        holderNotice: String?,
        bundleComputed: Boolean,
        bundlePrimary: String?,
    ): String? = when {
        holderNotice != null -> holderNotice
        bundleComputed -> bundlePrimary
        else -> preRoundNotice
    }

    /** Compagni persistiti che restano validi DOPO un giro (passo 445). */
    data class RoundNoticeCompanions(
        val secondary: String?,
        val history: String?,
    )

    /**
     * Passo 445 (fronte 1): COMPAGNI AVVISI DOPO IL GIRO,
     * CONSAPEVOLI DELLO SLOT. Stesso difetto del passo 445 per
     * gli esiti, lato avvisi: a fine giro l'avviso primario e'
     * quello del giro (custode, passo 421), ma l'avviso
     * secondario dello slot breve (433/438) e l'avviso dello
     * slot storico (439), ripristinati dai record persistiti,
     * restavano mostrati anche quando il giro appena concluso
     * era DELLO SLOT a cui appartengono — un avviso superato
     * dal giro restava in riga come attuale. Regola per slot:
     * - giro dello slot STORICO: l'avviso storico etichettato
     *   e' superato dal giro (null); il secondario breve resta
     *   valido (il giro non tocca lo slot breve);
     * - giro dello slot BREVE: il secondario breve e' superato
     *   dal giro (null); l'avviso storico etichettato resta
     *   valido (il giro non tocca lo slot storico);
     * - compagni gia' null restano null, mai inventati.
     */
    fun companionsAfterRound(
        isHistory: Boolean,
        secondary: String?,
        history: String?,
    ): RoundNoticeCompanions = RoundNoticeCompanions(
        secondary = if (isHistory) secondary else null,
        history = if (isHistory) null else history,
    )

    /**
     * Passo 446 (fronte 1): AVVISO PRIMARIO DOPO IL GIRO. Difetto
     * trovato rileggendo runRawRound alla luce dei passi 422/445:
     * l'avviso primario e' quello del custode calcolato PRIMA del
     * giro (passo 421, serve a rendere visibile la decisione di
     * ripresa/scarto presa in quel giro), ma a fine giro restava
     * in riga invariato anche quando il giro aveva TENTATO la
     * ripresa: l'avviso diceva ancora «parziale in attesa di
     * ripresa alla pagina N» accanto all'esito del giro (passo
     * 422) che dichiarava la ripresa completata, di nuovo
     * parziale a un'altra pagina o fallita — due dichiarazioni
     * in contraddizione, e la pagina di ripresa dell'avviso era
     * quella VECCHIA, non quella del nuovo parziale che il
     * chiamante registra nel custode dopo il giro. Qui la
     * regola e' secca:
     * - ripresa tentata in questo giro = l'avviso pre-giro e'
     *   superato dall'esito del giro (null): vale l'esito 422 e,
     *   dal giro successivo, l'avviso del nuovo parziale;
     * - nessuna ripresa tentata (nessun candidato: giro da zero
     *   o scarto/stantio dichiarati dal custode) = l'avviso
     *   pre-giro resta, e' la dichiarazione del custode per
     *   questo giro e nulla lo ha superato;
     * - avviso gia' null resta null, mai inventato.
     */
    fun primaryNoticeAfterRound(
        resumeAttempted: Boolean,
        preRoundNotice: String?,
    ): String? = if (resumeAttempted) null else preRoundNotice

    /**
     * Passo 447 (fronte 1): AVVISO PRIMARIO DOPO IL GIRO,
     * CONSAPEVOLE DELLO SLOT. Difetto residuo del passo 446
     * trovato rileggendo runRawRound alla luce del passo 438:
     * il passo 446 azzera l'avviso primario a fine giro ogni
     * volta che il giro ha tentato la ripresa, ma l'avviso
     * primario in riga non e' sempre quello del custode dello
     * slot del giro: quando il custode non dichiara nulla, il
     * primario viene dal ripiego cross-slot (passo 438) ed e'
     * l'avviso persistito dell'ALTRO slot (parziale in attesa
     * di ripresa, scarto o STANTIO dichiarati). La ripresa
     * tentata in questo giro riguarda il candidato dello slot
     * del giro: non supera in alcun modo l'avviso dell'altro
     * slot, che il giro non ha toccato — azzerarlo lo faceva
     * sparire in silenzio fino al giro successivo. Regole:
     * - ripresa tentata e avviso primario DELLO SLOT del giro
     *   (custode che dichiara) = superato dall'esito del giro
     *   (regola 446, null);
     * - ripresa tentata ma avviso primario CROSS-SLOT (custode
     *   del giro vuoto, primario dal ripiego 438) = l'avviso
     *   dell'altro slot RESTA, nulla in questo giro lo supera;
     * - nessuna ripresa tentata = l'avviso resta (regola 446);
     * - avviso gia' null resta null, mai inventato.
     */
    /** Compagni avvisi dopo il giro consapevoli dell'origine in-giro (passo 448). */
    data class RoundNoticeCompanionsInRound(
        val secondary: String?,
        val history: String?,
    )

    /**
     * Passo 448 (fronte 1): COMPAGNI AVVISI DOPO IL GIRO
     * CONSAPEVOLI DELL'ORIGINE IN-GIRO. Difetto trovato
     * rileggendo runRawRound alla luce dei passi 440/445: la
     * regola 445 azzera a fine giro il compagno dello slot del
     * giro, ma l'avviso secondario breve in un giro breve col
     * custode vuoto viene assegnato DENTRO questo stesso giro
     * dal fascio 444 (regola del passo 440: primario dal
     * ripiego storico, secondario breve etichettato) — non e'
     * un compagno persistito superato dal giro, e' una
     * dichiarazione calcolata in questo giro, e la regola 445
     * lo azzerava subito: il passo 440 non arrivava mai a
     * schermo a fine giro. Regole:
     * - compagno assegnato DENTRO questo giro = resta, in
     *   qualunque slot (e' attuale per costruzione);
     * - compagno preesistente (ripristinato prima del giro)
     *   dello slot del giro = superato (regola 445, null);
     * - compagno preesistente dell'altro slot = resta (445);
     * - compagni gia' null restano null, mai inventati.
     */
    fun companionsAfterRoundInRoundAware(
        isHistory: Boolean,
        secondary: String?,
        history: String?,
        secondaryAssignedInRound: Boolean,
        historyAssignedInRound: Boolean,
    ): RoundNoticeCompanionsInRound = RoundNoticeCompanionsInRound(
        secondary = if (secondaryAssignedInRound || isHistory) secondary else null,
        history = if (historyAssignedInRound || !isHistory) history else null,
    )

    fun primaryNoticeAfterRoundForSlot(
        resumeAttempted: Boolean,
        preRoundNoticeFromRoundSlot: Boolean,
        preRoundNotice: String?,
    ): String? =
        if (resumeAttempted && preRoundNoticeFromRoundSlot) null else preRoundNotice

    private fun slotNotice(raw: String?, dates: List<String>, nowEpochMillis: Long): String? {
        val rec = GoogleHealthRawResumeStore.parse(raw) ?: return null
        return GoogleHealthRawResumeNotice.noticeFor(
            rec.toResult(), rec.dates, dates, rec.createdEpochMillis, nowEpochMillis,
        )
    }
}
