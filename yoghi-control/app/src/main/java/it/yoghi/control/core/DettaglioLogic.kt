package it.yoghi.control.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// L-TAP-DETTAGLIO (difetto di Nicola sulla 0.21, 2027-01-01): i tap sulle
// singole voci non aprivano i dettagli — le righe elenco Sedi erano
// Quadrone con onClick vuoto e Presidi/Linee/Aggiornamenti non avevano
// azione. Logica PURA: per ogni tipo di voce costruisce la scheda di
// dettaglio (etichetta/valore) con TUTTI i campi che la fonte espone,
// anche quelli non mostrati in riga. Campi assenti = righe assenti.
object DettaglioLogic {

    data class Dettaglio(val titolo: String, val righe: List<DevLogic.RigaDev>)

    private fun ora(epochMs: Long?): String =
        epochMs?.let { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ITALY).format(Date(it)) } ?: "mai"

    private fun righe(vararg voci: Pair<String, String?>): List<DevLogic.RigaDev> =
        voci.mapNotNull { (e, v) ->
            // Nota di campo (finestra 0.22): il canale puo serializzare
            // un'assenza come stringa letterale «null» — un'assenza non si
            // rende mai come valore tecnico.
            v?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.let { DevLogic.RigaDev(e, it) }
        }

    fun perSede(s: SedeStato): Dettaglio = Dettaglio(
        titolo = s.sede,
        righe = righe(
            "Tipo" to when (s.kind) {
                "chat" -> "chat di lavoro"
                "guardia" -> "guardia / automatismo"
                else -> s.kind
            },
            "Ultima evidenza" to ora(s.lastEvidenceAtEpochMs),
            "Esito" to s.lastOutcome,
            "Fonte dell'evidenza" to s.lastEvidenceSource,
            "Cadenza dichiarata" to (s.cadenceSeconds?.let { "$it s" } ?: s.cadence),
            "Oltre doppia cadenza" to s.oltreDoppiaCadenza?.let { if (it) "sì — giudizio del canale" else "no" },
            "Segnale del canale" to s.segnale?.let {
                if (it == "timestamp_futuro_rifiutato") "evidenza rifiutata: orario futuro" else it
            },
            "Interruttore" to s.enabled?.let { if (it) "acceso" else "spento" },
            "Aggiornato" to ora(s.updatedAtEpochMs),
        ),
    )

    fun perAi(a: AiEsterna): Dettaglio = Dettaglio(
        titolo = a.nome,
        righe = righe(
            "Stato" to (a.stato ?: a.attivo?.let { if (it) "libero" else "caduto" } ?: "non pubblicato"),
            "Classe" to if (a.classe == "pesante") "motore pesante" else "motore ordinario",
            "Modello" to a.modello,
            "Ultimo controllo" to ora(a.ultimoControlloAtEpochMs),
            "Esito ultimo controllo" to a.ultimoEsitoSonda,
            "Richieste svolte (24 h)" to a.richieste24hOk.toString(),
            "Richieste fallite (24 h)" to a.richieste24hFail.toString(),
            "Ultima richiesta" to ora(a.ultimoRunAtEpochMs),
            "Esito ultima richiesta" to a.ultimoRunEsito,
            "Cadenza sonda" to a.cadenzaSondaS?.let { "$it s" },
        ),
    )

    fun perPresidio(p: Presidio): Dettaglio = Dettaglio(
        titolo = p.titolo,
        righe = righe(
            "Stato" to p.dettaglio,
            "Fascia" to when (p.fascia) {
                Fascia.VERDE -> "verde"
                Fascia.AMBRA -> "ambra"
                Fascia.ROSSO -> "rosso"
                Fascia.GRIGIO -> "grigio"
            },
            "Scadenza" to p.scadenzaAtEpochMs?.let { ora(it) },
            "Proprietario" to p.proprietario,
            "Meccanismo" to when (p.meccanismo) {
                "scadenza_fissa" -> "scadenza fissa"
                "rinnovo_scorrevole" -> "rinnovo scorrevole"
                "senza_scadenza" -> "senza scadenza"
                else -> p.meccanismo
            },
            "Dettaglio meccanismo" to p.dettaglioMeccanismo,
            "Prossimo fatto atteso" to p.prossimoFattoAtteso,
            "Scadenza del fatto atteso" to p.scadenzaFattoAtEpochMs?.let { ora(it) },
            "Prossima verifica" to p.prossimaVerifica,
            "Fonte non raggiungibile" to if (p.fonteNonRaggiungibile) "sì" else null,
        ),
    )

    fun perLinea(l: Linea): Dettaglio = Dettaglio(
        titolo = l.nome,
        righe = righe(
            "Proprietario" to l.proprietario,
            "Ultimo fatto" to l.ultimoFatto,
            "Quando" to ora(l.ultimoFattoAtEpochMs),
            "Fonte" to l.ultimoFattoFonte,
            "Prossimo atteso" to l.prossimoAtteso,
            "Scadenza atteso" to l.prossimoAttesoAtEpochMs?.let { ora(it) },
            "Stato dichiarato" to l.statoDichiarato,
            "Ultimo verdetto" to l.ultimoVerdetto,
            "Verdetto del" to l.ultimoVerdettoAtEpochMs?.let { ora(it) },
        ),
    )

    fun perApp(r: AggiornamentiLogic.RigaAggiornamento): Dettaglio = Dettaglio(
        titolo = r.displayName,
        righe = righe(
            "Versioni" to r.testoVersioni,
            "Stato" to when (r.stato) {
                CoreLogic.StatoAggiornamento.DISPONIBILE -> "aggiornamento disponibile"
                CoreLogic.StatoAggiornamento.AGGIORNATO -> "aggiornata"
                CoreLogic.StatoAggiornamento.NON_INSTALLATA -> "non installata"
                CoreLogic.StatoAggiornamento.PIU_RECENTE_DEL_CANALE -> "più recente del canale"
                null -> "non ancora letto"
            },
            "Pacchetto" to r.packageName,
            "Versione attesa (codice)" to r.versionCodeAtteso?.toString(),
            "Firma attesa (sha256)" to r.sha256Offerta,
            // Rimozione dichiarata (richiesta di Nicola 2027-01-02):
            // la riga con l'indirizzo scritto dell'offerta non si
            // mostra piu; il comportamento della riga resta invariato.
        ),
    )
}
