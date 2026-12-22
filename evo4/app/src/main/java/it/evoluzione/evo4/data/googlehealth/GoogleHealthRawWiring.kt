package it.evoluzione.evo4.data.googlehealth

/**
 * Cablaggio del lettore grezzi in app (passo 250, logica pura):
 * unico punto in cui la chiave per-progetto da build-time diventa la
 * config di lettura grezzi e, SOLO se presente, il lettore da passare
 * a EvoluzioneViewModel.
 *
 * Onesta':
 * - chiave assente/vuota/spazi -> config non configurata e lettore
 *   null: Evoluzione dichiara «chiave assente, lettura non collegata»
 *   e NON parte nessuna richiesta (gate doppio: qui e nella sessione);
 * - chiave presente -> lettore presente, ma la fonte NON viene
 *   dichiarata collegata: con RLS senza policy il giro reale
 *   restituira' 403 dichiarato (ACCESS_DENIED_RLS) finche' non esiste
 *   un percorso di lettura dedicato; il lettore esegue, gli esiti
 *   sono quelli reali della sessione;
 * - la chiave vive solo in memoria nella config: mai in URL (il
 *   trasporto la mette negli header), mai in log o riepiloghi.
 */
object GoogleHealthRawWiring {

    /** Normalizza la chiave grezza da build: spazi/null -> assente. */
    fun configFromBuildKey(rawKey: String?): GoogleHealthRawReadConfig =
        GoogleHealthRawReadConfig(apiKey = rawKey?.trim().orEmpty())

    /**
     * Lettore per EvoluzioneViewModel, o null senza chiave.
     * [pageFetcher] iniettabile per i test host; in produzione e'
     * [HttpUrlConnectionRawPageFetcher].
     */
    fun createReader(
        config: GoogleHealthRawReadConfig,
        pageFetcher: GoogleHealthRawPageFetcher = HttpUrlConnectionRawPageFetcher,
    ): (suspend (List<String>) -> GoogleHealthRawReadResult)? {
        if (!config.isConfigured) return null
        val client = GoogleHealthRawHttpClient(config, pageFetcher = pageFetcher)
        return { dates -> client.read(dates) }
    }
}
