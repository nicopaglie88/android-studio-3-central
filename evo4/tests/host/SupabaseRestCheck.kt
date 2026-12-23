import it.evoluzione.evo4.data.remote.HttpGet
import it.evoluzione.evo4.data.remote.SupabaseRestConfig
import it.evoluzione.evo4.data.remote.SupabaseRestParsing
import it.evoluzione.evo4.data.remote.SupabaseRestRequests
import it.evoluzione.evo4.data.remote.SupabaseRestTransport
import it.evoluzione.evo4.data.sync.Watermark
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val cfg = SupabaseRestConfig(apiKey = "test-key-non-reale")
    check(cfg.isConfigured)
    check(!SupabaseRestConfig().isConfigured) { "senza chiave deve risultare non configurato" }

    // Richieste: URL/headers PostgREST sullo schema evoluzione, chiave solo negli header.
    val dailyReq = SupabaseRestRequests.dailyByDate(cfg, "2026-12-18")
    check(dailyReq.url.startsWith("https://vpbifqqenekvhgbdeaow.supabase.co/rest/v1/daily_values?")) { dailyReq.url }
    check(dailyReq.url.contains("record_date=eq.2026-12-18")) { dailyReq.url }
    check(dailyReq.url.contains("parameters!inner(code)")) { dailyReq.url }
    check(dailyReq.headers["Accept-Profile"] == "evoluzione")
    check(dailyReq.headers["apikey"] == "test-key-non-reale")
    check(!dailyReq.url.contains("test-key")) { "la chiave non deve finire nell'URL" }

    val mealReq = SupabaseRestRequests.mealsByDate(cfg, "2026-12-14")
    check(mealReq.url.contains("/food_meals?") && mealReq.url.contains("meal_date=eq.2026-12-14")) { mealReq.url }
    check(mealReq.url.contains("food_items(")) { mealReq.url }

    val logReq = SupabaseRestRequests.changeLogAfter(cfg, Watermark(14660L), 500)
    check(logReq.url.contains("/change_log?") && logReq.url.contains("id=gt.14660") && logReq.url.contains("limit=500")) { logReq.url }

    // Rifiuti onesti: niente chiave, data non ISO, limite fuori range.
    check(runCatching { SupabaseRestRequests.dailyByDate(SupabaseRestConfig(), "2026-12-18") }.isFailure)
    check(runCatching { SupabaseRestRequests.dailyByDate(cfg, "18/12/2026") }.isFailure)
    check(runCatching { SupabaseRestRequests.changeLogAfter(cfg, Watermark(0L), 0) }.isFailure)

    // Parsing con payload nella forma PostgREST reale (valori reali 2026-12-18 / pranzo 2026-12-14).
    val dailyJson = """[{"record_date":"2026-12-18","value_numeric":24110,"unit":"count","source":"health_connect","parameters":{"code":"steps"}},{"record_date":"2026-12-18","value_numeric":null,"unit":"min","source":"health_connect","parameters":{"code":"hrv_ms"}}]"""
    val daily = SupabaseRestParsing.dailyValues(dailyJson)
    check(daily.size == 2 && daily[0].parameterCode == "steps" && daily[0].valueNumeric == 24110.0) { "$daily" }
    check(daily[1].valueNumeric == null) { "null deve restare null, mai 0: $daily" }
    check(runCatching { SupabaseRestParsing.dailyValues("""[{"record_date":"2026-12-18"}]""") }.isFailure)

    val mealJson = """[{"id":"3446f8cd-f6b6-44f2-9773-e3dea54d12c5","meal_date":"2026-12-14","meal_type":"lunch","source":"chat","notes":null,"external_request_id":null,"food_items":[{"food_name":"Albume Esselunga","quantity":200,"quantity_unit":"g","calories_kcal":88,"protein_g":20.4,"carbohydrate_g":1.8,"fat_g":0,"fiber_g":null,"brand":"Esselunga"},{"food_name":"Olio di oliva","quantity":10,"quantity_unit":"g","calories_kcal":90,"protein_g":0,"carbohydrate_g":0,"fat_g":10,"fiber_g":null,"brand":null}]}]"""
    val meals = SupabaseRestParsing.foodMeals(mealJson)
    check(meals.size == 1 && meals[0].items.size == 2) { "$meals" }
    check(kotlin.math.abs(meals[0].totalCaloriesKcal - 178.0) < 0.001) { "kcal: ${meals[0].totalCaloriesKcal}" }
    check(meals[0].externalRequestId == null && meals[0].notes == null) { "null storici restano null" }

    val logJson = """[{"id":14662,"changed_at":"2026-12-19T11:08:00+00:00","table_name":"daily_values","operation":"UPDATE","row_id":"r2"},{"id":14661,"changed_at":"2026-12-19T11:07:59+00:00","table_name":"daily_values","operation":"INSERT","row_id":null}]"""
    val log = SupabaseRestParsing.changeLog(logJson)
    check(log.map { it.id } == listOf(14661L, 14662L)) { "ordine per id: $log" }
    check(log[0].rowId == null)

    // Trasporto end-to-end con HTTP falso: le tre letture passano dal percorso reale.
    var seenUrl = ""
    val http = HttpGet { url, headers ->
        seenUrl = url
        check(headers["Accept-Profile"] == "evoluzione")
        when {
            url.contains("/daily_values") -> dailyJson
            url.contains("/food_meals") -> mealJson
            url.contains("/change_log") -> logJson
            else -> throw IllegalArgumentException("URL inatteso: $url")
        }
    }
    val transport = SupabaseRestTransport(cfg, http)
    check(transport.fetchDailyValues("2026-12-18")[0].valueNumeric == 24110.0)
    check(seenUrl.contains("/daily_values"))
    check(transport.fetchFoodMeals("2026-12-14")[0].totalCaloriesKcal == 178.0)
    check(transport.fetchChangeLogAfter(Watermark(14660L)).size == 2)

    // Storico pasti completo (passo 361): nessuna data, ordine per data, limite dichiarato.
    val histReq = SupabaseRestRequests.mealsHistory(cfg, 500)
    check(histReq.url.contains("/food_meals?") && histReq.url.contains("limit=500") && !histReq.url.contains("meal_date=eq.")) { histReq.url }
    check(runCatching { SupabaseRestRequests.mealsHistory(cfg, 0) }.isFailure)
    check(transport.fetchAllFoodMeals(500)[0].totalCaloriesKcal == 178.0)
    check(seenUrl.contains("limit=500")) { "URL storico visto dal trasporto: $seenUrl" }

    println("SupabaseRestCheck OK: richieste PostgREST schema evoluzione senza chiave in URL, rifiuti senza chiave/data non ISO, parsing daily reali 24110 con null onesto, pasto 178 kcal con null storici, change_log ordinato per id, trasporto end-to-end con HTTP falso")
}
