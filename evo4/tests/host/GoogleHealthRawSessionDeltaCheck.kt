import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionDeltaLogic

/**
 * Verifica host confronto giri grezzi di sessione (passo 255):
 * senza precedente nessun testo; nuovi tipi presenti e tipi non
 * piu' presenti in questo giro dichiarati in ordine di piano;
 * variazione righe come differenza dei conteggi deduplicati.
 */
fun main() {
    val date = "2026-12-18"
    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val stepsWeight = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"1000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val prev = GoogleHealthRawImport.build(stepsOnly, listOf(date))
    val cur = GoogleHealthRawImport.build(stepsWeight, listOf(date))
    check(GoogleHealthRawSessionDeltaLogic.deltaText(null, cur) == null) { "senza precedente nessun confronto" }
    val d = GoogleHealthRawSessionDeltaLogic.delta(prev, cur)
    check(d.newPresentTypes == listOf("weight")) { "nuovi presenti: ${d.newPresentTypes}" }
    check(d.noLongerPresentTypes.isEmpty()) { "nessun tipo perso: ${d.noLongerPresentTypes}" }
    check(d.totalRowsDelta == 2) { "delta righe +2: ${d.totalRowsDelta}" }
    val text = GoogleHealthRawSessionDeltaLogic.deltaText(prev, cur)!!
    check(text.contains("nuovi tipi presenti: weight")) { "testo nuovi: $text" }
    check(text.contains("variazione righe archivio: +2")) { "testo delta: $text" }
    val back = GoogleHealthRawSessionDeltaLogic.deltaText(cur, prev)!!
    check(back.contains("tipi non presenti in questo giro: weight")) { "testo ritorno: $back" }
    check(back.contains("variazione righe archivio: -2")) { "testo delta negativo: $back" }
    println("GoogleHealthRawSessionDeltaCheck OK: nuovi weight, ritorno -2 righe, nessun confronto senza precedente")
}
