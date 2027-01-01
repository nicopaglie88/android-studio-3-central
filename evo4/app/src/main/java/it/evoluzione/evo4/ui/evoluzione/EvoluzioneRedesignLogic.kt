package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.evoluzione.DataSource

/**
 * Logica pura del ridisegno «Evoluzione» (lotto 996, E126; mockup
 * 72–74 approvati da Nicola il 2026-12-31, specifica vincolante):
 * sintesi vetrina, autorizzazioni in parole e dettaglio fonte.
 * Tutto deriva dalle righe reali dello stato (SourceRow) e da fatti
 * dichiarati sulle vie di lettura: nessun dato, orario o permesso
 * viene inventato (scostamenti dichiarati nel manifesto 996:
 * autorizzazioni solo per le fonti con stato reale in app; ultima
 * raccolta solo dalle marche reali per canale del lotto 977).
 */
data class EvoluzioneSummary(val title: String, val detail: String)

fun evoluzioneSummary(
    rows: List<SourceRow>,
    canaleConnected: Boolean = false,
    canalePresente: Boolean = false,
    canaleLastUpdate: String? = null,
): EvoluzioneSummary {
    val totale = rows.size + if (canalePresente) 1 else 0
    val connected = rows.count { it.connected } + if (canalePresente && canaleConnected) 1 else 0
    val title = when {
        totale > 0 && connected == totale -> "Tutto sincronizzato"
        connected == 0 -> "Nessuna fonte collegata"
        connected == 1 -> "1 fonte collegata su $totale"
        else -> "$connected fonti collegate su $totale"
    }
    val last = (rows.mapNotNull { it.lastUpdateText } + listOfNotNull(canaleLastUpdate)).maxOrNull()
    val raccolta = if (last != null) "ultima raccolta $last"
        else "ultima raccolta non nota in questa sessione"
    val missing = rows.filter { !it.connected }.map { it.label } +
        if (canalePresente && !canaleConnected) listOf("Canale dati EVO") else emptyList()
    val base = "$connected fonti attive · $raccolta"
    val detail = if (missing.isEmpty()) base
        else "$base · intervento richiesto per: ${missing.joinToString(", ")}"
    return EvoluzioneSummary(title, detail)
}

data class PermissionRow(
    val label: String,
    val description: String,
    val connected: Boolean,
    val statusText: String,
)

/** Autorizzazioni (mockup 73): una riga per fonte con stato reale. */
fun permissionRows(rows: List<SourceRow>): List<PermissionRow> = rows.map { row ->
    PermissionRow(
        label = when (row.label) {
            DataSource.HEALTH_CONNECT.label -> "Health Connect — lettura dati"
            DataSource.GOOGLE_HEALTH.label -> "Fitbit — canale diretto"
            DataSource.ZEPP_BILANCIA.label -> "Bilancia Zepp — account collegato"
            else -> row.label
        },
        description = row.providesText,
        connected = row.connected,
        statusText = if (row.connected) "Attivo" else "Da dare",
    )
}

/** Sovraccarico per lo stato completo: le autorizzazioni vivono sulle righe. */
fun permissionRows(state: EvoluzioneUiState): List<PermissionRow> = permissionRows(state.rows)

fun missingPermissionsText(rows: List<PermissionRow>): String {
    val missing = rows.count { !it.connected }
    return when {
        missing == 0 -> "Tutti i permessi sono a posto"
        missing == 1 -> "Manca 1 permesso su ${rows.size}"
        else -> "Mancano $missing permessi su ${rows.size}"
    }
}

data class SourceChannel(val label: String, val statusText: String)
data class SourceArrival(val label: String, val valueText: String)
data class SourceDetail(val channels: List<SourceChannel>, val arrivals: List<SourceArrival>)

/**
 * Dettaglio fonte (mockup 74): vie di lettura e cosa arriva, con i
 * limiti scritti nella scheda (per Fitbit/Google Health: intervalli
 * RR e battito grezzo non trasmessi — fatto noto dalle analisi).
 * I testi descrivono le VIE, non uno stato live: lo stato live della
 * fonte resta quello della sua scheda (collegata/non collegata).
 */
fun sourceDetail(source: DataSource): SourceDetail = when (source) {
    DataSource.GOOGLE_HEALTH -> SourceDetail(
        channels = listOf(
            SourceChannel("Battito dal vivo (BLE)", "in diretta durante le sedute"),
            SourceChannel("Canale diretto server", "dati appena il Fitbit si aggiorna, anche a telefono spento"),
            SourceChannel("Health Connect (riscontro)", "riscontro e riserva sul telefono"),
        ),
        arrivals = listOf(
            SourceArrival("Battito, passi, attività", "sì"),
            SourceArrival("Sonno e fasi", "sì"),
            SourceArrival("SpO2 e temperatura notturna", "via canale"),
            SourceArrival("Intervalli RR / battito grezzo", "non trasmessi"),
        ),
    )
    DataSource.HEALTH_CONNECT -> SourceDetail(
        channels = listOf(
            SourceChannel("Lettura locale sul telefono", "diretta in app, coi permessi dati"),
        ),
        arrivals = listOf(
            SourceArrival("Passi, sonno, attività", "sì"),
            SourceArrival("Frequenza cardiaca", "sì"),
            SourceArrival("Peso dalla bilancia collegata", "sì, se presente in Health Connect"),
        ),
    )
    DataSource.ZEPP_BILANCIA -> SourceDetail(
        channels = listOf(
            SourceChannel("Ponte cloud Zepp", "a ogni pesata, in automatico"),
        ),
        arrivals = listOf(
            SourceArrival("Peso", "sì"),
            SourceArrival("Composizione corporea", "a ogni pesata, se attiva sulla bilancia"),
        ),
    )
    DataSource.FITBIT_SERVER -> SourceDetail(
        channels = listOf(
            SourceChannel("API Fitbit diretta (legacy)", "spenta da Google il 2026-11-02"),
        ),
        arrivals = listOf(
            SourceArrival("Dati via API diretta", "non arrivano più: sostituita dal canale Google Health"),
        ),
    )
}

/** Dettaglio del «Canale dati EVO» (mockup 74 applicato al motore):
 * vie e arrivi dichiarati come fatti del disegno del canale, lo stato
 * live resta quello della scheda (sync applicata o no). */
fun sourceDetailCanale(): SourceDetail = SourceDetail(
    channels = listOf(
        SourceChannel("Canale server (Worker)", "riceve i dati appena le fonti si aggiornano, anche a telefono spento"),
        SourceChannel("Archivio Neon", "dati grezzi conservati, elaborazioni ricalcolabili"),
        SourceChannel("Lettura in app", "l'app legge gli elaborati dal canale a ogni aggiornamento"),
    ),
    arrivals = listOf(
        SourceArrival("Dati grezzi delle fonti", "sì, conservati come arrivano"),
        SourceArrival("Elaborazioni EVO (presunte, riepiloghi)", "sì, ricalcolate dal motore"),
        SourceArrival("Intervalli RR / battito grezzo", "non trasmessi"),
    ),
)

/** Risolve il dettaglio dal nome reso in scheda; label ignota -> null (nessun dettaglio inventato). */
fun sourceDetailFor(label: String): SourceDetail? = when (label) {
    "Fitbit Air" -> sourceDetail(DataSource.GOOGLE_HEALTH)
    "Canale dati EVO" -> sourceDetailCanale()
    else -> DataSource.values().firstOrNull { it.label == label }?.let { sourceDetail(it) }
}

data class SourceCardModel(
    val label: String,
    val contentLine: String,
    val syncLabel: String,
    val syncValue: String,
    val connected: Boolean,
    /** Etichetta della riga reale da cui la scheda deriva (dettaglio/stato); per il Canale è la sua stessa etichetta. */
    val rowLabel: String,
)

/**
 * Schede fonte compatte del mockup 72 (rientro E128, lotto 1001):
 * quattro schede nell'ordine approvato — Fitbit Air · Health Connect ·
 * Bilancia Zepp · Canale dati EVO — una riga di contenuto e ultima
 * sync a destra. Fitbit Air eredita stato e marca reali del canale
 * Google Health; il Canale dati EVO è collegato solo se una sync è
 * stata applicata (watermark reale, passato dal costruttore di stato);
 * marca assente = «non nota», mai un orario inventato.
 */
fun evoluzioneSourceCards(
    rows: List<SourceRow>,
    canaleConnected: Boolean,
    canaleLastUpdate: String?,
): List<SourceCardModel> {
    fun rowOf(source: DataSource): SourceRow? = rows.firstOrNull { it.label == source.label }
    val gh = rowOf(DataSource.GOOGLE_HEALTH)
    val hc = rowOf(DataSource.HEALTH_CONNECT)
    val zepp = rowOf(DataSource.ZEPP_BILANCIA)
    fun syncOf(row: SourceRow?): String = row?.lastUpdateText ?: "non nota"
    return listOf(
        SourceCardModel(
            label = "Fitbit Air",
            contentLine = "Battito dal vivo via BLE · passi, sonno e attività via canale diretto",
            syncLabel = "ultima sync",
            syncValue = syncOf(gh),
            connected = gh?.connected == true,
            rowLabel = DataSource.GOOGLE_HEALTH.label,
        ),
        SourceCardModel(
            label = "Health Connect",
            contentLine = "Lettura locale sul telefono · fa da riscontro e riserva",
            syncLabel = "ultima sync",
            syncValue = syncOf(hc),
            connected = hc?.connected == true,
            rowLabel = DataSource.HEALTH_CONNECT.label,
        ),
        SourceCardModel(
            label = "Bilancia Zepp",
            contentLine = "Peso e composizione a ogni pesata",
            syncLabel = "ultima pesata",
            syncValue = syncOf(zepp),
            connected = zepp?.connected == true,
            rowLabel = DataSource.ZEPP_BILANCIA.label,
        ),
        SourceCardModel(
            label = "Canale dati EVO",
            contentLine = "Il motore che riceve e decifra i dati delle fonti",
            syncLabel = "ultimo giro",
            syncValue = canaleLastUpdate ?: "non nota",
            connected = canaleConnected,
            rowLabel = "Canale dati EVO",
        ),
    )
}

/** Pulsante del mockup 73: presente solo se manca almeno un permesso. */
fun authorizeAllLabel(missing: Int): String? =
    if (missing > 0) "Autorizza tutto ciò che manca" else null
