package it.evoluzione.evo4.ui.foodchat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/** Archivio grezzo del database alimenti locale della chat (in app: SharedPreferences). */
interface FoodChatStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

data class FoodChatUiState(
    val catalogSize: Int,
    val lines: List<FoodChatLine>,
    val parseStatus: String?,
    val savedMessage: String?,
    val totalsText: String?,
)

/**
 * ViewModel Chat alimenti: il catalogo integrato nasce dagli alimenti
 * storici locali (ultimi 90 giorni di diario Room) + catalogo barcode +
 * alimenti nuovi salvati dalla chat (FoodChatStore). La conferma salva il
 * pasto nel diario via EvoRepository.saveMeal e i nuovi alimenti nel
 * database locale. Nessuna ricerca in rete, dichiarato nella schermata.
 */
class FoodChatViewModel(
    private val repository: EvoRepository,
    private val store: FoodChatStore,
    private val localCatalogProvider: () -> List<FoodItemRecord> = { emptyList() },
    private val onMealSaved: () -> Unit = {},
) : ViewModel() {

    private val _state = MutableStateFlow<FoodChatUiState?>(null)
    val state: StateFlow<FoodChatUiState?> = _state

    private var catalog: List<FoodItemRecord> = emptyList()
    private var chatFoods: List<FoodItemRecord> = emptyList()
    private var lines: List<FoodChatLine> = emptyList()
    private var parseStatus: String? = null

    private fun current(saved: String? = null): FoodChatUiState = FoodChatUiState(
        catalogSize = catalog.size,
        lines = lines,
        parseStatus = parseStatus,
        savedMessage = saved,
        totalsText = if (lines.isEmpty()) null else chatTotalsText(lines),
    )

    fun load() {
        viewModelScope.launch {
            chatFoods = parseChatFoods(store.readRaw())
            val history = repository.recentMeals(90)
            catalog = buildIntegratedCatalog(history, localCatalogProvider() + chatFoods)
            lines = emptyList()
            parseStatus = null
            _state.value = current()
        }
    }

    fun analyze(text: String) {
        val parse = parseFoodChat(text, catalog)
        lines = parse.lines
        parseStatus = parse.statusText
        _state.value = current(parse.statusText)
    }

    fun setQuantity(index: Int, quantityG: Double?) {
        if (index !in lines.indices) return
        lines = lines.mapIndexed { i, l -> if (i == index) withQuantity(l, quantityG) else l }
        _state.value = current()
    }

    fun setManualValues(index: Int, kcal: Double?, protein: Double?, carbs: Double?, fat: Double?) {
        if (index !in lines.indices) return
        val line = lines[index]
        val per = manualPer100Food(line.requestedName, kcal, protein, carbs, fat)
        if (per == null) {
            _state.value = current("Valori non validi per «${line.requestedName}»: servono almeno le kcal per 100 g (>= 0)")
            return
        }
        lines = lines.mapIndexed { i, l -> if (i == index) withManualValues(l, per) else l }
        _state.value = current("Valori salvati per «${line.requestedName}»: entrera' nel pasto e nel database alimenti")
    }

    fun removeLine(index: Int) {
        if (index !in lines.indices) return
        lines = lines.filterIndexed { i, _ -> i != index }
        _state.value = current()
    }

    /** Conferma: salva il pasto nel diario di oggi e i nuovi alimenti nel database locale. */
    fun confirm(mealType: String) {
        val result = buildChatMeal(UUID.randomUUID().toString(), LocalDate.now().toString(), mealType, lines)
        if (result.meal == null) {
            _state.value = current(result.statusText)
            return
        }
        viewModelScope.launch {
            repository.saveMeal(result.meal)
            if (result.newFoods.isNotEmpty()) {
                chatFoods = mergeChatFoods(chatFoods, result.newFoods)
                store.writeRaw(serializeChatFoods(chatFoods))
                val history = repository.recentMeals(90)
                catalog = buildIntegratedCatalog(history, localCatalogProvider() + chatFoods)
            }
            lines = emptyList()
            parseStatus = null
            _state.value = current(result.statusText)
            onMealSaved()
        }
    }
}
