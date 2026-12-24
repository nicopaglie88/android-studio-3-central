package it.evoluzione.evo4.data.googlehealth

/**
 * Passo 424 (fronte 1): scelta dell'esito di ripresa grezzi da
 * mostrare ALL'APERTURA di Evoluzione, senza dover lanciare un giro.
 *
 * Il passo 423 persiste l'esito per slot, ma lo ripristinava solo
 * dentro il primo giro della sessione: aprendo Evoluzione dopo un
 * riavvio, l'ultimo esito reale non si vedeva finche' Nicola non
 * toccava di nuovo la sincronizzazione. Qui la scelta e' pura:
 *
 * - se in QUESTA sessione un giro ha gia' fissato o cancellato
 *   l'esito (sessionTouched), vale il testo di sessione — anche
 *   null: il record persistito non resuscita mai un esito che la
 *   sessione corrente ha gia' superato;
 * - altrimenti, con un solo slot che porta un esito valido, si
 *   mostra quello;
 * - con entrambi gli slot validi vince lo slot STORICO: e' il giro
 *   lungo che popola Home e analisi del mattino, quindi l'esito
 *   che conta per sapere a che punto e' lo storico;
 * - nessun esito valido = nessun testo, mai uno inventato.
 *
 * I testi in ingresso sono gia' stati rivalidati dal parse del
 * passo 423 (record guasto = null a monte): qui non si riparla.
 */
object GoogleHealthRawResumeOutcomeRestore {

    const val STALE_TEXT: String =
        "Esito ripresa grezzi STANTIO dichiarato (passo 425): l'ultimo esito salvato ha oltre 7 giorni, non viene mostrato come attuale; vale solo un nuovo giro, mai un esito vecchio presunto fresco"

    /**
     * Passo 425: come [pick] ma con la scadenza onesta dell'esito
     * persistito (stessa soglia di 7 giorni del record di ripresa,
     * passo 420, via [GoogleHealthRawResumeAge.isStale]): uno slot
     * STANTIO non viene mostrato come esito attuale; se entrambi
     * gli slot sono stanti si dichiara lo stantio, mai silenzio ne'
     * un esito vecchio spacciato per fresco; istante ignoto
     * (record pre-425) = mai stantio inventato; uno slot fresco
     * vince su uno stantio.
     */
    fun pickFresh(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return sessionText
        val shortStale = shortText != null && GoogleHealthRawResumeAge.isStale(shortEpochMillis, nowEpochMillis)
        val historyStale = historyText != null && GoogleHealthRawResumeAge.isStale(historyEpochMillis, nowEpochMillis)
        val freshShort = if (shortStale) null else shortText
        val freshHistory = if (historyStale) null else historyText
        val picked = pick(false, null, freshShort, freshHistory)
        if (picked != null) return picked
        if (shortStale || historyStale) return STALE_TEXT
        return null
    }

    /**
     * Passo 426: ETA' DICHIARATA dell'esito persistito scelto.
     * Il passo 425 dichiara lo stantio oltre 7 giorni, ma un esito
     * fresco di 3 giorni veniva mostrato senza eta', come se fosse
     * di adesso. Qui l'eta' si dichiara SOLO da un istante noto e
     * coerente (stesse fasce del passo 420): istante ignoto
     * (record pre-425), orologio assente o indietro = nessuna eta',
     * mai inventata; esito STANTIO = resta la dichiarazione di
     * stantio del passo 425, senza eta' aggiunta.
     */
    fun ageSuffix(createdEpochMillis: Long, nowEpochMillis: Long): String? {
        if (createdEpochMillis <= 0 || nowEpochMillis <= 0) return null
        if (nowEpochMillis < createdEpochMillis) return null
        if (GoogleHealthRawResumeAge.isStale(createdEpochMillis, nowEpochMillis)) return null
        val elapsedMin = (nowEpochMillis - createdEpochMillis) / 60_000
        val whenText = when {
            elapsedMin < 60 -> "meno di un'ora fa"
            elapsedMin < 24 * 60 -> if (elapsedMin / 60 == 1L) "1 ora fa" else "${elapsedMin / 60} ore fa"
            else -> if (elapsedMin / (24 * 60) == 1L) "1 giorno fa" else "${elapsedMin / (24 * 60)} giorni fa"
        }
        return "esito salvato $whenText"
    }

    /**
     * Passo 426: come [pickFresh] ma l'esito persistito scelto
     * porta la sua eta' dichiarata ([ageSuffix]) quando l'istante
     * e' noto: «<esito> · esito salvato N ore fa». Il testo di
     * sessione (esito del giro corrente) non porta mai un'eta':
     * e' attuale per costruzione. Lo STANTIO dichiarato resta
     * invariato.
     */
    fun pickFreshWithAge(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        val picked = pickFresh(
            sessionTouched, sessionText, shortText, shortEpochMillis,
            historyText, historyEpochMillis, nowEpochMillis,
        ) ?: return null
        if (sessionTouched) return picked
        if (picked == STALE_TEXT) return picked
        // L'istante rilevante e' quello dello slot scelto da pickFresh:
        // storico se presente e fresco, altrimenti il breve.
        val historyStale = historyText != null &&
            GoogleHealthRawResumeAge.isStale(historyEpochMillis, nowEpochMillis)
        val chosenEpoch = if (historyText != null && !historyStale) historyEpochMillis else shortEpochMillis
        val suffix = ageSuffix(chosenEpoch, nowEpochMillis) ?: return picked
        return "$picked · $suffix"
    }

    fun pick(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        historyText: String?,
    ): String? {
        if (sessionTouched) return sessionText
        if (shortText != null && historyText != null) return historyText
        return historyText ?: shortText
    }

    const val STALE_SHORT_TEXT: String =
        "Esito slot breve: STANTIO dichiarato (passo 434): l'esito salvato dello slot breve ha oltre 7 giorni, non viene mostrato come attuale"

    /**
     * Passo 434 (fronte 1): ESITO SECONDARIO all'apertura. Come per
     * l'avviso al passo 433, la scelta primaria (424/425/426) con
     * esiti su entrambi gli slot mostra solo lo STORICO: l'esito
     * dello slot breve spariva in silenzio. Qui torna SOLO quando
     * entrambi gli slot portano un esito e la sessione non e' stata
     * toccata da un giro, etichettato «Esito slot breve»:
     * - breve fresco = suo testo, con l'eta' dichiarata (426) se
     *   l'istante e' noto, mai inventata;
     * - breve STANTIO (oltre 7 giorni, passo 425) = stantio
     *   dichiarato per lo slot breve, mai l'esito vecchio mostrato
     *   come attuale;
     * - un solo slot con esito, sessione toccata o nessun esito =
     *   null, mai un secondo esito duplicato o inventato.
     */
    fun secondaryOutcomeAtOpen(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return null
        if (shortText == null || historyText == null) return null
        val shortStale = GoogleHealthRawResumeAge.isStale(shortEpochMillis, nowEpochMillis)
        val historyStale = GoogleHealthRawResumeAge.isStale(historyEpochMillis, nowEpochMillis)
        // Breve fresco + storico stantio: il primario (425) e' gia'
        // il breve stesso, un secondario lo duplicherebbe.
        if (historyStale && !shortStale) return null
        // Entrambi stanti: lo stantio e' gia' dichiarato dal primario.
        if (shortStale && historyStale) return null
        if (shortStale) return STALE_SHORT_TEXT
        val suffix = ageSuffix(shortEpochMillis, nowEpochMillis)
        return if (suffix != null) "Esito slot breve: $shortText · $suffix" else "Esito slot breve: $shortText"
    }

    const val STALE_HISTORY_TEXT: String =
        "Esito slot storico: STANTIO dichiarato (passo 435): l'esito salvato dello slot storico ha oltre 7 giorni e non viene mostrato come attuale; vale l'esito fresco dello slot breve"

    /**
     * Passo 435 (fronte 1): STANTIO DELLO SLOT STORICO DICHIARATO
     * all'apertura. Anello residuo dei passi 425/434: con esito
     * breve FRESCO ed esito storico STANTIO, la scelta primaria
     * (425) mostra il breve e lo storico vecchio spariva in
     * silenzio — a differenza dello slot breve, il cui stantio il
     * passo 434 dichiara. Qui torna SOLO in quel caso esatto:
     * - storico stantio + breve presente e fresco = nota di
     *   stantio dello slot storico, mai l'esito vecchio mostrato;
     * - entrambi stanti o solo lo storico stantio = lo dichiara
     *   gia' il primario (STALE_TEXT del passo 425), nota nulla;
     * - storico fresco/assente, istante ignoto (mai stantio
     *   inventato) o sessione toccata da un giro = null.
     */
    fun staleHistoryNoteAtOpen(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return null
        if (historyText == null || shortText == null) return null
        if (!GoogleHealthRawResumeAge.isStale(historyEpochMillis, nowEpochMillis)) return null
        if (GoogleHealthRawResumeAge.isStale(shortEpochMillis, nowEpochMillis)) return null
        return STALE_HISTORY_TEXT
    }

    /** Compagni esito all'apertura in un'unica scelta pura (passo 455). */
    data class AtOpenOutcomeCompanions(
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 455 (fronte 1): COMPAGNI ESITO ALL'APERTURA IN
     * UN'UNICA SCELTA PURA. Asimmetria residua trovata rileggendo
     * ensureRawResumeOutcomeRestoredAtOpen alla luce del passo
     * 454: gli AVVISI all'apertura hanno dal passo 454 la loro
     * funzione compagni pura (noticeCompanionsAtOpen), mentre gli
     * ESITI all'apertura venivano ancora calcolati nel ViewModel
     * con due chiamate separate e slegate (passi 434 e 435) —
     * nessun contratto unico e puro che garantisca la coppia:
     * secondario breve (434) e nota di stantio storico (435)
     * nascono dalle stesse regole e dalla stessa guardia di
     * sessione, e un domani una modifica a una delle due chiamate
     * nel ViewModel potrebbe divergere dall'altra in silenzio.
     * Qui la coppia ha la sua funzione pura, regole 434/435
     * invariate, calcolabile a prescindere dal primario: il
     * chiamante assegna il primario solo se assente e ogni
     * compagno solo se assente. Il check del passo 455 prova
     * l'equivalenza totale con secondaryOutcomeAtOpen e
     * staleHistoryNoteAtOpen su ogni combinazione di
     * record/eta'/sessione — mai compagni duplicati o inventati.
     */
    fun outcomeCompanionsAtOpen(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): AtOpenOutcomeCompanions = AtOpenOutcomeCompanions(
        secondary = secondaryOutcomeAtOpen(
            sessionTouched = sessionTouched,
            shortText = shortText,
            shortEpochMillis = shortEpochMillis,
            historyText = historyText,
            historyEpochMillis = historyEpochMillis,
            nowEpochMillis = nowEpochMillis,
        ),
        staleHistoryNote = staleHistoryNoteAtOpen(
            sessionTouched = sessionTouched,
            shortText = shortText,
            shortEpochMillis = shortEpochMillis,
            historyText = historyText,
            historyEpochMillis = historyEpochMillis,
            nowEpochMillis = nowEpochMillis,
        ),
    )

    /** Fascio esito completo all'apertura in un'unica scelta pura (passo 456). */
    data class AtOpenOutcomeBundle(
        val primary: String?,
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 456 (fronte 1): FASCIO ESITO ALL'APERTURA IN
     * UN'UNICA SCELTA PURA, CON UN UNICO ISTANTE. Difetto
     * trovato rileggendo ensureRawResumeOutcomeRestoredAtOpen
     * alla luce del passo 455: primario (pickFreshWithAge) e
     * compagni (outcomeCompanionsAtOpen, passo 455) venivano
     * ancora calcolati con DUE chiamate separate, e il
     * ViewModel campionava System.currentTimeMillis() DUE
     * VOLTE — un istante per il primario e un altro per i
     * compagni. Sul confine di stantio (7 giorni, passo 425)
     * le due scelte potevano divergere: primario scelto come
     * fresco con un istante e compagni valutati stanti con
     * l'altro, o viceversa — due dichiarazioni incoerenti
     * nella stessa riga. Qui primario e compagni nascono da
     * UNA sola funzione pura con UN solo istante: regole
     * 424-426 (primario) e 434/435 (compagni) invariate. Il
     * chiamante assegna primario e ogni compagno solo se
     * assenti. Il check del passo 456 prova l'equivalenza
     * totale con pickFreshWithAge + outcomeCompanionsAtOpen
     * a parita' di istante su ogni combinazione di
     * record/eta'/sessione — mai esiti duplicati o inventati.
     */
    fun outcomeBundleAtOpen(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): AtOpenOutcomeBundle {
        val companions = outcomeCompanionsAtOpen(
            sessionTouched = sessionTouched,
            shortText = shortText,
            shortEpochMillis = shortEpochMillis,
            historyText = historyText,
            historyEpochMillis = historyEpochMillis,
            nowEpochMillis = nowEpochMillis,
        )
        return AtOpenOutcomeBundle(
            primary = pickFreshWithAge(
                sessionTouched = sessionTouched,
                sessionText = sessionText,
                shortText = shortText,
                shortEpochMillis = shortEpochMillis,
                historyText = historyText,
                historyEpochMillis = historyEpochMillis,
                nowEpochMillis = nowEpochMillis,
            ),
            secondary = companions.secondary,
            staleHistoryNote = companions.staleHistoryNote,
        )
    }

    /**
     * Passo 436 (fronte 1): RIPRISTINO DENTRO IL GIRO allineato
     * alle regole dell'apertura. Anello residuo dei passi
     * 423/425/426: il ripristino dentro il primo giro per slot
     * (ensureRawResumeRestored) leggeva SOLO il record dello slot
     * del giro e lo trattava da solo — un record dello slot
     * corrente STANTIO dichiarava lo stantio generico anche se
     * l'altro slot portava un esito FRESCO (all'apertura, passo
     * 425, il fresco vince e lo stantio non si mostra), e un giro
     * senza record sul suo slot non vedeva mai l'esito fresco
     * dell'altro slot. Qui la scelta e' la stessa dell'apertura
     * ([pickFreshWithAge] senza sessione toccata): precedenza
     * allo storico tra freschi, fresco vince su stantio, entrambi
     * stanti (o un solo stantio senza freschi) = STANTIO
     * dichiarato, eta' dichiarata solo da istante noto, mai un
     * esito inventato.
     */
    fun restoredInRound(
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? = pickFreshWithAge(
        sessionTouched = false,
        sessionText = null,
        shortText = shortText,
        shortEpochMillis = shortEpochMillis,
        historyText = historyText,
        historyEpochMillis = historyEpochMillis,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 437 (fronte 1): ESITO SECONDARIO DENTRO IL GIRO.
     * Anello residuo dei passi 434/436: al passo 436 il ripristino
     * dentro il giro e' stato allineato all'apertura per l'esito
     * PRIMARIO, ma l'esito secondario dello slot breve (434) e la
     * nota di stantio dello slot storico (435) si calcolavano
     * SOLO all'apertura: se il primo contatto con i record
     * persistiti avviene dentro un giro, l'esito breve non
     * vincitore e lo stantio dello storico sparivano in silenzio.
     * Qui valgono le stesse regole dell'apertura senza sessione
     * toccata ([secondaryOutcomeAtOpen]): breve dichiarato con
     * eta' se nota, breve stantio dichiarato, mai duplicati.
     */
    fun secondaryOutcomeInRound(
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? = secondaryOutcomeAtOpen(
        sessionTouched = false,
        shortText = shortText,
        shortEpochMillis = shortEpochMillis,
        historyText = historyText,
        historyEpochMillis = historyEpochMillis,
        nowEpochMillis = nowEpochMillis,
    )

    /**
     * Passo 437 (fronte 1): NOTA DI STANTIO DELLO SLOT STORICO
     * DENTRO IL GIRO. Stesso anello residuo per la nota del passo
     * 435 ([staleHistoryNoteAtOpen] senza sessione toccata):
     * breve fresco + storico stantio incontrati dentro un giro =
     * nota di stantio dello storico dichiarata; negli altri casi
     * nulla, mai uno stantio inventato.
     */
    fun staleHistoryNoteInRound(
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? = staleHistoryNoteAtOpen(
        sessionTouched = false,
        shortText = shortText,
        shortEpochMillis = shortEpochMillis,
        historyText = historyText,
        historyEpochMillis = historyEpochMillis,
        nowEpochMillis = nowEpochMillis,
    )

    /** Esiti ripristinati dentro un giro (passo 442): primario, secondario e nota di stantio, o tutti null. */
    data class InRoundOutcomeBundle(
        val primary: String?,
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 442 (fronte 1): RIPRISTINO DENTRO IL GIRO CON GUARDIA
     * DI SESSIONE. Difetto trovato rileggendo il percorso dei
     * passi 436/437: il ripristino dentro il giro
     * (ensureRawResumeRestored) NON controllava se la sessione
     * era gia' stata toccata da un giro, mentre all'apertura la
     * guardia c'e' (passo 424: il persistito non resuscita mai un
     * esito superato dalla sessione). Scenario reale: un primo
     * giro di uno slot fissa l'esito di sessione — anche null,
     * quando il giro non passa dal lettore con ripresa — e il
     * primo giro dell'ALTRO slot (ripristino una-tantum per slot)
     * ripristinava primario, secondario e nota di stantio dai
     * record persistiti, resuscitando un esito che la sessione
     * corrente aveva gia' superato. Qui la scelta e' pura e
     * completa: sessione toccata = fascio tutto null (vale
     * l'esito di sessione, anche null); sessione non toccata =
     * le regole dei passi 436/437 invariate, mai esiti inventati.
     */
    fun outcomeBundleInRound(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): InRoundOutcomeBundle {
        if (sessionTouched) return InRoundOutcomeBundle(null, null, null)
        return InRoundOutcomeBundle(
            primary = restoredInRound(shortText, shortEpochMillis, historyText, historyEpochMillis, nowEpochMillis),
            secondary = secondaryOutcomeInRound(shortText, shortEpochMillis, historyText, historyEpochMillis, nowEpochMillis),
            staleHistoryNote = staleHistoryNoteInRound(shortText, shortEpochMillis, historyText, historyEpochMillis, nowEpochMillis),
        )
    }

    /** Compagni esito dentro un giro indipendenti dal primario (passo 453). */
    data class InRoundOutcomeCompanions(
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 453 (fronte 1): COMPAGNI ESITO DENTRO IL GIRO
     * INDIPENDENTI DAL PRIMARIO. Difetto trovato rileggendo
     * ensureRawResumeRestored in EvoluzioneViewModel alla luce
     * dei passi 437/442: il fascio dentro il giro si calcolava
     * SOLO se l'esito primario era ancora nullo — secondario
     * breve (437/434) e nota di stantio storico (437/435)
     * erano ostaggio della guardia sul primario, mentre
     * all'apertura ogni compagno ha la sua guardia (passi
     * 434/435). Con primario gia' presente (ripristinato
     * all'apertura) e compagni assenti, il primo giro della
     * sessione non li calcolava affatto: i record persistiti
     * dell'altro slot restavano senza dichiarazione per tutta
     * la sessione, anche quando il fascio li avrebbe dichiarati.
     * Qui i compagni hanno la loro funzione pura, con la
     * guardia di sessione del passo 442 e le regole dei passi
     * 437/434/435 invariate, calcolabile a prescindere dal
     * primario: il chiamante assegna il primario solo se
     * assente e ogni compagno solo se assente. Il check del
     * passo 453 prova l'equivalenza totale coi compagni del
     * fascio 442 su ogni combinazione di record, e che i
     * compagni esistono anche quando il primario del fascio
     * e' presente — mai compagni inventati.
     */
    fun outcomeCompanionsInRound(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): InRoundOutcomeCompanions {
        val bundle = outcomeBundleInRound(
            sessionTouched = sessionTouched,
            shortText = shortText,
            shortEpochMillis = shortEpochMillis,
            historyText = historyText,
            historyEpochMillis = historyEpochMillis,
            nowEpochMillis = nowEpochMillis,
        )
        return InRoundOutcomeCompanions(
            secondary = bundle.secondary,
            staleHistoryNote = bundle.staleHistoryNote,
        )
    }

    /**
     * Passo 458 (fronte 1): FASCIO ESITO DENTRO IL GIRO IN
     * UN'UNICA SCELTA PURA, CON UN UNICO ISTANTE. Speculare
     * ai passi 456/457 per l'apertura, difetto trovato
     * rileggendo ensureRawResumeRestored alla luce del passo
     * 453: dentro il giro primario (outcomeBundleInRound,
     * passo 442) e compagni (outcomeCompanionsInRound, passo
     * 453) venivano ancora calcolati con DUE chiamate
     * separate, e il ViewModel campionava
     * System.currentTimeMillis() DUE VOLTE. Sul confine di
     * stantio (7 giorni, passo 425) le due scelte potevano
     * divergere: primario scelto come fresco con un istante
     * e compagni valutati stanti con l'altro, o viceversa.
     * Qui primario e compagni nascono da UNA sola funzione
     * pura con UN solo istante: e' il fascio 442 stesso,
     * che gia' contiene primario, secondario e nota di
     * stantio — questa funzione ne e' l'unico punto di
     * ingresso per il ripristino dentro il giro, cosi' il
     * chiamante non puo' piu' ricomporlo da due chiamate.
     * Regole 436/437/442 invariate; guardie separate nel
     * chiamante (primario e ogni compagno solo se assenti,
     * passo 453). Il check del passo 458 prova l'equivalenza
     * totale con outcomeBundleInRound + outcomeCompanionsInRound
     * a parita' di istante su ogni combinazione di
     * record/eta'/sessione — mai esiti duplicati o inventati.
     */
    fun outcomeRestoreBundleInRound(
        sessionTouched: Boolean,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): InRoundOutcomeBundle = outcomeBundleInRound(
        sessionTouched = sessionTouched,
        shortText = shortText,
        shortEpochMillis = shortEpochMillis,
        historyText = historyText,
        historyEpochMillis = historyEpochMillis,
        nowEpochMillis = nowEpochMillis,
    )

    /** Compagni persistiti che restano validi DOPO un giro (passo 445). */
    data class RoundOutcomeCompanions(
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 445 (fronte 1): COMPAGNI PERSISTITI DOPO IL GIRO,
     * CONSAPEVOLI DELLO SLOT. Difetto trovato rileggendo
     * runRawRound alla luce dei passi 442-444: a fine giro il
     * primario diventa l'esito del giro (passo 422), ma l'esito
     * secondario dello slot breve (434/437) e la nota di stantio
     * dello slot storico (435/437), ripristinati dai record
     * persistiti, restavano mostrati per tutta la sessione anche
     * quando il giro appena concluso era proprio DELLO SLOT a
     * cui appartengono: un compagno superato dal giro restava in
     * riga accanto al nuovo esito, come se fosse ancora attuale.
     * Qui la regola e' per slot, speculare al passo 444:
     * - giro dello slot STORICO: la nota di stantio dello
     *   storico e' superata dal giro (null); l'esito secondario
     *   dello slot breve resta valido (il giro non lo tocca);
     * - giro dello slot BREVE: l'esito secondario breve e'
     *   superato dal giro (null); la nota di stantio dello
     *   storico resta valida (il giro non lo tocca);
     * - compagni gia' null restano null, mai inventati.
     */
    fun companionsAfterRound(
        isHistory: Boolean,
        secondary: String?,
        staleHistoryNote: String?,
    ): RoundOutcomeCompanions = RoundOutcomeCompanions(
        secondary = if (isHistory) secondary else null,
        staleHistoryNote = if (isHistory) null else staleHistoryNote,
    )

    /** Compagni esito dopo il giro consapevoli dell'origine in-giro (passo 449). */
    data class RoundOutcomeCompanionsInRound(
        val secondary: String?,
        val staleHistoryNote: String?,
    )

    /**
     * Passo 449 (fronte 1): COMPAGNI ESITO DOPO IL GIRO
     * CONSAPEVOLI DELL'ORIGINE IN-GIRO. Difetto speculare a
     * quello corretto per gli avvisi al passo 448, trovato
     * rileggendo runRawRound alla luce dei passi 437/445:
     * la regola 445 azzera a fine giro il compagno esito
     * dello slot del giro, ma l'esito secondario breve e la
     * nota di stantio dello storico possono essere assegnati
     * DENTRO questo stesso giro dal ripristino in-giro
     * (fascio del passo 437, via ensureRawResumeRestored):
     * in un giro storico la nota di stantio appena calcolata
     * e in un giro breve l'esito secondario appena calcolato
     * non sono compagni persistiti superati dal giro, sono
     * dichiarazioni di questo giro, e la regola 445 li
     * azzerava subito: il passo 437 non arrivava mai a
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
        staleHistoryNote: String?,
        secondaryAssignedInRound: Boolean,
        staleHistoryAssignedInRound: Boolean,
    ): RoundOutcomeCompanionsInRound = RoundOutcomeCompanionsInRound(
        secondary = if (secondaryAssignedInRound || isHistory) secondary else null,
        staleHistoryNote = if (staleHistoryAssignedInRound || !isHistory) staleHistoryNote else null,
    )
}
