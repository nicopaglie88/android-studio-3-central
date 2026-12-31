import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.ui.evoluzione.SourceRow
import it.evoluzione.evo4.ui.evoluzione.evoluzioneSummary
import it.evoluzione.evo4.ui.evoluzione.missingPermissionsText
import it.evoluzione.evo4.ui.evoluzione.permissionRows
import it.evoluzione.evo4.ui.evoluzione.sourceDetail
import it.evoluzione.evo4.ui.evoluzione.sourceDetailFor

/**
 * Test del lotto 996 (programma priorità 18:51 punto 5; fronte E126)
 * — scritto PRIMA dell'implementazione. Regola: ridisegno Evoluzione
 * dai mockup approvati 72–74: sintesi onesta dalle righe reali,
 * autorizzazioni con stato in parole solo dalle fonti con stato vero,
 * dettaglio fonte con canali e «cosa arriva / non arriva» dichiarato
 * (RR non trasmessi). Nessun dato inventato.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }
    fun row(label: String, connected: Boolean, last: String? = null) =
        SourceRow(label, connected, if (connected) "Collegata" else "Non collegata",
            "Passi", "via", null, lastUpdateText = last)

    // 1) Sintesi: tutte collegate, ultima raccolta = marca più recente.
    val tutte = listOf(
        row("Health Connect", true),
        row("Zepp (bilancia)", true, "06:24"),
        row("Google Health lato server", true, "11:40"),
    )
    val s = evoluzioneSummary(tutte)
    ck(s.title == "Tutto sincronizzato", "titolo tutte collegate: ${s.title}")
    ck(s.detail.contains("3 fonti attive") && s.detail.contains("ultima raccolta 11:40"),
        "dettaglio con marca più recente: ${s.detail}")

    // 2) Sintesi parziale: dichiara chi manca; senza marche, assenza dichiarata.
    val parziale = listOf(row("Health Connect", true), row("Zepp (bilancia)", false))
    val sp = evoluzioneSummary(parziale)
    ck(sp.title == "1 fonte collegata su 2", "titolo parziale: ${sp.title}")
    ck(sp.detail.contains("non nota in questa sessione"), "nessuna marca -> dichiarato: ${sp.detail}")
    ck(sp.detail.contains("Zepp"), "fonte mancante nominata: ${sp.detail}")

    // 3) Nessuna collegata.
    val nessuna = evoluzioneSummary(listOf(row("Health Connect", false)))
    ck(nessuna.title == "Nessuna fonte collegata", "titolo nessuna: ${nessuna.title}")

    // 4) Autorizzazioni: stato in parole dalle righe reali + conteggio.
    val permessi = permissionRows(tutte)
    ck(permessi.size == 3 && permessi.all { it.statusText == "Attivo" },
        "tutte attive: ${permessi.map { it.statusText }}")
    ck(missingPermissionsText(permessi) == "Tutti i permessi sono a posto",
        "conteggio zero mancanti: ${missingPermissionsText(permessi)}")
    val permessiParziali = permissionRows(parziale)
    ck(permessiParziali.count { it.statusText == "Da dare" } == 1,
        "una da dare: ${permessiParziali.map { it.statusText }}")
    ck(missingPermissionsText(permessiParziali) == "Manca 1 permesso su 2",
        "conteggio dichiarato: ${missingPermissionsText(permessiParziali)}")

    // 5) Dettaglio fonte Google Health/Fitbit: canali + RR non trasmessi.
    val gh = sourceDetail(DataSource.GOOGLE_HEALTH)
    ck(gh.channels.any { it.label.contains("BLE") }, "canale BLE presente: ${gh.channels}")
    ck(gh.arrivals.any { it.label.contains("Intervalli RR") && it.valueText == "non trasmessi" },
        "RR dichiarati non trasmessi: ${gh.arrivals}")
    ck(gh.arrivals.any { it.label.contains("Sonno") && it.valueText == "sì" },
        "sonno arriva: ${gh.arrivals}")

    // 6) Dettagli Zepp e Health Connect presenti; risoluzione per label resa.
    val zepp = sourceDetail(DataSource.ZEPP_BILANCIA)
    ck(zepp.arrivals.any { it.label.contains("Peso") }, "zepp peso: ${zepp.arrivals}")
    val hc = sourceDetailFor("Health Connect")
    ck(hc != null && hc.channels.any { it.label.contains("telefono") },
        "hc risolto per label: ${hc?.channels}")
    ck(sourceDetailFor("Fonte inesistente") == null, "label ignota -> null, nessun dettaglio inventato")

    println("EvoluzioneRidisegno996Check OK: sintesi onesta, autorizzazioni in parole, dettaglio fonte con limiti dichiarati")
}
