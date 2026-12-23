package it.evoluzione.evo4.ui.evoluzione

/**
 * Logica pura del PONTE FRESCHEZZA DALLE FONTI REALI (passo 378,
 * fronte 7 — porting Analisi Fitbit: «stati di freschezza onesti
 * per fonte in Evoluzione»).
 *
 * Finora la schermata Freschezza mostrava SOLO misure dichiarate
 * a mano (realSourcesConnected = false sempre). Questo ponte
 * costruisce i record di freschezza da LETTURE REALI fornite dal
 * chiamante: per ogni fonte, l'istante di misura piu' recente che
 * la fonte stessa ha prodotto (ultima misura Health Connect,
 * ultima pesata Zepp, ultimo record Google Health lato server,
 * ultimo inserimento manuale), con l'origine dichiarata.
 *
 * Regole oneste:
 * - nessun istante viene letto dal sistema, presunto o inventato:
 *   una lettura con istante non reale (formato diverso da
 *   AAAA-MM-GGTHH:MM, data/ora inesistenti) e' RIFIUTATA e
 *   conteggiata, mai corretta;
 * - stessa fonte + stesso istante forniti due volte = duplicato
 *   rifiutato e conteggiato, mai una doppia misura;
 * - origine vuota = lettura rifiutata e conteggiata: una misura
 *   reale senza origine dichiarata non e' attribuibile a una
 *   fonte, mai attribuita a fantasia;
 * - realSourcesConnected e' TRUE solo se almeno una lettura reale
 *   valida e' arrivata: con zero letture valide lo stato resta
 *   «fonti reali non collegate», dichiarato;
 * - i rifiuti del ponte si SOMMANO a quelli della freschezza
 *   globale (istanti posteriori al riferimento) in un unico
 *   conteggio dichiarato, mai nascosti;
 * - il riferimento resta quello dichiarato: mai un «adesso»
 *   presunto; senza riferimento valido la freschezza non e'
 *   calcolabile, dichiarato anche col ponte attivo.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Lettura reale di una fonte: istante di misura + origine dichiarata. */
data class RealSourceReading(
    val source: FreshnessSource,
    /** Istante di MISURA reale, formato AAAA-MM-GGTHH:MM. */
    val measuredAt: String,
    /** Origine dichiarata della lettura (es. «ultimo import Health Connect»). */
    val origin: String,
)

data class RealFreshnessFeed(
    /** Record validi normalizzati, in ordine di prima apparizione per fonte+istante. */
    val records: List<FreshnessRecord>,
    /** Origini delle letture valide, per fonte+istante, nella stessa chiave dei record. */
    val origins: Map<String, String>,
    /** Letture rifiutate dal ponte: istante non reale, origine vuota o duplicato. */
    val rejectedReadings: Int,
    /** Stato schermata costruito dai soli record reali; realSourcesConnected onesto. */
    val uiState: FreshnessUiState,
)

private fun realReadingKey(source: FreshnessSource, measuredAt: String): String =
    "${source.name}|$measuredAt"

/**
 * Costruisce il feed di freschezza dalle letture reali fornite.
 * [referenceAt] e' l'istante di riferimento DICHIARATO (mai un
 * adesso presunto); se non valido, lo stato non e' calcolabile.
 */
fun buildRealFreshnessFeed(
    readings: List<RealSourceReading>,
    referenceAt: String?,
): RealFreshnessFeed {
    var rejected = 0
    val records = ArrayList<FreshnessRecord>()
    val origins = LinkedHashMap<String, String>()
    val seen = HashSet<String>()
    for (r in readings) {
        val at = parseFreshnessInstant(r.measuredAt)
        val origin = r.origin.trim()
        when {
            at == null -> rejected++
            origin.isEmpty() -> rejected++
            !seen.add(realReadingKey(r.source, at)) -> rejected++
            else -> {
                records.add(FreshnessRecord(r.source, at))
                origins[realReadingKey(r.source, at)] = origin
            }
        }
    }
    val connected = records.isNotEmpty()
    val global = buildGlobalFreshnessState(records, referenceAt ?: "")
    val totalRejected = rejected + global.rejectedRecords
    val adjustedGlobal = global.copy(
        rejectedRecords = totalRejected,
        statusText = if (!connected) {
            "Fonti reali non collegate alla freschezza: nessuna lettura reale valida " +
                "(${readings.size} fornite, $rejected rifiutate dal ponte); " +
                "la freschezza resta sulle sole misure dichiarate"
        } else {
            global.statusText +
                "; ponte fonti reali: ${records.size} letture reali da ${origins.values.distinct().size} origini dichiarate" +
                (if (rejected > 0) ", $rejected letture rifiutate dal ponte e conteggiate" else "")
        },
    )
    return RealFreshnessFeed(
        records = records,
        origins = origins,
        rejectedReadings = rejected,
        uiState = FreshnessUiState(
            records = records,
            referenceAt = parseFreshnessInstant(referenceAt),
            global = adjustedGlobal,
            realSourcesConnected = connected,
        ),
    )
}

/** Testo onesto del collegamento reale, per la card della schermata. */
fun realFeedConnectionText(uiState: FreshnessUiState): String =
    if (uiState.realSourcesConnected) {
        "Fonti reali COLLEGATE a questa schermata: le misure mostrate vengono dalle letture " +
            "reali delle fonti (origine dichiarata per lettura), non da misure dichiarate a mano. " +
            "Il riferimento resta quello dichiarato: mai un adesso presunto."
    } else {
        "Misure e istante di riferimento qui sono DICHIARATI in questa schermata e salvati in locale " +
            "su questo dispositivo. Il collegamento alle misure reali delle fonti non e' ancora " +
            "collegato a questa schermata: nessuna ora viene letta dal sistema e il riferimento " +
            "non e' mai un adesso presunto."
    }
