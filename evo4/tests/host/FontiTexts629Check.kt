import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.ApplyResult

/**
 * Lotto 629 (audit ottimizzazioni 2026-12-26, voce 1 — residuo testi
 * Fonti/Google Health): i testi utente dello stato fonte non contengono
 * piu' formule interne ne' cause superate:
 * - niente «freschezza non presunta» / «lettura grezzi» / «dato grezzi»;
 * - niente «serve il progetto Google Cloud (intervento di Nicola)»:
 *   quel progetto esiste dal 2026-12-22, il ramo dichiara solo
 *   l'effetto («non attivo: i dati non arrivano dal server»);
 * - riepilogo: niente «payload» / «mapping» / «fuori range», stesso
 *   significato (campi vuoti mai contati come zero, scartati contati).
 * Il pacchetto data/fitbit resta riferimento storico NON cablato
 * (passo 239) e non e' toccato.
 */
fun main() {
    val noRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, null)
    check(noRaw == "Collegata — nessun aggiornamento dati ancora visto in questa sessione: l'ora dell'ultimo dato non è nota") { "testo senza giro: $noRaw" }
    val withRaw = GoogleHealthImport.statusTextWithLastRaw(true, true, "2026-12-26T10:00:00Z")
    check(withRaw == "Collegata — ultimo aggiornamento dati: 2026-12-26T10:00:00Z") { "testo con giro: $withRaw" }

    val serverOff = GoogleHealthImport.statusText(false, false)
    check(serverOff == "Fetcher server Google Health non attivo: i dati non arrivano dal server") { "testo server spento: $serverOff" }

    val all = listOf(
        noRaw, withRaw, serverOff,
        GoogleHealthImport.statusText(true, false),
        GoogleHealthImport.statusText(true, true),
        GoogleHealthImport.summarize(true, true, GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null),
    )
    for (t in all) {
        check(!t.contains("presunta") && !t.contains("grezzi") && !t.contains("intervento di Nicola") && !t.contains("progetto Google Cloud")) { "formula interna o causa superata in: $t" }
    }

    val oneRecord = GoogleHealthMappingResult(
        listOf(DailyValueRecord("steps", "2026-12-26", 100.0, "passi", "google_health")),
        listOf("steps: passi fuori range"),
    )
    val partial = GoogleHealthImport.summarize(true, true, oneRecord, listOf("sleep", "weight"), ApplyResult(1, 0, 0))
    check(partial.contains("parziale: 2 tipi di dato non arrivati (restano vuoti, mai contati come zero)")) { "nota parziale semplice: $partial" }
    check(partial.contains("1 valori fuori intervallo scartati")) { "nota scartati semplice: $partial" }
    check(!partial.contains("payload") && !partial.contains("mapping")) { "niente gergo nel riepilogo: $partial" }

    println("FontiTexts629Check OK: testi fonte Google Health in parole semplici, niente formule interne ne' cause superate, significato onesto invariato")
}
