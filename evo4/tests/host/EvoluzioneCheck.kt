import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.evoluzione.SourceStatus
import it.evoluzione.evo4.ui.evoluzione.*

/**
 * Verifica host sezione Evoluzione: catalogo fonti completo, stati onesti
 * (mai «collegata» senza collegamento reale), sync dal watermark reale.
 */
fun main() {
    // Stato attuale reale: nessuna fonte, nessun watermark, nessun dato locale
    val empty = currentEvoluzioneState(localDays = 0, syncWatermarkId = null)
    check(empty.connectedCount == 0 && empty.rows.size == 3) { "catalogo 3 fonti: $empty" }
    check(empty.rows.all { !it.connected && it.statusText == "Non collegata" }) { "tutte non collegate: ${empty.rows}" }
    check(empty.rows.map { it.label } == listOf("Health Connect", "Zepp (bilancia)", "Google Health lato server")) {
        "ordine catalogo: ${empty.rows.map { it.label }}"
    }
    check(empty.syncText == "Sync mai eseguita su questo dispositivo") { "sync mai eseguita: ${empty.syncText}" }
    check(empty.headerText.contains("nessun dato locale")) { "header vuoto onesto: ${empty.headerText}" }

    // Dati locali presenti ma fonti non collegate: header distinto, mai sync finta
    val localOnly = currentEvoluzioneState(localDays = 5, syncWatermarkId = null)
    check(localOnly.headerText.contains("solo quelli già sul telefono")) { "header solo locale: ${localOnly.headerText}" }

    // Watermark reale (max change_log noto 14660): testo con id esatto
    val synced = currentEvoluzioneState(localDays = 5, syncWatermarkId = 14660L)
    check(synced.syncText == "Ultima sincronizzazione applicata" && !synced.syncText.contains("change_log")) { "sync utente 567: ${synced.syncText}" }

    // Una fonte collegata: conteggio e stato puntuale, le altre restano non collegate
    val partial = buildEvoluzioneState(
        listOf(SourceStatus(DataSource.HEALTH_CONNECT, connected = true)), 14660L, 5)
    check(partial.connectedCount == 1 && partial.headerText.startsWith("1 fonti collegate su 3")) { "parziale: ${partial.headerText}" }
    check(partial.rows[0].statusText == "Collegata" && partial.rows[1].statusText == "Non collegata") { "stati puntuali: ${partial.rows}" }

    // Google Health: nota rinnovo in parole semplici (lotto 865, E77 voce 2); Zepp: fornisce peso via ponte cloud (E53/C.9, non Health Connect)
    val gh = empty.rows.first { it.label == "Google Health lato server" }
    check(gh.note?.contains("rinnovato spesso") == true && gh.providesText.contains("Cuore") && gh.howItConnects.contains("anche a telefono spento")) { "google health: $gh" }
    val zepp = empty.rows.first { it.label == "Zepp (bilancia)" }
    check(zepp.providesText.contains("Peso") && zepp.howItConnects.contains("ponte cloud") && !zepp.howItConnects.contains("Health Connect")) { "zepp: $zepp" }

    println("EvoluzioneCheck OK: catalogo 3 fonti in ordine, stati non collegate onesti, header vuoto/solo-locale distinti, sync mai eseguita vs watermark id=14660, conteggio parziale 1/3, nota rinnovo semplice Google Health presente")
}
