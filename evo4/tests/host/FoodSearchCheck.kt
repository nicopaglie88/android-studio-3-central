import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodsearch.*

/**
 * Verifica host ricerca alimenti, recenti e preferiti (P1-17):
 * ricerca solo locale con normalizzazione dichiarata e ordine
 * deterministico, recenti solo da catalogo con tetto dichiarato,
 * preferiti solo da catalogo senza duplicati, persistenza
 * roundtrip/tollerante.
 */
fun main() {
    val pasta = FoodItemRecord("Pasta", 80.0, "g", 280.0, 10.0, 52.0, 2.0, 3.0, null)
    val pastaIntegrale = FoodItemRecord("Pasta integrale", 80.0, "g", 260.0, 11.0, 48.0, 2.5, 6.0, null)
    val yogurt = FoodItemRecord("Yogùrt greco", 150.0, "g", 145.0, 15.0, 6.0, 7.0, null, "MarcaY")
    val riso = FoodItemRecord("Riso basmati", 80.0, "g", 290.0, 6.0, 62.0, 1.0, 1.0, null)
    val catalog = listOf(pasta, pastaIntegrale, yogurt, riso, pasta)

    // Normalizzazione dichiarata
    check(normalizeFoodText("  Yogùrt   GRECO ") == "yogurt greco") { "normalizzazione accenti/spazi" }
    check(normalizeFoodText("") == "" && normalizeFoodText("   ") == "") { "vuoto normalizzato" }

    // Ricerca: solo locale, deduplicata, ordine esatto > prefisso > contenuto, marca
    val exact = searchFoods(catalog, "pasta")
    check(exact.reason == null && exact.results.map { it.foodName } == listOf("Pasta", "Pasta integrale")) { "esatto+prefisso: $exact" }
    val accent = searchFoods(catalog, "yogurt")
    check(accent.results == listOf(yogurt)) { "accenti ignorati: $accent" }
    val byBrand = searchFoods(catalog, "marcay")
    check(byBrand.results == listOf(yogurt)) { "ricerca per marca dichiarata: $byBrand" }
    check(searchFoods(catalog, "sushi").let { it.results.isEmpty() && it.statusText.contains("nessuna ricerca in rete") }) { "assente dichiarato, nulla inventato" }
    check(searchFoods(catalog, "  ").reason != null) { "ricerca vuota rifiutata" }
    check(searchFoods(emptyList(), "pasta").reason!!.contains("Catalogo locale vuoto")) { "catalogo vuoto rifiutato" }
    val favFirst = searchFoods(catalog, "pasta", favorites = listOf("Pasta integrale"))
    check(favFirst.results.map { it.foodName } == listOf("Pasta", "Pasta integrale")) { "rango vince sui preferiti: $favFirst" }
    val containsFav = searchFoods(listOf(pastaIntegrale, FoodItemRecord("Gran pasta", 1.0, "g", null, null, null, null, null, null)), "pasta", favorites = listOf("Gran pasta"))
    check(containsFav.results.map { it.foodName } == listOf("Pasta integrale", "Gran pasta")) { "prefisso prima del contenuto: $containsFav" }

    // Recenti: solo da catalogo, testa aggiornata, tetto dichiarato
    val r1 = recordRecentUse(emptyList(), pasta, 1000L, catalog)
    check(r1.reason == null && r1.recents == listOf(RecentFoodUse("Pasta", 1000L)) && r1.droppedOldestCount == 0) { "primo recente: $r1" }
    val r2 = recordRecentUse(r1.recents, riso, 2000L, catalog)
    val r3 = recordRecentUse(r2.recents, pasta, 3000L, catalog)
    check(r3.recents == listOf(RecentFoodUse("Pasta", 3000L), RecentFoodUse("Riso basmati", 2000L))) { "riuso in testa senza duplicati: $r3" }
    check(recordRecentUse(emptyList(), null, 1000L, catalog).reason != null) { "alimento assente rifiutato" }
    check(recordRecentUse(emptyList(), FoodItemRecord("Sushi", 1.0, "g", null, null, null, null, null, null), 1000L, catalog).reason!!.contains("non presente")) { "fuori catalogo rifiutato" }
    check(recordRecentUse(emptyList(), pasta, 0L, catalog).reason != null) { "istante non valido rifiutato" }
    var many = emptyList<RecentFoodUse>()
    val manyCatalog = (1..12).map { FoodItemRecord("Alimento $it", 1.0, "g", null, null, null, null, null, null) }
    var droppedTotal = 0
    manyCatalog.forEachIndexed { i, food -> val r = recordRecentUse(many, food, (i + 1) * 1000L, manyCatalog); many = r.recents; droppedTotal += r.droppedOldestCount }
    check(many.size == MAX_RECENTS && many.first().foodName == "Alimento 12" && many.last().foodName == "Alimento 3" && droppedTotal == 2) { "tetto recenti con scarti contati: $many dropped=$droppedTotal" }

    // Preferiti: solo da catalogo, toggle dichiarato, nessun duplicato
    val f1 = toggleFavorite(emptyList(), "Pasta", catalog)
    check(f1.isFavorite && f1.favorites == listOf("Pasta")) { "preferito aggiunto: $f1" }
    val f2 = toggleFavorite(f1.favorites, "pasta", catalog)
    check(!f2.isFavorite && f2.favorites.isEmpty()) { "toggle rimuove: $f2" }
    check(toggleFavorite(emptyList(), "Sushi", catalog).reason!!.contains("non presente")) { "preferito fuori catalogo rifiutato" }
    check(toggleFavorite(emptyList(), " ", catalog).reason != null) { "nome vuoto rifiutato" }

    // Stato onesto e persistenza roundtrip/tollerante
    check(buildFoodSearchState(0, emptyList(), emptyList()).statusText.contains("Catalogo locale vuoto")) { "stato vuoto onesto" }
    check(buildFoodSearchState(4, f1.favorites, r3.recents).statusText.contains("1 preferiti · 2 recenti")) { "stato con conteggi" }
    check(parseFavorites(serializeFavorites(listOf("Pasta", "Riso basmati"))) == listOf("Pasta", "Riso basmati")) { "roundtrip preferiti" }
    check(parseFavorites("F|Pasta\nF|pasta\nX|Nope\nF|") == listOf("Pasta")) { "preferiti tollerante/deduplicati" }
    check(parseRecents(serializeRecents(r3.recents)) == r3.recents) { "roundtrip recenti" }
    check(parseRecents("R|Pasta|1000\nR|Pasta|2000\nR|Riso|abc\nR||500\nR|Riso basmati|3000") == listOf(RecentFoodUse("Pasta", 1000L), RecentFoodUse("Riso basmati", 3000L))) { "recenti tollerante/deduplicati" }
    check(parseFavorites(null).isEmpty() && parseRecents("").isEmpty()) { "vuoto tollerante" }

    println("FoodSearchCheck OK: ricerca solo locale con normalizzazione dichiarata e ordine deterministico, nessun alimento inventato, recenti solo da catalogo con tetto e scarti contati, preferiti solo da catalogo senza duplicati, persistenza roundtrip/tollerante")

    // Stato schermata (passo 108): derivati risolti nel catalogo, salvataggio via store
    class MemStore : FoodSearchStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    class MemRecentsStore : FoodSearchRecentsStore {
        var raw: String? = null
        override fun readRecentsRaw(): String? = raw
        override fun writeRecentsRaw(raw: String) { this.raw = raw }
    }
    val store = MemStore()
    val recentsStore = MemRecentsStore()
    val ui = persistFoodSearchData(store, recentsStore, catalog, f1.favorites, r3.recents, exact, "salvato")
    check(ui.statusText.contains("1 preferiti · 2 recenti") && ui.savedMessage == "salvato" && ui.lastSearch == exact) { "stato schermata derivato: $ui" }
    check(ui.recentFoods == listOf(pasta, riso) && ui.favoriteFoods == listOf(pasta)) { "recenti/preferiti risolti nel catalogo: ${ui.recentFoods} ${ui.favoriteFoods}" }
    check(ui.isFavorite("pasta") && !ui.isFavorite("Riso basmati")) { "isFavorite normalizzato" }
    check(parseFavorites(store.raw) == f1.favorites && parseRecents(recentsStore.raw) == r3.recents) { "rilettura esatta da store" }
    val emptyUi = buildFoodSearchUiState(emptyList(), emptyList(), emptyList())
    check(emptyUi.recentFoods.isEmpty() && emptyUi.favoriteFoods.isEmpty() && emptyUi.statusText.contains("Catalogo locale vuoto")) { "stato schermata vuoto onesto" }
    val orphanUi = buildFoodSearchUiState(catalog, listOf("Sushi"), listOf(RecentFoodUse("Sushi", 5000L)))
    check(orphanUi.favoriteFoods.isEmpty() && orphanUi.recentFoods.isEmpty()) { "fuori catalogo saltati nella risoluzione, mai inventati" }

    println("FoodSearchCheck OK: stato schermata con catalogo/preferiti/recenti derivati e vuoti dichiarati, recenti e preferiti risolti nel solo catalogo, salvataggio via store con rilettura esatta di preferiti e recenti")
}
