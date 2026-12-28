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

/**
 * Diario — PACCHETTO DIARIO PRATICO (lotti 658+659, richiesta di Nicola
 * 2026-12-26 22:34, SPEC-06/E16 rafforzata):
 * - VIA LE BIFORCAZIONI: spariscono «＋ Aggiungi pasto», la scelta
 *   «Opzione 1 Chat / Opzione 2 Lista pasti» e la tripla
 *   Manuale/Barcode/Chat. Resta UN solo pannello di inserimento.
 * - LE RIGHE PASTO SONO IL TASTO: tocco su uno dei sei pasti → il
 *   pannello si fissa su quel pasto. Lotto 679 (E23): il pannello e'
 *   SEMPRE aperto all'ingresso (prima partiva chiuso e la chat
 *   «spariva»); il tocco cambia pasto, non chiude mai.
 * - Nel pannello: campo testo + icone fotocamera/galleria/microfono/
 *   barcode sulla stessa riga (in FoodChatCard), proposta → UN tasto
 *   «Salva». (Lotto 682/E26: chip «Come ieri» rimossa su richiesta di
 *   Nicola — resta la forma scritta «<pasto> come ieri» in chat.)
 * - Correzioni di Nicola sulla 924 (2026-12-26 23:02, lotti 661+662):
 *   il pasto del pannello si cambia dall'ELENCO A SCOMPARSA nella card
 *   (preimpostato sulla riga aperta, cambiabile da li'); fotocamera
 *   diretta e microfono ripristinati sulla riga del campo.
 * - VISTA INSERITI COMPATTA: pasto vuoto = UNA riga; i totali stanno
 *   sulla riga del pasto; alimento = una riga con kcal a destra e
 *   NESSUN bottone — tocco sulla riga = correzione, con «Elimina voce»
 *   (e «Rimuovi pasto») DENTRO la correzione.
 * - TOTALE GIORNATA sempre visibile: e' la barra inferiore della pagina.
 * I parametri itemSearch/onAddItem/onAddMeal/onSelectMeal restano nella
 * firma per il cablaggio esistente (MainActivity) ma il modulo manuale
 * separato non e' piu' raggiunto dalla pagina: scrivere il nome nel
 * pannello E' l'inserimento manuale (stessa ricerca DB privato/OFF).
 */
@Composable
fun DiarioScreen(
    state: DiarioState,
    selectedMealId: String?,
    foodChatState: it.evoluzione.evo4.ui.foodchat.FoodChatUiState? = null,
    onFoodChatAnalyze: (String) -> Unit = {},
    onFoodChatAnalyzeFixed: (String, String?) -> Unit = { t, _ -> onFoodChatAnalyze(t) },
    onFoodChatAnalyzePhoto: (List<String>) -> Unit = {},
    onFoodChatAnalyzePhotoFixed: (List<String>, String?) -> Unit = { b, _ -> onFoodChatAnalyzePhoto(b) },
    // Lotto 655: foto + EAN dalla scansione barcode dedicata.
    onFoodChatAnalyzePhotoBarcode: (List<String>, String?) -> Unit = { b, _ -> onFoodChatAnalyzePhoto(b) },
    onFoodChatAnalyzePhotoBarcodeFixed: (List<String>, String?, String?) -> Unit = { b, _, _ -> onFoodChatAnalyzePhoto(b) },
    // Lotto 657: foto completa (blocchi, EAN, base64, mime) per il livello Gemini.
    onFoodChatAnalyzePhotoFull: (List<String>, String?, String?, String?) -> Unit = { b, ean, _, _ -> onFoodChatAnalyzePhotoBarcode(b, ean) },
    onFoodChatAnalyzePhotoFullFixed: (List<String>, String?, String?, String?, String?) -> Unit = { b, fixed, ean, _, _ -> onFoodChatAnalyzePhotoBarcodeFixed(b, fixed, ean) },
    onFoodChatQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onFoodChatManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onFoodChatRemove: (Int) -> Unit = {},
    onFoodChatConfirm: (String) -> Unit = {},
    onFoodChatSearchWeb: (Int) -> Unit = {},
    // Lotto 748 (E48-b): spunta «salva nel database».
    onFoodChatToggleSaveToDb: (Int) -> Unit = {},
    onFoodChatToggleGeminiConfirm: (Int) -> Unit = {},
    // Lotto 810 (E71): tap su una riga pronta = inserimento immediato nel pasto.
    onFoodChatInsertLine: (Int, String) -> Unit = { _, _ -> },
    onFoodChatRetryGemini: () -> Unit = {},
    onFoodChatConfirmWeb: (Int) -> Unit = {},
    onFoodChatRejectWeb: (Int) -> Unit = {},
    onFoodChatSelectWeb: (Int, Int) -> Unit = { _, _ -> },
    onFoodChatRemovePhoto: (Int) -> Unit = {},
    // Lotto 816 (E74, T6-21): gestione catalogo personale dalla card chat.
    onFoodChatRemovePersonalFood: (String) -> Unit = {},
    onFoodChatUpdatePersonalFood: (String, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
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
    onOpenBarcode: () -> Unit = {},
    // Lotto 679 (E23): il pannello parte SEMPRE aperto.
    // Lotto 732: nell'app il pasto iniziale e' quello della fascia
    // oraria (MainActivity passa null); un valore esplicito serve
    // solo alle fixture dei test screenshot: vedi DiarioLogic.
    initialPanelMealType: String? = null,
) {
    // Lotto 679 (E23, «ed e' sparita la chat»): il pannello NON parte
    // piu' chiuso. Prima panelMealCode nasceva null e la chat esisteva
    // solo dopo un tocco su una riga (e un secondo tocco la richiudeva):
    // aprendo il Diario la chat non si vedeva affatto. Ora il pannello
    // e' sempre aperto, ancorato subito sotto il riepilogo, sul pasto
    // selezionato o della fascia oraria; il tocco su una riga cambia
    // il pasto, non chiude mai (panelMealAfterRowTap).
    var panelMealCode by remember {
        mutableStateOf(initialPanelMeal(initialPanelMealType, java.time.LocalTime.now().hour))
    }
    // Lotto 677 (E22): il pasto il cui DETTAGLIO voci e' aperto (null =
    // nessun dettaglio) — si apre SOLO dal tap dedicato sulla zona
    // destra della riga, mai dal tap di selezione.
    var detailMealCode by remember { mutableStateOf<String?>(null) }
    // Lotto 659: la riga alimento aperta in correzione ("mealType:index").
    var correctionKey by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = EvoTokens.Bg,
        // Lotto 659: TOTALE GIORNATA sempre visibile, barra inferiore.
        // Lotto 680 (E23): navigationBarsPadding — la barra riserva lo
        // spazio della pillola di navigazione di sistema, cosi' il
        // testo TOTALE resta sempre sopra la pillola e mai mezzo
        // coperto, anche quando la barra a scomparsa si nasconde e la
        // distanza del contenitore scende alla sola maniglia.
        bottomBar = {
            Box(
                Modifier.fillMaxWidth().background(EvoTokens.Surface)
                    .navigationBarsPadding()
                    .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = 12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TOTALE GIORNATA", style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                    Text(state.dayTotalText, style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).pageEntryMotion().verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = 4.dp),
            // Lotto 676 (E22): interlinee della pagina ridotte (10 -> 6)
            // per il budget a schermata unica; lo scorrimento resta
            // solo rete di sicurezza per dettaglio/conversazioni lunghe.
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            // Lotto 728 (E40-c, direttiva 2026-12-27 15:43): testa
            // in UNA riga — intestazione «Oggi» e riepilogo calorie
            // consumate/obiettivo (lotto 671, E21) fusi, niente due
            // righe separate «Diario di oggi» + «Oggi …».
            Text("Oggi · ${state.calorieGoalText}", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            // Lotto 674 (fix CI 931): la riga coi totali completi NON
            // si ripete qui — vive una volta sola nella barra TOTALE
            // GIORNATA (la sentinella del test visivo la conta esatta).
            state.residualText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }
            // Lotto 787 (E59, quadro C.10): lo stato vuoto era costruito
            // in DiarioLogic e mai reso — a Diario vuoto non si vedeva
            // ne' l'invito ne' la forma scritta «come ieri» (I-DIA-02).
            state.emptyText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }

            // Lotto 671 (E21) + 676/677 (E22, Nicola 2026-12-27 05:56):
            // il RIEPILOGO PASTI sta SUBITO SOTTO «Oggi» e il riepilogo
            // calorie, ed E' la SCELTA del pasto. Riga COMPATTA da
            // MEAL_ROW_HEIGHT_DP (36 dp, E22 — il minimo 48 dp di E21
            // e' superato dalla richiesta esplicita di compattezza) con
            // DUE zone di tocco distinte: ETICHETTA (sinistra) = tap di
            // selezione per l'inserimento; ZONA DESTRA (valori + «›»,
            // solo con voci) = tap DEDICATO che apre il DETTAGLIO del
            // pasto (voci con correzione/eliminazione). Le voci NON
            // sono piu' elencate sotto ogni riga: stanno solo nel
            // dettaglio aperto apposta (prima erano sempre visibili e
            // gonfiavano la pagina: e' la causa principale delle righe
            // «troppo larghe» e del riquadro coperto dalla barra).
            // Lotto 728 (E40-c): etichetta «RIEPILOGO PASTI» via —
            // le sei righe sono auto-evidenti (rimozione dichiarata
            // nel manifesto 728; le righe e le loro funzioni restano).
            state.summary.forEach { slot ->
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (panelMealCode == slot.mealType) EvoTokens.SurfaceAlt else EvoTokens.Bg)
                            .height(MEAL_ROW_HEIGHT_DP.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        // Zona SINISTRA: selezione del pasto.
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clickable {
                                    if (mealRowTap(false, slot) == MealRowTap.SELECT) {
                                        // Lotto 679 (E23): seleziona, mai chiudere.
                                        panelMealCode = panelMealAfterRowTap(panelMealCode, slot.mealType)
                                    }
                                }.padding(horizontal = 8.dp),
                            contentAlignment = androidx.compose.ui.Alignment.CenterStart,
                        ) {
                            Text(slot.label, style = MaterialTheme.typography.bodyLarge,
                                color = if (panelMealCode == slot.mealType) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = FontWeight.Bold)
                        }
                        // Zona DESTRA dedicata: dettaglio (solo con voci).
                        val detailText = mealSlotDetailText(slot)
                        Box(
                            Modifier.fillMaxHeight()
                                .clickable {
                                    if (mealRowTap(true, slot) == MealRowTap.DETAIL) {
                                        detailMealCode = if (detailMealCode == slot.mealType) null else slot.mealType
                                        correctionKey = null
                                    } else {
                                        // Lotto 679 (E23): seleziona, mai chiudere.
                                        panelMealCode = panelMealAfterRowTap(panelMealCode, slot.mealType)
                                    }
                                }.padding(horizontal = 8.dp),
                            contentAlignment = androidx.compose.ui.Alignment.CenterEnd,
                        ) {
                            Text(detailText ?: "—", style = MaterialTheme.typography.bodyMedium,
                                color = EvoTokens.Silver,
                                fontWeight = if (slot.isEmpty) FontWeight.Normal else FontWeight.Bold)
                        }
                    }
                    // DETTAGLIO del pasto (lotto 677): reso SOLO se
                    // aperto dal tap dedicato sulla zona destra.
                    if (detailMealCode == slot.mealType) slot.items.forEachIndexed { index, item ->
                        val key = "${slot.mealType}:$index"
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                correctionKey = if (correctionKey == key) null else key
                            }.padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(itemRowLeftText(item),
                                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                                modifier = Modifier.weight(1f))
                            Text(itemRowKcalText(item),
                                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        }
                        if (correctionKey == key) {
                            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                                val mealId = slot.meal?.backendId
                                if (mealId != null) {
                                    Text("Elimina voce", style = MaterialTheme.typography.bodyMedium,
                                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            correctionKey = null; onRemoveItem(mealId, index)
                                        })
                                }
                                if (slot.canRemoveMeal && mealId != null) {
                                    Text("Rimuovi pasto", style = MaterialTheme.typography.bodyMedium,
                                        color = EvoTokens.SilverDim,
                                        modifier = Modifier.clickable {
                                            correctionKey = null; onRemoveMeal(mealId)
                                        })
                                }
                            }
                        }
                    }
                }
            }

            // PANNELLO UNICO DI INSERIMENTO (lotto 658; E21: sotto il
            // riepilogo-scelta; E23 lotto 679: SEMPRE presente e
            // ancorato qui, subito sotto il riepilogo e sopra la barra
            // TOTALE — mai sotto la piega all'apertura, mai chiudibile
            // dal riepilogo). Pasto = quello scelto nel riepilogo.
            val panelMeal = panelMealCode
            run {
                foodChatState?.let { chat ->
                    it.evoluzione.evo4.ui.foodchat.FoodChatCard(chat,
                        onAnalyze = { t -> onFoodChatAnalyzeFixed(t, panelMeal) },
                        onAnalyzePhoto = { b -> onFoodChatAnalyzePhotoFixed(b, panelMeal) },
                        onAnalyzePhotoWithBarcode = { b, ean -> onFoodChatAnalyzePhotoBarcodeFixed(b, panelMeal, ean) },
                        onAnalyzePhotoFull = { b, ean, b64, mime -> onFoodChatAnalyzePhotoFullFixed(b, panelMeal, ean, b64, mime) },
                        onSetQuantity = onFoodChatQuantity,
                        onSetManual = onFoodChatManual,
                        onRemoveLine = onFoodChatRemove,
                        onConfirm = onFoodChatConfirm,
                        onSearchWeb = onFoodChatSearchWeb,
                        onToggleSaveToDb = onFoodChatToggleSaveToDb,
                        onToggleGeminiConfirm = onFoodChatToggleGeminiConfirm,
                        onInsertLine = { idx -> onFoodChatInsertLine(idx, panelMeal) },
                        onRetryGemini = onFoodChatRetryGemini,
                        onConfirmWeb = onFoodChatConfirmWeb,
                        onRejectWeb = onFoodChatRejectWeb,
                        onSelectWebProposal = onFoodChatSelectWeb,
                        onRemovePhoto = onFoodChatRemovePhoto,
                        onRemovePersonalFood = onFoodChatRemovePersonalFood,
                        onUpdatePersonalFood = onFoodChatUpdatePersonalFood,
                        fixedMealType = panelMeal,
                        // Lotto 661: cambio pasto dall'elenco a
                        // scomparsa nel pannello — il pannello resta
                        // aperto e si rifissa sul nuovo pasto (analisi
                        // e «Salva» seguono panelMealCode).
                        onFixedMealChange = { panelMealCode = it },
                        onBarcode = onOpenBarcode)
                }
            }
        }
    }
}
