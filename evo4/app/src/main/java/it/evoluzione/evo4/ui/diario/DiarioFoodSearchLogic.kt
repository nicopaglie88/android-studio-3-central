package it.evoluzione.evo4.ui.diario

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.OffSearchStatus

/**
 * Logica pura della RICERCA ALIMENTI nel modulo «Aggiungi voce al
 * pasto» del Diario (passo 477; Nicola 2026-12-24 07:31, dal collaudo
 * reale sulla 790/791: «nei Pasti non c'e' dove scrivere gli alimenti
 * per la ricerca» — il modulo era solo manuale).
 *
 * STESSA ricerca della chat alimenti, riusata senza duplicazioni
 * divergenti: prima il database integrato/storico (searchFoods su
 * FoodSearchLogic), poi Open Food Facts in automatico quando il cibo
 * non e' nel database (stesso fetcher, stesso parser e stesso
 * ordinamento del passo 473: parseOpenFoodFacts/sortOffProposals).
 * Qui vivono solo le decisioni pure del modulo Diario:
 * - quando partire con la ricerca in rete (solo se il locale non
 *   ha trovato nulla: mai rete inutile, mai «non trovato» finto);
 * - come compilare i campi del modulo da un risultato scelto
 *   (valori per 100 g SCALATI sulla quantita' gia' scritta, se
 *   presente; senza quantita' restano i valori per 100 g);
 * - i testi di stato onesti: «nessun risultato» distinto da
 *   «ricerca non riuscita (rete)», come nel passo 473.
 * Nessuna rete e nessuna API Android in questo file.
 */

/** True quando la ricerca locale non ha trovato nulla e la rete deve partire in automatico. */
fun diarioShouldSearchWeb(localResults: List<FoodItemRecord>): Boolean = localResults.isEmpty()

/**
 * Valori con cui compilare i campi del modulo Diario da un risultato
 * scelto. Il risultato porta i valori PER 100 g (quantity = 100):
 * con una quantita' scritta valida (> 0) i valori si scalano su
 * quella quantita' (sono i totali della voce, come li salva il
 * modulo); senza quantita' si compilano i valori per 100 g.
 * Valori assenti nel risultato restano assenti (null), mai inventati.
 */
data class DiarioItemFill(
    val foodName: String,
    val kcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    /** True se i valori sono stati scalati sulla quantita' scritta. */
    val scaledToQuantity: Boolean,
)

fun diarioItemFill(result: FoodItemRecord, quantityG: Double?): DiarioItemFill {
    val factor = if (quantityG != null && quantityG > 0.0) quantityG / 100.0 else 1.0
    fun scale(v: Double?): Double? = v?.let { it * factor }
    return DiarioItemFill(
        foodName = result.foodName,
        kcal = scale(result.caloriesKcal),
        proteinG = scale(result.proteinG),
        carbsG = scale(result.carbohydrateG),
        fatG = scale(result.fatG),
        scaledToQuantity = factor != 1.0,
    )
}

/** Testo di stato onesto della ricerca nel Diario, distinto per esito (mai rete = «non trovato»). */
fun diarioSearchStatusText(
    query: String,
    localCount: Int,
    webStatus: OffSearchStatus?,
    webCount: Int,
): String {
    val q = query.trim()
    if (localCount > 0) return "Database: $localCount risultati per «$q» — tocca quello giusto per compilare i campi"
    return when (webStatus) {
        null -> "Nessun risultato nel database per «$q»: ricerca su Open Food Facts in corso…"
        OffSearchStatus.OK -> "Open Food Facts: $webCount risultati per «$q» — tocca quello giusto per compilare i campi"
        OffSearchStatus.EMPTY -> "Nessun risultato per «$q», ne' nel database ne' su Open Food Facts: compila i valori a mano"
        OffSearchStatus.NETWORK_ERROR -> "Ricerca in rete non riuscita per «$q» (connessione): NON e' un «non trovato» — riprova o compila i valori a mano"
        OffSearchStatus.UNREADABLE -> "Risposta di rete non leggibile per «$q»: compila i valori a mano"
    }
}
