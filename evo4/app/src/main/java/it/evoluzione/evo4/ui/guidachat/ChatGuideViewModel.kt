package it.evoluzione.evo4.ui.guidachat

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Guida diario da chat (checklist P1-46): la proposta e i
 * requisiti di accessibilita' sono DICHIARATI in questa schermata e
 * persistiti in locale (ChatGuideStore, in app SharedPreferences).
 * L'inserimento reale nel Diario NON e' collegato: questa vista
 * prepara solo la bozza dichiarata, mai un inserimento automatico.
 * Rifiuto = nessun salvataggio e motivo mostrato.
 */
class ChatGuideViewModel(
    private val store: ChatGuideStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ChatGuideUiState?>(null)
    val state: StateFlow<ChatGuideUiState?> = _state

    private var proposal: DeclaredChatProposal = DeclaredChatProposal()
    private var declaredA11y: List<String> = emptyList()

    private fun current(message: String? = null): ChatGuideUiState {
        val s = buildChatGuideUiState(proposal, declaredA11y)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistChatGuideData(store, proposal, declaredA11y, message)
    }

    fun load() {
        proposal = parseChatProposal(store.readProposalRaw())
        declaredA11y = parseDeclaredA11y(store.readA11yRaw())
        _state.value = current()
    }

    fun setProposal(
        mealType: String?,
        foodName: String,
        quantityText: String,
        quantityUnit: String,
        caloriesText: String,
        proteinText: String,
        carbohydrateText: String,
        fatText: String,
        reviewConfirmed: Boolean,
    ) {
        fun num(text: String, label: String): Pair<Double?, String?> {
            if (text.isBlank()) return null to null
            val v = parseDeclaredGuideNumber(text)
            return if (v != null) v to null else null to "$label «$text» non numerico o non finito: rifiutato, mai corretto"
        }
        val (quantity, qErr) = num(quantityText, "Quantita'")
        if (qErr != null) { _state.value = current(qErr); return }
        val (calories, cErr) = num(caloriesText, "Kcal")
        if (cErr != null) { _state.value = current(cErr); return }
        val (protein, pErr) = num(proteinText, "Proteine")
        if (pErr != null) { _state.value = current(pErr); return }
        val (carbs, cbErr) = num(carbohydrateText, "Carboidrati")
        if (cbErr != null) { _state.value = current(cbErr); return }
        val (fat, fErr) = num(fatText, "Grassi")
        if (fErr != null) { _state.value = current(fErr); return }
        val next = DeclaredChatProposal(
            mealType = mealType,
            foodName = foodName.trim().takeIf { it.isNotEmpty() },
            quantity = quantity,
            quantityUnit = quantityUnit.trim().takeIf { it.isNotEmpty() },
            caloriesKcal = calories, proteinG = protein, carbohydrateG = carbs, fatG = fat,
            reviewConfirmed = reviewConfirmed,
        )
        val r = setDeclaredChatProposal(proposal, next)
        if (r.reason != null) { _state.value = current(r.reason); return }
        proposal = r.proposal
        persist("Proposta da chat guidata dichiarata e salvata in locale (bozza solo con conferma esplicita, inserimento reale nel Diario non collegato)")
    }

    fun clearProposal() {
        proposal = DeclaredChatProposal()
        persist("Proposta da chat guidata rimossa: di nuovo NON dichiarata, mai inventata")
    }

    fun addA11y(id: String) {
        val r = addDeclaredA11y(declaredA11y, id)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredA11y = r.declared
        persist("Requisito accessibilita' «${id.trim()}» dichiarato")
    }

    fun removeA11y(id: String) {
        val r = removeDeclaredA11y(declaredA11y, id)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredA11y = r.declared
        persist("Requisito accessibilita' «${id.trim()}» rimosso dai dichiarati")
    }
}
