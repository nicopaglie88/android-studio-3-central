import it.evoluzione.evo4.ui.account.*

/**
 * Verifica host sezione Account/Auth: validazioni locali oneste, sessione
 * persistente solo con preferenza attiva e mai con password, sessione
 * scaduta dichiarata, stato NOT_CONNECTED senza accessi simulati e
 * catalogo funzioni tutte dichiarate non disponibili.
 */
fun main() {
    // Email
    check(validateEmail("  nicopaglie@gmail.com ") == "nicopaglie@gmail.com") { "email valida con trim" }
    check(validateEmail("") == null) { "email vuota rifiutata" }
    check(validateEmail("senza-chiocciola.it") == null) { "senza @ rifiutata" }
    check(validateEmail("a@b@c.it") == null) { "doppia @ rifiutata" }
    check(validateEmail("a@dominio") == null) { "dominio senza punto rifiutato" }
    check(validateEmail("a b@c.it") == null) { "spazio rifiutato" }
    check(validateEmail("@c.it") == null) { "locale vuoto rifiutato" }

    // Password
    check(!validateLoginPassword("")) { "login: password vuota rifiutata" }
    check(validateLoginPassword("x")) { "login: nessuna regola di forza sulla password esistente" }
    check(validatePasswordChange("corta", "corta")!!.contains("almeno")) { "nuova troppo corta rifiutata" }
    check(validatePasswordChange("lunga-abbastanza", "diversa-qui")!!.contains("non coincide")) { "riconferma diversa rifiutata" }
    check(validatePasswordChange("lunga-abbastanza", "lunga-abbastanza") == null) { "cambio valido passa il pre-controllo" }

    // Sessione persistente (P0-35)
    val now = 1_800_000_000_000L
    val session = StoredSession("nicopaglie@gmail.com", now + 3_600_000L)
    check(session.isValidAt(now)) { "sessione in corso valida" }
    check(!session.isValidAt(now + 3_600_000L)) { "alla scadenza non piu' valida" }
    val saved = serializeSession(session, stayLoggedIn = true)
    check(saved.contains("nicopaglie@gmail.com") && !saved.contains("password", ignoreCase = true)) {
        "serializzazione senza password: $saved"
    }
    check(parseSession(saved) == session) { "round-trip sessione" }
    check(serializeSession(session, stayLoggedIn = false).isEmpty()) { "preferenza off = nessuna sessione salvata" }
    check(parseSession("") == null && parseSession("corrotto!!!") == null) { "parse corrotto = nessuna sessione" }
    check(parseSession("email=non-valida\nexpires=123") == null) { "email corrotta = nessuna sessione inventata" }

    // Stato onesto
    val state = buildAccountState(session, now)
    check(state.connection == AuthConnection.NOT_CONNECTED) { "stato NOT_CONNECTED" }
    check(state.statusText.contains("non ancora collegato")) { "stato dichiarato: ${state.statusText}" }
    check(state.sessionText.contains("non ancora verificata")) { "sessione mai dichiarata attiva: ${state.sessionText}" }
    check(state.capabilities.size == 6 && state.capabilities.none { it.available }) {
        "catalogo: 6 funzioni, nessuna spacciata per disponibile"
    }
    val expired = buildAccountState(StoredSession("nicopaglie@gmail.com", now - 1), now)
    check(expired.sessionText.contains("scaduta")) { "scaduta dichiarata: ${expired.sessionText}" }
    check(buildAccountState(null, now).sessionText.contains("Nessuna sessione")) { "assenza dichiarata" }

    println("AccountCheck OK: email/password validate con motivi, cambio con riconferma, sessione persistente solo con preferenza e senza password, scaduta dichiarata, stato NOT_CONNECTED onesto, 6 funzioni Account/Auth dichiarate non disponibili")
}
