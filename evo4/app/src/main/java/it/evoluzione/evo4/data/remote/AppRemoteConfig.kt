package it.evoluzione.evo4.data.remote

/**
 * Unico punto in cui la chiave per-progetto Supabase entra nell'app:
 * arriva a BUILD time in BuildConfig.SUPABASE_API_KEY (proprieta' Gradle
 * `evo4SupabaseApiKey` o variabile d'ambiente EVO4_SUPABASE_API_KEY,
 * in CI dal secret GitHub EVO4_SUPABASE_API_KEY). MAI nel sorgente,
 * MAI in URL, MAI in log/errori (la usa solo [SupabaseRestRequests]
 * negli header).
 *
 * Senza chiave (default) la config NON e' configurata e
 * [RemoteSourceFactory] restituisce [NotConnectedRemoteDataSource]:
 * comportamento identico a prima del cablaggio, nessuna sync finta.
 * La chiave vera la fornisce Nicola col setup per-progetto
 * `custom.supabase-evo` (anon key con RLS, da valutare con lui).
 */
object AppRemoteConfig {

    /** Normalizza la chiave grezza da build: spazi/null -> assente. */
    fun fromBuildKey(rawKey: String?): SupabaseRestConfig =
        SupabaseRestConfig(apiKey = rawKey?.trim().orEmpty())

    /**
     * Config Neon (lotto 490): Data API Neon + JWT della sessione
     * salvata, se valida. Senza sessione valida resta la sola chiave
     * storica e le letture dichiarano l'esito reale del server.
     */
    fun neonConfig(rawKey: String?, session: SupabaseAuthSession?, nowEpochMs: Long): SupabaseRestConfig {
        val token = if (session?.isValidAt(nowEpochMs) == true) session.accessToken else ""
        return SupabaseRestConfig(apiKey = rawKey?.trim().orEmpty(), bearerToken = token)
    }

    /**
     * Config di SOLA VALUTAZIONE per il gate «remoto collegato»
     * (lotto 558): il token e' presente se la sessione e' valida
     * OPPURE e' scaduta ma rinnovabile (token di sessione salvato
     * presente: al primo uso vero l'ensurer la rinnova). Mai usare
     * questa config per costruire un trasporto di lettura: un token
     * scaduto verrebbe rifiutato dal server; le letture passano da
     * SessionEnsurer.ensuredConfig.
     */
    fun neonPeekConfig(rawKey: String?, session: SupabaseAuthSession?, nowEpochMs: Long): SupabaseRestConfig {
        val token = when {
            session == null -> ""
            session.isValidAt(nowEpochMs) -> session.accessToken
            !session.refreshToken.isNullOrBlank() -> session.accessToken
            else -> ""
        }
        return SupabaseRestConfig(apiKey = rawKey?.trim().orEmpty(), bearerToken = token)
    }
}
