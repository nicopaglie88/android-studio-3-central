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
    /** Esito dichiarato della sync storico backend (passo 361); null prima del load. */
    val historySyncText: String?,
    val lines: List<FoodChatLine>,
    val parseStatus: String?,
    val savedMessage: String?,
    val totalsText: String?,
    /** Indice della riga con ricerca web in corso; -1 = nessuna. */
    val webSearchingIndex: Int = -1,
)

/**
 * ViewModel Chat alimenti (correzione passo 361 da collaudo reale):
 * - il catalogo integrato nasce dallo STORICO COMPLETO: a ogni load, se il
 *   remoto e' collegato, syncMealsHistory scarica TUTTI i pasti storici
 *   dal backend (la finestra di 7 giorni della sync ordinaria lasciava il
 *   catalogo a 0 pur con 75 voci storiche presenti), poi il catalogo si
 *   costruisce da TUTTI i pasti locali + catalogo barcode + alimenti
 *   salvati dalla chat. Il contatore riflette gli alimenti reali caricati;
 * - un cibo non trovato puo' essere cercato su Open Food Facts
 *   ([webFetcher] iniettato; null = ricerca web non collegata, dichiarato):
 *   la proposta resta IN ATTESA finche' Nicola non conferma; solo i valori
 *   confermati entrano nel pasto e nel database locale.
 * La conferma salva il pasto nel diario via EvoRepository.saveMeal e i
 * nuovi alimenti (a mano o web confermati) nel database locale.
 */
class FoodChatViewModel(
    private val repository: EvoRepository,
    private val store: FoodChatStore,
    private val localCatalogProvider: () -> List<FoodItemRecord> = { emptyList() },
    private val onMealSaved: () -> Unit = {},
    private val webFetcher: OpenFoodFactsFetcher? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<FoodChatUiState?>(null)
    val state: StateFlow<FoodChatUiState?> = _state

    private var catalog: List<FoodItemRecord> = emptyList()
    private var chatFoods: List<FoodItemRecord> = emptyList()
    private var lines: List<FoodChatLine> = emptyList()
    private var parseStatus: String? = null
    private var historySyncText: String? = null
    private var webSearchingIndex: Int = -1

    private fun current(saved: String? = null): FoodChatUiState = FoodChatUiState(
        catalogSize = catalog.size,
        historySyncText = historySyncText,
        lines = lines,
        parseStatus = parseStatus,
        savedMessage = saved,
        totalsText = if (lines.isEmpty()) null else chatTotalsText(lines),
        webSearchingIndex = webSearchingIndex,
    )

    private suspend fun rebuildCatalog() {
        val history = repository.allLocalMeals()
        catalog = buildIntegratedCatalog(history, localCatalogProvider() + chatFoods)
    }

    fun load() {
        viewModelScope.launch {
            chatFoods = parseChatFoods(store.readRaw())
            historySyncText = if (!repository.isRemoteConnected()) {
                rebuildCatalog()
                "Backend non collegato: catalogo dai soli dati gia' sul telefono (${catalog.size} alimenti)"
            } else {
                try {
                    val applied = repository.syncMealsHistory()
                    rebuildCatalog()
                    val meals = repository.mealCount()
                    "Storico backend sincronizzato: $meals pasti sul telefono · ${catalog.size} alimenti nel database integrato" +
                        " (nuovi ${applied.inserted}, aggiornati ${applied.updated}, gia' presenti ${applied.skipped})"
                } catch (e: Exception) {
                    rebuildCatalog()
                    "Sync storico non riuscita (${e.message ?: "errore di rete"}): catalogo dai dati gia' sul telefono (${catalog.size} alimenti)"
                }
            }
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

    /**
     * Ricerca di riserva in rete per una riga non trovata: la prima
     * proposta Open Food Facts diventa proposta IN ATTESA di conferma
     * (mai applicata da sola). Fetcher assente o rete muta = dichiarato,
     * resta l'inserimento a mano.
     */
    fun searchWeb(index: Int) {
        if (index !in lines.indices || webSearchingIndex >= 0) return
        val line = lines[index]
        if (line.found || line.ready) return
        val fetcher = webFetcher
        if (fetcher == null) {
            _state.value = current("Ricerca in rete non collegata in questa build: inserisci i valori a mano per «${line.requestedName}»")
            return
        }
        webSearchingIndex = index
        _state.value = current()
        viewModelScope.launch {
            val json = try { fetcher.searchJson(line.requestedName) } catch (e: Exception) { null }
            val result = parseOpenFoodFacts(json, line.requestedName)
            webSearchingIndex = -1
            val proposal = result.proposals.firstOrNull()
            if (proposal == null) {
                _state.value = current(result.statusText)
            } else {
                lines = lines.mapIndexed { i, l -> if (i == index) withWebProposal(l, proposal) else l }
                _state.value = current(result.statusText + " · proposta: ${proposal.foodName} — confermala nella riga per usarla")
            }
        }
    }

    /** Conferma esplicita della proposta web: da qui il cibo entra in pasto e database locale. */
    fun confirmWeb(index: Int) {
        if (index !in lines.indices) return
        val name = lines[index].requestedName
        lines = lines.mapIndexed { i, l -> if (i == index) confirmWebProposal(l) else l }
        _state.value = current("Valori Open Food Facts confermati per «$name»: entrera' nel pasto e nel database alimenti")
    }

    fun rejectWeb(index: Int) {
        if (index !in lines.indices) return
        val name = lines[index].requestedName
        lines = lines.mapIndexed { i, l -> if (i == index) rejectWebProposal(l) else l }
        _state.value = current("Proposta Open Food Facts rifiutata per «$name»: nessun valore usato")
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
                rebuildCatalog()
            }
            lines = emptyList()
            parseStatus = null
            _state.value = current(result.statusText)
            onMealSaved()
        }
    }
}
