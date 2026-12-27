package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.foodchat.FoodChatStore
import it.evoluzione.evo4.ui.foodchat.FoodChatViewModel
import it.evoluzione.evo4.ui.foodchat.OpenFoodFactsFetcher
import java.net.SocketTimeoutException

/**
 * Lotto 765 (E30-a): cablaggio della Chat alimenti, estratto da
 * MainActivity a comportamento invariato: stesso store
 * (prefs «evo4_foodchat»/«foods»), stesso fetcher OFF per codice
 * a barre (lotto 655), stesso fetcher Gemini vision (lotto 657,
 * chiave solo in header), stesso provider della chiave dalle
 * Impostazioni e stesso canale Diagnostica foto (lotto 617).
 * Catalogo locale, fetcher OFF di ricerca e callback di salvataggio
 * restano costruiti in MainActivity (condivisi col Diario, passo
 * 477) e arrivano come parametri.
 */
fun createFoodChatViewModel(
    context: Context,
    repository: EvoRepository,
    localCatalogProvider: () -> List<FoodItemRecord>,
    webFetcher: OpenFoodFactsFetcher,
    onMealSaved: () -> Unit,
): FoodChatViewModel {
    val foodChatPrefs = context.getSharedPreferences("evo4_foodchat", Context.MODE_PRIVATE)
    return FoodChatViewModel(repository, object : FoodChatStore {
        override fun readRaw(): String? = foodChatPrefs.getString("foods", null)
        override fun writeRaw(raw: String) { foodChatPrefs.edit().putString("foods", raw).apply() }
    }, localCatalogProvider = localCatalogProvider, onMealSaved = onMealSaved,
    webFetcher = webFetcher,
    // Lotto 655: fetcher OFF per CODICE a barre (API product per
    // EAN, stessa onesta' di rete della ricerca: fallimento =
    // null dichiarato, mai un «non trovato»).
    productFetcher = it.evoluzione.evo4.ui.foodchat.OpenFoodFactsProductFetcher { gtin ->
        fetchOffProductText(gtin)
    },
    // Lotto 657 (LOTTO C): livello Gemini vision — chiave di
    // Nicola dalle Impostazioni (prefs dedicate, mai nel repo),
    // chiave SOLO in header x-goog-api-key, mai nell'URL.
    geminiFetcher = it.evoluzione.evo4.ui.foodchat.GeminiVisionFetcher { apiKey, requestJson, model ->
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // Lotto 766 (E49): esito strutturato (corpo/codice/timeout)
            // invece del solo String? — timeout e 4xx/5xx vanno
            // distinti a monte; lettura 20 s; disconnect sempre.
            var conn: java.net.HttpURLConnection? = null
            try {
                conn = java.net.URL(
                    it.evoluzione.evo4.ui.foodchat.geminiGenerateContentUrl(model)
                ).openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = it.evoluzione.evo4.ui.foodchat.GEMINI_CONNECT_TIMEOUT_MS
                conn.readTimeout = it.evoluzione.evo4.ui.foodchat.GEMINI_READ_TIMEOUT_MS
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("x-goog-api-key", apiKey)
                conn.outputStream.use { it.write(requestJson.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                it.evoluzione.evo4.ui.foodchat.GeminiHttpOutcome(
                    stream?.bufferedReader()?.use { it.readText() }, code, false)
            } catch (e: SocketTimeoutException) {
                it.evoluzione.evo4.ui.foodchat.GeminiHttpOutcome(null, null, true)
            } catch (e: Exception) {
                it.evoluzione.evo4.ui.foodchat.GeminiHttpOutcome(null, null, false)
            } finally {
                conn?.disconnect()
            }
        }
    },
    geminiKeyProvider = {
        it.evoluzione.evo4.data.security.SecurePrefs.encrypted(context, "evo4_gemini").getString("api_key", null)
    },
    // Lotto 617 (E4-bis): canale Diagnostica dell'ultima foto
    // alimenti (righe OCR grezze + classificazione), stessa
    // prefs dei crash, leggibile da remoto.
    photoDiagnosticHook = { record ->
        context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE).edit()
            .putString("last_ocr", record).apply()
    },
    // Lotto 767 (E49-b): ultimo esito Gemini (solo metadati) nella
    // stessa prefs Diagnostica, chiave «last_gemini».
    geminiDiagnosticHook = { record ->
        context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE).edit()
            .putString("last_gemini", record).apply()
    })
}

/**
 * Lotto 778 (riparazione CI 1009): fetcher OFF per codice a barre
 * estratto in funzione nominata — il corpo e' quello del lambda del
 * lotto 655/766/776, invariato (stesso URL, timeout 10 s/15 s,
 * User-Agent, esito testo o null onesto). L'estrazione riduce
 * createFoodChatViewModel sotto la soglia detekt LongMethod (62/60
 * in CI 1009 dopo la riscrittura inline del lotto 776).
 * Lotto 776: conn dichiarata FUORI dal runCatching e disconnessa
 * in finally — la forma del lotto 766 (.also { conn.disconnect() }
 * dopo getOrNull) riferiva una val locale al blocco: errore di
 * compilazione «Unresolved reference 'conn'» (CI 1008).
 */
suspend fun fetchOffProductText(gtin: String): String? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        var conn: java.net.HttpURLConnection? = null
        try {
            runCatching {
                conn = java.net.URL(
                    it.evoluzione.evo4.ui.foodchat.openFoodFactsProductUrl(gtin)
                ).openConnection() as java.net.HttpURLConnection
                conn?.connectTimeout = 10_000
                conn?.readTimeout = 15_000
                conn?.setRequestProperty("User-Agent", "EVO4/655 Android")
                conn?.inputStream?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
        } finally {
            conn?.disconnect()
        }
    }
