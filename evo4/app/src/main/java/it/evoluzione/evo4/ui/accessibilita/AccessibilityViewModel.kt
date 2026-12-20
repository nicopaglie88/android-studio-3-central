package it.evoluzione.evo4.ui.accessibilita

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Accessibilita': tema/icona, coppie, target, campioni
 * e scala font sono DICHIARATI in questa schermata e persistiti
 * in locale (AccessibilityStore, in app SharedPreferences).
 * La lettura di tema/scala di sistema NON e' collegata: nessun
 * valore di sistema viene letto o presunto. Rifiuto = nessun
 * salvataggio e motivo mostrato.
 */
class AccessibilityViewModel(
    private val store: AccessibilityStore,
) : ViewModel() {

    private val _state = MutableStateFlow<AccessibilityUiState?>(null)
    val state: StateFlow<AccessibilityUiState?> = _state

    private var themeMode: A11yThemeMode? = null
    private var iconName: String? = null
    private var pairs: List<A11yColorPair> = emptyList()
    private var targets: List<A11yTarget> = emptyList()
    private var samples: List<A11yTextSample> = emptyList()
    private var scale: Int? = null

    private fun current(message: String? = null): AccessibilityUiState {
        val s = buildAccessibilityUiState(themeMode, iconName, pairs, targets, samples, scale)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistAccessibilityData(store, themeMode, iconName, pairs, targets, samples, scale, message)
    }

    fun load() {
        themeMode = parseA11yTheme(store.readThemeRaw())
        iconName = parseA11yIcon(store.readIconRaw())
        pairs = parseA11yPairs(store.readPairsRaw())
        targets = parseA11yTargets(store.readTargetsRaw())
        samples = parseA11yTextSamples(store.readSamplesRaw())
        scale = parseA11yScale(store.readScaleRaw())
        _state.value = current()
    }

    fun setTheme(mode: A11yThemeMode) { themeMode = mode; persist("Tema dichiarato: ${mode.label}") }
    fun clearTheme() {
        if (themeMode == null) { _state.value = current("Nessun tema dichiarato: rimozione rifiutata"); return }
        themeMode = null; persist("Tema dichiarato rimosso: tema non dichiarato, mai presunto")
    }
    fun setIcon(text: String) {
        val v = text.trim()
        if (v.isEmpty()) { _state.value = current("Nome icona vuoto: rifiutato, mai inventato"); return }
        iconName = v; persist("Icona dichiarata: «$v»")
    }
    fun clearIcon() {
        if (iconName == null) { _state.value = current("Nessuna icona dichiarata: rimozione rifiutata"); return }
        iconName = null; persist("Icona dichiarata rimossa")
    }
    fun setScale(text: String) {
        val v = text.trim().toIntOrNull()
        if (v == null || v !in 50..400) { _state.value = current("Scala font «$text» non valida (serve 50..400%): rifiutata, mai presunta di sistema"); return }
        scale = v; persist("Scala font dichiarata: $v% (scenario 130% ${if (v >= REQUIRED_FONT_SCALE_PERCENT) "coperto" else "NON coperto"})")
    }
    fun addPair(name: String, fg: String, bg: String, large: Boolean) {
        val r = addA11yPair(pairs, A11yColorPair(name, fg, bg, large))
        if (r.reason != null) { _state.value = current(r.reason); return }
        pairs = r.pairs; persist("Coppia «${name.trim()}» aggiunta alle coppie dichiarate")
    }
    fun removePair(name: String) {
        val r = removeA11yPair(pairs, name)
        if (r.reason != null) { _state.value = current(r.reason); return }
        pairs = r.pairs; persist("Coppia «$name» rimossa")
    }
    fun addTarget(name: String, widthText: String, heightText: String) {
        val w = widthText.trim().toIntOrNull(); val h = heightText.trim().toIntOrNull()
        if (w == null || h == null) { _state.value = current("Dimensioni target non numeriche: rifiutate, mai corrette"); return }
        val r = addA11yTarget(targets, A11yTarget(name, w, h))
        if (r.reason != null) { _state.value = current(r.reason); return }
        targets = r.targets; persist("Target «${name.trim()}» aggiunto")
    }
    fun removeTarget(name: String) {
        val r = removeA11yTarget(targets, name)
        if (r.reason != null) { _state.value = current(r.reason); return }
        targets = r.targets; persist("Target «$name» rimosso")
    }
    fun addSample(name: String, baseText: String) {
        val b = baseText.trim().replace(',', '.').toDoubleOrNull()
        if (b == null) { _state.value = current("Dimensione campione «$baseText» non numerica: rifiutata, mai corretta"); return }
        val r = addA11yTextSample(samples, A11yTextSample(name, b))
        if (r.reason != null) { _state.value = current(r.reason); return }
        samples = r.samples; persist("Campione «${name.trim()}» aggiunto")
    }
    fun removeSample(name: String) {
        val r = removeA11yTextSample(samples, name)
        if (r.reason != null) { _state.value = current(r.reason); return }
        samples = r.samples; persist("Campione «$name» rimosso")
    }
}
