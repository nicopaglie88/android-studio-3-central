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
}
