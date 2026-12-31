package it.yoghi.control.core

// L4 · Presidi — logica PURA di presentazione (niente Android, niente rete):
// trasforma le voci di GET /presidi (già parsate da PresidiParser) nelle righe,
// nella sintesi in parole e nel badge fissati da R1 (chat 4) e SPECIFICHE §3/§8.
// Presentazione R1: sintesi in parole in testa; pallino MAI da solo
// (nome+dettaglio+scadenza in parole); righe NON toccabili; grigio = non
// leggibile, distinto da rosso. Onestà: con voci non leggibili la sintesi NON
// dichiara «tutto in regola»; senza voci non dichiara nulla.

object PresidiLogic {

    /** Riga pronta per la UI: la UI disegna, non decide. */
    data class RigaPresidio(
        val chiave: String,
        val titolo: String,
        val dettaglio: String,
        val fascia: Fascia,
        /** Scadenza in parole («scade tra 3 giorni» / «scaduta da 1 giorno»); null se la voce non ha scadenza. */
        val testoScadenza: String?,
        /** Scadenza BREVE per la colonna destra (disegni 62/68: «domani», «tra 27 giorni»); null se la voce non ha scadenza. */
        val testoScadenzaBreve: String? = null,
        // L-ATTESO-REALE: atteso contro reale, dalla riga di registro.
        val proprietario: String? = null,
        val meccanismo: String? = null,
        val prossimoFattoAtteso: String? = null,
        /** Scadenza del fatto atteso in parole; null se il canale non la espone. */
        val testoScadenzaFatto: String? = null,
        val prossimaVerifica: String? = null,
        val dettaglioMeccanismo: String? = null,
        /** L-S3-RESA (a): istante dell'ultimo controllo riuscito della riga,
         *  dai suoi campi (lettoAt - eta_fonte); null = la riga non lo dichiara. */
        val ultimoControlloEpochMs: Long? = null,
    )

    /** Sintesi in parole in testa alla sezione (R1). */
    sealed interface Sintesi {
        data object InRegola : Sintesi
        /** Almeno un rosso o un ambra: i conteggi vanno detti, non nascosti. */
        data class Attenzione(val rossi: Int, val ambra: Int) : Sintesi
        /** Tutte le voci lette sono in regola ma alcune non sono leggibili. */
        data class Parziale(val nonLeggibili: Int) : Sintesi
        /** Nessuna voce, o tutte non leggibili: mai «in regola» a vuoto. */
        data object NonVerificabile : Sintesi
    }

    fun righe(presidi: List<Presidio>, nowEpochMs: Long): List<RigaPresidio> =
        presidi.map { p ->
            RigaPresidio(
                chiave = p.chiave,
                titolo = p.titolo,
                dettaglio = p.dettaglio,
                fascia = p.fascia,
                testoScadenza = p.scadenzaAtEpochMs?.let { testoScadenza(it, nowEpochMs) },
                testoScadenzaBreve = p.scadenzaAtEpochMs?.let { testoScadenzaBreve(it, nowEpochMs) },
                proprietario = p.proprietario,
                meccanismo = p.meccanismo,
                prossimoFattoAtteso = p.prossimoFattoAtteso,
                testoScadenzaFatto = p.scadenzaFattoAtEpochMs?.let { testoScadenza(it, nowEpochMs) },
                prossimaVerifica = p.prossimaVerifica,
                dettaglioMeccanismo = p.dettaglioMeccanismo,
                ultimoControlloEpochMs = p.etaFonteSecondi?.let { p.lettoAtEpochMs - it * 1_000L },
            )
        }

    /** L-FIX5.3: array registro assente dal canale -> NonVerificabile, mai InRegola. */
    fun sintesi(
        righe: List<RigaPresidio>,
        registroPresente: Boolean,
        sintesiFasce: SintesiFasce? = null,
    ): Sintesi {
        if (!registroPresente) return Sintesi.NonVerificabile
        if (sintesiFasce != null) return sintesiDaCanale(righe, sintesiFasce)
        return sintesi(righe)
    }

    /**
     * L-FASCE · Sintesi dai conteggi UFFICIALI del canale (`sintesi_fasce`,
     * fasce finali del payload): l'app non ricalcola mai le fasce dalle
     * date — tipi e meccanismi diversi (controllo vs scadenza, rinnovo
     * scorrevole) renderebbero il ricalcolo divergente (precedente:
     * oauth_b_giorno8 verde nel payload, ambra nel ricalcolo).
     * I conteggi del canale coprono le righe di registro; la riga viva
     * Guardia Remote è costruita dall'app e il suo contributo si somma
     * dalla sua fascia, calcolata sulle soglie di specifica.
     */
    private fun sintesiDaCanale(righe: List<RigaPresidio>, sf: SintesiFasce): Sintesi {
        if (righe.isEmpty()) return Sintesi.NonVerificabile
        val guardia = righe.firstOrNull { it.chiave == "remote_guardia" }
        val rossi = sf.rossi + if (guardia?.fascia == Fascia.ROSSO) 1 else 0
        val ambra = sf.ambra + if (guardia?.fascia == Fascia.AMBRA) 1 else 0
        return when {
            rossi > 0 || ambra > 0 -> Sintesi.Attenzione(rossi, ambra)
            guardia?.fascia == Fascia.GRIGIO -> Sintesi.Parziale(1)
            else -> Sintesi.InRegola
        }
    }

    fun sintesi(righe: List<RigaPresidio>): Sintesi {
        if (righe.isEmpty()) return Sintesi.NonVerificabile
        val rossi = righe.count { it.fascia == Fascia.ROSSO }
        val ambra = righe.count { it.fascia == Fascia.AMBRA }
        val grigi = righe.count { it.fascia == Fascia.GRIGIO }
        return when {
            rossi > 0 || ambra > 0 -> Sintesi.Attenzione(rossi, ambra)
            grigi == righe.size -> Sintesi.NonVerificabile
            grigi > 0 -> Sintesi.Parziale(grigi)
            else -> Sintesi.InRegola
        }
    }

    fun testoSintesi(s: Sintesi): String = when (s) {
        Sintesi.InRegola -> "Tutto in regola"
        is Sintesi.Attenzione -> buildString {
            append("Da controllare: ")
            val parti = mutableListOf<String>()
            if (s.rossi > 0) parti += "${s.rossi} in rosso"
            if (s.ambra > 0) parti += "${s.ambra} in ambra"
            append(parti.joinToString(", "))
        }
        is Sintesi.Parziale -> "In regola, ma ${s.nonLeggibili} non leggibili"
        Sintesi.NonVerificabile -> "Stato non verificabile"
    }

    /**
     * Badge numerico su Presidi (home e barra): solo rossi e ambra IN SCADENZA
     * (SPECIFICHE §0/§8: «Badge su Presidi solo per rossi/ambra in scadenza»).
     * Un rosso di stato vivo senza scadenza non gonfia il badge: resta visibile
     * nella sintesi e nel LED, non nel conteggio scadenze.
     */
    fun conteggioBadge(righe: List<RigaPresidio>): Int =
        righe.count { it.testoScadenza != null && (it.fascia == Fascia.ROSSO || it.fascia == Fascia.AMBRA) }

    /** LED del quadrone Presidi in home: il peggiore stato leggibile; tutto grigio/vuoto = GRIGIO. */
    fun fasciaHome(righe: List<RigaPresidio>): Fascia = when {
        righe.any { it.fascia == Fascia.ROSSO } -> Fascia.ROSSO
        righe.any { it.fascia == Fascia.AMBRA } -> Fascia.AMBRA
        righe.isNotEmpty() && righe.all { it.fascia == Fascia.GRIGIO } -> Fascia.GRIGIO
        righe.isEmpty() -> Fascia.GRIGIO
        else -> Fascia.VERDE
    }

    /**
     * Scadenza BREVE per la colonna destra delle righe Presidi (giudizio
     * aspetto chat 4 su YOGHI-7, 19:33 — disegni 62/68): la scadenza si
     * legge a colpo d'occhio a destra («domani», «tra 27 giorni»), mentre
     * la descrizione resta intera a sinistra. Il conto è per GIORNI DI
     * CALENDARIO (fuso del dispositivo): domani = il giorno dopo oggi,
     * qualunque sia l'ora; ieri = il giorno prima.
     */
    /** Giorni di CALENDARIO tra due istanti (fuso del dispositivo). */
    fun giorniCalendario(daEpochMs: Long, aEpochMs: Long): Long {
        fun inizioGiorno(epochMs: Long): Long {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
            c.set(java.util.Calendar.HOUR_OF_DAY, 0)
            c.set(java.util.Calendar.MINUTE, 0)
            c.set(java.util.Calendar.SECOND, 0)
            c.set(java.util.Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }
        // I giorni di calendario non sono sempre 24 h (ora legale): si
        // arrotonda al giorno intero più vicino invece di troncare.
        return Math.round(
            (inizioGiorno(aEpochMs) - inizioGiorno(daEpochMs)).toDouble() / CoreLogic.GIORNO_MS
        )
    }

    fun testoScadenzaBreve(scadenzaAtEpochMs: Long, nowEpochMs: Long): String {
        val giorni = giorniCalendario(nowEpochMs, scadenzaAtEpochMs)
        return when {
            giorni == 0L -> "oggi"
            giorni == 1L -> "domani"
            giorni > 1L -> "tra $giorni giorni"
            giorni == -1L -> "ieri"
            else -> "da ${-giorni} giorni"
        }
    }

    /**
     * Scadenza in parole, mai una data grezza da sola (R1).
     * L-ATTESO-CHIP: il conteggio in giorni usa lo STESSO contatore di
     * calendario della forma breve (giorniCalendario): chip e riga
     * «Atteso» sulla stessa riga non possono più dire 6 e 5 giorni per
     * scadenze vicine (finestra 0.12, punto 3: divisione grezza in ms
     * contro giorni di calendario arrotondati). Sotto il giorno resta la
     * granularità in ore.
     */
    fun testoScadenza(scadenzaAtEpochMs: Long, nowEpochMs: Long): String {
        val deltaMs = scadenzaAtEpochMs - nowEpochMs
        val giorni = giorniCalendario(nowEpochMs, scadenzaAtEpochMs)
        val ore = deltaMs / 3_600_000L
        return when {
            deltaMs < 0 -> {
                val g = -giorni
                if (g >= 1) "scaduta da $g ${if (g == 1L) "giorno" else "giorni"}"
                else "scaduta da ${-ore} ${if (-ore == 1L) "ora" else "ore"}"
            }
            giorni >= 1 -> "scade tra $giorni ${if (giorni == 1L) "giorno" else "giorni"}"
            ore >= 1 -> "scade tra $ore ${if (ore == 1L) "ora" else "ore"}"
            else -> "scade tra meno di un'ora"
        }
    }
}
