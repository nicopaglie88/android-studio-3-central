package it.evoluzione.evo4.ui.notifiche

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Notifiche: preferenze persistite in locale (NotificheStore,
 * in app SharedPreferences) tramite la logica host-verificata; il
 * permesso di sistema e' letto dal provider reale di MainActivity
 * (POST_NOTIFICATIONS su Android 13+, sempre concesso prima).
 * Il centro interno parte vuoto: nessun evento reale e' ancora stato
 * registrato dall'app in questa sessione — mai eventi inventati.
 * Nessun Worker di promemoria e' ancora collegato: la schermata lo
 * dichiara, le preferenze sono solo salvate e pronte.
 */
class NotificheViewModel(
    private val store: NotificheStore,
    private val permissionProvider: () -> Boolean = { false },
) : ViewModel() {

    private val _state = MutableStateFlow<NotificheUiState?>(null)
    val state: StateFlow<NotificheUiState?> = _state

    private var events: List<NotificationEvent> = emptyList()

    fun load() {
        _state.value = buildNotificheState(parsePrefs(store.readRaw()), events, permissionProvider())
    }

    private fun apply(prefs: NotificationPrefs) {
        val (_, newState) = saveNotifichePrefs(store, prefs, events, permissionProvider())
        _state.value = newState
    }

    fun toggleCategory(category: NotificationCategory, enabled: Boolean) {
        val current = _state.value?.prefs ?: parsePrefs(store.readRaw())
        apply(toggleCategory(current, category, enabled))
    }

    fun setQuietEnabled(enabled: Boolean) {
        val current = _state.value?.prefs ?: parsePrefs(store.readRaw())
        apply(current.copy(quietEnabled = enabled))
    }

    fun setShowPreview(show: Boolean) {
        val current = _state.value?.prefs ?: parsePrefs(store.readRaw())
        apply(current.copy(showPreview = show))
    }

    /** Orari silenziosi da testi «HH:MM»: parse fallito = nulla salvato, motivo dichiarato. */
    fun saveQuietWindow(startText: String, endText: String) {
        val current = _state.value?.prefs ?: parsePrefs(store.readRaw())
        val start = parseMinuteOfDay(startText)
        val end = parseMinuteOfDay(endText)
        if (start == null || end == null) {
            _state.value = buildNotificheState(current, events, permissionProvider())
                .copy(savedMessage = "Orari non validi (formato HH:MM): non ho salvato nulla")
            return
        }
        apply(current.copy(quietEnabled = true, quietStartMin = start, quietEndMin = end))
    }

    fun markRead(id: String) {
        events = markRead(events, id)
        val current = _state.value?.prefs ?: parsePrefs(store.readRaw())
        _state.value = buildNotificheState(current, events, permissionProvider())
    }
}
