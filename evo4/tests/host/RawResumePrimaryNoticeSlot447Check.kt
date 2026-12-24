import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore

/** Passo 447 (fronte 1): avviso primario dopo il giro consapevole dello slot — ripresa tentata azzera solo l'avviso dello slot del giro; l'avviso cross-slot (altro slot, ripiego 438) resta. */
fun main() {
    val notice = "Ripresa grezzi: parziale in attesa di ripresa alla pagina 3 di prova"
    // Ripresa tentata + avviso dello slot del giro (custode che dichiara): superato (regola 446).
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(true, true, notice) == null) { "ripresa tentata, avviso slot giro: superato" }
    // Ripresa tentata + avviso cross-slot (custode del giro vuoto): l'altro slot non e' toccato, resta.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(true, false, notice) == notice) { "ripresa tentata, avviso cross-slot: resta" }
    // Nessuna ripresa tentata: resta in entrambi i casi.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(false, true, notice) == notice) { "nessuna ripresa, avviso slot giro: resta" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(false, false, notice) == notice) { "nessuna ripresa, avviso cross-slot: resta" }
    // Avviso gia' null: resta null in ogni combinazione, mai inventato.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(true, true, null) == null) { "null, ripresa, slot giro" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(true, false, null) == null) { "null, ripresa, cross-slot" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(false, false, null) == null) { "null, nessuna ripresa" }
    println("RawResumePrimaryNoticeSlot447Check OK")
}
