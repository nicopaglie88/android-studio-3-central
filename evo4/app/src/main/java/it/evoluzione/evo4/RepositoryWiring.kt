package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.local.room.EvoDatabase
import it.evoluzione.evo4.data.remote.AppRemoteConfig
import it.evoluzione.evo4.data.remote.UrlConnectionHttpGet
import it.evoluzione.evo4.data.repository.EvoRepository

/**
 * Lotto 753 (E30-a): cablaggio del repository, estratto da
 * MainActivity a comportamento invariato.
 *
 * Lotto 558: l'ensurer di sessione viene assegnato DOPO la
 * costruzione del repository; i provider della sorgente remota lo
 * leggono A OGNI LETTURA tramite [RepositorySessionHolder] (mai
 * alla costruzione). Senza ensurer (lettura partita prima
 * dell'assegnazione) vale la config dalla sessione salvata,
 * come prima del lotto 753.
 */
class RepositorySessionHolder {
    var ensurer: it.evoluzione.evo4.data.remote.SessionEnsurer? = null
}

fun createEvoRepository(
    context: Context,
    db: EvoDatabase,
    holder: RepositorySessionHolder,
): EvoRepository = EvoRepository(
    dailyDao = db.dailyValueDao(),
    foodDao = db.foodDao(),
    syncStateDao = db.syncStateDao(),
    remote = it.evoluzione.evo4.data.remote.SessionRemoteDataSource(
        // Lotto 558 (guasto CORPO 2026-12-25): la sorgente del
        // repository risolve la config a ogni lettura tramite
        // l'ensurer (rinnovo incluso) — prima il trasporto era
        // costruito una sola volta qui, col JWT valido in
        // questo istante, e restava morto a JWT scaduto.
        configProvider = {
            holder.ensurer?.ensuredConfig(System.currentTimeMillis())
                ?: AppRemoteConfig.neonConfig(
                    BuildConfig.SUPABASE_API_KEY,
                    it.evoluzione.evo4.data.remote.deserializeAuthSession(
                        it.evoluzione.evo4.data.security.SecurePrefs.encrypted(context, "evo4_auth").getString("session", null)),
                    System.currentTimeMillis(),
                )
        },
        peekProvider = {
            holder.ensurer?.peekConfig(System.currentTimeMillis())
                ?: AppRemoteConfig.neonPeekConfig(
                    BuildConfig.SUPABASE_API_KEY,
                    it.evoluzione.evo4.data.remote.deserializeAuthSession(
                        it.evoluzione.evo4.data.security.SecurePrefs.encrypted(context, "evo4_auth").getString("session", null)),
                    System.currentTimeMillis(),
                )
        },
        httpFactory = { UrlConnectionHttpGet() },
    ),
    workoutDao = db.workoutDao(),
)
