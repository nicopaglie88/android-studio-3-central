import it.evoluzione.evo4.data.fitbit.FitbitImport
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.ui.evoluzione.currentEvoluzioneState

/**
 * Verifica host cablaggio Fitbit in sezione Evoluzione (passo 33): la riga
 * Fitbit mostra il testo reale di FitbitImport (server non configurato /
 * consenso mancante / collegata), mai «Collegata» senza entrambi i
 * prerequisiti; riepilogo e flag in-corso passano allo stato UI; i default
 * senza parametri Fitbit restano invariati (regressione passi precedenti).
 */
fun main() {
    // Default invariati: nessun parametro Fitbit = campi null/false, riga generica.
    val plain = currentEvoluzioneState(localDays = 0, syncWatermarkId = null)
    check(plain.fitbitStatusText == null && plain.fitbitSummary == null && !plain.fitbitRunning) { "default fitbit: $plain" }
    check(plain.rows.first { it.label == "Fitbit diretto lato server" }.statusText == "Non collegata") { "default riga fitbit" }

    // Server non configurato: testo specifico sulla riga, fonte NON collegata.
    val noServerText = FitbitImport.statusText(false, false)
    val noServer = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(FitbitImport.status(false, false)),
        fitbitStatusText = noServerText,
        fitbitSummary = FitbitImport.summarize(false, false,
            it.evoluzione.evo4.data.fitbit.FitbitMappingResult(emptyList(), emptyList()), emptyList(), null),
    )
    val noServerRow = noServer.rows.first { it.label == "Fitbit diretto lato server" }
    check(!noServerRow.connected && noServerRow.statusText.contains("registrazione dell'app Fitbit")) { "riga server mancante: $noServerRow" }
    check(noServer.connectedCount == 0) { "conteggio senza server: ${noServer.connectedCount}" }
    check(noServer.fitbitSummary == noServerText) { "riepilogo non eseguito = motivo: ${noServer.fitbitSummary}" }

    // Solo consenso senza server: resta non collegata (servono entrambi).
    val consentOnly = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(FitbitImport.status(false, true)),
        fitbitStatusText = FitbitImport.statusText(false, true),
    )
    check(!consentOnly.rows.first { it.label == "Fitbit diretto lato server" }.connected) { "solo consenso != collegata" }

    // Solo server senza consenso: testo consenso, non collegata.
    val serverOnly = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(FitbitImport.status(true, false)),
        fitbitStatusText = FitbitImport.statusText(true, false),
    )
    val serverOnlyRow = serverOnly.rows.first { it.label == "Fitbit diretto lato server" }
    check(!serverOnlyRow.connected && serverOnlyRow.statusText.contains("Consenso OAuth")) { "riga consenso mancante: $serverOnlyRow" }

    // Entrambi: collegata vera, conteggio 1/3, flag in-corso preservato.
    val connected = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = 14660L,
        statuses = listOf(FitbitImport.status(true, true)),
        fitbitStatusText = FitbitImport.statusText(true, true),
        fitbitSummary = "Fitbit: già aggiornato, 12 valori invariati, nessun duplicato",
        fitbitRunning = true,
    )
    val connectedRow = connected.rows.first { it.label == "Fitbit diretto lato server" }
    check(connectedRow.connected && connectedRow.statusText == "Collegata") { "riga collegata: $connectedRow" }
    check(connected.connectedCount == 1 && connected.headerText.startsWith("1 fonti collegate su 3")) { "conteggio collegata: ${connected.headerText}" }
    check(connected.fitbitRunning && connected.fitbitSummary!!.contains("nessun duplicato")) { "stato import preservato" }
    check(connected.rows.first { it.label == "Health Connect" }.statusText == "Non collegata") { "altre righe invariate" }
    check(DataSource.FITBIT_SERVER.label == "Fitbit diretto lato server") { "label fonte" }

    println("FitbitEvoluzioneCheck OK: default invariati, riga Fitbit con testi server/consenso distinti e mai collegata con un solo prerequisito, collegata vera 1/3 con entrambi, riepilogo e flag in-corso preservati")
}
