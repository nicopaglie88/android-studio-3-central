package it.evoluzione.evo4.ui.diario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * ViewModel Diario: carica il diario di oggi da Room, crea pasti con UUID
 * client (backendId provvisorio + externalRequestId = stesso UUID, chiave di
 * dedup per la futura sync) e persiste subito ogni mutazione via
 * EvoRepository.saveMeal/deleteMeal. Il fabbisogno viene dallo snapshot di
 * oggi (total_calories_kcal), mai stimato: se manca, nessun residuo.
 */
/** Stato della ricerca alimenti nel modulo «Aggiungi voce» (passo 477). */
data class DiarioItemSearchState(
    val query: String = "",
    val localResults: List<it.evoluzione.evo4.data.model.FoodItemRecord> = emptyList(),
    val webResults: List<it.evoluzione.evo4.data.model.FoodItemRecord> = emptyList(),
    val webStatus: it.evoluzione.evo4.ui.foodchat.OffSearchStatus? = null,
    val searching: Boolean = false,
    val statusText: String? = null,
    /** Compilazione campi richiesta dalla scelta di un risultato (id crescente). */
    val fill: DiarioItemFill? = null,
    val fillId: Int = 0,
)

class DiarioViewModel(
    private val repository: EvoRepository,
    private val localCatalogProvider: () -> List<it.evoluzione.evo4.data.model.FoodItemRecord> = { emptyList() },
    private val webFetcher: it.evoluzione.evo4.ui.foodchat.OpenFoodFactsFetcher? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<DiarioState?>(null)
    val state: StateFlow<DiarioState?> = _state

    private val _itemSearch = MutableStateFlow(DiarioItemSearchState())
    val itemSearch: StateFlow<DiarioItemSearchState> = _itemSearch

    private var selectedMealId: String? = null

    /**
     * Ricerca nel modulo «Aggiungi voce» (passo 477): STESSA ricerca
     * della chat alimenti — prima il database integrato/storico
     * (pasti locali + catalogo locale, via buildIntegratedCatalog e
     * searchFoods), poi Open Food Facts in automatico SOLO se il
     * locale non trova nulla (stesso fetcher/parser/ordinamento 473).
     * Stati onesti via diarioSearchStatusText.
     */
    fun searchItemFood(query: String) {
        val q = query.trim()
        if (q.isEmpty() || _itemSearch.value.searching) return
        _itemSearch.value = DiarioItemSearchState(query = q, searching = true,
            statusText = "Ricerca di «$q» nel database…")
        viewModelScope.launch {
            val catalog = it.evoluzione.evo4.ui.foodchat.buildIntegratedCatalog(
                repository.allLocalMeals(), localCatalogProvider())
            val local = it.evoluzione.evo4.ui.foodsearch.searchFoods(catalog, q).results
            if (!diarioShouldSearchWeb(local)) {
                _itemSearch.value = DiarioItemSearchState(query = q, localResults = local,
                    statusText = diarioSearchStatusText(q, local.size, null, 0))
                return@launch
            }
            val fetcher = webFetcher
            if (fetcher == null) {
                _itemSearch.value = DiarioItemSearchState(query = q,
                    webStatus = it.evoluzione.evo4.ui.foodchat.OffSearchStatus.NETWORK_ERROR,
                    statusText = "Nessun risultato nel database per «$q» e ricerca in rete non collegata in questa build: compila i valori a mano")
                return@launch
            }
            _itemSearch.value = DiarioItemSearchState(query = q,
                statusText = diarioSearchStatusText(q, 0, null, 0))
            val json = try { fetcher.searchJson(q) } catch (e: Exception) { null }
            val result = it.evoluzione.evo4.ui.foodchat.parseOpenFoodFacts(json, q)
            _itemSearch.value = DiarioItemSearchState(query = q,
                webResults = result.proposals, webStatus = result.status,
                statusText = diarioSearchStatusText(q, 0, result.status, result.proposals.size))
        }
    }

    /** Scelta di un risultato (locale o web): compila i campi del modulo, scalati sulla quantita' scritta. */
    fun selectItemResult(index: Int, fromWeb: Boolean, quantityG: Double?) {
        val s = _itemSearch.value
        val result = (if (fromWeb) s.webResults else s.localResults).getOrNull(index) ?: return
        _itemSearch.value = s.copy(
            fill = diarioItemFill(result, quantityG), fillId = s.fillId + 1,
            statusText = "«${result.foodName}» scelto: campi compilati" +
                if (quantityG != null && quantityG > 0.0) " per ${quantityG} g — controlla e aggiungi la voce" else " (valori per 100 g) — controlla e aggiungi la voce")
    }

    /** Lotto 534: giorno dell'ultimo caricamento, per il reset alla ripresa. */
    private var loadedDateIso: String? = null

    /**
     * Lotto 534 (recidiva 518): il Diario torna visibile/in primo piano.
     * Se il giorno di calendario e' cambiato dall'ultimo caricamento (o
     * lo stato e' su un giorno diverso da oggi), si ricarica su OGGI —
     * stessa regola pura della Home (HomeDateLogic.shouldResetToToday).
     */
    fun onResume() {
        val today = LocalDate.now()
        if (it.evoluzione.evo4.ui.home.HomeDateLogic.shouldResetToToday(
                _state.value?.date, today.toString(), loadedDateIso)) {
            load(today)
        }
    }

    fun load(date: LocalDate = LocalDate.now()) {
        loadedDateIso = date.toString()
        viewModelScope.launch {
            val iso = date.toString()
            val requirement = repository.snapshot(iso).value("total_calories_kcal")
            // Lotto 658: i pasti di IERI con voci accendono la chip
            // «Come ieri» nel pannello (Diario Pratico, punto 3).
            val yesterdayIso = date.minusDays(1).toString()
            val yesterdayTypes = yesterdayMealTypesWithItems(repository.diary(yesterdayIso).meals)
            _state.value = buildDiario(iso, repository.diary(iso), requirement)
                .copy(yesterdayMealTypes = yesterdayTypes)
        }
    }

    fun addMeal(mealType: String) {
        viewModelScope.launch {
            val iso = LocalDate.now().toString()
            val meal = createMeal(UUID.randomUUID().toString(), iso, mealType) ?: return@launch
            repository.saveMeal(meal)
            selectedMealId = meal.backendId
            load()
        }
    }

    fun selectMeal(mealId: String) { selectedMealId = mealId }

    fun selectedMeal(): FoodMealRecord? =
        _state.value?.meals?.firstOrNull { it.backendId == selectedMealId }
            ?: _state.value?.meals?.lastOrNull()

    fun addItem(foodName: String, quantity: Double?, quantityUnit: String?,
                caloriesKcal: Double?, proteinG: Double?, carbohydrateG: Double?, fatG: Double?) {
        val meal = selectedMeal() ?: return
        viewModelScope.launch {
            val updated = addItem(meal, foodName, quantity, quantityUnit, caloriesKcal, proteinG, carbohydrateG, fatG)
            if (updated != meal) { repository.saveMeal(updated); selectedMealId = updated.backendId }
            load()
        }
    }

    fun removeItem(mealId: String, itemIndex: Int) {
        val meal = _state.value?.meals?.firstOrNull { it.backendId == mealId } ?: return
        viewModelScope.launch {
            val updated = removeItem(meal, itemIndex)
            if (updated != meal) repository.saveMeal(updated)
            load()
        }
    }

    fun removeMeal(mealId: String) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)
            if (selectedMealId == mealId) selectedMealId = null
            load()
        }
    }
}
