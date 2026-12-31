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
 * EvoRepository.saveMeal/deleteMeal. L'obiettivo (lotto 693, E44) e' il
 * PRESUNTO dello stesso motore della Dashboard (EnergyBalanceLogic:
 * BMR Mifflin + attive efficaci HC+sessioni, ripiego coerente dalle
 * totali) — mai piu' il totale cumulativo total_calories_kcal, che era
 * un'altra definizione e un'altra sorgente (fuga dati 2026-12-27:
 * Diario 3.312 contro Dashboard 2.007). Motore non calcolabile
 * (profilo/peso/fonti assenti) -> obiettivo null: nessun numero
 * inventato e nessun totale travestito da obiettivo.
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
    /** Lotto 693 (E44): profilo per il motore energia, stessa fonte
     * della Home (prefs impostazioni parsate in MainActivity). */
    private val settingsProvider: () -> it.evoluzione.evo4.ui.impostazioni.EvoSettings? = { null },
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
                repository.allLocalMeals(), localCatalogProvider(),
                verifiedDb = repository.verifiedFoods())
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
        // Lotto 827 (E76, voce chat 1 2026-12-28 09:14): alla
        // riapertura del Diario si scaricano i pasti di OGGI dal
        // remoto — cosi' un pasto scritto su Neon dalla chat
        // collegata compare senza attendere la sync periodica.
        refreshMealsFromRemote()
    }

    /**
     * Sync pasti di oggi dal remoto (idempotente in EvoRepository:
     * dedup su UUID backend / externalRequestId, nessun duplicato,
     * nessuno storico scaricato). Un errore di rete NON rompe la
     * vista: restano i dati locali gia' in Room e la sync successiva
     * riprova — mai un'eccezione verso la UI, mai un dato inventato.
     */
    fun refreshMealsFromRemote() {
        viewModelScope.launch {
            try { repository.syncMeals(LocalDate.now().toString()) } catch (e: Exception) { /* resta il locale */ }
            load()
        }
    }

    fun load(date: LocalDate = LocalDate.now()) {
        loadedDateIso = date.toString()
        viewModelScope.launch {
            val iso = date.toString()
            // Lotto 693 (E44): obiettivo = presunto del motore, lo
            // STESSO numero della Dashboard per costruzione (stessa
            // funzione pura, stessi ingredienti): profilo dalle
            // impostazioni, peso = ultima pesata <= data, attive HC +
            // kcal sessioni del giorno, totale solo come ripiego
            // coerente del motore. Niente motore -> nessun obiettivo.
            val snap = repository.snapshot(iso)
            val settings = settingsProvider()
            // Lotto 957 (D1): fornitore unico — storia pesi dagli
            // stessi snapshot degli ultimi 30 giorni (ordine
            // crescente del repository), peso = ultima pesata <= data
            // scelto dal fornitore, come in tutti gli altri punti.
            val snaps30 = repository.snapshotsBetween(
                date.minusDays(30).toString(), iso)
            val weightHistory = snaps30
                .filter { it.recordDate <= iso }
                .mapNotNull { sn -> sn.value("weight_kg")?.let { sn.recordDate to it } }
            val now = java.time.LocalTime.now()
            val minutes = if (date == LocalDate.now()) now.hour * 60 + now.minute else 1440
            val requirement = if (settings != null) {
                it.evoluzione.evo4.ui.home.presunteDelGiorno(
                    snap, weightHistory,
                    it.evoluzione.evo4.ui.home.ProfiloPresunte(settings.heightCm, settings.birthYear, settings.sex),
                    minutes,
                )?.projectedKcal
            } else null
            // Lotto 682 (E26): niente piu' caricamento dei pasti di ieri
            // per la chip «Come ieri» (rimossa su richiesta di Nicola);
            // (il percorso scritto «come ieri» viveva nel guscio
            // foodchat, rimosso col lotto 947.)
            // Lotto 885: obiettivi macro dalle impostazioni (stessa
            // fonte della Dashboard) per il riepilogo unico.
            // Lotto 995 (E125): rendimento ultimi 7 giorni — stessi
            // ingredienti e stesso motore del giorno singolo per
            // ogni giorno della finestra (snapshot del giorno dagli
            // snapshotsBetween gia' caricati, storia pesi condivisa;
            // giorni passati a giornata intera, il giorno in vista
            // riusa il requirement gia' calcolato).
            val snapByDate = snaps30.associateBy { it.recordDate }
            val rendimentoInputs = (6 downTo 0).map { back ->
                val d = date.minusDays(back.toLong())
                val dIso = d.toString()
                val proj = when {
                    settings == null -> null
                    dIso == iso -> requirement
                    else -> it.evoluzione.evo4.ui.home.presunteDelGiorno(
                        snapByDate[dIso], weightHistory,
                        it.evoluzione.evo4.ui.home.ProfiloPresunte(
                            settings.heightCm, settings.birthYear, settings.sex),
                        1440)?.projectedKcal
                }
                RendimentoDayInput(dIso, repository.diary(dIso).totalCaloriesKcal, proj)
            }
            _state.value = if (settings != null) buildDiario(iso, repository.diary(iso), requirement,
                it.evoluzione.evo4.ui.home.MacroGoals(
                    settings.proteinGoalG, settings.carbsGoalG, settings.fatGoalG),
                rendimentoInputs = rendimentoInputs)
            else buildDiario(iso, repository.diary(iso), requirement,
                rendimentoInputs = rendimentoInputs)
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
