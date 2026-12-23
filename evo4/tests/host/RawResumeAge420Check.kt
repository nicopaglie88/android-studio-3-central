import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeAge
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/**
 * Passo 420 (fronte 1): ETA' e SCADENZA del record di ripresa grezzi —
 * istante di salvataggio nel record (campo finale opzionale, formato
 * 419 leggibile), eta' dichiarata solo da istante reale, record
 * stantio (oltre 7 giorni) rifiutato al ripristino e come candidato.
 */
fun main() {
    val dates = listOf("2026-12-17", "2026-12-18")
    val t0 = 1_766_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "Lettura grezzi PARZIALE di prova", partial = true, failedPage = 2,
    )

    // Record con istante: round-trip; senza istante: formato 419 invariato.
    val rawTimed = GoogleHealthRawResumeStore.serialize(partial, dates, t0)
    check(rawTimed != null && rawTimed.endsWith("|$t0")) { "campo istante finale: $rawTimed" }
    check(GoogleHealthRawResumeStore.parse(rawTimed)!!.createdEpochMillis == t0) { "istante dal parse" }
    val rawPlain = GoogleHealthRawResumeStore.serialize(partial, dates)
    check(GoogleHealthRawResumeStore.parse(rawPlain)!!.createdEpochMillis == 0L) { "formato 419 = istante ignoto" }
    check(GoogleHealthRawResumeStore.parse(rawTimed!!.replace("|$t0", "|abc"))!!.createdEpochMillis == 0L) { "istante illeggibile = ignoto, record valido" }
    check(GoogleHealthRawResumeStore.parse(rawTimed.replace("|$t0", "|-5"))!!.createdEpochMillis == 0L) { "istante negativo = ignoto" }

    // Eta': fasce e singolari (passi 404/405), ignota = null.
    check(GoogleHealthRawResumeAge.ageText(0, t0) == null) { "istante assente = nessuna eta'" }
    check(GoogleHealthRawResumeAge.ageText(t0, 0) == null) { "orologio assente = nessuna eta'" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 - 1) == null) { "orologio indietro = nessuna eta'" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 + 30 * 60_000)!!.contains("meno di un'ora fa")) { "fascia <1h" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 + 90 * 60_000)!!.contains("1 ora fa")) { "singolare 1 ora" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 + 5 * 3_600_000)!!.contains("5 ore fa")) { "plurale ore" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 + 36 * 3_600_000L)!!.contains("1 giorno fa")) { "singolare 1 giorno" }
    check(GoogleHealthRawResumeAge.ageText(t0, t0 + 3 * day)!!.contains("3 giorni fa")) { "plurale giorni" }

    // Stantio: soglia esatta 7 giorni; ignoto/indietro mai stantio.
    check(!GoogleHealthRawResumeAge.isStale(t0, t0 + 7 * day - 1)) { "sotto soglia = fresco" }
    check(GoogleHealthRawResumeAge.isStale(t0, t0 + 7 * day)) { "alla soglia = stantio" }
    check(!GoogleHealthRawResumeAge.isStale(0, t0 + 30 * day)) { "istante ignoto = mai stantio inventato" }
    check(!GoogleHealthRawResumeAge.isStale(t0, t0 - day)) { "orologio indietro = mai stantio" }
    check(GoogleHealthRawResumeAge.staleText(t0, t0 + 8 * day)!!.contains("STANTIO")) { "testo stantio" }
    check(GoogleHealthRawResumeAge.staleText(t0, t0 + day) == null) { "fresco = nessun testo stantio" }
    check(GoogleHealthRawResumeAge.staleText(0, t0 + 30 * day) == null) { "ignoto = nessun testo stantio" }

    // Custode: ripristino stantio rifiutato; fresco ripristinato con istante.
    val staleHolder = GoogleHealthRawResumeHolder()
    check(!staleHolder.restoreFrom(rawTimed, t0 + 8 * day)) { "ripristino stantio rifiutato" }
    check(!staleHolder.hasStoredPartial()) { "stantio non accende nulla" }
    val freshHolder = GoogleHealthRawResumeHolder()
    check(freshHolder.restoreFrom(rawTimed, t0 + day)) { "ripristino fresco" }
    check(freshHolder.storedEpochMillis() == t0) { "istante conservato nel custode" }
    check(freshHolder.candidateFor(dates, t0 + 2 * day) != null) { "candidato fresco con orologio" }
    // Lo stesso custode, interrogato dopo la soglia: candidato negato e custode svuotato.
    check(freshHolder.candidateFor(dates, t0 + 8 * day) == null) { "candidato stantio negato" }
    check(!freshHolder.hasStoredPartial()) { "custode svuotato dallo stantio" }
    // Record pre-420 (istante ignoto): candidato valido a qualsiasi orologio.
    val legacyHolder = GoogleHealthRawResumeHolder()
    check(legacyHolder.restoreFrom(rawPlain, t0 + 30 * day)) { "ripristino record pre-420" }
    check(legacyHolder.candidateFor(dates, t0 + 30 * day) != null) { "pre-420 mai stantio inventato" }
    // Export con istante dal custode di sessione.
    val sessionHolder = GoogleHealthRawResumeHolder()
    sessionHolder.record(partial, dates)
    check(sessionHolder.exportRecord(t0)!!.endsWith("|$t0")) { "export con istante" }
    check(sessionHolder.exportRecord() == rawPlain) { "export senza istante = formato 419" }

    println("RawResumeAge420Check OK")
}
