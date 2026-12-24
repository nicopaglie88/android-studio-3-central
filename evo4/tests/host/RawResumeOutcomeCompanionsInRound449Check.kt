import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 449 (fronte 1): compagni esito dopo il giro consapevoli dell'origine in-giro — un compagno assegnato dentro questo giro (passo 437) resta; un preesistente dello slot del giro e' superato (445); dell'altro slot resta. */
fun main() {
    val sec = "Esito slot breve: prova"
    val stale = "Esito slot storico: STANTIO dichiarato"
    // Giro storico, nota stantio assegnata in-giro (passo 437): resta (il difetto 449 la azzerava).
    var r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(true, sec, stale, secondaryAssignedInRound = false, staleHistoryAssignedInRound = true)
    check(r.secondary == sec && r.staleHistoryNote == stale) { "giro storico, nota in-giro: resta, secondario resta" }
    // Giro storico, nota preesistente: superata (445); secondario preesistente: resta.
    r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(true, sec, stale, secondaryAssignedInRound = false, staleHistoryAssignedInRound = false)
    check(r.secondary == sec && r.staleHistoryNote == null) { "giro storico, nota preesistente: superata" }
    // Giro breve, secondario assegnato in-giro (passo 437): resta.
    r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(false, sec, stale, secondaryAssignedInRound = true, staleHistoryAssignedInRound = false)
    check(r.secondary == sec && r.staleHistoryNote == stale) { "giro breve, secondario in-giro: resta, nota resta" }
    // Giro breve, secondario preesistente: superato (445); nota preesistente: resta.
    r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(false, sec, stale, secondaryAssignedInRound = false, staleHistoryAssignedInRound = false)
    check(r.secondary == null && r.staleHistoryNote == stale) { "giro breve, secondario preesistente: superato" }
    // Giro breve, nota assegnata in-giro: resta.
    r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(false, sec, stale, secondaryAssignedInRound = false, staleHistoryAssignedInRound = true)
    check(r.secondary == null && r.staleHistoryNote == stale) { "giro breve, nota in-giro: resta" }
    // Null restano null in ogni combinazione, mai inventati.
    r = GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(true, null, null, secondaryAssignedInRound = true, staleHistoryAssignedInRound = true)
    check(r.secondary == null && r.staleHistoryNote == null) { "null restano null" }
    println("RawResumeOutcomeCompanionsInRound449Check OK")
}
