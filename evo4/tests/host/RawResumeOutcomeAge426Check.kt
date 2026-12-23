import it.evoluzione.evo4.data.googlehealth.*

/** Passo 426 (fronte 1): eta' dichiarata dell'esito ripresa persistito + stantio dichiarato dentro il giro. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    // ageSuffix: fasce e singolari
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + 30 * 60 * 1000) == "esito salvato meno di un'ora fa") { "fascia <1h" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + hour) == "esito salvato 1 ora fa") { "singolare ora" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + 5 * hour) == "esito salvato 5 ore fa") { "ore" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + day) == "esito salvato 1 giorno fa") { "singolare giorno" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + 3 * day) == "esito salvato 3 giorni fa") { "giorni" }
    // Mai eta' inventata: ignoto, orologio indietro, stantio
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(0, now) == null) { "istante ignoto = nessuna eta'" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now - hour) == null) { "orologio indietro = nessuna eta'" }
    check(GoogleHealthRawResumeOutcomeRestore.ageSuffix(now, now + 7 * day) == null) { "stantio = nessuna eta' (vale STANTIO)" }
    // pickFreshWithAge: esito fresco con eta'
    val withAge = GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(false, null, "ESITO BREVE", now, null, 0, now + 2 * hour)
    check(withAge == "ESITO BREVE · esito salvato 2 ore fa") { "breve con eta': $withAge" }
    // Storico fresco vince e porta la SUA eta'
    val hist = GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(false, null, "BREVE", now, "STORICO", now + hour, now + 2 * hour)
    check(hist == "STORICO · esito salvato 1 ora fa") { "storico con sua eta': $hist" }
    // Storico stantio, breve fresco: vince il breve con la sua eta'
    val freshWins = GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(false, null, "BREVE", now, "STORICO", now - 8 * day, now + hour)
    check(freshWins == "BREVE · esito salvato 1 ora fa") { "fresco vince con eta': $freshWins" }
    // Istante ignoto: esito senza eta', mai inventata
    check(GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(false, null, "ESITO", 0, null, 0, now) == "ESITO") { "ignoto senza eta'" }
    // Stantio: dichiarazione invariata, senza eta'
    val stale = GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(false, null, "ESITO", now, null, 0, now + 8 * day)
    check(stale == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "stantio invariato: $stale" }
    // Sessione: mai eta' sul testo corrente
    check(GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(true, "SESSIONE", "ESITO", now, null, 0, now + 2 * hour) == "SESSIONE") { "sessione senza eta'" }
    check(GoogleHealthRawResumeOutcomeRestore.pickFreshWithAge(true, null, "ESITO", now, null, 0, now + 2 * hour) == null) { "sessione nulla non resuscita" }
    println("RawResumeOutcomeAge426Check OK")
}
