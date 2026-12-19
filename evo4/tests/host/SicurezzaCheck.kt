import it.evoluzione.evo4.ui.sicurezza.*

/**
 * Verifica host area Sicurezza/Blocco app: opt-in di fabbrica, PIN mai in
 * chiaro (solo hash con salt), PIN banali rifiutati, blocco distinto da
 * logout, tentativi con attesa dichiarata, biometria mai attiva senza
 * disponibilita' reale del dispositivo, persistenza roundtrip/tollerante.
 */
fun main() {
    val off = SicurezzaPrefs()
    check(!isLockActive(off, biometricAvailable = true)) { "default: nessun blocco (opt-in)" }
    val stOff = buildSicurezzaState(off, biometricAvailable = false)
    check(!stOff.active && stOff.statusText.contains("non attivo")) { "stato default onesto" }
    check(stOff.sessionNote.contains("non chiude la sessione")) { "P1-06 dichiarato: blocco != logout" }

    // Validazione PIN: lunghezza, solo cifre, banali rifiutati
    check(validateNewPin("123") != null) { "3 cifre rifiutate" }
    check(validateNewPin("1234567") != null) { "7 cifre rifiutate" }
    check(validateNewPin("12a4") != null) { "lettere rifiutate" }
    check(validateNewPin("1111") != null) { "cifre uguali rifiutate" }
    check(validateNewPin("1234") != null) { "sequenza crescente rifiutata" }
    check(validateNewPin("4321") != null) { "sequenza decrescente rifiutata" }
    check(validateNewPin("5820") == null) { "PIN valido accettato" }

    // Impostazione: riconferma diversa rifiutata senza modifiche; ok = solo hash
    val salt = "a1b2c3d4"
    val mismatch = setupPin(off, "5820", "5821", salt)
    check(mismatch.reason != null && mismatch.prefs == off) { "riconferma diversa: nulla scritto" }
    val set = setupPin(off, "5820", "5820", salt)
    check(set.reason == null && set.prefs.method == LockMethod.PIN) { "PIN impostato" }
    check(set.prefs.pinHashHex != null && set.prefs.pinHashHex!!.length == 64) { "conservato solo hash SHA-256" }
    check(!set.prefs.pinHashHex!!.contains("5820")) { "hash non contiene il PIN" }
    check(serializePrefs(set.prefs).contains("5820") == false) { "serializzazione senza PIN in chiaro" }
    check(pinMatches("5820", set.prefs)) { "PIN corretto riconosciuto" }
    check(!pinMatches("5821", set.prefs)) { "PIN errato rifiutato" }
    check(!pinMatches("5820", set.prefs.copy(pinSaltHex = "ffff"))) { "salt diverso = nessuna corrispondenza" }
    check(isLockActive(set.prefs, biometricAvailable = false)) { "blocco PIN attivo" }

    // shouldLock: apertura senza background = bloccata; entro timeout = libera; oltre = bloccata
    val p1min = set.prefs // autoLock UN_MINUTO di default
    check(shouldLock(p1min, false, null, 10_000)) { "apertura a freddo bloccata" }
    check(!shouldLock(p1min, false, 10_000, 50_000)) { "40s < 1min: non blocca" }
    check(shouldLock(p1min, false, 10_000, 70_000)) { "60s = 1min: blocca" }
    check(!shouldLock(off, true, null, 10_000)) { "senza blocco mai bloccata" }

    // Tentativi: conteggio dichiarato, al 5° scatta attesa; in attesa anche il PIN giusto e' rifiutato
    var cur = set.prefs
    repeat(4) { i ->
        val r = attemptUnlock(cur, false, 100_000, pin = "0001")
        check(!r.unlocked && r.reason.contains("${i + 1} di 5")) { "tentativo ${i + 1} dichiarato" }
        cur = r.prefs
    }
    val fifth = attemptUnlock(cur, false, 100_000, pin = "0001")
    check(!fifth.unlocked && fifth.reason.contains("blocco tentativi")) { "5° tentativo: attesa dichiarata" }
    val during = attemptUnlock(fifth.prefs, false, 130_000, pin = "5820")
    check(!during.unlocked && during.reason.contains("riprova tra")) { "in attesa anche il PIN giusto e' rifiutato" }
    val after = attemptUnlock(fifth.prefs, false, 100_000 + LOCKOUT_MS, pin = "5820")
    check(after.unlocked && after.prefs.failedAttempts == 0 && after.prefs.lockoutUntilMs == 0L) {
        "dopo l'attesa il PIN giusto sblocca e azzera"
    }

    // Biometria: mai attiva senza disponibilita' reale; esito solo dal prompt di sistema
    val bio = SicurezzaPrefs(method = LockMethod.BIOMETRIA)
    check(!isLockActive(bio, biometricAvailable = false)) { "biometria non disponibile = blocco non attivo" }
    check(buildSicurezzaState(bio, false).statusText.contains("non disponibile")) { "indisponibilita' dichiarata" }
    check(isLockActive(bio, biometricAvailable = true)) { "biometria disponibile = attiva" }
    check(!attemptUnlock(bio, true, 0, biometricSuccess = false).unlocked) { "prompt fallito = resta bloccata" }
    check(attemptUnlock(bio, true, 0, biometricSuccess = true).unlocked) { "prompt riuscito = sblocca" }

    // Disattivazione: richiede la credenziale; errata = nessuna modifica
    val wrongOff = disableLock(set.prefs, pin = "9999")
    check(wrongOff.reason != null && wrongOff.prefs.method == LockMethod.PIN) { "disattivazione con PIN errato rifiutata" }
    val okOff = disableLock(set.prefs, pin = "5820")
    check(okOff.reason == null && okOff.prefs.method == LockMethod.NONE && okOff.prefs.pinHashHex == null) {
        "disattivazione con PIN corretto: metodo e hash azzerati"
    }

    // Persistenza: roundtrip esatto delle prefs significative; corrotta = default onesto
    val full = set.prefs.copy(autoLock = AutoLock.CINQUE_MINUTI)
    val round = parsePrefs(serializePrefs(full))
    check(round == full.copy(failedAttempts = 0, lockoutUntilMs = 0)) { "roundtrip esatto (contatori di sessione esclusi)" }
    check(parsePrefs(null) == SicurezzaPrefs()) { "null = default" }
    check(parsePrefs("metodo??;hash=xyz") == SicurezzaPrefs()) { "corrotta = default, mai attiva a meta'" }
    val halfPin = parsePrefs("method=PIN;salt=abcd")
    check(halfPin.method == LockMethod.NONE) { "PIN senza hash = metodo azzerato, mai attivo a meta'" }

    // Persistenza via store (passo 53): salvato = rileggibile, stato con prefs reali
    val memStore = object : SicurezzaStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val savedState = saveSicurezzaPrefs(memStore, full, biometricAvailable = false)
    check(savedState.prefs == full && savedState.savedMessage != null) { "stato salvato con prefs e messaggio" }
    check(parsePrefs(memStore.readRaw()) == full.copy(failedAttempts = 0, lockoutUntilMs = 0)) { "store: rilettura = prefs salvate" }
    check(!memStore.readRaw()!!.contains("5820")) { "store: nessun PIN in chiaro persistito" }
    val bioState = saveSicurezzaPrefs(memStore, bio, biometricAvailable = false)
    check(!bioState.active && bioState.prefs.method == LockMethod.BIOMETRIA) { "biometria salvata ma dichiarata non attiva senza disponibilita'" }

    println("SicurezzaCheck OK: opt-in default spento, PIN solo hash con salt e banali rifiutati, " +
        "blocco distinto da logout, tentativi 5 con attesa dichiarata, biometria solo se reale, " +
        "persistenza roundtrip/tollerante e salvataggio via store")
}
