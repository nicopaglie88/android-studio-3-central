package it.evoluzione.evo4.data.remote

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.Watermark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sorgente remota che risolve la config A OGNI LETTURA (lotto 558 —
 * guasto provato sul campo il 2026-12-25 12:56-13:01, build 852:
 * CORPO fermo al set BIA del 15/12 pur con il set del giorno completo
 * su Neon e tre «Aggiorna» eseguiti lato server).
 *
 * Dato del guasto (diagnosi nel codice, regola 7): EvoRepository
 * riceveva il trasporto costruito UNA SOLA VOLTA in onCreate con il
 * JWT della sessione salvata in quell'istante e solo se valido in
 * quell'istante (AppRemoteConfig.neonConfig). Col JWT scaduto
 * all'avvio la config restava senza token per tutta la vita del
 * processo (su Neon la sola chiave storica non legge nulla: ruolo
 * anonymous senza grant) e ogni sync daily_values moriva in silenzio
 * (runCatching in Home, gate isRemoteConnected sul trasporto statico),
 * mentre i percorsi con ensurer (segnalino «Aggiorna», workout)
 * rinnovavano e funzionavano — ecco perche' le richieste arrivavano
 * al server ma i daily_values non tornavano mai in app. Anche il
 * worker periodico costruiva la config dalla sola chiave build-time,
 * senza sessione: morto allo stesso modo.
 *
 * Qui il trasporto si costruisce a ogni fetch dalla config corrente
 * del [configProvider] (in app e nel worker: SessionEnsurer, che
 * rinnova la sessione scaduta e persiste quella nuova): un rinnovo
 * o un login successivi all'avvio valgono SUBITO, senza riavvii.
 * La risoluzione avviene su Dispatchers.IO perche' l'ensurer puo'
 * fare HTTP sincrono di rinnovo. Senza config utilizzabile il
 * delegato e' NotConnectedRemoteDataSource: letture vuote oneste,
 * mai dati inventati.
 */
class SessionRemoteDataSource(
    private val configProvider: () -> NeonRestConfig,
    private val peekProvider: () -> NeonRestConfig,
    private val httpFactory: () -> HttpGet,
) : RemoteDataSource {

    /**
     * Gate «remoto collegato» senza rete: sulla config di valutazione
     * (peek) — su Neon serve un JWT presente (valido o rinnovabile
     * col token di sessione salvato); fuori da Neon basta la config.
     */
    fun isConnectedNow(): Boolean {
        val config = peekProvider()
        return if (config.isNeon) config.bearerToken.isNotBlank() else config.isConfigured
    }

    private suspend fun delegate(): RemoteDataSource =
        withContext(Dispatchers.IO) {
            RemoteSourceFactory.create(configProvider(), httpFactory)
        }

    override suspend fun fetchDailyValues(recordDate: String): List<DailyValueRecord> =
        delegate().fetchDailyValues(recordDate)

    override suspend fun fetchFoodMeals(mealDate: String): List<FoodMealRecord> =
        delegate().fetchFoodMeals(mealDate)

    override suspend fun fetchAllFoodMeals(limit: Int): List<FoodMealRecord> =
        delegate().fetchAllFoodMeals(limit)

    override suspend fun fetchFoodMealsPage(limit: Int, offset: Int): List<FoodMealRecord> =
        delegate().fetchFoodMealsPage(limit, offset)

    override suspend fun fetchChangeLogAfter(watermark: Watermark, limit: Int): List<ChangeLogEntry> =
        delegate().fetchChangeLogAfter(watermark, limit)

    override suspend fun fetchVerifiedFoods(limit: Int): List<FoodItemRecord> =
        delegate().fetchVerifiedFoods(limit)
}
