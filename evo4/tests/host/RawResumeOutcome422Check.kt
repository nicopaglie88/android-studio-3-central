import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcome

/**
 * Passo 422 (fronte 1): ESITO DELLA RIPRESA dichiarato — l'avviso
 * pre-giro del passo 421 non basta: completata, di nuovo parziale o
 * fallita senza progresso si dichiara dall'esito reale del giro.
 */
fun main() {
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "parziale", partial = true, failedPage = 2,
    )
    val ok = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.OK,
        failure = null, build = null, pagesUsed = 3, truncated = false,
        summary = "ok", partial = false, failedPage = null,
    )
    val partialAgain = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 2, truncated = false,
        summary = "parziale2", partial = true, failedPage = 3,
    )
    val failedNoProgress = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "fallito", partial = false, failedPage = null,
    )

    // Nessuna ripresa tentata = nessun esito.
    check(GoogleHealthRawResumeOutcome.outcomeFor(null, ok) == null) { "senza ripresa nessun esito" }
    check(GoogleHealthRawResumeOutcome.outcomeFor(ok, ok) == null) { "resumeFrom non parziale = nessun esito" }

    // Completata.
    val o1 = GoogleHealthRawResumeOutcome.outcomeFor(partial, ok)
    check(o1 != null && o1.contains("COMPLETATA") && o1.contains("pagina 2") && o1.contains("3 pagine")) { "esito completata: $o1" }

    // Di nuovo parziale: pagina assoluta nuova dichiarata.
    val o2 = GoogleHealthRawResumeOutcome.outcomeFor(partial, partialAgain)
    check(o2 != null && o2.contains("PARZIALE") && o2.contains("pagina 3") && o2.contains("mai un completamento")) { "esito parziale: $o2" }

    // Fallita senza progresso nuovo.
    val o3 = GoogleHealthRawResumeOutcome.outcomeFor(partial, failedNoProgress)
    check(o3 != null && o3.contains("FALLITA") && o3.contains("mai un successo")) { "esito fallita: $o3" }

    println("RawResumeOutcome422Check OK")
}
