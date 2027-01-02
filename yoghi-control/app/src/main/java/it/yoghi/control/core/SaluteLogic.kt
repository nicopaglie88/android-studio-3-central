package it.yoghi.control.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

// L-SALUTE · Logica PURA della schermata «Salute del sistema»
// (riga toccata per riavvio CI: il run sul commit sigillato era fallito
// alla risoluzione del plugin compose, infrastruttura, e il commit vuoto
// non riavvia i workflow filtrati per percorso.)
// (mockup 83 approvato da Nicola il 2027-01-02: schermata SINGOLA,
// niente scorrimento). La sintesi segue la regola del LED peggiore;
// i problemi aperti sono un elenco DERIVATO dalle fonti che gia
// scorrono (linee scadute, presidi in fascia ambra/rossa, motori
// caduti) — nessuna fonte nuova, nessun numero inventato (S2).

object SaluteLogic {

    data class Sintesi(
        val fascia: Fascia,
        val titolo: String,
        val dettaglio: String,
        val parola: String,
    )

    data class Cella(val valore: String, val etichetta: String, val fascia: Fascia)

    /** Formato compatto del mockup: 1.415.456.850 -> «1.415 M»,
     *  8.400.000 -> «8,4 M», 494.725 -> «495 mila», null -> «—». */
    fun compatta(v: Long?): String {
        if (v == null) return "—"
        val it = DecimalFormatSymbols(Locale.ITALIAN)
        return when {
            v >= 1_000_000L -> {
                val milioni = v / 1_000_000.0
                if (milioni >= 100.0) DecimalFormat("#,##0", it).format(v / 1_000_000L) + " M"
                else {
                    val f = DecimalFormat("#,##0.0", it).format(milioni)
                    (if (f.endsWith(",0")) f.dropLast(2) else f) + " M"
                }
            }
            v >= 1_000L -> DecimalFormat("#,##0", it).format((v + 500) / 1_000) + " mila"
            else -> v.toString()
        }
    }

    /** Totale = interni (giornata chiusa) + esterni (24 h riportati);
     *  null se manca uno dei due addendi. */
    fun totale(c: ContatoriSalute?): Long? {
        val i = c?.tokenInterniGiorno ?: return null
        val e = c.esterniToken ?: return null
        return i + e
    }

    /** Voci di problema derivate dalle fonti esistenti. */
    fun problemi(
        righeLinee: List<LineeLogic.RigaLinea>,
        presidi: List<Presidio>?,
        motori: List<AiEsterna>?,
    ): List<String> {
        val out = mutableListOf<String>()
        righeLinee.filter { it.stato == LineeLogic.StatoLinea.SCADUTA }
            .forEach { out += "Linea «${it.nome}» scaduta" }
        presidi?.filter { it.fascia == Fascia.ROSSO || it.fascia == Fascia.AMBRA }
            ?.forEach { out += it.titolo }
        motori?.filter { (it.stato ?: "").lowercase() == "caduto" }
            ?.forEach { out += "Motore ${it.nome} caduto" }
        return out
    }

    fun sintesi(
        righeLinee: List<LineeLogic.RigaLinea>?,
        presidi: List<Presidio>?,
        motori: List<AiEsterna>?,
        approvazioniInAttesa: Int?,
    ): Sintesi {
        if (righeLinee == null && motori == null) {
            return Sintesi(Fascia.GRIGIO, "Stato da verificare",
                "Lettura non riuscita", "—")
        }
        val voci = problemi(righeLinee ?: emptyList(), presidi, motori)
        val rossi = (righeLinee?.count { it.fascia == Fascia.ROSSO } ?: 0) +
            (presidi?.count { it.fascia == Fascia.ROSSO } ?: 0) +
            (motori?.count { (it.stato ?: "").lowercase() == "caduto" } ?: 0)
        val attese = approvazioniInAttesa ?: 0
        val codaAttesa = when {
            attese == 1 -> "1 cosa aspetta te, qui sotto"
            attese > 1 -> "$attese cose aspettano te, qui sotto"
            else -> null
        }
        return when {
            rossi > 0 -> Sintesi(Fascia.ROSSO, "C'è un problema",
                listOfNotNull(
                    if (voci.size == 1) "1 problema aperto" else "${voci.size} problemi aperti",
                    codaAttesa).joinToString(" · "), "PROBLEMA")
            voci.isNotEmpty() -> Sintesi(Fascia.AMBRA, "Sistema da guardare",
                listOfNotNull(
                    if (voci.size == 1) "1 problema aperto" else "${voci.size} problemi aperti",
                    codaAttesa).joinToString(" · "), "GUARDA")
            else -> Sintesi(Fascia.VERDE, "Sistema sano",
                codaAttesa ?: "Nessun blocco", "OK")
        }
    }

    fun celleToken(c: ContatoriSalute?): List<Cella> = listOf(
        Cella(compatta(c?.tokenInterniGiorno), "da Yoghi", Fascia.GRIGIO),
        Cella(compatta(c?.esterniToken), "all'esterno", Fascia.GRIGIO),
        Cella(compatta(c?.risparmiatiGiorno), "risparmiati", Fascia.VERDE),
        Cella(compatta(totale(c)), "totale", Fascia.GRIGIO),
    )

    // Righe piatte del mockup 84/85 (layout essenziale approvato):
    // etichetta a sinistra, valore a destra; verde solo per i risparmiati.
    data class RigaKV(val etichetta: String, val valore: String, val verde: Boolean = false,
                      val ambra: Boolean = false, val piccola: Boolean = false)

    /** Numero intero esatto, separatore migliaia italiano. */
    fun esatto(v: Long?): String {
        if (v == null) return "—"
        return DecimalFormat("#,##0", DecimalFormatSymbols(Locale.ITALIAN)).format(v)
    }

    /**
     * Valore token in riga (parola di Nicola 2027-01-02 10:47: «il
     * numero corretto se ci sta»): esatto finche la forma intera sta
     * in riga (<= 13 caratteri, la scala attuale dei miliardi);
     * oltre, forma compatta e l'esatto resta nella vista sviluppatore.
     */
    fun valoreToken(v: Long?): String {
        if (v == null) return "—"
        val e = esatto(v)
        return if (e.length <= 13) e else compatta(v)
    }

    /** Finestre della schermata (mockup 86, chat 4): ordine in fila
     *  ORARIO - 24 ORE - NOTTURNO, base al centro. */
    enum class Finestra { ORA, GIORNO, NOTTE }

    fun totaleOra(c: ContatoriSalute?): Long? {
        val i = c?.interniOra ?: return null
        val e = c.esterniOraToken ?: return null
        return i + e
    }

    /** Orario della finestra ora dalla stringa della fonte
     *  («2027-01-02 12:00-13:00 Europe/Rome» -> «12:00-13:00» con
     *  trattino lungo); null se la forma non e quella attesa. */
    fun oreFinestraOra(c: ContatoriSalute?): String? {
        val f = c?.oraFinestra ?: return null
        val parti = f.split(" ")
        if (parti.size < 2) return null
        val seg = parti[1].split("-")
        if (seg.size != 2) return null
        return seg[0] + "\u2013" + seg[1]
    }

    fun righeToken(c: ContatoriSalute?, motori: List<AiEsterna>?, finestra: Finestra,
                   attesePresenti: Boolean = false): List<RigaKV> {
        val base = when (finestra) {
            Finestra.GIORNO -> listOf(
                RigaKV("Usati da Yoghi", valoreToken(c?.tokenInterniGiorno)),
                RigaKV("Usati all'esterno", valoreToken(c?.esterniToken)),
                RigaKV("Risparmiati", valoreToken(c?.risparmiatiGiorno), verde = true),
                RigaKV("Totale", valoreToken(totale(c))),
            )
            Finestra.NOTTE -> listOf(
                RigaKV("Usati da Yoghi", valoreToken(c?.interniNotte)),
                RigaKV("Usati all'esterno", valoreToken(c?.esterniNotteToken)),
                RigaKV("Risparmiati", valoreToken(c?.risparmiatiNotte), verde = true),
                RigaKV("Totale", valoreToken(totaleNotte(c))),
            )
            Finestra.ORA -> listOf(
                RigaKV("Usati da Yoghi", valoreToken(c?.interniOra)),
                RigaKV("Usati all'esterno", valoreToken(c?.esterniOraToken)),
                RigaKV("Risparmiati", valoreToken(c?.risparmiatiOra), verde = true),
                RigaKV("Totale", valoreToken(totaleOra(c))),
            )
        }
        // Righe «di cui» (richiesta di Nicola 2027-01-02 10:47): solo
        // se la fonte le pubblica; assenti = omesse, mai inventate.
        // Resa B (decisione principale 2027-01-02): il «di cui a
        // pagamento» mostra i PUNTI QUOTA veri della settimana («25
        // punti · 25% sett.») — unita reale di cio che Nicola paga,
        // nessuna finestra mescolata e nessuna banda nella vista
        // semplice (banda e metodo in vista sviluppatore). La riga
        // punti vive solo nella finestra 24 h; se un domani la fonte
        // pubblica il valore in contati della finestra, quello
        // prende il posto dei punti. Notte: solo i contati, se ci sono.
        val pag = c?.pagato
        val pagatiContati = when (finestra) {
            Finestra.NOTTE -> pag?.pagatiNotte
            Finestra.GIORNO -> pag?.pagatiGiorno
            Finestra.ORA -> c?.pagatiOra
        }
        val rigaPagati: RigaKV? = when {
            pagatiContati != null ->
                RigaKV("di cui a pagamento", valoreToken(pagatiContati), piccola = true)
            finestra == Finestra.GIORNO && pag != null && (pag.puntiSettimana != null || pag.quotaPct != null) ->
                RigaKV(
                    "di cui a pagamento",
                    listOfNotNull(
                        pag.puntiSettimana?.let { "$it punti" },
                        pag.quotaPct?.let { "$it% sett." },
                    ).joinToString(" · "),
                    piccola = true,
                )
            else -> null
        }
        // «Di cui» per motore (richiesta di Nicola 2027-01-02 13:59;
        // forma della chat 4): i motori maggiori nominati + «di cui
        // altri motori» con la somma di tutti gli altri, cosi le
        // righe sommano sempre al totale esterno. Solo finestra
        // 24 h (lo spaccato per motore alla fonte e sulle 24 h).
        // Condizione di spazio della chat 4: col blocco ASPETTA TE
        // presente i nominati scendono a 1, l'aggregata non sparisce
        // mai (mai tagliare, mai scorrere).
        val perMotore = if (finestra == Finestra.GIORNO) {
            val conToken = motori?.filter { it.token24h != null }
                ?.sortedByDescending { it.token24h } ?: emptyList()
            val nominati = if (attesePresenti) conToken.take(1) else conToken.take(2)
            val righe = nominati.map {
                RigaKV("di cui ${it.nome}", valoreToken(it.token24h), piccola = true)
            }.toMutableList()
            if (conToken.size > nominati.size) {
                val resto = conToken.drop(nominati.size).sumOf { it.token24h ?: 0L }
                righe += RigaKV("di cui altri motori", valoreToken(resto), piccola = true)
            }
            righe
        } else emptyList()
        val rispPagati = when (finestra) {
            Finestra.NOTTE -> pag?.risparmiatiPagatiNotte
            Finestra.GIORNO -> pag?.risparmiatiPagatiGiorno
            Finestra.ORA -> c?.risparmiatiPagatiOra
        }
        return base + listOfNotNull(
            rigaPagati,
            rispPagati?.let {
                RigaKV("di cui risparmiati a pagamento", valoreToken(it), verde = true, piccola = true)
            },
        ) + perMotore
    }

    fun totaleNotte(c: ContatoriSalute?): Long? {
        val i = c?.interniNotte ?: return null
        val e = c?.esterniNotteToken ?: return null
        return i + e
    }

    fun righeLavoro(c: ContatoriSalute?, problemi: List<String>, finestra: Finestra): List<RigaKV> {
        // Problemi aperti: snapshot attuale in OGNI finestra
        // (specifica sede 95, addendum 2027-01-02 08:47).
        val problemiRiga = RigaKV("Problemi aperti", problemi.size.toString(), ambra = problemi.isNotEmpty())
        return when (finestra) {
            Finestra.GIORNO -> listOf(
                RigaKV("Incarichi spostati all'esterno", c?.spostatiEsterno24h?.toString() ?: "—"),
                RigaKV("Incarichi svolti", c?.svolti24h?.toString() ?: "—"),
                problemiRiga,
            )
            Finestra.NOTTE -> listOf(
                RigaKV("Incarichi spostati all'esterno", c?.spostatiNotte?.toString() ?: "—"),
                RigaKV("Incarichi svolti", c?.svoltiNotte?.toString() ?: "—"),
                problemiRiga,
            )
            Finestra.ORA -> listOf(
                RigaKV("Incarichi spostati all'esterno", c?.spostatiOra?.toString() ?: "—"),
                RigaKV("Incarichi svolti", c?.svoltiOra?.toString() ?: "—"),
                problemiRiga,
            )
        }
    }

    fun celleLavoro(c: ContatoriSalute?, numeroProblemi: Int): List<Cella> = listOf(
        Cella(c?.spostatiEsterno24h?.toString() ?: "—", "spostati all'esterno", Fascia.GRIGIO),
        Cella(c?.svolti24h?.toString() ?: "—", "svolti · 24 h", Fascia.GRIGIO),
        Cella(numeroProblemi.toString(), "problemi aperti",
            if (numeroProblemi > 0) Fascia.AMBRA else Fascia.GRIGIO),
    )
}
