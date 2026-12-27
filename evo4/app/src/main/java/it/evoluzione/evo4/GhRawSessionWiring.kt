package it.evoluzione.evo4

/**
 * Lotto 755 (E30-a): cablaggio della sessione del lettore grezzi
 * Google Health, estratto da MainActivity a comportamento
 * invariato.
 *
 * Passo 414: il rinnovo per il lettore grezzi viene assegnato
 * DOPO la costruzione, quando il client Auth esiste; i provider
 * del lettore lo leggono A OGNI GIRO tramite [GhRawSessionHolder]
 * (mai alla costruzione). La config di sessione e' ricostruita
 * a ogni invocazione dalla sessione salvata, come prima del
 * lotto 755.
 */
class GhRawSessionHolder {
    var refresher: ((it.evoluzione.evo4.data.remote.NeonAuthSession) -> String?)? = null
}

fun ghRawSessionConfigProvider(
    savedSessionRaw: () -> String?,
): () -> it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig = {
    it.evoluzione.evo4.data.googlehealth.GoogleHealthRawAuthBridge.configForSession(
        BuildConfig.SUPABASE_API_KEY,
        it.evoluzione.evo4.data.remote.deserializeAuthSession(savedSessionRaw()),
        System.currentTimeMillis(),
    )
}
