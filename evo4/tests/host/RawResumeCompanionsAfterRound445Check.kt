import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 445 (fronte 1): compagni persistiti dopo il giro consapevoli dello slot — quelli dello slot del giro sono superati, quelli dell'altro slot restano. */
fun main() {
    val secOut = "Esito slot breve: esito di prova"
    val staleNote = "Esito slot storico: STANTIO dichiarato di prova"
    val secNotice = "Avviso slot breve: avviso di prova"
    val histNotice = "Avviso slot storico: avviso di prova"

    // ESITI, giro STORICO: nota stantio storico superata (null), secondario breve resta.
    val outHist = GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(true, secOut, staleNote)
    check(outHist.secondary == secOut) { "esiti/storico: secondario breve resta: $outHist" }
    check(outHist.staleHistoryNote == null) { "esiti/storico: nota stantio superata: $outHist" }
    // ESITI, giro BREVE: secondario breve superato (null), nota stantio storico resta.
    val outShort = GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(false, secOut, staleNote)
    check(outShort.secondary == null) { "esiti/breve: secondario superato: $outShort" }
    check(outShort.staleHistoryNote == staleNote) { "esiti/breve: nota stantio resta: $outShort" }
    // ESITI, compagni null: restano null in entrambi gli slot, mai inventati.
    check(GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(true, null, null).let { it.secondary == null && it.staleHistoryNote == null }) { "esiti/storico null" }
    check(GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(false, null, null).let { it.secondary == null && it.staleHistoryNote == null }) { "esiti/breve null" }
    // ESITI, un solo compagno presente: giro breve con solo secondario = azzerato, nota resta null.
    check(GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(false, secOut, null).let { it.secondary == null && it.staleHistoryNote == null }) { "esiti/breve solo secondario" }
    check(GoogleHealthRawResumeOutcomeRestore.companionsAfterRound(true, null, staleNote).let { it.secondary == null && it.staleHistoryNote == null }) { "esiti/storico solo nota" }

    // AVVISI, giro STORICO: avviso storico etichettato superato (null), secondario breve resta.
    val notHist = GoogleHealthRawResumeNoticeRestore.companionsAfterRound(true, secNotice, histNotice)
    check(notHist.secondary == secNotice) { "avvisi/storico: secondario breve resta: $notHist" }
    check(notHist.history == null) { "avvisi/storico: storico superato: $notHist" }
    // AVVISI, giro BREVE: secondario breve superato (null), avviso storico resta.
    val notShort = GoogleHealthRawResumeNoticeRestore.companionsAfterRound(false, secNotice, histNotice)
    check(notShort.secondary == null) { "avvisi/breve: secondario superato: $notShort" }
    check(notShort.history == histNotice) { "avvisi/breve: storico resta: $notShort" }
    // AVVISI, compagni null: restano null, mai inventati.
    check(GoogleHealthRawResumeNoticeRestore.companionsAfterRound(true, null, null).let { it.secondary == null && it.history == null }) { "avvisi/storico null" }
    check(GoogleHealthRawResumeNoticeRestore.companionsAfterRound(false, null, null).let { it.secondary == null && it.history == null }) { "avvisi/breve null" }
    println("RawResumeCompanionsAfterRound445Check OK")
}
