import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 424 (fronte 1): scelta pura dell'esito ripresa da mostrare all'apertura di Evoluzione. */
fun main() {
    val short = "Esito ripresa grezzi: COMPLETATA (giro breve)"
    val history = "Esito ripresa grezzi: PARZIALE (storico)"
    val session = "Esito ripresa grezzi: FALLITA (sessione)"

    // Nessun esito da nessuna parte: nessun testo, mai inventato.
    check(GoogleHealthRawResumeOutcomeRestore.pick(false, null, null, null) == null) { "vuoto deve restare vuoto" }
    // Un solo slot valido: quello.
    check(GoogleHealthRawResumeOutcomeRestore.pick(false, null, short, null) == short) { "solo breve" }
    check(GoogleHealthRawResumeOutcomeRestore.pick(false, null, null, history) == history) { "solo storico" }
    // Entrambi gli slot: vince lo storico (giro lungo che popola Home).
    check(GoogleHealthRawResumeOutcomeRestore.pick(false, null, short, history) == history) { "entrambi -> storico" }
    // Sessione gia' toccata da un giro: vale il testo di sessione...
    check(GoogleHealthRawResumeOutcomeRestore.pick(true, session, short, history) == session) { "sessione vince sul persistito" }
    // ...anche quando il giro di sessione ha CANCELLATO l'esito (null):
    // il record persistito non resuscita mai un esito superato.
    check(GoogleHealthRawResumeOutcomeRestore.pick(true, null, short, history) == null) { "sessione nulla non resuscita" }
    println("RawResumeOutcomeRestore424Check OK")
}
