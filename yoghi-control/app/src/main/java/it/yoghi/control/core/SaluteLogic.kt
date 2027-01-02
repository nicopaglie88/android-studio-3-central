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
        Cella(compatta(c?.tokenInterniGiorno), "usati da Yoghi", Fascia.GRIGIO),
        Cella(compatta(c?.esterniToken), "usati all'esterno", Fascia.GRIGIO),
        Cella(compatta(c?.risparmiatiGiorno), "risparmiati", Fascia.VERDE),
        Cella(compatta(totale(c)), "totale", Fascia.GRIGIO),
    )

    fun celleLavoro(c: ContatoriSalute?, numeroProblemi: Int): List<Cella> = listOf(
        Cella(c?.spostatiEsterno24h?.toString() ?: "—", "incarichi spostati all'esterno", Fascia.GRIGIO),
        Cella(c?.svolti24h?.toString() ?: "—", "incarichi svolti · 24 h", Fascia.GRIGIO),
        Cella(numeroProblemi.toString(), "problemi aperti",
            if (numeroProblemi > 0) Fascia.AMBRA else Fascia.GRIGIO),
    )
}
