package it.evoluzione.evo4.ui.evoluzione

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Freschezza globale: misure dichiarate e istante di
 * riferimento dichiarato sono persistiti in locale
 * (FreshnessStore, in app SharedPreferences).
 *
 * ONESTA': tutto cio' che questa schermata mostra e' DICHIARATO
 * in questa schermata — il collegamento alle misure reali delle
 * fonti non e' ancora collegato, quindi nessuna ora viene letta
 * dal sistema e il riferimento non viene mai sostituito con un
 * «adesso» presunto. Ogni azione passa dalla logica pura:
 * rifiuto dichiarato = nessun salvataggio e motivo mostrato.
 */
class FreshnessViewModel(
    private val store: FreshnessStore,
) : ViewModel() {

    private val _state = MutableStateFlow<FreshnessUiState?>(null)
    val state: StateFlow<FreshnessUiState?> = _state

    private var records: List<FreshnessRecord> = emptyList()
    private var referenceAt: String? = null

    private fun current(message: String? = null): FreshnessUiState {
        val s = buildFreshnessUiState(records, referenceAt)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistFreshnessData(store, records, referenceAt, message)
    }

    /**
     * Mostra la freschezza costruita dalle LETTURE REALI delle
     * fonti (passo 378): lo stato viene dal ponte puro
     * [buildRealFreshnessFeed] col riferimento dichiarato corrente.
     * Le misure dichiarate a mano NON vengono toccate ne' salvate
     * sopra: restano nello store e tornano con load()/le azioni
     * dichiarate. Zero letture valide = stato onesto «fonti reali
     * non collegate», mai un collegamento dichiarato a vuoto.
     */
    fun showRealFeed(readings: List<RealSourceReading>) {
        val feed = buildRealFreshnessFeed(readings, referenceAt)
        _state.value = feed.uiState.copy(
            savedMessage = if (feed.uiState.realSourcesConnected) {
                "Freschezza dalle fonti reali: ${feed.records.size} letture reali, " +
                    "${feed.rejectedReadings} rifiutate dal ponte e conteggiate"
            } else {
                "Nessuna lettura reale valida (${readings.size} fornite, ${feed.rejectedReadings} rifiutate): " +
                    "fonti reali non collegate, dichiarato"
            },
        )
    }

    fun load() {
        records = parseFreshnessRecords(store.readRecordsRaw())
        referenceAt = parseFreshnessInstant(store.readReferenceRaw())
        _state.value = current()
    }

    /** Imposta l'istante di riferimento DICHIARATO: istante non reale = rifiuto, nessun salvataggio. */
    fun setReference(text: String) {
        val parsed = parseFreshnessInstant(text)
        if (parsed == null) {
            _state.value = current("Istante di riferimento «$text» non valido (serve AAAA-MM-GGTHH:MM, data e ora reali): rifiutato, mai sostituito con un adesso presunto")
            return
        }
        referenceAt = parsed
        persist("Istante di riferimento dichiarato: $parsed (la freschezza si calcola solo rispetto a questo istante dichiarato)")
    }

    /** Aggiunge una misura DICHIARATA (fonte, istante AAAA-MM-GGTHH:MM): rifiuto dichiarato = nessun salvataggio. */
    fun addRecord(source: FreshnessSource, instantText: String) {
        val result = addFreshnessRecord(records, FreshnessRecord(source, instantText.trim()))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        records = result.records
        persist("Misura di ${source.label} alle ${instantText.trim()} aggiunta alle misure dichiarate")
    }

    /** Rimuove una misura dichiarata: rifiuto dichiarato = nessun salvataggio. */
    fun removeRecord(record: FreshnessRecord) {
        val result = removeFreshnessRecord(records, record)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        records = result.records
        persist("Misura di ${record.source.label} alle ${record.measuredAt} rimossa dalle misure dichiarate")
    }
}
