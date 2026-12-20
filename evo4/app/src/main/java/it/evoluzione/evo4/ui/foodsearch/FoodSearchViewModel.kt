package it.evoluzione.evo4.ui.foodsearch

import androidx.lifecycle.ViewModel
import it.evoluzione.evo4.data.model.FoodItemRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Ricerca alimenti: preferiti e recenti persistiti in
 * locale (FoodSearchStore/FoodSearchRecentsStore, in app
 * SharedPreferences); il catalogo viene dal provider dichiarato
 * dal chiamante (in app: alimenti del catalogo barcode locale,
 * letti a ogni apertura) e l'ultima ricerca e' solo di sessione.
 *
 * ONESTA': la ricerca avviene SOLO nel catalogo locale fornito —
 * nessuna ricerca in rete e nessun alimento inventato; gli
 * alimenti del diario Room non sono ancora collegati come fonte
 * del catalogo e la schermata lo dichiara. Ogni azione passa
 * dalla logica pura: rifiuto dichiarato = nessun salvataggio e
 * motivo mostrato.
 */
class FoodSearchViewModel(
    private val store: FoodSearchStore,
    private val recentsStore: FoodSearchRecentsStore,
    private val catalogProvider: () -> List<FoodItemRecord> = { emptyList() },
) : ViewModel() {

    private val _state = MutableStateFlow<FoodSearchUiState?>(null)
    val state: StateFlow<FoodSearchUiState?> = _state

    private var catalog: List<FoodItemRecord> = emptyList()
    private var favorites: List<String> = emptyList()
    private var recents: List<RecentFoodUse> = emptyList()
    private var lastSearch: FoodSearchResult? = null

    private fun current(message: String? = null): FoodSearchUiState {
        val s = buildFoodSearchUiState(catalog, favorites, recents, lastSearch)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        catalog = catalogProvider()
        favorites = parseFavorites(store.readRaw())
        recents = parseRecents(recentsStore.readRecentsRaw())
        lastSearch = null
        _state.value = current()
    }

    /** Cerca SOLO nel catalogo locale: esito e motivo dichiarati dalla logica pura. */
    fun search(query: String) {
        val result = searchFoods(catalog, query, favorites)
        lastSearch = result
        _state.value = current(result.reason ?: result.statusText)
    }

    /**
     * Registra l'uso di un alimento dai risultati (istante reale
     * di dispositivo) nei recenti e lo mostra in testa: rifiuto
     * dichiarato = nessun salvataggio.
     */
    fun useFood(foodName: String) {
        val food = catalog.firstOrNull {
            normalizeFoodText(it.foodName) == normalizeFoodText(foodName)
        }
        val result = recordRecentUse(recents, food, System.currentTimeMillis(), catalog)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        recents = result.recents
        _state.value = persistFoodSearchData(store, recentsStore, catalog, favorites, recents, lastSearch,
            "«${food!!.foodName}» registrato nei recenti" +
                if (result.droppedOldestCount > 0) " · ${result.droppedOldestCount} recenti piu' vecchi scartati (tetto ${MAX_RECENTS})" else "")
    }

    /** Attiva/disattiva un preferito: rifiuto dichiarato = nessun salvataggio. */
    fun toggleFavorite(foodName: String) {
        val result = toggleFavorite(favorites, foodName, catalog)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        favorites = result.favorites
        _state.value = persistFoodSearchData(store, recentsStore, catalog, favorites, recents, lastSearch,
            if (result.isFavorite) "«${foodName.trim()}» aggiunto ai preferiti"
            else "«${foodName.trim()}» rimosso dai preferiti")
    }
}
