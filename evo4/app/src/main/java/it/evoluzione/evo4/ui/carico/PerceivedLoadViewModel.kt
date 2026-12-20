package it.evoluzione.evo4.ui.carico

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Carico percepito: schermata, caricamento, segnaposto
 * skeleton e animazioni sono DICHIARATI in questa schermata e
 * persistiti in locale (PerceivedLoadStore, in app
 * SharedPreferences). Il rendering reale di skeleton e animazioni
 * NON e' collegato: nessun effetto reale viene presunto.
 * Rifiuto = nessun salvataggio e motivo mostrato.
 */
class PerceivedLoadViewModel(
    private val store: PerceivedLoadStore,
) : ViewModel() {

    private val _state = MutableStateFlow<PerceivedLoadUiState?>(null)
    val state: StateFlow<PerceivedLoadUiState?> = _state

    private var screenId: String? = null
    private var loading: Boolean = false
    private var placeholders: List<SkeletonPlaceholder> = emptyList()
    private var animations: List<AnimationSpec> = emptyList()

    private fun current(message: String? = null): PerceivedLoadUiState {
        val s = buildPerceivedLoadUiState(screenId, loading, placeholders, animations)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistPerceivedLoadData(store, screenId, loading, placeholders, animations, message)
    }

    fun load() {
        screenId = parseScreenId(store.readScreenRaw())
        loading = parseLoadingDeclared(store.readLoadingRaw())
        placeholders = parsePlaceholders(store.readPlaceholdersRaw())
        animations = parseAnimations(store.readAnimationsRaw())
        _state.value = current()
    }

    fun setScreen(name: String) {
        if (name.isBlank()) { _state.value = current("Nome schermata vuoto: rifiutato, mai inventato"); return }
        screenId = name.trim(); persist("Schermata dichiarata: «${name.trim()}»")
    }
    fun clearScreen() {
        if (screenId == null) { _state.value = current("Nessuna schermata dichiarata: rimozione rifiutata"); return }
        screenId = null; persist("Schermata dichiarata rimossa: mai presunta")
    }
    fun setLoading(declared: Boolean) {
        loading = declared
        persist(if (declared) "Caricamento dichiarato per la schermata (rendering reale non collegato, dichiarato)" else "Caricamento NON dichiarato: skeleton mai presunto")
    }
    fun addPlaceholder(section: String, widthText: String, heightText: String, finalWidthText: String, finalHeightText: String) {
        fun num(t: String) = t.trim().replace(',', '.').toDoubleOrNull()
        val w = num(widthText); val h = num(heightText); val fw = num(finalWidthText); val fh = num(finalHeightText)
        if (w == null || h == null || fw == null || fh == null) {
            _state.value = current("Dimensioni segnaposto non numeriche: rifiutate, mai corrette"); return
        }
        val r = addSkeletonPlaceholder(placeholders, SkeletonPlaceholder(section, w, h, fw, fh))
        if (r.reason != null) { _state.value = current(r.reason); return }
        placeholders = r.placeholders; persist("Segnaposto «${section.trim()}» aggiunto ai segnaposto dichiarati")
    }
    fun removePlaceholder(sectionId: String) {
        val r = removeSkeletonPlaceholder(placeholders, sectionId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        placeholders = r.placeholders; persist("Segnaposto «$sectionId» rimosso")
    }
    fun addAnimation(name: String, kind: AnimationKind, durationText: String) {
        val d = durationText.trim().toIntOrNull()
        if (d == null) { _state.value = current("Durata animazione «$durationText» non numerica: rifiutata, mai corretta"); return }
        val r = addAnimationSpec(animations, AnimationSpec(name, kind, d))
        if (r.reason != null) { _state.value = current(r.reason); return }
        animations = r.animations; persist("Animazione «${name.trim()}» aggiunta alle animazioni dichiarate")
    }
    fun removeAnimation(name: String) {
        val r = removeAnimationSpec(animations, name)
        if (r.reason != null) { _state.value = current(r.reason); return }
        animations = r.animations; persist("Animazione «$name» rimossa")
    }
}
