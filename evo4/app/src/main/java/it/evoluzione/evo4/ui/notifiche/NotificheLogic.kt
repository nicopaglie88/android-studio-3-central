package it.evoluzione.evo4.ui.notifiche

/**
 * Logica pura dell'area «Notifiche» (checklist P1-31 notifiche opt-in,
 * P1-32 orari silenziosi/anteprima/privacy, P2-03 centro notifiche interno;
 * privacy P0-47: nessun dato di salute in log o notifiche).
 *
 * Regole oneste:
 * - tutte le categorie sono OPT-IN: default spente, mai attive di fabbrica;
 * - serve anche il permesso di sistema (Android 13+ POST_NOTIFICATIONS):
 *   senza permesso nessuna notifica viene dichiarata possibile;
 * - gli orari silenziosi bloccano tutte le categorie (nessuna eccezione
 *   nascosta) e l'esito dichiara sempre il motivo del blocco;
 * - il testo di anteprima e' SEMPRE generico per categoria: non contiene
 *   mai valori di salute (peso, kcal, passi, FC), anche se l'anteprima
 *   e' attiva — l'anteprima controlla solo se mostrare il testo generico
 *   o solo «Nuova notifica»;
 * - il centro notifiche interno conserva solo eventi reali registrati
 *   dall'app (lista vuota = nessun evento, mai eventi inventati) ed e'
 *   idempotente per id (replay = nessun duplicato).
 * Nessuna rete, nessun Android API in questo file.
 */

enum class NotificationCategory { ALLENAMENTO, PASTO, PASSI, SYNC, OTA }

fun categoryLabel(category: NotificationCategory): String = when (category) {
    NotificationCategory.ALLENAMENTO -> "Allenamento"
    NotificationCategory.PASTO -> "Pasti"
    NotificationCategory.PASSI -> "Passi"
    NotificationCategory.SYNC -> "Sincronizzazione"
    NotificationCategory.OTA -> "Aggiornamenti app"
}

/** Testo generico per categoria: nessun valore di salute, per P0-47. */
fun previewTextFor(category: NotificationCategory): String = when (category) {
    NotificationCategory.ALLENAMENTO -> "È ora del tuo allenamento"
    NotificationCategory.PASTO -> "Promemoria pasto"
    NotificationCategory.PASSI -> "Promemoria movimento"
    NotificationCategory.SYNC -> "Sincronizzazione completata"
    NotificationCategory.OTA -> "È disponibile un aggiornamento dell'app"
}

const val PREVIEW_HIDDEN_TEXT: String = "Nuova notifica"

data class NotificationPrefs(
    /** Opt-in per categoria; assente = spenta (default per tutte). */
    val enabled: Map<NotificationCategory, Boolean> = emptyMap(),
    val quietEnabled: Boolean = false,
    /** Minuti dal mezzanotte locale, 0..1439. */
    val quietStartMin: Int = 22 * 60,
    val quietEndMin: Int = 7 * 60,
    /** Se false, l'anteprima mostra solo PREVIEW_HIDDEN_TEXT. */
    val showPreview: Boolean = true,
) {
    fun isEnabled(category: NotificationCategory): Boolean = enabled[category] == true
}

/** Ritorna il motivo di rifiuto, o null se le preferenze sono valide. */
fun validatePrefs(prefs: NotificationPrefs): String? = when {
    prefs.quietStartMin !in 0..1439 || prefs.quietEndMin !in 0..1439 ->
        "Orari silenziosi non validi (0-23:59)"
    prefs.quietEnabled && prefs.quietStartMin == prefs.quietEndMin ->
        "Orario di inizio e fine degli orari silenziosi coincidono"
    else -> null
}

/** Finestra silenziosa, anche a cavallo della mezzanotte (es. 22:00-07:00). */
fun isQuietAt(prefs: NotificationPrefs, minuteOfDay: Int): Boolean {
    if (!prefs.quietEnabled || minuteOfDay !in 0..1439) return false
    val start = prefs.quietStartMin
    val end = prefs.quietEndMin
    return if (start < end) minuteOfDay in start until end
    else minuteOfDay >= start || minuteOfDay < end
}

data class NotifyDecision(val allowed: Boolean, val reason: String)

/**
 * Decisione completa e dichiarata: permesso di sistema, opt-in categoria,
 * orari silenziosi — in quest'ordine, col primo motivo di blocco.
 */
fun decideNotify(
    category: NotificationCategory,
    prefs: NotificationPrefs,
    minuteOfDay: Int,
    systemPermissionGranted: Boolean,
): NotifyDecision = when {
    !systemPermissionGranted ->
        NotifyDecision(false, "Permesso notifiche di sistema non concesso: nessuna notifica possibile")
    !prefs.isEnabled(category) ->
        NotifyDecision(false, "Categoria «${categoryLabel(category)}» non attiva: le notifiche sono opt-in")
    isQuietAt(prefs, minuteOfDay) ->
        NotifyDecision(false, "Orari silenziosi attivi: notifica trattenuta")
    else -> NotifyDecision(true, "Notifica consentita")
}

/** Testo effettivamente mostrato: generico, o nascosto se l'anteprima e' off. */
fun visibleTextFor(category: NotificationCategory, prefs: NotificationPrefs): String =
    if (prefs.showPreview) previewTextFor(category) else PREVIEW_HIDDEN_TEXT

// --- Centro notifiche interno (P2-03) ---

data class NotificationEvent(
    val id: String,
    val category: NotificationCategory,
    val minuteOfDay: Int,
    val read: Boolean = false,
) {
    /** Testo dell'evento: sempre il generico di categoria, mai dati di salute. */
    val text: String get() = previewTextFor(category)
}

data class AddEventResult(val events: List<NotificationEvent>, val accepted: Boolean, val reason: String)

/** Aggiunta idempotente per id: un replay non crea duplicati (dichiarato). */
fun addEvent(events: List<NotificationEvent>, event: NotificationEvent): AddEventResult {
    if (event.id.isBlank()) return AddEventResult(events, false, "Identificativo evento mancante")
    if (events.any { it.id == event.id }) {
        return AddEventResult(events, false, "Evento già presente: nessun duplicato")
    }
    return AddEventResult(events + event, true, "Evento registrato")
}

fun markRead(events: List<NotificationEvent>, id: String): List<NotificationEvent> =
    events.map { if (it.id == id) it.copy(read = true) else it }

fun unreadCount(events: List<NotificationEvent>): Int = events.count { !it.read }

data class NotificheUiState(
    val prefs: NotificationPrefs,
    val statusText: String,
    val centerText: String,
    val events: List<NotificationEvent>,
    val unread: Int,
    val savedMessage: String? = null,
)

fun buildNotificheState(
    prefs: NotificationPrefs,
    events: List<NotificationEvent>,
    systemPermissionGranted: Boolean,
): NotificheUiState {
    val activeCount = NotificationCategory.entries.count { prefs.isEnabled(it) }
    val statusText = when {
        !systemPermissionGranted ->
            "Permesso notifiche di sistema non concesso: nessuna notifica verrà mostrata"
        activeCount == 0 ->
            "Nessuna categoria attiva: le notifiche sono opt-in e di default spente"
        else ->
            "$activeCount categorie attive su ${NotificationCategory.entries.size}" +
                if (prefs.quietEnabled) " · orari silenziosi attivi" else ""
    }
    return NotificheUiState(
        prefs = prefs,
        statusText = statusText,
        centerText = if (events.isEmpty()) {
            "Nessuna notifica registrata"
        } else {
            "${events.size} notifiche registrate · ${unreadCount(events)} non lette"
        },
        events = events,
        unread = unreadCount(events),
    )
}

/**
 * Bozza LOCALE dei campi orari silenziosi (lotto 556 — propagazione
 * della regola del lotto 554, guasto provato sul campo il 2026-12-25
 * sulla build 852 in Impostazioni): i campi erano legati con
 * `remember(state.prefs.quietStartMin)` / `remember(...quietEndMin)`,
 * cosi' una ripubblicazione delle preferenze salvate (es. il toggle di
 * una categoria o dell'anteprima, che salva e ripubblica le prefs)
 * REINIZIALIZZAVA i campi dagli orari salvati e cancellava l'orario
 * digitato e non ancora salvato. Regola: la bozza nasce UNA volta dai
 * valori salvati, vive in locale mentre Nicola scrive e viene applicata
 * SOLO a «Salva orari silenziosi»; una ripubblicazione non la
 * sovrascrive MAI.
 */
data class NotificheFieldDrafts(
    val quietStart: String,
    val quietEnd: String,
)

/** Bozza iniziale dai soli valori salvati (formattazione della schermata). */
fun draftsFromPrefs(prefs: NotificationPrefs): NotificheFieldDrafts = NotificheFieldDrafts(
    quietStart = formatMinuteOfDay(prefs.quietStartMin),
    quietEnd = formatMinuteOfDay(prefs.quietEndMin),
)

/**
 * Preferenze salvate ripubblicate mentre l'utente scrive: la bozza in
 * corso VINCE sempre, invariata. Solo «Salva orari silenziosi» la applica.
 */
fun notificheDraftsAfterSavedState(draft: NotificheFieldDrafts, saved: NotificationPrefs): NotificheFieldDrafts = draft

// --- Persistenza locale preferenze (passo 49: schermata) ---

/** «22:00» da minuti dal mezzanotte; fuori range = testo dichiarato non valido. */
fun formatMinuteOfDay(minuteOfDay: Int): String {
    if (minuteOfDay !in 0..1439) return "non valido"
    return "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)
}

/** Parse «HH:MM» (anche «H:MM»): ore 0-23, minuti 0-59; altro = null (rifiutato). */
fun parseMinuteOfDay(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

fun quietText(prefs: NotificationPrefs): String =
    if (!prefs.quietEnabled) "Orari silenziosi: non attivi"
    else "Orari silenziosi: ${formatMinuteOfDay(prefs.quietStartMin)}–${formatMinuteOfDay(prefs.quietEndMin)}"

/**
 * Serializzazione deterministica (ordine categorie fisso): solo le
 * categorie ATTIVE sono scritte — assente = spenta (default opt-in),
 * cosi' il roundtrip conserva esattamente la mappa originale.
 */
fun serializePrefs(prefs: NotificationPrefs): String = buildString {
    for (cat in NotificationCategory.entries) {
        if (prefs.isEnabled(cat)) append("cat.").append(cat.name).append("=true\n")
    }
    append("quietEnabled=").append(prefs.quietEnabled).append('\n')
    append("quietStartMin=").append(prefs.quietStartMin).append('\n')
    append("quietEndMin=").append(prefs.quietEndMin).append('\n')
    append("showPreview=").append(prefs.showPreview)
}

/** Parse tollerante: ogni campo corrotto/mancante ricade sul SUO default. */
fun parsePrefs(raw: String?): NotificationPrefs {
    if (raw.isNullOrBlank()) return NotificationPrefs()
    var out = NotificationPrefs()
    for (line in raw.lineSequence()) {
        val idx = line.indexOf('=')
        if (idx <= 0) continue
        val key = line.substring(0, idx).trim()
        val value = line.substring(idx + 1).trim()
        out = when {
            key.startsWith("cat.") -> {
                val cat = NotificationCategory.entries.firstOrNull { it.name == key.removePrefix("cat.") }
                val b = value.toBooleanStrictOrNull()
                if (cat != null && b != null) out.copy(enabled = out.enabled + (cat to b)) else out
            }
            key == "quietEnabled" -> value.toBooleanStrictOrNull()?.let { out.copy(quietEnabled = it) } ?: out
            key == "quietStartMin" -> value.toIntOrNull()?.takeIf { it in 0..1439 }?.let { out.copy(quietStartMin = it) } ?: out
            key == "quietEndMin" -> value.toIntOrNull()?.takeIf { it in 0..1439 }?.let { out.copy(quietEndMin = it) } ?: out
            key == "showPreview" -> value.toBooleanStrictOrNull()?.let { out.copy(showPreview = it) } ?: out
            else -> out
        }
    }
    return out
}

/** Archivio grezzo delle preferenze (in app: SharedPreferences; host: in memoria). */
interface NotificheStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

fun toggleCategory(prefs: NotificationPrefs, category: NotificationCategory, enabled: Boolean): NotificationPrefs =
    prefs.copy(enabled = prefs.enabled + (category to enabled))

/**
 * Salvataggio validato: preferenze non valide = nulla scritto e stato
 * corrente con motivo; valide = persistite e stato aggiornato.
 * @return (salvato, stato da mostrare)
 */
fun saveNotifichePrefs(
    store: NotificheStore,
    prefs: NotificationPrefs,
    events: List<NotificationEvent>,
    systemPermissionGranted: Boolean,
): Pair<Boolean, NotificheUiState> {
    val error = validatePrefs(prefs)
    if (error != null) {
        val current = parsePrefs(store.readRaw())
        return false to buildNotificheState(current, events, systemPermissionGranted)
            .copy(savedMessage = "$error: non ho salvato nulla")
    }
    store.writeRaw(serializePrefs(prefs))
    return true to buildNotificheState(prefs, events, systemPermissionGranted)
        .copy(savedMessage = "Preferenze notifiche salvate su questo dispositivo")
}
