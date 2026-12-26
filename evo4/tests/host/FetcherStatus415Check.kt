import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult

/**
 * Verifica host stato fetcher onesto (passo 415): le costanti
 * verificate riflettono i fatti server del 2026-12-22 (fetcher
 * ACTIVE + webhook ACTIVE + prima lettura reale; consenso concesso
 * da Nicola) — lo stato fonte e' «Collegata» senza chiedere un
 * intervento gia' avvenuto; il riepilogo con applied=null e
 * prerequisiti presenti dichiara che i dati arrivano dall'archivio
 * grezzi, mai un import presunto; i testi per prerequisiti mancanti
 * restano distinti e onesti (funzione pura invariata).
 */
fun main() {
    check(GoogleHealthImport.SERVER_FETCHER_VERIFIED) { "fetcher server verificato 2026-12-22" }
    check(GoogleHealthImport.OAUTH_CONSENT_VERIFIED) { "consenso OAuth verificato 2026-12-22" }
    check(GoogleHealthImport.isConnected(GoogleHealthImport.SERVER_FETCHER_VERIFIED, GoogleHealthImport.OAUTH_CONSENT_VERIFIED)) { "fonte collegata dai fatti verificati" }
    check(GoogleHealthImport.status(GoogleHealthImport.SERVER_FETCHER_VERIFIED, GoogleHealthImport.OAUTH_CONSENT_VERIFIED).connected) { "stato catalogo collegata" }
    check(GoogleHealthImport.statusText(true, true) == "Collegata") { "testo collegata" }
    check(!GoogleHealthImport.statusText(true, true).contains("intervento di Nicola")) { "mai intervento gia' avvenuto" }

    // Import non eseguito ma prerequisiti presenti: dichiara la via grezzi, non un import.
    val notExecuted = GoogleHealthImport.summarize(true, true, GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null)
    check(notExecuted.contains("archivio sul server") && notExecuted.contains("nessun import diretto")) { "riepilogo via archivio server (lotto 629): $notExecuted" }
    check(!notExecuted.contains("intervento di Nicola")) { "riepilogo senza intervento stantio" }

    // Prerequisiti mancanti: testi onesti invariati (ipotesi pura, non lo stato reale).
    check(GoogleHealthImport.summarize(false, false, GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null).contains("non attivo")) { "riepilogo server mancante (lotto 629)" }
    check(GoogleHealthImport.summarize(true, false, GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null).contains("non ancora concesso")) { "riepilogo consenso mancante" }

    println("FetcherStatus415Check OK: costanti verificate 2026-12-22, fonte collegata senza «intervento di Nicola» stantio, import non eseguito dichiarato come via archivio grezzi, testi per prerequisiti mancanti invariati")
}
