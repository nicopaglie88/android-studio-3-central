package it.yoghi.control.core

// L7 · Sedi — logica PURA di presentazione (SPECIFICHE §10, verdetto chat 7):
// semantica a DUE FAMIGLIE, LED mai dipinto:
// (a) CON cadenza (job/guardie/editore): VERDE se interruttore attivo ed
//     evidenza entro 2 cadenze; AMBRA se in ritardo entro 3 cadenze (attesa
//     regolare/ritardo); ROSSO solo per FATTI — interruttore spento, oppure
//     evidenza oltre 3 cadenze (>2 cadenze mancate), oppure esito di anomalia
//     dichiarato dalla fonte; GRIGIO se l'evidenza manca o la cadenza non è
//     dichiarata (nessuna aspettativa = nessun colore).
// (b) SENZA cadenza (chat): SEMPRE GRIGIO — «attività non leggibile» è un
//     fatto onesto, mai verde (nessuna aspettativa) e mai rosso (il silenzio
//     senza incarichi non è un guasto).
// Editore fermo: se il più recente updated_at ha più di 5 minuti, TUTTE le
// righe diventano GRIGIO «canale stato fermo» (prova di accettazione §10).

object SediLogic {

    const val EDITORE_FERMO_MS: Long = 5 * 60_000L

    data class RigaSede(
        val sede: String,
        val kind: String,
        val fascia: Fascia,
        val lastEvidenceAtEpochMs: Long?,
        val fonte: String,
        val esito: String,
        val canaleFermo: Boolean,
        /** L-S3-RESA: segnale S9 del canale (es. timestamp_futuro_rifiutato). */
        val segnale: String? = null,
        /** L-S3-RESA: giudizio di doppia cadenza del canale, reso non ricalcolato. */
        val oltreDoppiaCadenza: Boolean? = null,
    )

    /** Cadenza dichiarata ("60s" / "8m" / "1h") in ms; formato ignoto = null. */
    fun cadenzaMs(cadence: String?): Long? {
        val t = cadence?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        val numero = t.dropLast(1).toLongOrNull() ?: return null
        if (numero <= 0) return null
        return when (t.last()) {
            's' -> numero * 1_000L
            'm' -> numero * 60_000L
            'h' -> numero * 3_600_000L
            else -> null
        }
    }

    /** Il canale è fermo se NESSUNA riga è stata aggiornata entro 5 minuti. */
    fun canaleFermo(sedi: List<SedeStato>, nowEpochMs: Long): Boolean {
        if (sedi.isEmpty()) return false
        val ultimo = sedi.mapNotNull { it.updatedAtEpochMs }.maxOrNull() ?: return true
        return nowEpochMs - ultimo > EDITORE_FERMO_MS
    }

    fun fascia(sede: SedeStato, nowEpochMs: Long, canaleFermo: Boolean): Fascia {
        if (canaleFermo) return Fascia.GRIGIO
        // Famiglia (b): le chat non hanno cadenza — mai un colore.
        if (sede.kind == "chat") return Fascia.GRIGIO
        // Fatto: interruttore spento senza dichiarazione = rosso (SPECIFICHE §10).
        if (sede.enabled == false) return Fascia.ROSSO
        // Fatto: anomalia dichiarata dalla fonte stessa.
        val esito = sede.lastOutcome.lowercase()
        if (esito.contains("anomal") || esito.contains("errore") || esito.contains("failed")) {
            return Fascia.ROSSO
        }
        // L-S3-RESA: oltre_doppia_cadenza è il giudizio del CANALE sulla
        // freschezza (campi vivi, deploy ae28469d): l'app lo RENDE rosso,
        // mai lo ricalcola dalle età — una sola fonte del giudizio (S2/S3).
        if (sede.oltreDoppiaCadenza == true) return Fascia.ROSSO
        val cad = (sede.cadenceSeconds?.times(1_000L)) ?: cadenzaMs(sede.cadence)
            ?: return Fascia.GRIGIO // nessuna aspettativa dichiarata
        val evidenza = sede.lastEvidenceAtEpochMs ?: return Fascia.GRIGIO
        val eta = nowEpochMs - evidenza
        return when {
            eta <= 2 * cad -> Fascia.VERDE
            eta <= 3 * cad -> Fascia.AMBRA
            else -> Fascia.ROSSO // >2 cadenze mancate
        }
    }

    fun righe(sedi: List<SedeStato>, nowEpochMs: Long): List<RigaSede> {
        val fermo = canaleFermo(sedi, nowEpochMs)
        return sedi.map { s ->
            RigaSede(
                sede = s.sede,
                kind = s.kind,
                fascia = fascia(s, nowEpochMs, fermo),
                lastEvidenceAtEpochMs = s.lastEvidenceAtEpochMs,
                fonte = s.lastEvidenceSource,
                esito = s.lastOutcome,
                canaleFermo = fermo,
                segnale = s.segnale,
                oltreDoppiaCadenza = s.oltreDoppiaCadenza,
            )
        }
    }

    /** LED del quadrone Sedi in home: peggiore stato delle sole sedi con cadenza. */
    fun fasciaHome(righe: List<RigaSede>): Fascia = when {
        righe.any { it.fascia == Fascia.ROSSO } -> Fascia.ROSSO
        righe.any { it.fascia == Fascia.AMBRA } -> Fascia.AMBRA
        righe.any { it.fascia == Fascia.VERDE } -> Fascia.VERDE
        else -> Fascia.GRIGIO
    }

    fun testoSintesi(righe: List<RigaSede>): String {
        if (righe.isEmpty()) return "Stato non ancora letto"
        if (righe.first().canaleFermo) return "Canale stato fermo"
        val conCadenza = righe.count { it.kind != "chat" }
        val rossi = righe.count { it.fascia == Fascia.ROSSO }
        return when {
            // L-MICRO (1) (giudizio chat 4 su YOGHI-6, 17:06): singolare/plurale.
            rossi == 1 -> "1 sede in rosso su $conCadenza con cadenza"
            rossi > 0 -> "$rossi sedi in rosso su $conCadenza con cadenza"
            else -> "${righe.size} sedi lette dal canale"
        }
    }

    /**
     * L-MICRO (2): sintesi BREVE del bottone-gruppo Sedi — conteggio +
     * conteggio per fascia peggiore, SENZA il nome della sede peggiore
     * (il nome lungo su una riga veniva ellissato tagliando l'informazione;
     * alternativa ammessa dal giudizio chat 4 alla riga su due righe del
     * mockup 58: sintesi più corta senza il nome, altezza 66 dp invariata).
     */
    fun testoSintesiGruppo(righeGruppo: List<RigaSede>): String {
        // L-INFO-FIX (foto campo 18:51): il suffisso «· tocca per l'elenco»
        // veniva ellissato («tocca per l'elen…») — rimosso: il bottone ha
        // già la freccia «›» che dichiara il tap; la sintesi resta corta.
        if (righeGruppo.isEmpty()) return "0 sedi"
        val rossi = righeGruppo.count { it.fascia == Fascia.ROSSO }
        val ambra = righeGruppo.count { it.fascia == Fascia.AMBRA }
        val dettaglio = when {
            rossi == 1 -> " · 1 in rosso"
            rossi > 0 -> " · $rossi in rosso"
            ambra == 1 -> " · 1 in ambra"
            ambra > 0 -> " · $ambra in ambra"
            else -> ""
        }
        val sedi = if (righeGruppo.size == 1) "1 sede" else "${righeGruppo.size} sedi"
        return "$sedi$dettaglio"
    }
}
