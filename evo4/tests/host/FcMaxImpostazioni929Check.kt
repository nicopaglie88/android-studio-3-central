import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.parseMaxHrReference
import it.evoluzione.evo4.ui.impostazioni.clearFcMax
import it.evoluzione.evo4.ui.impostazioni.fcMaxSettingsText
import it.evoluzione.evo4.ui.impostazioni.saveEstimatedFcMax
import it.evoluzione.evo4.ui.impostazioni.saveMeasuredFcMax

/** Lotto 929 (sezione B, precondizione): campo+store FCmax in Impostazioni.
 *  Store in memoria con lo stesso formato grezzo delle prefs (evo4_cardio/maxhr). */
class MemRefStore(var raw: String? = null) : CardioRefStore {
    override fun readRefRaw(): String? = raw
    override fun writeRefRaw(raw: String) { this.raw = raw }
}

fun main() {
    // Nessun riferimento: testo onesto, nessuna zona inventata.
    check(fcMaxSettingsText(null).contains("non dichiarata")) { "testo assente" }
    // Misurata valida: persiste «misurata|bpm» sullo store condiviso e il testo la dichiara.
    val store = MemRefStore()
    val msg1 = saveMeasuredFcMax(store, 185)
    check(store.raw == "misurata|185") { "raw misurata: ${store.raw}" }
    check(msg1.contains("185")) { "messaggio misurata" }
    check(fcMaxSettingsText(parseMaxHrReference(store.readRefRaw())).contains("misurata dichiarata: 185 bpm")) { "testo misurata" }
    // Misurata fuori intervallo: rifiuto dichiarato, store invariato.
    val msg2 = saveMeasuredFcMax(store, 90)
    check(store.raw == "misurata|185") { "rifiuto non deve scrivere: ${store.raw}" }
    check(msg2.contains("fuori intervallo")) { "messaggio rifiuto" }
    // Stimata da eta' 38 anni: Tanaka 208-0,7*38 = 181, dichiarata stima.
    val msg3 = saveEstimatedFcMax(store, 38)
    check(store.raw == "stimata|181") { "raw stimata: ${store.raw}" }
    check(msg3.contains("181") && msg3.contains("stima")) { "messaggio stimata" }
    check(fcMaxSettingsText(parseMaxHrReference(store.readRefRaw())).contains("stimata")) { "testo stimata" }
    // Eta' fuori intervallo: rifiuto, store invariato.
    saveEstimatedFcMax(store, 5)
    check(store.raw == "stimata|181") { "rifiuto eta' non deve scrivere" }
    // Rimozione: store vuoto, testo torna «non dichiarata».
    clearFcMax(store)
    check(store.raw.isNullOrEmpty()) { "raw dopo rimozione: ${store.raw}" }
    check(parseMaxHrReference(store.readRefRaw()) == null) { "parse dopo rimozione" }
    println("FcMaxImpostazioni929Check OK")
}
