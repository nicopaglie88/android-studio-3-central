import it.evoluzione.evo4.ui.diagnostica.*

/**
 * Verifica host area Diagnostica (P1-33/P1-34/P0-47): anteprima dai soli
 * fatti tecnici, redazione di email/segreti/numeri lunghi nei testi
 * liberi, copia controllata identica all'anteprima, crash reporting
 * opt-in default spento con rifiuti dichiarati, registro idempotente
 * senza duplicati e senza invio, persistenza preferenze roundtrip.
 */
fun main() {
    val facts = DiagnosticFacts(
        appVersionName = "0.1.0",
        versionCode = 45L,
        androidRelease = "15",
        sdkInt = 35,
        localDays = 12,
        localPlans = 3,
        syncStatusText = "Sincronizzato 09:41",
        sourceStatusTexts = listOf("Health Connect: collegata", "Zepp: collegata"),
        lastErrorText = "Sync fallita per utente nicopaglie@gmail.com token abcdefghijklmnopqrstuvwxyz012345 id 123456789",
    )

    // Anteprima: fatti tecnici presenti, nessun dato sensibile del testo libero
    val lines = previewLines(facts, crashEnabled = false, crashEventCount = 0)
    check(lines.any { it == "App: EVO 4.0 0.1.0 (build 45)" }) { "riga app/build: $lines" }
    check(lines.any { it == "Dati locali: 12 giorni · 3 schede" }) { "conteggi reali: $lines" }
    check(lines.any { it == "Sync: Sincronizzato 09:41" }) { "stato sync dichiarato: $lines" }
    check(lines.count { it.startsWith("Fonte:") } == 2) { "fonti elencate: $lines" }
    val joined = lines.joinToString("\n")
    check(!joined.contains("nicopaglie@gmail.com")) { "email mai in anteprima" }
    check(!joined.contains("abcdefghijklmnopqrstuvwxyz012345")) { "token mai in anteprima" }
    check(!joined.contains("123456789")) { "numero lungo mai in anteprima" }
    check(joined.contains("[email rimossa]") && joined.contains("[segreto rimosso]")) { "redazioni dichiarate: $joined" }
    check(lines.any { it.contains("nessun invio automatico") }) { "invio automatico escluso in anteprima" }

    // Vuoti onesti: sync mai eseguita, nessuna fonte, nessun errore
    val empty = previewLines(DiagnosticFacts("0.1.0", 1L, "14", 34), crashEnabled = false, crashEventCount = 0)
    check(empty.any { it.contains("mai eseguita") }) { "sync mai eseguita dichiarata" }
    check(empty.any { it == "Fonti: nessuna fonte dichiarata" }) { "nessuna fonte dichiarata" }
    check(empty.any { it == "Ultimo errore: nessuno registrato" }) { "nessun errore dichiarato" }

    // Redazione: testo pulito invariato, vuoto = vuoto
    check(redactSensitive("Sync non riuscita") == "Sync non riuscita") { "testo pulito invariato" }
    check(redactSensitive(null) == "" && redactSensitive("  ") == "") { "vuoto resta vuoto" }
    check(redactSensitive("chiama 3331234567") == "chiama [numero rimosso]") { "numero lungo rimosso" }

    // Copia controllata: esattamente l'anteprima mostrata
    val state = buildDiagnosticaState(facts, CrashPrefs(), emptyList())
    check(state.copyText == state.preview.joinToString("\n")) { "copia identica all'anteprima" }
    check(!state.crashEnabled && state.statusText.contains("non attive")) { "default opt-in spento dichiarato" }

    // Crash reporting: spento = rifiuto dichiarato, nulla registrato
    val off = recordCrashEvent(emptyList(), CrashPrefs(false), "e1", 1_700_000_000_000L, "IllegalStateException", "boom")
    check(off.events.isEmpty() && off.reason!!.contains("non attive")) { "spento: rifiuto dichiarato" }

    // Acceso: registrato con messaggio redatto; replay idempotente
    val on = CrashPrefs(true)
    val first = recordCrashEvent(emptyList(), on, "e1", 1_700_000_000_000L, "IllegalStateException", "fallito per a@b.com")
    check(first.reason == null && first.events.size == 1) { "acceso: evento registrato" }
    check(!first.events[0].message.contains("a@b.com")) { "messaggio evento redatto" }
    val replay = recordCrashEvent(first.events, on, "e1", 1_700_000_000_001L, "IllegalStateException", "ancora")
    check(replay.events.size == 1 && replay.reason!!.contains("nessun duplicato")) { "replay: nessun duplicato" }
    check(recordCrashEvent(first.events, on, " ", 1L, "X", "y").events.size == 1) { "id vuoto rifiutato" }
    check(recordCrashEvent(first.events, on, "e2", 0L, "X", "y").events.size == 1) { "istante non valido rifiutato" }
    check(clearCrashEvents().isEmpty()) { "svuotamento locale senza invio" }

    // Stato acceso: dichiarato locale, nessun invio
    val stateOn = buildDiagnosticaState(facts, on, first.events)
    check(stateOn.crashEnabled && stateOn.crashEventCount == 1 && stateOn.statusText.contains("nessun invio automatico")) { "stato acceso onesto" }

    // Persistenza: roundtrip esatto; corrotto = default spento
    check(parseCrashPrefs(serializeCrashPrefs(CrashPrefs(true))) == CrashPrefs(true)) { "roundtrip acceso" }
    check(parseCrashPrefs(serializeCrashPrefs(CrashPrefs(false))) == CrashPrefs(false)) { "roundtrip spento" }
    check(parseCrashPrefs("crashEnabled=si") == CrashPrefs(false)) { "valore ignoto = spento, mai attivo a meta'" }
    check(parseCrashPrefs(null) == CrashPrefs(false) && parseCrashPrefs("") == CrashPrefs(false)) { "assenza = spento" }

    // Salvataggio via store (passo 61: schermata): persiste solo il flag,
    // lo stato ritorna col messaggio; rilettura = prefs salvate
    class MemStore(var raw: String? = null) : DiagnosticaStore {
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val store = MemStore()
    val saved = saveCrashPrefs(store, CrashPrefs(true), facts, first.events, "salvato")
    check(saved.crashEnabled && saved.savedMessage == "salvato" && saved.crashEventCount == 1) { "stato salvato via store: $saved" }
    check(parseCrashPrefs(store.readRaw()) == CrashPrefs(true)) { "rilettura store = prefs salvate" }
    check(store.raw == "crashEnabled=1") { "persistito solo il flag, nessun evento: ${store.raw}" }
    val savedOff = saveCrashPrefs(store, CrashPrefs(false), facts, emptyList())
    check(!savedOff.crashEnabled && parseCrashPrefs(store.readRaw()) == CrashPrefs(false)) { "disattivazione persistita" }

    println("DiagnosticaCheck OK: anteprima da soli fatti tecnici, email/segreti/numeri lunghi " +
        "redatti nei testi liberi, copia identica all'anteprima, crash opt-in default spento " +
        "con rifiuti dichiarati, registro idempotente senza duplicati e senza invio, " +
        "persistenza roundtrip/tollerante e salvataggio via store")
}
