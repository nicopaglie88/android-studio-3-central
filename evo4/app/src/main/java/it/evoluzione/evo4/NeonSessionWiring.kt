package it.evoluzione.evo4

/**
 * Lotto 754 (E30-a): cablaggio della sessione Neon, estratto da
 * MainActivity a comportamento invariato.
 *
 * Lotto 514: l'ensurer unico «sessione valida o rinnovata» per i
 * percorsi autenticati Neon (segnalino, workout, stato) viene
 * assegnato DOPO la costruzione, quando il client Auth esiste;
 * i provider lo leggono A OGNI GIRO tramite [NeonSessionHolder]
 * (mai alla costruzione). Senza ensurer (giro partito prima
 * dell'assegnazione) vale la config dalla sessione salvata,
 * come prima del lotto 754.
 */
class NeonSessionHolder(
    private val savedSessionRaw: () -> String?,
) {
    var ensurer: (() -> it.evoluzione.evo4.data.remote.NeonRestConfig)? = null

    fun configEnsured(): it.evoluzione.evo4.data.remote.NeonRestConfig =
        ensurer?.invoke()
            ?: it.evoluzione.evo4.data.remote.AppRemoteConfig.neonConfig(
                BuildConfig.SUPABASE_API_KEY,
                it.evoluzione.evo4.data.remote.deserializeAuthSession(savedSessionRaw()),
                System.currentTimeMillis(),
            )
}
