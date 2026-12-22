import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRefetchWindow

/**
 * Verifica host finestra rilettura grezzi (passo 253): primo giro =
 * base 7 giorni; giro precedente con righe in archivio fuori
 * finestra = estesa a 30; solo tipi assenti = base (l'ampiezza non
 * li recupera); copertura completa = base; date reali crescenti che
 * terminano al giorno dato; il piano di completamento entra nel
 * riepilogo del ponte solo da incompleto.
 */
fun main() {
    val date = "2026-12-18"
    val rowsJson = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    // Primo giro: nessun precedente -> base.
    check(GoogleHealthRawRefetchWindow.daysFor(null) == GoogleHealthImport.IMPORT_DAYS) { "primo giro base" }
    val firstDates = GoogleHealthRawRefetchWindow.windowDates(date, null)
    check(firstDates.size == 7 && firstDates.first() == "2026-12-12" && firstDates.last() == date) {
        "finestra base 7 giorni crescente: $firstDates" }
    check(GoogleHealthRawRefetchWindow.windowText(null).contains("primo giro")) { "testo primo giro" }

    // Precedente con tipi solo ASSENTI (steps presente nel giorno,
    // gli altri 7 mai arrivati): resta base, dichiarato.
    val partial = GoogleHealthRawImport.build(rowsJson, listOf(date))
    check(GoogleHealthRawRefetchWindow.daysFor(partial) == GoogleHealthImport.IMPORT_DAYS) {
        "solo assenti non estendono" }
    check(GoogleHealthRawRefetchWindow.windowText(partial).contains("l'ampiezza non li recupera")) {
        "testo assenti onesto: ${GoogleHealthRawRefetchWindow.windowText(partial)}" }

    // Precedente con righe FUORI FINESTRA (archivio del 18, giro sul
    // 19): estesa a 30, date dal 20/11 al 19/12.
    val outOfWindow = GoogleHealthRawImport.build(rowsJson, listOf("2026-12-19"))
    check(GoogleHealthRawRefetchWindow.daysFor(outOfWindow) == GoogleHealthRawRefetchWindow.EXTENDED_DAYS) {
        "fuori finestra estende" }
    val extended = GoogleHealthRawRefetchWindow.windowDates("2026-12-19", outOfWindow)
    check(extended.size == 30 && extended.first() == "2026-11-20" && extended.last() == "2026-12-19") {
        "finestra estesa 30 giorni: ${extended.first()}..${extended.last()}" }
    check(extended == extended.sorted() && extended.distinct().size == 30) { "date crescenti senza duplicati" }
    val extText = GoogleHealthRawRefetchWindow.windowText(outOfWindow)
    check(extText.contains("30 giorni") && extText.contains("steps")) { "testo estensione con tipi: $extText" }

    // Piano nel riepilogo: incompleto -> presente e dichiarato non
    // eseguito; vuoto -> nessuna nota piano (gia' dichiarato vuoto).
    val summary = GoogleHealthRawImport.summarize(partial, null)
    check(summary.contains("piano completamento grezzi: rilettura necessaria")) { "piano nel riepilogo: $summary" }
    check(summary.contains("piano dichiarato, non eseguito")) { "piano mai spacciato per eseguito: $summary" }
    val emptySummary = GoogleHealthRawImport.summarize(GoogleHealthRawImport.build("[]", listOf(date)), null)
    check(!emptySummary.contains("piano completamento")) { "vuoto senza nota piano: $emptySummary" }

    // Passo 254: etichetta pulsante = finestra REALE del prossimo giro.
    check(GoogleHealthRawRefetchWindow.importLabel(null) ==
        it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_LABEL) {
        "etichetta base = costante storica" }
    check(GoogleHealthRawRefetchWindow.importLabel(partial).contains("ultimi 7 giorni")) {
        "etichetta resta 7 con soli assenti" }
    check(GoogleHealthRawRefetchWindow.importLabel(outOfWindow).contains("ultimi 30 giorni")) {
        "etichetta dichiara 30 con righe fuori finestra: ${GoogleHealthRawRefetchWindow.importLabel(outOfWindow)}" }

    println("GoogleHealthRawRefetchWindowCheck OK: base 7 al primo giro e con soli assenti, estesa 30 con righe fuori finestra (2026-11-20..2026-12-19), piano incompleto nel riepilogo e dichiarato non eseguito")
}
