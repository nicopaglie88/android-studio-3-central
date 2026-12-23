package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.shouldRefreshAfterHttpFailure

/**
 * Passo 414 — rinnovo su 401 DENTRO il giro di lettura grezzi.
 *
 * I passi 412/413 hanno chiuso il rinnovo all'avvio/in Account e la
 * DECISIONE pura (un 401 = tenta il rinnovo una sola volta), ma il
 * giro grezzi in Evoluzione usava ancora il token fotografato nella
 * config alla creazione del lettore: un 401 a giro in corso restava
 * un fallimento dichiarato senza rinnovo ne' riprova, e la sessione
 * si rinnovava solo al giro successivo (dopo un'apertura di Account
 * o un riavvio). Qui la decisione del passo 413 viene applicata nel
 * punto in cui il 401 accade davvero:
 *
 * - primo esito con fallimento HTTP 401 e refresh token salvato:
 *   [refresh] viene chiamato UNA sola volta e, se restituisce un
 *   access token nuovo e diverso, il giro viene ripetuto UNA sola
 *   volta con la config aggiornata; l'esito della riprova e'
 *   l'esito del giro (anche se e' un secondo 401: fallimento
 *   dichiarato, mai un ciclo di rinnovi);
 * - 403 (policy/RLS), errori di rete (status nullo), 5xx, sessione
 *   assente o senza refresh token: nessun rinnovo tentato, l'esito
 *   originale resta quello dichiarato;
 * - rinnovo fallito (null/vuoto), eccezione del rinnovo o token
 *   identico a quello rifiutato: nessun giro ripetuto con lo stesso
 *   token, l'esito originale resta quello dichiarato — mai un
 *   rinnovo presunto riuscito.
 *
 * Funzione pura e sincrona: rete e persistenza della sessione
 * rinnovata stanno nel [refresh] iniettato dal cablaggio
 * (GoogleHealthRawWiring + MainActivity); qui si decide e si
 * riesegue soltanto.
 */
object GoogleHealthRawAuthRetry {

    fun readWithSingleAuthRefresh(
        read: (GoogleHealthRawReadConfig) -> GoogleHealthRawReadResult,
        config: GoogleHealthRawReadConfig,
        session: SupabaseAuthSession?,
        refresh: (SupabaseAuthSession) -> String?,
    ): GoogleHealthRawReadResult {
        val first = read(config)
        val status = first.failure?.httpStatus
        if (!shouldRefreshAfterHttpFailure(status, session, alreadyAttempted = false)) {
            return first
        }
        val current = session ?: return first
        val newToken = try {
            refresh(current)?.trim().orEmpty()
        } catch (e: Exception) {
            return first // rinnovo in eccezione: esito originale dichiarato, mai presunto
        }
        if (newToken.isEmpty() || newToken == config.accessToken.trim()) return first
        return read(config.copy(accessToken = newToken))
    }
}
