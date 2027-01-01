import it.evoluzione.evo4.ui.evoluzione.SourceRow
import it.evoluzione.evo4.ui.evoluzione.authorizeAllLabel
import it.evoluzione.evo4.ui.evoluzione.evoluzioneSourceCards
import it.evoluzione.evo4.ui.evoluzione.sourceDetailFor

/**
 * Test del lotto 1001 (fronte E128) — scritto PRIMA dell'implementazione.
 * Regola (giudizio chat 4 sulla riprova 1202, mockup 72–74 vincolanti):
 * 4 schede fonte compatte nell'ordine del mockup (Fitbit Air · Health
 * Connect · Bilancia Zepp · Canale dati EVO), una riga di contenuto +
 * ultima sync a destra, marche mai inventate; dettaglio fonte anche per
 * Fitbit Air e Canale dati EVO; pulsante 73 «Autorizza tutto ciò che
 * manca» solo se manca qualcosa.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }
    fun row(label: String, connected: Boolean, last: String? = null) =
        SourceRow(label, connected, if (connected) "Collegata" else "Non collegata",
            "Passi", "via", null, lastUpdateText = last)

    val rows = listOf(
        row("Health Connect", true, null),
        row("Zepp (bilancia)", true, "06:24"),
        row("Google Health lato server", true, "11:40"),
    )
    val cards = evoluzioneSourceCards(rows, canaleConnected = true, canaleLastUpdate = "11:40")
    ck(cards.size == 4, "quattro schede fonte: ${cards.size}")
    ck(cards.map { it.label } == listOf("Fitbit Air", "Health Connect", "Bilancia Zepp", "Canale dati EVO"),
        "ordine mockup 72: ${cards.map { it.label }}")
    val fitbit = cards[0]
    ck(fitbit.connected && fitbit.syncValue == "11:40", "Fitbit Air eredita stato/marca Google Health: $fitbit")
    ck(fitbit.contentLine.contains("BLE"), "riga contenuto Fitbit Air con BLE: ${fitbit.contentLine}")
    ck(cards[1].syncValue == "non nota", "Health Connect senza marca -> non nota, mai inventata: ${cards[1]}")
    ck(cards[2].syncLabel == "ultima pesata" && cards[2].syncValue == "06:24", "Zepp ultima pesata: ${cards[2]}")
    val canale = cards[3]
    ck(canale.connected && canale.syncLabel == "ultimo giro" && canale.syncValue == "11:40",
        "Canale dati EVO da sync reale: $canale")

    // Canale mai applicato: non collegato e marca non nota.
    val spente = evoluzioneSourceCards(rows.map { it.copy(connected = false, lastUpdateText = null) },
        canaleConnected = false, canaleLastUpdate = null)
    ck(!spente[3].connected && spente[3].syncValue == "non nota", "canale spento onesto: ${spente[3]}")
    ck(spente.all { it.syncValue == "non nota" }, "nessuna marca inventata: $spente")

    // Dettagli: Fitbit Air e Canale dati EVO risolvono; RR resta dichiarato.
    val detFitbit = sourceDetailFor("Fitbit Air")
    ck(detFitbit != null && detFitbit.arrivals.any { it.label.contains("Intervalli RR") && it.valueText == "non trasmessi" },
        "dettaglio Fitbit Air con RR non trasmessi: $detFitbit")
    val detCanale = sourceDetailFor("Canale dati EVO")
    ck(detCanale != null && detCanale.channels.isNotEmpty() && detCanale.arrivals.isNotEmpty(),
        "dettaglio Canale dati EVO presente: $detCanale")

    // Mockup 73: pulsante unico solo se manca qualcosa.
    ck(authorizeAllLabel(1) == "Autorizza tutto ciò che manca", "label con 1 mancante")
    ck(authorizeAllLabel(3) == "Autorizza tutto ciò che manca", "label con 3 mancanti")
    ck(authorizeAllLabel(0) == null, "nessun pulsante a zero mancanti")

    println("EvoluzioneRientro1001Check OK: 4 schede compatte mockup 72, dettagli Fitbit/Canale, pulsante 73")
}
