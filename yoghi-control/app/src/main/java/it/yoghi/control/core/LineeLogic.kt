package it.yoghi.control.core

// L-LINEE (S12) · Logica PURA della schermata Linee: lo stato di ogni
// linea si DERIVA qui dalle evidenze grezze (disegno chat 7: l'editore
// pubblica evidenze, i colori li calcola l'app). Regole dichiarate:
// - stato dichiarato dalla linea (pausa, blocco): si rende com'e, AMBRA,
//   MAI «scaduta» — una pausa dichiarata non e un ritardo;
// - prossimo atteso scaduto senza un fatto piu recente: SCADUTA, ROSSO;
// - fatto entro 24 h: IN CORSO, VERDE;
// - atteso futuro: IN ATTESA, AMBRA; senza atteso ne fatti recenti:
//   IN ATTESA, GRIGIO.
object LineeLogic {

    enum class StatoLinea { IN_CORSO, IN_ATTESA, SCADUTA, DICHIARATA }

    data class RigaLinea(
        val nome: String,
        val fascia: Fascia,
        val stato: StatoLinea,
        val statoTesto: String,
        val proprietario: String?,
        val ultimoFatto: String?,
        val ultimoFattoAtEpochMs: Long?,
        val ultimoFattoFonte: String?,
        val prossimoAtteso: String?,
        val prossimoAttesoAtEpochMs: Long?,
        val ultimoVerdetto: String?,
        val ultimoVerdettoAtEpochMs: Long?,
    )

    private const val GIORNO_MS = 24L * 60 * 60 * 1000

    fun stato(l: Linea, nowMs: Long): StatoLinea {
        if (!l.statoDichiarato.isNullOrBlank()) return StatoLinea.DICHIARATA
        val atteso = l.prossimoAttesoAtEpochMs
        if (atteso != null && atteso < nowMs &&
            (l.ultimoFattoAtEpochMs == null || l.ultimoFattoAtEpochMs < atteso)
        ) return StatoLinea.SCADUTA
        if (l.ultimoFattoAtEpochMs != null && nowMs - l.ultimoFattoAtEpochMs <= GIORNO_MS) {
            return StatoLinea.IN_CORSO
        }
        return StatoLinea.IN_ATTESA
    }

    fun righe(linee: List<Linea>, nowMs: Long): List<RigaLinea> = linee.map { l ->
        val st = stato(l, nowMs)
        RigaLinea(
            nome = l.nome,
            fascia = when (st) {
                StatoLinea.IN_CORSO -> Fascia.VERDE
                StatoLinea.IN_ATTESA ->
                    if (l.prossimoAttesoAtEpochMs != null) Fascia.AMBRA else Fascia.GRIGIO
                StatoLinea.SCADUTA -> Fascia.ROSSO
                StatoLinea.DICHIARATA -> Fascia.AMBRA
            },
            stato = st,
            statoTesto = when (st) {
                StatoLinea.IN_CORSO -> "in corso"
                StatoLinea.IN_ATTESA -> "in attesa"
                StatoLinea.SCADUTA -> "scaduta"
                StatoLinea.DICHIARATA -> l.statoDichiarato ?: "dichiarata"
            },
            proprietario = l.proprietario,
            ultimoFatto = l.ultimoFatto,
            ultimoFattoAtEpochMs = l.ultimoFattoAtEpochMs,
            ultimoFattoFonte = l.ultimoFattoFonte,
            prossimoAtteso = l.prossimoAtteso,
            prossimoAttesoAtEpochMs = l.prossimoAttesoAtEpochMs,
            ultimoVerdetto = l.ultimoVerdetto,
            ultimoVerdettoAtEpochMs = l.ultimoVerdettoAtEpochMs,
        )
    }

    fun fasciaHome(righe: List<RigaLinea>): Fascia = when {
        righe.any { it.fascia == Fascia.ROSSO } -> Fascia.ROSSO
        righe.any { it.fascia == Fascia.AMBRA } -> Fascia.AMBRA
        righe.any { it.fascia == Fascia.VERDE } -> Fascia.VERDE
        else -> Fascia.GRIGIO
    }

    fun testoSintesi(righe: List<RigaLinea>): String {
        if (righe.isEmpty()) return "Nessuna linea pubblicata dal canale"
        val inCorso = righe.count { it.stato == StatoLinea.IN_CORSO }
        val scadute = righe.count { it.stato == StatoLinea.SCADUTA }
        val dichiarate = righe.count { it.stato == StatoLinea.DICHIARATA }
        val parti = mutableListOf("${righe.size} linee", "$inCorso in corso")
        if (scadute > 0) parti += "$scadute scadute"
        if (dichiarate > 0) parti += "$dichiarate ferme per dichiarazione"
        return parti.joinToString(" · ")
    }
}
