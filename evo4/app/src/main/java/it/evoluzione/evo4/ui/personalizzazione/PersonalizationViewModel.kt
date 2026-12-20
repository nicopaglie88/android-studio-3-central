package it.evoluzione.evo4.ui.personalizzazione

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Personalizzazione: tema, densita', haptics, campioni
 * e ordine Home sono DICHIARATI in questa schermata e persistiti
 * in locale (PersonalizationStore, in app SharedPreferences).
 * Applicazione reale al tema, seguire-sistema, vibrazione reale
 * e applicazione dell'ordine alla Home reale NON sono collegati:
 * nessun effetto reale viene presunto. Rifiuto = nessun
 * salvataggio e motivo mostrato.
 */
class PersonalizationViewModel(
    private val store: PersonalizationStore,
) : ViewModel() {

    private val _state = MutableStateFlow<PersonalizationUiState?>(null)
    val state: StateFlow<PersonalizationUiState?> = _state

    private var theme: ThemePreference? = null
    private var density: DensityMode? = null
    private var haptics: List<HapticPreference> = emptyList()
    private var samples: List<DensitySample> = emptyList()
    private var order: List<String> = emptyList()

    private fun current(message: String? = null): PersonalizationUiState {
        val s = buildPersonalizationUiState(theme, density, haptics, samples, order)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistPersonalizationData(store, theme, density, haptics, samples, order, message)
    }

    fun load() {
        theme = parseThemePreference(store.readThemeRaw())
        density = parseDensityMode(store.readDensityRaw())
        haptics = parseHaptics(store.readHapticsRaw())
        samples = parseDensitySamples(store.readSamplesRaw())
        order = parseHomeOrder(store.readOrderRaw())
        _state.value = current()
    }

    fun setTheme(mode: ThemePreference) { theme = mode; persist("Tema dichiarato: ${mode.label} (applicazione al tema reale non collegata, dichiarata)") }
    fun clearTheme() {
        if (theme == null) { _state.value = current("Nessun tema dichiarato: rimozione rifiutata"); return }
        theme = null; persist("Tema dichiarato rimosso: tema non dichiarato, mai presunto")
    }
    fun setDensity(mode: DensityMode) { density = mode; persist("Densita' dichiarata: ${mode.label} (${mode.factorPercent}%)") }
    fun clearDensity() {
        if (density == null) { _state.value = current("Nessuna densita' dichiarata: rimozione rifiutata"); return }
        density = null; persist("Densita' dichiarata rimossa: mai presunta standard")
    }
    fun setHaptic(category: HapticCategory, enabled: Boolean) {
        val r = setHapticPreference(haptics, HapticPreference(category, enabled))
        haptics = r.haptics; persist("Haptics ${category.label}: dichiarato ${if (enabled) "attivo" else "spento"} (vibrazione reale non collegata, dichiarata)")
    }
    fun removeHaptic(category: HapticCategory) {
        val r = removeHapticPreference(haptics, category)
        if (r.reason != null) { _state.value = current(r.reason); return }
        haptics = r.haptics; persist("Dichiarazione haptics ${category.label} rimossa: categoria non dichiarata, mai presunta")
    }
    fun addSample(name: String, baseText: String) {
        val b = baseText.trim().replace(',', '.').toDoubleOrNull()
        if (b == null) { _state.value = current("Spaziatura campione «$baseText» non numerica: rifiutata, mai corretta"); return }
        val r = addDensitySample(samples, DensitySample(name, b))
        if (r.reason != null) { _state.value = current(r.reason); return }
        samples = r.samples; persist("Campione «${name.trim()}» aggiunto ai campioni dichiarati")
    }
    fun removeSample(name: String) {
        val r = removeDensitySample(samples, name)
        if (r.reason != null) { _state.value = current(r.reason); return }
        samples = r.samples; persist("Campione «$name» rimosso")
    }
    fun declareSpecOrder() { order = HOME_SECTION_IDS; persist("Ordine Home dichiarato: ordine di riferimento SPEC-HOME, applicazione alla Home reale non collegata, dichiarata") }
    fun moveSection(id: String, up: Boolean) {
        val r = moveHomeSection(order, id, up)
        if (r.reason != null) { _state.value = current(r.reason); return }
        order = r.order; persist("Sezione «${HOME_SECTION_LABELS[id] ?: id}» spostata ${if (up) "su" else "giu'"} nell'ordine dichiarato")
    }
    fun clearOrder() {
        if (order.isEmpty()) { _state.value = current("Nessun ordine Home dichiarato: rimozione rifiutata"); return }
        order = emptyList(); persist("Ordine Home dichiarato rimosso: resta il riferimento SPEC-HOME, nessun ordine efficace presunto")
    }
}
