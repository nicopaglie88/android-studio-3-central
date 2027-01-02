package it.yoghi.control.core

// L-ESTERNO (mockup 79-82 approvati da Nicola il 2027-01-01) · Logica
// pura della struttura «Esterno»: sintesi del quadrone Home, mappa dei
// collegamenti alle sedi dei motori, resa della scheda Generatore.
//
// DELEGA PONTE (registro 2027-01-01): modulo delegato in classe N ad
// Adaption DeepSeek V4.1 Flash (run 20270101T215003-20819-9846) su SPEC
// scritta in casa (control-2.0/delega-esterno/SPEC.md). Verifica in casa
// caso per caso: sintesi (vuota, mista col caduto, saturo, deboli),
// mappa URL 10/10, vistaGeneratore nelle tre forme — tutto conforme.
// Adattamenti in casa dichiarati: il tipo reale dei motori in app e
// AiEsterna (la SPEC lo chiamava AiMotore) e la fascia resa e Fascia
// di CoreModels; GeneratoreStato sta in CoreModels con gli altri modelli.

object EsternoLogic {

    /**
     * Parola di stato della riga Motori in Salute (S2 etichette oneste,
     * rilievo di Nicola 2027-01-02: «SATURI» con 9 motori liberi su 10
     * era un'etichetta falsa). La parola dice il conteggio vero:
     * «OK» solo se tutti liberi, «CADUTI» solo se tutti caduti,
     * altrimenti «N/T liberi»; «—» se lo stato non e noto.
     */
    fun parolaMotori(motori: List<AiEsterna>): String {
        if (motori.isEmpty()) return "—"
        val totale = motori.size
        val liberi = motori.count { it.stato == "libero" }
        val caduti = motori.count { it.stato == "caduto" }
        val noti = motori.count {
            it.stato == "libero" || it.stato == "debole" ||
                it.stato == "saturo" || it.stato == "caduto"
        }
        return when {
            noti == totale && liberi == totale -> "OK"
            noti == totale && caduti == totale -> "CADUTI"
            noti == 0 -> "—"
            else -> "$liberi/$totale liberi"
        }
    }

    fun sintesiMotori(motori: List<AiEsterna>): Pair<Fascia, String> {
        if (motori.isEmpty()) return Fascia.GRIGIO to "Lettura non riuscita"
        val totale = motori.size
        val liberi = motori.count { it.stato == "libero" }
        val caduti = motori.count { it.stato == "caduto" }
        val saturi = motori.count { it.stato == "saturo" }
        val deboli = motori.count { it.stato == "debole" }
        val noti = motori.count {
            it.stato == "libero" || it.stato == "debole" ||
                it.stato == "saturo" || it.stato == "caduto"
        }
        val fascia = when {
            caduti > 0 -> Fascia.ROSSO
            saturi > 0 || deboli > 0 -> Fascia.AMBRA
            noti == totale && liberi == totale -> Fascia.VERDE
            else -> Fascia.GRIGIO
        }
        // Testo onesto (S2, nota finestra vc50): la frase nomina TUTTI
        // i gruppi presenti, non solo il primo non libero — prima con
        // 7 liberi · 1 saturo · 2 deboli rendeva «7 liberi · 1 saturo»
        // e i deboli sparivano dalla frase.
        fun gruppo(n: Int, singolare: String, plurale: String): String? =
            when {
                n <= 0 -> null
                n == 1 -> "1 $singolare"
                else -> "$n $plurale"
            }
        val altri = totale - noti
        val parti = listOfNotNull(
            "$totale motori",
            gruppo(liberi, "libero", "liberi") ?: if (liberi == 0) "0 liberi" else null,
            gruppo(caduti, "caduto", "caduti"),
            gruppo(saturi, "saturo", "saturi"),
            gruppo(deboli, "debole", "deboli"),
            gruppo(altri, "sconosciuto", "sconosciuti"),
        )
        return fascia to parti.joinToString(" · ")
    }

    /**
     * Nota della riga motore: modello + esecuzioni svolte nelle 24 h
     * (richiesta di Nicola 2027-01-02: i conteggi si vedevano in Sedi e
     * mancavano in Esterno — ripristinati qui, stessa fonte della vista
     * AI esterne). Le fallite si dichiarano solo se presenti.
     */
    fun notaMotore(m: AiEsterna): String {
        val parti = mutableListOf<String>()
        if (!m.modello.isNullOrBlank()) parti += m.modello!!
        parti += "${m.richieste24hOk} eseguite (24 h)"
        if (m.richieste24hFail > 0) parti += "${m.richieste24hFail} fallite"
        if (m.token24h != null) parti += "${SaluteLogic.valoreToken(m.token24h)} token"
        return parti.joinToString(" · ")
    }

    /** Totale token gestiti dai motori nelle 24 h (somma dei
     *  conteggi pubblicati; null se nessun motore li pubblica). */
    fun totaleTokenMotori(motori: List<AiEsterna>?): Long? {
        val valori = motori?.mapNotNull { it.token24h } ?: return null
        if (valori.isEmpty()) return null
        return valori.sum()
    }

    /** Collegamento alla sede/console del motore (mockup 80: la riga
     *  intera e il collegamento). Indirizzi verificati alla fonte il
     *  2027-01-01 (console ufficiali dei servizi). */
    fun urlMotore(chiave: String): String? = when (chiave) {
        "groq" -> "https://console.groq.com"
        "cloudflare" -> "https://dash.cloudflare.com"
        "nvidia" -> "https://build.nvidia.com"
        "gemini" -> "https://aistudio.google.com"
        "openrouter" -> "https://openrouter.ai"
        "adaption" -> "https://adaptionlabs.ai"
        "zai" -> "https://z.ai"
        "sensenova" -> "https://platform.sensenova.ai/console"
        "munito" -> "https://console.munito.ai"
        "agnes" -> "https://agnes-ai.com"
        else -> null
    }

    data class VistaGeneratore(
        val titoloStato: String,
        val fascia: Fascia,
        val righe: List<Pair<String, String>>,
        val nota: String?,
    )

    /**
     * Dettaglio BREVE del Generatore per le righe della vista semplice
     * (rilievi B1/B2 della finestra vc46: il dettaglio libero della
     * fonte e gergo tecnico lungo e sforava la schermata). Solo i
     * numeri, in parole piane; il testo tecnico intero resta nella
     * vista sviluppatore.
     */
    fun dettaglioBreveGeneratore(g: GeneratoreStato?): String {
        if (g == null) return "dati non ancora disponibili"
        if (!g.attivo && g.stato == "non_attivo") return "Pilota non ancora partita"
        if (g.pacchettiEmessi == 0) return "Nessun pacchetto ancora"
        return buildString {
            append(g.pacchettiEmessi)
            append(if (g.pacchettiEmessi == 1) " pacchetto emesso" else " pacchetti emessi")
            append(" · "); append(g.ritorniAccettati)
            append(if (g.ritorniAccettati == 1) " accettato" else " accettati")
            if (g.ritorniRespinti > 0) {
                append(" · "); append(g.ritorniRespinti)
                append(if (g.ritorniRespinti == 1) " respinto" else " respinti")
            }
        }
    }

    fun vistaGeneratore(g: GeneratoreStato?): VistaGeneratore {
        if (g == null) {
            return VistaGeneratore(
                titoloStato = "DATI NON ANCORA DISPONIBILI",
                fascia = Fascia.GRIGIO,
                righe = emptyList(),
                nota = "Lo stato del generatore non arriva ancora in app: nessun numero inventato.",
            )
        }
        if (g.stato == "non_attivo") {
            return VistaGeneratore(
                titoloStato = "NON ANCORA ATTIVO",
                fascia = Fascia.GRIGIO,
                righe = listOf(
                    "Pacchetti emessi" to "—",
                    "Ritorni accettati" to "—",
                    "Ritorni respinti" to "—",
                    "Risparmio misurato" to "—",
                ),
                nota = g.dettaglio ?: "I numeri veri arrivano con la pilota.",
            )
        }
        val attivo = g.stato == "attivo"
        return VistaGeneratore(
            titoloStato = if (attivo) "ATTIVO" else "FERMO",
            fascia = if (attivo) Fascia.VERDE else Fascia.AMBRA,
            righe = listOf(
                "Pacchetti emessi" to g.pacchettiEmessi.toString(),
                "Ritorni accettati" to g.ritorniAccettati.toString(),
                "Ritorni respinti" to g.ritorniRespinti.toString(),
                "Risparmio misurato" to (g.risparmioMisurato ?: "non ancora misurato"),
            ),
            nota = g.dettaglio,
        )
    }
}
