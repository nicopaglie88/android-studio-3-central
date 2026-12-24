import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport

/** Passo 470 (stati onesti fetcher): statusTextWithLastRaw dichiara l'ultima lettura grezzi reale o la freschezza non presunta; prerequisiti mancanti invariati. */
fun main() {
    val noRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, null)
    check(noRaw.startsWith("Collegata") && noRaw.contains("non ancora vista") && noRaw.contains("non presunta")) { "senza giro: $noRaw" }
    check(GoogleHealthImport.statusTextWithLastRaw(true, true, "  ") == noRaw) { "istante vuoto = nessun giro" }
    val withRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, "2026-12-24T05:00:00Z")
    check(withRaw == "Collegata — ultimo dato grezzi: 2026-12-24T05:00:00Z") { "con giro reale: $withRaw" }
    check(GoogleHealthImport.statusTextWithLastRaw(false, true, "2026-12-24T05:00:00Z").contains("non ancora configurato")) { "server mancante invariato" }
    check(GoogleHealthImport.statusTextWithLastRaw(true, false, null).contains("non ancora concesso")) { "consenso mancante invariato" }
    check(!noRaw.contains("intervento di Nicola") && !withRaw.contains("intervento di Nicola")) { "mai intervento gia' avvenuto" }
    println("FetcherStatus470Check OK")
}
