import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.ui.evoluzione.currentEvoluzioneState

/**
 * Verifica host cablaggio Google Health in sezione Evoluzione (passo 239,
 * sostituisce FitbitEvoluzioneCheck del passo 33: API Fitbit legacy spenta
 * il 2026-11-02): la riga Google Health mostra il testo reale di
 * GoogleHealthImport (fetcher non configurato / consenso OAuth Google
 * mancante / collegata), mai «Collegata» senza entrambi i prerequisiti;
 * riepilogo e flag in-corso passano allo stato UI; i default senza
 * parametri Google Health restano invariati.
 */
fun main() {
    val plain = currentEvoluzioneState(localDays = 0, syncWatermarkId = null)
    check(plain.ghStatusText == null && plain.ghSummary == null && !plain.ghRunning) { "default gh: $plain" }
    check(plain.rows.first { it.label == "Google Health lato server" }.statusText == "Non collegata") { "default riga gh" }
    check(plain.rows.none { it.label.contains("Fitbit") }) { "nessuna riga Fitbit legacy nel catalogo" }

    val noServerText = GoogleHealthImport.statusText(false, false)
    val noServer = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(GoogleHealthImport.status(false, false)),
        ghStatusText = noServerText,
        ghSummary = GoogleHealthImport.summarize(false, false,
            it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null),
    )
    val noServerRow = noServer.rows.first { it.label == "Google Health lato server" }
    check(!noServerRow.connected && noServerRow.statusText.contains("non attivo")) { "riga fetcher mancante (lotto 629): $noServerRow" }
    check(noServer.connectedCount == 0) { "conteggio senza fetcher: ${noServer.connectedCount}" }
    check(noServer.ghSummary == noServerText) { "riepilogo non eseguito = motivo: ${noServer.ghSummary}" }

    val consentOnly = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(GoogleHealthImport.status(false, true)),
        ghStatusText = GoogleHealthImport.statusText(false, true),
    )
    check(!consentOnly.rows.first { it.label == "Google Health lato server" }.connected) { "solo consenso != collegata" }

    val serverOnly = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = null,
        statuses = listOf(GoogleHealthImport.status(true, false)),
        ghStatusText = GoogleHealthImport.statusText(true, false),
    )
    val serverOnlyRow = serverOnly.rows.first { it.label == "Google Health lato server" }
    check(!serverOnlyRow.connected && serverOnlyRow.statusText.contains("Consenso OAuth Google")) { "riga consenso mancante: $serverOnlyRow" }

    val connected = currentEvoluzioneState(
        localDays = 3, syncWatermarkId = 14660L,
        statuses = listOf(GoogleHealthImport.status(true, true)),
        ghStatusText = GoogleHealthImport.statusText(true, true),
        ghSummary = "Google Health: già aggiornato, 12 valori invariati, nessun duplicato",
        ghRunning = true,
    )
    val connectedRow = connected.rows.first { it.label == "Google Health lato server" }
    check(connectedRow.connected && connectedRow.statusText == "Collegata") { "riga collegata: $connectedRow" }
    check(connected.connectedCount == 1 && connected.headerText.startsWith("1 fonti collegate su 3")) { "conteggio collegata: ${connected.headerText}" }
    check(connected.ghRunning && connected.ghSummary!!.contains("nessun duplicato")) { "stato import preservato" }
    check(connected.rows.first { it.label == "Health Connect" }.statusText == "Non collegata") { "altre righe invariate" }
    check(DataSource.GOOGLE_HEALTH.label == "Google Health lato server") { "label fonte" }

    // Alias persistenza freschezza: il vecchio nome FITBIT_SERVER si rilegge come Google Health.
    val legacy = it.evoluzione.evo4.ui.evoluzione.parseFreshnessRecords("FITBIT_SERVER|2026-12-19T20:00")
    check(legacy.size == 1 && legacy[0].source == it.evoluzione.evo4.ui.evoluzione.FreshnessSource.GOOGLE_HEALTH) { "alias legacy freschezza: $legacy" }
    check(it.evoluzione.evo4.ui.evoluzione.serializeFreshnessRecords(legacy) == "GOOGLE_HEALTH|2026-12-19T20:00") { "serializzazione nuovo nome" }

    // Passo 248: testo grezzi passa allo stato UI; default null, mai «collegata» implicita.
    check(plain.ghRawText == null) { "default grezzi null: $plain" }
    val rawText = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.readinessText(
        it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig())
    val withRaw = currentEvoluzioneState(localDays = 0, syncWatermarkId = null, ghRawText = rawText)
    check(withRaw.ghRawText!!.contains("chiave per-progetto assente")) { "testo grezzi onesto: ${withRaw.ghRawText}" }
    check(withRaw.connectedCount == 0) { "testo grezzi non collega la fonte: ${withRaw.connectedCount}" }

    // Passo 249: flag in-corso del giro grezzi passa allo stato UI; default false.
    check(!plain.ghRawRunning) { "default grezzi non in corso: $plain" }
    val rawRunning = currentEvoluzioneState(localDays = 0, syncWatermarkId = null, ghRawText = rawText, ghRawRunning = true)
    check(rawRunning.ghRawRunning && rawRunning.ghRawText == rawText) { "giro grezzi in corso propagato: $rawRunning" }

    println("GoogleHealthEvoluzioneCheck OK: default invariati, riga Google Health con testi fetcher/consenso distinti e mai collegata con un solo prerequisito, collegata vera 1/3 con entrambi, riepilogo e flag in-corso preservati, alias freschezza FITBIT_SERVER->GOOGLE_HEALTH senza perdita, testo grezzi passo 248 onesto, flag giro grezzi passo 249 propagato")
}
