import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore

/** Passo 448 (fronte 1): compagni avvisi dopo il giro consapevoli dell'origine in-giro — un compagno assegnato dentro questo giro (passo 440) resta; un preesistente dello slot del giro e' superato (445); dell'altro slot resta. */
fun main() {
    val sec = "Avviso slot breve: prova"
    val his = "Avviso slot storico: prova"
    // Giro breve, secondario assegnato in-giro (passo 440): resta (il difetto 448 lo azzerava).
    var r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(false, sec, his, secondaryAssignedInRound = true, historyAssignedInRound = false)
    check(r.secondary == sec && r.history == his) { "giro breve, secondario in-giro: resta, storico resta" }
    // Giro breve, secondario preesistente: superato (445); storico preesistente: resta.
    r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(false, sec, his, secondaryAssignedInRound = false, historyAssignedInRound = false)
    check(r.secondary == null && r.history == his) { "giro breve, secondario preesistente: superato" }
    // Giro breve, storico assegnato in-giro: resta.
    r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(false, sec, his, secondaryAssignedInRound = false, historyAssignedInRound = true)
    check(r.secondary == null && r.history == his) { "giro breve, storico in-giro: resta" }
    // Giro storico, storico preesistente: superato (445); secondario preesistente: resta.
    r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(true, sec, his, secondaryAssignedInRound = false, historyAssignedInRound = false)
    check(r.secondary == sec && r.history == null) { "giro storico, storico preesistente: superato" }
    // Giro storico, storico assegnato in-giro: resta.
    r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(true, sec, his, secondaryAssignedInRound = false, historyAssignedInRound = true)
    check(r.secondary == sec && r.history == his) { "giro storico, storico in-giro: resta" }
    // Null restano null in ogni combinazione, mai inventati.
    r = GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(false, null, null, secondaryAssignedInRound = true, historyAssignedInRound = true)
    check(r.secondary == null && r.history == null) { "null restano null" }
    println("RawResumeNoticeCompanionsInRound448Check OK")
}
