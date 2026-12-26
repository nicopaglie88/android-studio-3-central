import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport

/** Passo 470 (stati onesti fetcher): statusTextWithLastRaw dichiara l'ultima lettura grezzi reale o la freschezza non presunta; prerequisiti mancanti invariati. */
fun main() {
    val noRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, null)
    check(noRaw.startsWith("Collegata") && noRaw.contains("ancora visto") && noRaw.contains("non è nota")) { "senza giro (lotto 629): $noRaw" }
    check(GoogleHealthImport.statusTextWithLastRaw(true, true, "  ") == noRaw) { "istante vuoto = nessun giro" }
    val withRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, "2026-12-24T05:00:00Z")
    check(withRaw == "Collegata — ultimo aggiornamento dati: 2026-12-24T05:00:00Z") { "con giro reale (lotto 629): $withRaw" }
    check(GoogleHealthImport.statusTextWithLastRaw(false, true, "2026-12-24T05:00:00Z").contains("non attivo")) { "server mancante (lotto 629)" }
    check(GoogleHealthImport.statusTextWithLastRaw(true, false, null).contains("non ancora concesso")) { "consenso mancante invariato" }
    check(!noRaw.contains("intervento di Nicola") && !withRaw.contains("intervento di Nicola")) { "mai intervento gia' avvenuto" }
    println("FetcherStatus470Check OK")
}
