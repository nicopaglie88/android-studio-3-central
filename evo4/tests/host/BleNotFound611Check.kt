import it.evoluzione.evo4.data.ble.BleHeartRateSession

/**
 * Lotto 611 (guasto campo 2026-12-26 mattina): la seduta mostrava
 * «Condivisione battito non attiva: attiva Share heart rate» anche
 * quando la sequenza BLE si era chiusa senza MAI connettere — causa
 * vera: Fitbit Air scarico (3%) e disconnesso dal telefono. Il testo
 * deve distinguere: mai connesso -> «non trovato, controlla carica»;
 * connesso almeno una volta ma senza servizio HR -> condivisione.
 */
fun ck611(cond: Boolean, msg: String) { if (!cond) throw AssertionError("BleNotFound611Check: $msg") }

fun main() {
    val empty = BleHeartRateSession.emptyStats()
    // Mai connesso in questa sequenza: NON deve incolpare la condivisione.
    val nf = BleHeartRateSession.statusText(true, true, false, false, empty, 5_000L, everConnected = false)
    ck611(nf.contains("non trovato") && nf.contains("carico"), "mai connesso = non trovato + carica: $nf")
    ck611(!nf.contains("Share heart rate"), "mai connesso: niente testo condivisione")
    ck611(nf == BleHeartRateSession.NOT_FOUND_TEXT, "testo non trovato = costante dichiarata")
    // Default del parametro = mai connesso (chiamate legacy oneste).
    ck611(BleHeartRateSession.statusText(true, true, false, false, empty, 5_000L) == BleHeartRateSession.NOT_FOUND_TEXT, "default everConnected=false")
    // Connesso almeno una volta, servizio HR mai arrivato: condivisione.
    val sh = BleHeartRateSession.statusText(true, true, false, false, empty, 5_000L, everConnected = true)
    ck611(sh.contains("Share heart rate"), "connesso senza HR = testo condivisione: $sh")
    ck611(sh == BleHeartRateSession.SHARE_HR_TEXT, "testo condivisione = costante dichiarata")
    // Prerequisiti restano primi: permesso e Bluetooth spento vincono su tutto.
    ck611(BleHeartRateSession.statusText(false, true, false, false, empty, 5_000L, everConnected = false).contains("Permesso"), "permesso primo")
    ck611(BleHeartRateSession.statusText(true, false, false, false, empty, 5_000L, everConnected = true).contains("Bluetooth spento"), "bt spento secondo")
    println("BleNotFound611Check OK")
}
