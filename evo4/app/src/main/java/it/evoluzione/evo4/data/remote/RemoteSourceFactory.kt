package it.evoluzione.evo4.data.remote

/**
 * Selezione della sorgente remota: UN solo punto di decisione, logica pura.
 *
 * Senza chiave per-progetto la sorgente e' [NotConnectedRemoteDataSource]:
 * nessuna richiesta parte, nessuna sync finta, nessun dato inventato.
 * Con chiave la sorgente e' [SupabaseRestTransport] sull'[HttpGet] fornito
 * (su Android [UrlConnectionHttpGet]; la factory dell'HTTP viene invocata
 * SOLO nel ramo configurato, cosi' senza chiave non si costruisce nemmeno
 * il client di rete).
 */
object RemoteSourceFactory {

    fun create(config: SupabaseRestConfig, httpFactory: () -> HttpGet): RemoteDataSource =
        if (config.isConfigured) SupabaseRestTransport(config, httpFactory())
        else NotConnectedRemoteDataSource

    /** Etichetta onesta dello stato di collegamento, da mostrare in UI/Evoluzione. */
    fun connectionLabel(config: SupabaseRestConfig): String =
        if (config.isConfigured) "Collegata via Data API Neon (schema evoluzione)"
        else "Non collegata: chiave per-progetto non ancora configurata"
}
