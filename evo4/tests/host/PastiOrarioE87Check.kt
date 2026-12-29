import it.evoluzione.evo4.data.remote.NeonRestParsing
import it.evoluzione.evo4.data.remote.NeonRestRequests
import it.evoluzione.evo4.data.remote.NeonRestConfig
import java.io.File

/**
 * Lotto 899 (E87, lotto dati) — l'orario di registrazione dei pasti:
 * (1) il parsing porta created_at dalla risposta di forma reale;
 * (2) senza created_at resta null (mai inventato);
 * (3) le tre select pasti lo chiedono alla fonte;
 * (4) guardia sorgente: migrazione 3→4 registrata e agganciata.
 */
fun main() {
    val json = """
    [{"id":"m1","meal_date":"2026-12-29","meal_type":"postworkout","source":"chatgpt",
      "notes":null,"external_request_id":null,
      "created_at":"2026-12-29T04:55:56.210086+00:00",
      "food_items":[{"food_name":"skyr","quantity":200.0,"quantity_unit":"g",
        "calories_kcal":124.0,"protein_g":22.0,"carbohydrate_g":8.0,"fat_g":0.4,
        "fiber_g":null,"brand":"Milbona"}]},
     {"id":"m2","meal_date":"2026-12-14","meal_type":"snack","source":"chat",
      "notes":null,"external_request_id":null,
      "food_items":[]}]
    """.trimIndent()
    val meals = NeonRestParsing.foodMeals(json)
    check(meals.size == 2) { "attesi 2 pasti" }
    check(meals[0].createdAt == "2026-12-29T04:55:56.210086+00:00") {
        "created_at non portato: ${meals[0].createdAt}"
    }
    check(meals[1].createdAt == null) { "senza created_at deve restare null" }

    val cfg = NeonRestConfig(baseUrl = "https://example.invalid", apiKey = "k")
    val urls = listOf(
        NeonRestRequests.mealsByDate(cfg, "2026-12-29").url,
        NeonRestRequests.mealsHistory(cfg).url,
        NeonRestRequests.mealsHistoryPage(cfg, 10, 0).url,
    )
    check(urls.all { it.contains("created_at") }) { "select pasti senza created_at: $urls" }

    val root = System.getProperty("user.dir")
    val mig = File("$root/app/src/main/java/it/evoluzione/evo4/data/local/room/EvoMigrations.kt").readText()
    check(mig.contains("MIGRATION_3_4") && mig.contains("ADD COLUMN createdAt TEXT")) {
        "migrazione 3->4 createdAt assente"
    }
    val factory = File("$root/app/src/main/java/it/evoluzione/evo4/data/local/room/EvoDatabaseFactory.kt").readText()
    check(factory.contains("MIGRATION_3_4")) { "migrazione 3->4 non agganciata in factory" }
    println("PastiOrarioE87Check OK")
}
