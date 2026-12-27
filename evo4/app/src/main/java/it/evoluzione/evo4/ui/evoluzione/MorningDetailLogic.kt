package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.home.buildMorningAnalysis

/**
 * DETTAGLIO ANALISI TECNICA IN EVOLUZIONE (passo 471, fronte 5 +
 * correzione Home dashboard del 2026-12-24).
 *
 * Divario verificato in lettura: l'analisi del mattino era calcolata
 * da HomeAssembler (passo 348) ma, dopo la Home rifatta a dashboard
 * (passo 467), NON era piu' resa in nessuna schermata: la specifica
 * della dashboard dice che «l'analisi tecnica resta calcolata e
 * consultabile nel dettaglio/Evoluzione», ma Evoluzione non la
 * mostrava. Questo file e' la logica pura del dettaglio:
 * - riusa buildMorningAnalysis senza duplicarne le regole (baseline
 *   personale 28 giorni, soglie dichiarate li');
 * - nessun dato locale = dichiarazione onesta in UNA riga breve,
 *   mai un verdetto inventato;
 * - con dati: verdetto + le righe gia' in forma breve del passo 407
 *   (metriche di recupero, carico, energia, trend 7 giorni), cosi'
 *   il dettaglio mostra esattamente cio' che l'analisi calcola.
 */

data class MorningDetailState(
    val hasLocalData: Boolean,
    val verdictLine: String,
    val lines: List<String>,
    val statusText: String,
)

fun buildMorningDetail(
    snapshots: List<DaySnapshot>,
    diaries: Map<String, DayDiary>,
    todayIso: String,
    /**
     * Lotto 700 (E45 residuo c): profilo per il presunto del motore
     * energia nell'analisi del mattino (stessa fonte di Home/Diario).
     * Null = energia NON calcolabile onesta: il totale Google NON
     * torna fabbisogno da questa porta.
     */
    profileHeightCm: Int? = null,
    profileBirthYear: Int? = null,
    profileSex: String? = null,
): MorningDetailState {
    val hasData = snapshots.any { it.values.isNotEmpty() }
    if (!hasData) {
        val line = "Analisi tecnica: nessun dato locale, non calcolabile."
        return MorningDetailState(
            hasLocalData = false,
            verdictLine = line,
            lines = emptyList(),
            statusText = line,
        )
    }
    val analysis = buildMorningAnalysis(snapshots, diaries, todayIso,
        profileHeightCm = profileHeightCm,
        profileBirthYear = profileBirthYear,
        profileSex = profileSex)
    return MorningDetailState(
        hasLocalData = true,
        verdictLine = analysis.statusText,
        lines = analysis.lines,
        statusText = analysis.statusText,
    )
}

/** Testo unico per la card di Evoluzione: verdetto + una riga per lettura. */
fun morningDetailText(detail: MorningDetailState): String =
    (listOf(detail.verdictLine) + detail.lines).joinToString("\n")
