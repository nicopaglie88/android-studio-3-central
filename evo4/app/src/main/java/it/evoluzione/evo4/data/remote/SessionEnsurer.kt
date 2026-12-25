package it.evoluzione.evo4.data.remote

/**
 * Ensurer di sessione Neon condiviso (lotto 558, estratto dal lambda
 * del lotto 514 in MainActivity): UN solo punto che, data la sessione
 * salvata nello store, restituisce la config Data API con un JWT
 * valido — rinnovando la sessione scaduta col token di sessione
 * salvato (SessionEnsureLogic, lotto 514), persistendo la sessione
 * rinnovata e svuotando lo store solo a revoca reale del server.
 *
 * Usato da MainActivity (percorsi autenticati UI e sorgente remota
 * del repository) e dal worker di sync periodica: prima del lotto
 * 558 ogni punto di costruzione ricavava la config per conto suo e
 * il repository restava con la config fotografata all'avvio.
 *
 * Il rinnovo fa HTTP sincrono: i chiamanti lo invocano fuori dal
 * thread principale (SessionRemoteDataSource risolve su IO).
 */
class SessionEnsurer(
    private val readRaw: () -> String?,
    private val writeRaw: (String) -> Unit,
    private val clearRaw: () -> Unit,
    private val refreshFn: (SupabaseAuthSession, Long) -> SupabaseSignInResult,
    private val apiKey: String?,
) {
    /** Config con sessione valida o rinnovata (rinnovo tentato se scaduta). */
    fun ensuredConfig(nowEpochMs: Long): SupabaseRestConfig {
        val saved = deserializeAuthSession(readRaw())
        val result = SessionEnsureLogic.ensure(saved, nowEpochMs) { session ->
            refreshFn(session, nowEpochMs)
        }
        when {
            result.outcome == SessionEnsureOutcome.RENEWED && result.session != null ->
                writeRaw(serializeAuthSession(result.session))
            result.clearStored -> clearRaw()
        }
        return AppRemoteConfig.neonConfig(apiKey, result.session, nowEpochMs)
    }

    /**
     * Config di SOLA VALUTAZIONE (gate «remoto collegato»): nessuna
     * rete, nessun rinnovo — dice solo se esiste una sessione
     * utilizzabile o rinnovabile. Mai usarla per costruire trasporti
     * di lettura veri: quelli passano da [ensuredConfig].
     */
    fun peekConfig(nowEpochMs: Long): SupabaseRestConfig =
        AppRemoteConfig.neonPeekConfig(apiKey, deserializeAuthSession(readRaw()), nowEpochMs)
}
