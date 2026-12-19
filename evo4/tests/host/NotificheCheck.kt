import it.evoluzione.evo4.ui.notifiche.*

/**
 * Verifica host area Notifiche: opt-in di default, permesso di sistema,
 * orari silenziosi anche a cavallo di mezzanotte, anteprima sempre
 * generica senza dati di salute, centro interno idempotente.
 */
fun main() {
    val off = NotificationPrefs()
    check(NotificationCategory.entries.all { !off.isEnabled(it) }) { "default tutte spente (opt-in)" }
    check(validatePrefs(off) == null) { "preferenze default valide" }

    val on = off.copy(enabled = mapOf(NotificationCategory.ALLENAMENTO to true))

    // Permesso di sistema mancante: blocco dichiarato, prima di tutto
    val noPerm = decideNotify(NotificationCategory.ALLENAMENTO, on, 600, systemPermissionGranted = false)
    check(!noPerm.allowed && noPerm.reason.contains("sistema")) { "senza permesso nessuna notifica: ${noPerm.reason}" }

    // Categoria spenta: blocco opt-in dichiarato
    val catOff = decideNotify(NotificationCategory.PASTO, on, 600, systemPermissionGranted = true)
    check(!catOff.allowed && catOff.reason.contains("opt-in")) { "categoria spenta bloccata: ${catOff.reason}" }

    // Orari silenziosi 22:00-07:00 a cavallo di mezzanotte
    val quiet = on.copy(quietEnabled = true, quietStartMin = 22 * 60, quietEndMin = 7 * 60)
    check(isQuietAt(quiet, 23 * 60)) { "23:00 silenzioso" }
    check(isQuietAt(quiet, 3 * 60)) { "03:00 silenzioso" }
    check(!isQuietAt(quiet, 12 * 60)) { "12:00 non silenzioso" }
    check(!isQuietAt(quiet, 7 * 60)) { "07:00 fine esclusa" }
    val held = decideNotify(NotificationCategory.ALLENAMENTO, quiet, 23 * 60, systemPermissionGranted = true)
    check(!held.allowed && held.reason.contains("silenziosi")) { "trattenuta in orari silenziosi" }
    val ok = decideNotify(NotificationCategory.ALLENAMENTO, quiet, 12 * 60, systemPermissionGranted = true)
    check(ok.allowed) { "consentita fuori dagli orari silenziosi" }

    // Finestra silenziosa diurna e validazione
    val day = on.copy(quietEnabled = true, quietStartMin = 13 * 60, quietEndMin = 15 * 60)
    check(isQuietAt(day, 14 * 60) && !isQuietAt(day, 15 * 60)) { "finestra diurna 13-15" }
    check(validatePrefs(off.copy(quietStartMin = 1440)) != null) { "minuti fuori range rifiutati" }
    check(validatePrefs(off.copy(quietEnabled = true, quietStartMin = 600, quietEndMin = 600)) != null) {
        "inizio=fine rifiutato"
    }

    // Anteprima: sempre generica, nessun numero/valore di salute; off = testo nascosto
    check(NotificationCategory.entries.all { previewTextFor(it).none { ch -> ch.isDigit() } }) {
        "anteprime senza cifre/valori di salute"
    }
    check(visibleTextFor(NotificationCategory.PASSI, on) == "Promemoria movimento") { "anteprima generica passi" }
    check(visibleTextFor(NotificationCategory.PASSI, on.copy(showPreview = false)) == PREVIEW_HIDDEN_TEXT) {
        "anteprima off = testo nascosto"
    }

    // Centro interno: vuoto onesto, aggiunta idempotente, letture
    val empty = buildNotificheState(off, emptyList(), systemPermissionGranted = true)
    check(empty.centerText == "Nessuna notifica registrata" && empty.unread == 0) { "centro vuoto onesto" }
    check(empty.statusText.contains("opt-in")) { "stato default opt-in dichiarato" }

    val ev = NotificationEvent("e1", NotificationCategory.OTA, 600)
    val added = addEvent(emptyList(), ev)
    check(added.accepted && added.events.size == 1) { "primo evento registrato" }
    val replay = addEvent(added.events, ev)
    check(!replay.accepted && replay.events.size == 1) { "replay senza duplicati" }
    check(!addEvent(added.events, ev.copy(id = " ")).accepted) { "id vuoto rifiutato" }
    check(unreadCount(added.events) == 1) { "1 non letta" }
    check(unreadCount(markRead(added.events, "e1")) == 0) { "segnata letta" }
    check(ev.text == previewTextFor(NotificationCategory.OTA)) { "testo evento generico" }

    val state = buildNotificheState(on, added.events, systemPermissionGranted = false)
    check(state.statusText.contains("non concesso")) { "stato senza permesso dichiarato" }
    check(state.centerText.contains("1 non lette")) { "conteggi centro reali: ${state.centerText}" }

    // Persistenza (passo 49): roundtrip, parse tollerante, salvataggio validato
    check(formatMinuteOfDay(22 * 60) == "22:00" && formatMinuteOfDay(7 * 60 + 5) == "07:05" && formatMinuteOfDay(1440) == "non valido") {
        "format minuti"
    }
    check(parseMinuteOfDay("22:00") == 22 * 60 && parseMinuteOfDay("7:05") == 7 * 60 + 5) { "parse HH:MM" }
    check(parseMinuteOfDay("24:00") == null && parseMinuteOfDay("12:60") == null && parseMinuteOfDay("abc") == null && parseMinuteOfDay("") == null) {
        "parse orari non validi rifiutati"
    }
    val prefs = NotificationPrefs(
        enabled = mapOf(NotificationCategory.PASSI to true, NotificationCategory.OTA to true),
        quietEnabled = true, quietStartMin = 21 * 60 + 30, quietEndMin = 6 * 60, showPreview = false)
    check(parsePrefs(serializePrefs(prefs)) == prefs) { "roundtrip serialize/parse: ${parsePrefs(serializePrefs(prefs))}" }
    val tolerant = parsePrefs("cat.PASSI=vero\nquietStartMin=9999\nshowPreview=false\nriga senza uguale")
    check(!tolerant.isEnabled(NotificationCategory.PASSI) && tolerant.quietStartMin == 22 * 60 && !tolerant.showPreview) {
        "parse tollerante: campi corrotti al loro default, validi letti: $tolerant"
    }
    check(parsePrefs(null) == NotificationPrefs() && parsePrefs("") == NotificationPrefs()) { "parse vuoto = default" }
    check(quietText(prefs).contains("21:30") && quietText(NotificationPrefs()) == "Orari silenziosi: non attivi") { "testo orari" }
    val toggled = toggleCategory(NotificationPrefs(), NotificationCategory.SYNC, true)
    check(toggled.isEnabled(NotificationCategory.SYNC) && !toggled.isEnabled(NotificationCategory.PASTO)) { "toggle categoria" }

    var stored: String? = null
    val store = object : NotificheStore {
        override fun readRaw(): String? = stored
        override fun writeRaw(raw: String) { stored = raw }
    }
    val (savedOk, savedState) = saveNotifichePrefs(store, prefs, emptyList(), systemPermissionGranted = true)
    check(savedOk && parsePrefs(stored) == prefs && savedState.savedMessage?.contains("salvate") == true) { "salvataggio valido persistito" }
    val bad = prefs.copy(quietStartMin = 600, quietEndMin = 600)
    val (savedBad, badState) = saveNotifichePrefs(store, bad, emptyList(), systemPermissionGranted = true)
    check(!savedBad && parsePrefs(stored) == prefs && badState.savedMessage?.contains("non ho salvato") == true) {
        "salvataggio non valido: nulla scritto, motivo dichiarato"
    }

    println("NotificheCheck OK: opt-in default spente, permesso sistema richiesto, orari silenziosi 22-07 a cavallo di mezzanotte e diurni, anteprima generica senza dati di salute, centro idempotente senza duplicati e vuoto onesto, persistenza roundtrip/tollerante e salvataggio validato")
}
