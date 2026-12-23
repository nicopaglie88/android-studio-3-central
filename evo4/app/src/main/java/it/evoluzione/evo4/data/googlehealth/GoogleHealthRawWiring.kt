package it.evoluzione.evo4.data.googlehealth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
     * Config con token di sessione dell'utente autenticato (passo
     * 341): chiave da build + JWT di sessione Supabase ripuliti; il
     * token viaggia solo negli header via trasporto, mai in URL.
     * Token assente/spazi -> config non autenticata (stato dichiarato
     * da GoogleHealthRawReadPolicy.statusText, mai collegata).
     */
    fun configFromBuildKeyAndToken(rawKey: String?, rawAccessToken: String?): GoogleHealthRawReadConfig =
        GoogleHealthRawReadConfig(
            apiKey = rawKey?.trim().orEmpty(),
            accessToken = rawAccessToken?.trim().orEmpty(),
        )

    /**
     * Lettore per EvoluzioneViewModel, o null senza chiave.
     * [pageFetcher] iniettabile per i test host; in produzione e'
     * [HttpUrlConnectionRawPageFetcher].
     */
    fun createReader(
        config: GoogleHealthRawReadConfig,
        pageFetcher: GoogleHealthRawPageFetcher = HttpUrlConnectionRawPageFetcher,
        sessionProvider: (() -> it.evoluzione.evo4.data.remote.SupabaseAuthSession?)? = null,
        sessionRefresher: ((it.evoluzione.evo4.data.remote.SupabaseAuthSession) -> String?)? = null,
    ): (suspend (List<String>) -> GoogleHealthRawReadResult)? {
        if (!config.isConfigured) return null
        // Passo 406 (crash provato sul campo 2026-12-23): client.read
        // fa rete BLOCCANTE via HttpURLConnection; eseguito sul thread
        // del chiamante (viewModelScope = Main) sollevava
        // NetworkOnMainThreadException non catturata e il processo
        // moriva al tocco. Il giro gira SEMPRE su Dispatchers.IO,
        // qui, unico punto di creazione del lettore.
        // Passo 414: se il cablaggio fornisce sessione e rinnovo, un
        // 401 a giro in corso tenta il rinnovo UNA sola volta e
        // ripete il giro col token nuovo (GoogleHealthRawAuthRetry);
        // senza cablaggio il comportamento resta quello storico.
        return { dates ->
            withContext(Dispatchers.IO) {
                if (sessionProvider != null && sessionRefresher != null) {
                    GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
                        read = { cfg -> GoogleHealthRawHttpClient(cfg, pageFetcher = pageFetcher).read(dates) },
                        config = config,
                        session = sessionProvider(),
                        refresh = sessionRefresher,
                    )
                } else {
                    GoogleHealthRawHttpClient(config, pageFetcher = pageFetcher).read(dates)
                }
            }
        }
    }

    /**
     * Lettore con RIPRESA per EvoluzioneViewModel (passo 418), o
     * null senza chiave: come [createReader] (sempre su
     * Dispatchers.IO, passo 406; rinnovo singolo su 401, passo 414)
     * ma il giro parte dall'esito parziale conservato dal custode
     * (passi 416/417): le pagine gia' lette non vengono rilette.
     * Un [resumeFrom] null o non coerente equivale a un giro da
     * zero (il piano puro decide, mai una ripresa presunta).
     */
    fun createResumeReader(
        config: GoogleHealthRawReadConfig,
        pageFetcher: GoogleHealthRawPageFetcher = HttpUrlConnectionRawPageFetcher,
        sessionProvider: (() -> it.evoluzione.evo4.data.remote.SupabaseAuthSession?)? = null,
        sessionRefresher: ((it.evoluzione.evo4.data.remote.SupabaseAuthSession) -> String?)? = null,
    ): (suspend (List<String>, GoogleHealthRawReadResult?) -> GoogleHealthRawReadResult)? {
        if (!config.isConfigured) return null
        return { dates, resumeFrom ->
            withContext(Dispatchers.IO) {
                if (sessionProvider != null && sessionRefresher != null) {
                    GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
                        read = { cfg -> GoogleHealthRawHttpClient(cfg, pageFetcher = pageFetcher).read(dates, resumeFrom) },
                        config = config,
                        session = sessionProvider(),
                        refresh = sessionRefresher,
                    )
                } else {
                    GoogleHealthRawHttpClient(config, pageFetcher = pageFetcher).read(dates, resumeFrom)
                }
            }
        }
    }
}
