package it.evoluzione.evo4.ui.diario

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.pageEntryMotion
import it.evoluzione.evo4.ui.home.barFraction
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.home.InfoPanelButton
import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoPanelView

/**
 * Diario — SOLA LETTURA (lotto 826, E76, cambio programma di Nicola
 * 2026-12-28 08:51, ordini 09:19 e 09:41):
 * - NIENTE INSERIMENTO IN APP: il pannello chat (campo testo, «+»
 *   foto/galleria/barcode, microfono, invio, proposte) NON e' piu'
 *   reso in questa pagina. L'inserimento pasti avviene fuori
 *   dall'app, dalla chat collegata; i pasti arrivano qui via sync
 *   (DiarioViewModel: syncMeals alla riapertura, lotto 827).
 *   RIMOZIONE DICHIARATA (R19) nel manifesto 826-827 e in consegna.
 * - Vista pulita: intestazione «Oggi» + consumate/obiettivo, sei
 *   righe pasto con kcal e macro PER PASTO sulla riga, TOTALE
 *   GIORNATA nella barra inferiore sempre visibile.
 * - TAP sull'intera riga pasto (con voci) = apre/chiude il DETTAGLIO
 *   degli alimenti: nome+quantita', kcal e macro per voce.
 * - UNICA scrittura rimasta: l'eliminazione — «Elimina voce» dal tap
 *   sulla voce e «Rimuovi pasto» in fondo al dettaglio, entrambe con
 *   conferma a due tap (lotto 917, A1/T6-35; lotto 984, E101).
 * (Lotto 947: i parametri di inserimento foodchat, non piu' usati
 * dalla resa, sono stati rimossi dalla firma.)
 */
@Composable
fun DiarioScreen(
    state: DiarioState,
    selectedMealId: String?,
    itemSearchState: DiarioItemSearchState? = null,
    onItemSearch: (String) -> Unit = {},
    onItemSelectResult: (Int, Boolean, Double?) -> Unit = { _, _, _ -> },
    onBack: () -> Unit = {},
    onAddMeal: (String) -> Unit = {},
    onSelectMeal: (String) -> Unit = {},
    onAddItem: (foodName: String, quantity: Double?, unit: String?, kcal: Double?,
                protein: Double?, carbs: Double?, fat: Double?) -> Unit =
        { _, _, _, _, _, _, _ -> },
    onRemoveItem: (mealId: String, itemIndex: Int) -> Unit = { _, _ -> },
    onRemoveMeal: (String) -> Unit = {},
    onOpenFoodChat: () -> Unit = {},
    initialPanelMealType: String? = null,
) {
    // Il pasto il cui DETTAGLIO alimenti e' aperto (null = nessuno).
    var detailMealCode by remember { mutableStateOf<String?>(null) }
    // La voce aperta con l'azione di eliminazione ("mealType:index").
    var correctionKey by remember { mutableStateOf<String?>(null) }
    // Lotto 917 (A1/T6-35): pasto ARMATO per la rimozione a due tap
    // (mealRemovalAction in DiarioLogic) — il primo tap non elimina.
    var armedRemovalMealType by remember { mutableStateOf<String?>(null) }
    // Lotto 984 (E101): voce ARMATA per l'eliminazione a due tap
    // (itemRemovalAction in DiarioLogic) — il primo tap non elimina.
    var armedRemovalItemKey by remember { mutableStateOf<String?>(null) }

    // Lotto 886 (scheda n. 2, layout 37/38): RIMOZIONE DICHIARATA
    // (R19) — la barra inferiore fissa «TOTALE GIORNATA» non c'e'
    // piu': e' sostituita dal blocco finale in pagina «TOTALE ·
    // OBIETTIVI · RENDIMENTO», che mostra le stesse informazioni in
    // forma completa (totale + obiettivo + macro + Delta).
    Scaffold(
        containerColor = EvoTokens.Bg,
    ) { padding ->
        Column(
            Modifier.padding(padding).pageEntryMotion().verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            // Lotto 991 (Coppia B · B2, pattern ℹ): pannello chiuso
            // di default, superficie InfoSurface.DIARIO.
            var showInfo by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Oggi · ${state.calorieGoalText}", style = MaterialTheme.typography.headlineSmall,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                InfoPanelButton(showInfo) { showInfo = !showInfo }
            }
            if (showInfo) {
                InfoPanelView(InfoPanelLogic.diaryPanelLines(null))
            }
            state.residualText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }
            // Lotto 886 (scheda n. 2, mockup 37): TESTA DINAMICA —
            // avanzamento della giornata dal riepilogo unico (885).
            // Lotto 904 (scheda n. 13): la testa misura l'avanzamento
            // verso l'obiettivo dai macro (Atwater); compare anche
            // senza presunte (motore N/D), sparisce solo con
            // obiettivo 0 (macro tutti a 0).
            val headSummary = state.daySummary
            val headText = headSummary?.let { diarioHeadText(it) }
            if (headSummary != null && headText != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(EvoTokens.Surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(headText, style = MaterialTheme.typography.bodyLarge,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        .background(EvoTokens.SurfaceAlt)) {
                        Box(Modifier.fillMaxWidth(
                            barFraction(headSummary.goalPct))
                            .height(6.dp).clip(RoundedCornerShape(3.dp))
                            .background(EvoTokens.Primary))
                    }
                    Text(diarioHeadNote(), style = MaterialTheme.typography.bodySmall,
                        color = EvoTokens.SilverDim)
                }
            }
            // Lotto 873 (pacchetto K, K8; mockup 36): riga-scheda
            // sottile subito sotto l'obiettivo e sopra i pasti —
            // un tocco apre la chat di inserimento alimenti.
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(EvoTokens.Surface)
                    .clickable { onOpenFoodChat() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(foodChatCardTitle(), style = MaterialTheme.typography.bodyLarge,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Text(foodChatCardSubtitle(), style = MaterialTheme.typography.bodySmall,
                        color = EvoTokens.SilverDim)
                }
                Text(foodChatCardAction(), style = MaterialTheme.typography.bodyLarge,
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
            }
            state.emptyText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }

            state.summary.forEach { slot ->
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (detailMealCode == slot.mealType) EvoTokens.SurfaceAlt else EvoTokens.Bg)
                            .height(MEAL_ROW_HEIGHT_DP.dp)
                            .clickable(enabled = !slot.isEmpty) {
                                detailMealCode = if (detailMealCode == slot.mealType) null else slot.mealType
                                correctionKey = null
                                armedRemovalMealType = null
                                armedRemovalItemKey = null
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(slot.label, style = MaterialTheme.typography.bodyLarge,
                            color = if (detailMealCode == slot.mealType) EvoTokens.Primary else EvoTokens.Silver,
                            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(mealSlotDetailText(slot) ?: "—", style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.Silver,
                            fontWeight = if (slot.isEmpty) FontWeight.Normal else FontWeight.Bold)
                    }
                    // Lotto 886 (mockup 37): barretta quota del pasto
                    // sul totale giornata — solo pasti non vuoti; il
                    // pasto vuoto resta una riga muta senza barretta.
                    if (!slot.isEmpty) {
                        val share = mealShareFraction(mealSlotKcal(slot),
                            state.daySummary?.intakeKcal ?: 0.0)
                        if (share > 0f) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
                                .height(3.dp).clip(RoundedCornerShape(2.dp))
                                .background(EvoTokens.SurfaceAlt)) {
                                Box(Modifier.fillMaxWidth(share).height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)).background(EvoTokens.Primary))
                            }
                        }
                    }
                    // DETTAGLIO del pasto: alimenti con kcal e macro per voce.
                    if (detailMealCode == slot.mealType) {
                        slot.items.forEachIndexed { index, item ->
                            val key = "${slot.mealType}:$index"
                            Column(Modifier.fillMaxWidth().clickable {
                                correctionKey = if (correctionKey == key) null else key
                                armedRemovalMealType = null
                                armedRemovalItemKey = null
                            }.padding(vertical = 3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(itemRowLeftText(item),
                                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                                        modifier = Modifier.weight(1f))
                                    Text(itemRowKcalText(item),
                                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                                }
                                val macro = itemMacroText(item)
                                if (macro.isNotEmpty()) {
                                    Text(macro, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                                }
                            }
                            if (correctionKey == key) {
                                val mealId = slot.meal?.backendId
                                if (mealId != null) {
                                    // Lotto 984 (E101): conferma a due tap —
                                    // il primo tap arma (etichetta di conferma),
                                    // solo il secondo sulla stessa voce elimina.
                                    Text(itemRemovalLabel(armedRemovalItemKey, key),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EvoTokens.Primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            when (itemRemovalAction(armedRemovalItemKey, key)) {
                                                MealRemovalAction.ARM -> armedRemovalItemKey = key
                                                MealRemovalAction.EXECUTE -> {
                                                    armedRemovalItemKey = null
                                                    correctionKey = null; onRemoveItem(mealId, index)
                                                }
                                                MealRemovalAction.IGNORE -> Unit
                                            }
                                        })
                                }
                            }
                        }
                        val mealId = slot.meal?.backendId
                        if (slot.canRemoveMeal && mealId != null) {
                            // Lotto 917 (A1/T6-35): conferma a due tap —
                            // il primo tap arma (etichetta di conferma),
                            // solo il secondo sullo stesso pasto rimuove.
                            val armed = armedRemovalMealType == slot.mealType
                            Text(mealRemovalLabel(armedRemovalMealType, slot.mealType),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (armed) EvoTokens.Primary else EvoTokens.SilverDim,
                                fontWeight = if (armed) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.clickable {
                                    when (mealRemovalAction(armedRemovalMealType, slot.mealType, slot.canRemoveMeal)) {
                                        MealRemovalAction.ARM -> armedRemovalMealType = slot.mealType
                                        MealRemovalAction.EXECUTE -> {
                                            armedRemovalMealType = null
                                            correctionKey = null; detailMealCode = null; onRemoveMeal(mealId)
                                        }
                                        MealRemovalAction.IGNORE -> Unit
                                    }
                                })
                        }
                    }
                }
            }
            // Lotto 886 (mockup 37/38): BLOCCO FINALE «TOTALE ·
            // OBIETTIVI · RENDIMENTO» — sostituisce la vecchia barra
            // inferiore TOTALE GIORNATA (rimozione dichiarata R19).
            // Senza riepilogo (motore N/D) mostra almeno il totale.
            val fin = state.daySummary
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(EvoTokens.Surface)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("TOTALE · OBIETTIVI · RENDIMENTO", style = MaterialTheme.typography.labelMedium,
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                // Lotto 888: le % hanno getter calcolati (niente
                // smart-cast): cattura in locali prima del ramo.
                // Lotto 904 (scheda n. 13): la riga principale misura
                // l'obiettivo dai macro (Atwater); le presunte stanno
                // sotto, etichettate «consumo previsto» (rendimento).
                // Lotto 906 (correzione CI del 904): il cancello di
                // visibilita' sta nella logica pura (diarioFinalReady)
                // — la vista non compone condizioni complesse (detekt
                // ComplexCondition sulla forma a 4 termini del 904).
                val finPct = fin?.goalPct
                if (fin != null && diarioFinalReady(fin) && finPct != null) {
                    Text("${fmtIntIT(fin.intakeKcal)} kcal · " +
                        "obiettivo ${fmtIntIT(fin.goalKcal.toDouble())} · " +
                        "${fmtIntIT(finPct)}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    diarioPresunteLine(fin)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.SilverDim)
                    }
                    listOf(
                        Triple("Proteine", macroSummaryLine("Proteine", fin.proteinG, fin.proteinGoalG, fin.proteinPct) to fin.proteinPct, fin.proteinAmber),
                        Triple("Carboidrati", macroSummaryLine("Carboidrati", fin.carbsG, fin.carbsGoalG, fin.carbsPct) to fin.carbsPct, fin.carbsAmber),
                        Triple("Grassi", macroSummaryLine("Grassi", fin.fatG, fin.fatGoalG, fin.fatPct) to fin.fatPct, fin.fatAmber),
                    ).forEach { (_, lineAndPct, amber) ->
                        val (line, pct) = lineAndPct
                        Text(line, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(EvoTokens.SurfaceAlt)) {
                            Box(Modifier.fillMaxWidth(barFraction(pct))
                                .height(4.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (amber) EvoTokens.Gold else EvoTokens.Primary))
                        }
                    }
                    diarioDeltaLine(fin)?.let {
                        Text(it, style = MaterialTheme.typography.bodyLarge,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(state.dayTotalText, style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                }
            }
            // Lotto 995 (E125): RENDIMENTO · ULTIMI 7 GIORNI —
            // assunte/presunte/Delta giorno per giorno (motore
            // unico), medie solo sui giorni con presunte valide.
            state.rendimentoWeek?.let { week ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(EvoTokens.Surface)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(rendimentoWeekTitle(), style = MaterialTheme.typography.labelMedium,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                    week.days.forEach { d ->
                        Text(rendimentoDayLine(d), style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.Silver)
                    }
                    val sintesi = rendimentoWeekSummaryLine(week)
                    if (sintesi != null) {
                        Text(sintesi, style = MaterialTheme.typography.bodyLarge,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    } else {
                        Text(rendimentoWeekEmptyText(), style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.SilverDim)
                    }
                }
            }
        }
    }
}
