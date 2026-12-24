import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore

/** Passo 446 (fronte 1): avviso primario dopo il giro — ripresa tentata = avviso pre-giro superato dall'esito del giro; nessuna ripresa = avviso del custode resta. */
fun main() {
    val notice = "Ripresa grezzi: parziale in attesa di ripresa alla pagina 3 di prova"
    // Ripresa tentata: l'avviso pre-giro NON resta (vale l'esito del giro, passo 422).
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRound(true, notice) == null) { "ripresa tentata: avviso pre-giro superato" }
    // Nessuna ripresa tentata: l'avviso del custode (scarto/stantio) resta invariato.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRound(false, notice) == notice) { "nessuna ripresa: avviso resta" }
    // Avviso gia' null: resta null in entrambi i casi, mai inventato.
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRound(true, null) == null) { "ripresa tentata, avviso null" }
    check(GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRound(false, null) == null) { "nessuna ripresa, avviso null" }
    println("RawResumePrimaryNoticeAfterRound446Check OK")
}
