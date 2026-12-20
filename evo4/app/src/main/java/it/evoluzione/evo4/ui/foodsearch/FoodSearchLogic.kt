package it.evoluzione.evo4.ui.foodsearch

import it.evoluzione.evo4.data.model.FoodItemRecord

/**
 * Logica pura di RICERCA ALIMENTI con RECENTI e PREFERITI.
 * (Etichetta corretta al passo 111: la mappa checklist R230
 * assegna P1-17 alla barra obiettivo proteine/kcal in Home —
 * vedi GoalBarLogic — non a questa funzione, che resta una
 * funzione reale del diario senza un proprio ID P1 nella mappa.)
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: la ricerca avviene SOLO nel
 *   catalogo fornito dal chiamante (alimenti gia' presenti in
 *   locale: diario, catalogo barcode, alimenti dichiarati);
 *   nessun alimento o valore viene cercato in rete o inventato;
 * - corrispondenza sul nome (e marca, se dichiarata) con
 *   normalizzazione dichiarata: maiuscole ignorate e accenti
 *   rimossi («yogurt» trova «Yogùrt»); ordine deterministico:
 *   nome esatto, poi prefisso, poi contenuto; a parita' di
 *   rango i preferiti vengono prima, poi ordine alfabetico;
 * - ricerca vuota o catalogo vuoto = esito dichiarato, nessun
 *   risultato simulato; nessun risultato = dichiarato con
 *   «nessuna ricerca in rete»;
 * - recenti: uso registrato con istante fornito dal chiamante,
 *   un solo recente per alimento (nome, maiuscole ignorate):
 *   riusarlo lo riporta in testa; al massimo [MAX_RECENTS],
 *   gli eccedenti piu' vecchi vengono scartati e conteggiati;
 *   un recente puo' nascere solo da un alimento del catalogo,
 *   altrimenti rifiuto dichiarato;
 * - preferiti: solo alimenti del catalogo, attivazione/
 *   disattivazione dichiarata per nome, nessun duplicato;
 * - persistenza tollerante: righe corrotte saltate, duplicati
 *   per nome risolti tenendo la prima occorrenza (la piu'
 *   recente per i recenti, la prima dichiarazione per i
 *   preferiti), mai nomi inventati.
 * Nessuna rete, nessun Android API in questo file.
 */

const val MAX_RECENTS: Int = 10

private val ACCENTS: Map<Char, Char> = mapOf(
    'à' to 'a', 'á' to 'a', 'â' to 'a', 'ä' to 'a',
    'è' to 'e', 'é' to 'e', 'ê' to 'e', 'ë' to 'e',
    'ì' to 'i', 'í' to 'i', 'î' to 'i', 'ï' to 'i',
    'ò' to 'o', 'ó' to 'o', 'ô' to 'o', 'ö' to 'o',
    'ù' to 'u', 'ú' to 'u', 'û' to 'u', 'ü' to 'u',
    'ç' to 'c', 'ñ' to 'n',
)

/** Normalizzazione dichiarata della ricerca: trim, minuscole, accenti rimossi, spazi compattati. */
fun normalizeFoodText(raw: String): String {
    val lowered = raw.trim().lowercase()
    val sb = StringBuilder()
    var lastSpace = true
    for (ch in lowered) {
        val c = ACCENTS[ch] ?: ch
        if (c.isWhitespace()) {
            if (!lastSpace) sb.append(' ')
            lastSpace = true
        } else {
            sb.append(c)
            lastSpace = false
        }
    }
    return sb.toString().trim()
}

private fun cleanName(name: String): String =
    name.trim().replace("|", " ").replace("\n", " ").replace("\r", " ")

private fun sameFood(a: String, b: String): Boolean =
    normalizeFoodText(a) == normalizeFoodText(b) && normalizeFoodText(a).isNotEmpty()

data class FoodSearchResult(
    val results: List<FoodItemRecord>,
    /** Motivo dichiarato se la ricerca non e' eseguibile, altrimenti null. */
    val reason: String?,
    val statusText: String,
)

/**
 * Cerca [query] nel solo [catalog]. [favorites] = nomi dei
 * preferiti dichiarati, usati solo per l'ordinamento a parita'
 * di rango. Risultati deduplicati per nome normalizzato
 * (vince la prima voce del catalogo).
 */
fun searchFoods(catalog: List<FoodItemRecord>, query: String, favorites: List<String> = emptyList()): FoodSearchResult {
    val q = normalizeFoodText(query)
    if (q.isEmpty()) {
        return FoodSearchResult(emptyList(), "Ricerca vuota: digita il nome di un alimento", "Nessuna ricerca: testo vuoto, nessun risultato simulato")
    }
    if (catalog.isEmpty()) {
        return FoodSearchResult(emptyList(), "Catalogo locale vuoto: nessun alimento in cui cercare", "Catalogo locale vuoto: nessuna ricerca in rete, nessun alimento inventato")
    }
    val favoriteKeys = favorites.map { normalizeFoodText(it) }.toSet()
    val seen = mutableSetOf<String>()
    val ranked = mutableListOf<Triple<Int, Int, FoodItemRecord>>()
    for (item in catalog) {
        val nameKey = normalizeFoodText(item.foodName)
        if (nameKey.isEmpty() || !seen.add(nameKey)) continue
        val brandKey = item.brand?.let { normalizeFoodText(it) }.orEmpty()
        val rank = when {
            nameKey == q -> 0
            nameKey.startsWith(q) -> 1
            nameKey.contains(q) -> 2
            brandKey.isNotEmpty() && brandKey.contains(q) -> 3
            else -> continue
        }
        val favRank = if (nameKey in favoriteKeys) 0 else 1
        ranked += Triple(rank, favRank, item)
    }
    val results = ranked
        .sortedWith(compareBy({ it.first }, { it.second }, { normalizeFoodText(it.third.foodName) }))
        .map { it.third }
    val status = if (results.isEmpty()) {
        "Nessun alimento locale corrisponde a «${query.trim()}»: nessuna ricerca in rete, nessun alimento inventato"
    } else {
        "${results.size} alimenti locali per «${query.trim()}»"
    }
    return FoodSearchResult(results, null, status)
}

/** Uso recente: nome dell'alimento e istante (epoch ms) forniti dal chiamante. */
data class RecentFoodUse(
    val foodName: String,
    val usedAtEpochMs: Long,
)

data class RecentsResult(
    val recents: List<RecentFoodUse>,
    val droppedOldestCount: Int,
    /** Motivo dichiarato del rifiuto, altrimenti null. */
    val reason: String?,
)

/**
 * Registra l'uso di un alimento del catalogo nei recenti:
 * stesso alimento = spostato in testa con istante aggiornato;
 * oltre [MAX_RECENTS] i piu' vecchi vengono scartati e contati.
 */
fun recordRecentUse(recents: List<RecentFoodUse>, food: FoodItemRecord?, usedAtEpochMs: Long, catalog: List<FoodItemRecord>): RecentsResult {
    if (food == null) {
        return RecentsResult(recents, 0, "Nessun alimento da registrare: uso non presente")
    }
    if (catalog.none { sameFood(it.foodName, food.foodName) }) {
        return RecentsResult(recents, 0, "Alimento «${food.foodName}» non presente nel catalogo locale: recente rifiutato")
    }
    if (usedAtEpochMs <= 0L) {
        return RecentsResult(recents, 0, "Istante d'uso non valido: recente rifiutato")
    }
    val rest = recents.filterNot { sameFood(it.foodName, food.foodName) }
    val updated = listOf(RecentFoodUse(cleanName(food.foodName), usedAtEpochMs)) + rest
    val dropped = (updated.size - MAX_RECENTS).coerceAtLeast(0)
    return RecentsResult(updated.take(MAX_RECENTS), dropped, null)
}

data class FavoritesResult(
    val favorites: List<String>,
    /** true se dopo l'operazione l'alimento e' tra i preferiti. */
    val isFavorite: Boolean,
    /** Motivo dichiarato del rifiuto, altrimenti null. */
    val reason: String?,
)

/** Attiva/disattiva un preferito: solo alimenti del catalogo, nessun duplicato. */
fun toggleFavorite(favorites: List<String>, foodName: String, catalog: List<FoodItemRecord>): FavoritesResult {
    val clean = cleanName(foodName)
    if (clean.isEmpty()) {
        return FavoritesResult(favorites, false, "Nome alimento vuoto: preferito rifiutato")
    }
    if (catalog.none { sameFood(it.foodName, clean) }) {
        return FavoritesResult(favorites, false, "Alimento «$clean» non presente nel catalogo locale: preferito rifiutato")
    }
    val existing = favorites.firstOrNull { sameFood(it, clean) }
    return if (existing != null) {
        FavoritesResult(favorites.filterNot { sameFood(it, clean) }, false, null)
    } else {
        FavoritesResult(favorites + clean, true, null)
    }
}

data class FoodSearchState(
    val favoriteCount: Int,
    val recentCount: Int,
    val statusText: String,
)

/** Stato onesto per la schermata: vuoti dichiarati, conteggi dai soli dati validi. */
fun buildFoodSearchState(catalogSize: Int, favorites: List<String>, recents: List<RecentFoodUse>): FoodSearchState {
    val status = when {
        catalogSize <= 0 ->
            "Catalogo locale vuoto: la ricerca si popola con gli alimenti del diario e del catalogo barcode, nessuna ricerca in rete"
        favorites.isEmpty() && recents.isEmpty() ->
            "Catalogo locale: $catalogSize alimenti · nessun preferito e nessun recente ancora"
        else ->
            "Catalogo locale: $catalogSize alimenti · ${favorites.size} preferiti · ${recents.size} recenti"
    }
    return FoodSearchState(favorites.size, recents.size, status)
}

// --- Stato schermata e persistenza (passo 108) ---

data class FoodSearchUiState(
    val catalog: List<FoodItemRecord>,
    val favorites: List<String>,
    val recents: List<RecentFoodUse>,
    /** Ultima ricerca di sessione; null = ancora nessuna ricerca eseguita. */
    val lastSearch: FoodSearchResult? = null,
    val savedMessage: String? = null,
) {
    val statusText: String get() = buildFoodSearchState(catalog.size, favorites, recents).statusText
    /** Alimenti recenti risolti nel catalogo (stesso ordine dei recenti); fuori catalogo = saltati. */
    val recentFoods: List<FoodItemRecord> get() = recents.mapNotNull { r ->
        catalog.firstOrNull { normalizeFoodText(it.foodName) == normalizeFoodText(r.foodName) }
    }
    /** Alimenti preferiti risolti nel catalogo (stesso ordine dei preferiti); fuori catalogo = saltati. */
    val favoriteFoods: List<FoodItemRecord> get() = favorites.mapNotNull { f ->
        catalog.firstOrNull { normalizeFoodText(it.foodName) == normalizeFoodText(f) }
    }
    fun isFavorite(foodName: String): Boolean =
        favorites.any { normalizeFoodText(it) == normalizeFoodText(foodName) }
}

/** Stato schermata onesto: catalogo/preferiti/recenti dai soli dati dati, vuoti dichiarati. */
fun buildFoodSearchUiState(
    catalog: List<FoodItemRecord>,
    favorites: List<String>,
    recents: List<RecentFoodUse>,
    lastSearch: FoodSearchResult? = null,
): FoodSearchUiState = FoodSearchUiState(catalog, favorites, recents, lastSearch)

/** Archivio grezzo dei preferiti (in app: SharedPreferences; host: in memoria). */
interface FoodSearchStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Archivio grezzo dei recenti (in app: SharedPreferences; host: in memoria). */
interface FoodSearchRecentsStore {
    fun readRecentsRaw(): String?
    fun writeRecentsRaw(raw: String)
}

/** Salvataggio: persiste preferiti e recenti, ritorna lo stato col messaggio. */
fun persistFoodSearchData(
    store: FoodSearchStore,
    recentsStore: FoodSearchRecentsStore,
    catalog: List<FoodItemRecord>,
    favorites: List<String>,
    recents: List<RecentFoodUse>,
    lastSearch: FoodSearchResult? = null,
    message: String = "Preferiti e recenti salvati su questo dispositivo",
): FoodSearchUiState {
    store.writeRaw(serializeFavorites(favorites))
    recentsStore.writeRecentsRaw(serializeRecents(recents))
    return buildFoodSearchUiState(catalog, favorites, recents, lastSearch)
        .copy(savedMessage = message)
}

// ---- Persistenza tollerante (una riga per voce: F|nome, R|nome|istante) ----

fun serializeFavorites(favorites: List<String>): String =
    favorites.map { cleanName(it) }.filter { it.isNotEmpty() }
        .distinctBy { normalizeFoodText(it) }
        .joinToString("\n") { "F|$it" }

fun parseFavorites(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = mutableListOf<String>()
    for (line in raw.lines()) {
        val parts = line.split("|")
        if (parts.size != 2 || parts[0] != "F") continue
        val name = parts[1].trim()
        if (name.isEmpty()) continue
        if (result.any { sameFood(it, name) }) continue
        result += name
    }
    return result
}

fun serializeRecents(recents: List<RecentFoodUse>): String =
    recents.take(MAX_RECENTS).joinToString("\n") { "R|${cleanName(it.foodName)}|${it.usedAtEpochMs}" }

fun parseRecents(raw: String?): List<RecentFoodUse> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = mutableListOf<RecentFoodUse>()
    for (line in raw.lines()) {
        val parts = line.split("|")
        if (parts.size != 3 || parts[0] != "R") continue
        val name = parts[1].trim()
        val instant = parts[2].trim().toLongOrNull()
        if (name.isEmpty() || instant == null || instant <= 0L) continue
        if (result.any { sameFood(it.foodName, name) }) continue
        result += RecentFoodUse(name, instant)
        if (result.size >= MAX_RECENTS) break
    }
    return result
}
