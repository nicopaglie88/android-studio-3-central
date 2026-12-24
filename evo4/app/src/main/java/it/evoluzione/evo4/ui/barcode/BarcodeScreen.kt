package it.evoluzione.evo4.ui.barcode

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients
import it.evoluzione.evo4.ui.ocrlabel.formatLabelNumber
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Barcode» (checklist P1-15): il codice a barre viene
 * validato come GTIN (cifra di controllo GS1) e cercato SOLO nel
 * catalogo locale degli alimenti gia' associati sul dispositivo;
 * un codice valido ma assente viene dichiarato non trovato, senza
 * ricerche in rete e senza valori inventati, e puo' essere
 * associato dichiarando nome e valori dall'etichetta. Dal passo 485:
 * scanner fotocamera REALE collegato (Google Code Scanner di
 * sistema, si apre al primo tap, nessun permesso fotocamera): il
 * codice letto compila il campo e parte subito la ricerca locale.
 * Il codice si puo' anche digitare o incollare a mano (riserva).
 */
@Composable
fun BarcodeScreen(
    state: BarcodeUiState,
    onBack: () -> Unit = {},
    onLookup: (String) -> Unit = {},
    onAssociate: (String, String, LabelNutrients) -> Unit = { _, _, _ -> },
    onRemove: (String) -> Unit = {},
) {
    var codeText by remember { mutableStateOf("") }
    var assocName by remember { mutableStateOf("") }
    var assocKcal by remember { mutableStateOf("") }
    var assocProtein by remember { mutableStateOf("") }
    var assocCarbs by remember { mutableStateOf("") }
    var assocSugars by remember { mutableStateOf("") }
    var assocFat by remember { mutableStateOf("") }
    var assocSaturated by remember { mutableStateOf("") }
    var assocFiber by remember { mutableStateOf("") }
    var assocSalt by remember { mutableStateOf("") }
    var assocPortion by remember { mutableStateOf("") }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    val lookup = state.lastLookup
    val context = LocalContext.current
    fun launchScanner() {
        // Passo 485: UN TAP = lo scanner si apre subito.
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (!raw.isNullOrBlank()) {
                    codeText = raw
                    scanStatus = null
                    onLookup(raw)
                } else {
                    scanStatus = "Codice letto ma vuoto: riprova o digitalo a mano."
                }
            }
            .addOnCanceledListener {
                scanStatus = "Scansione annullata: nessun codice letto."
            }
            .addOnFailureListener { e ->
                scanStatus = "Scanner non disponibile su questo dispositivo (${e.message ?: "errore"}): digita il codice a mano."
            }
    }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Barcode", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Catalogo e storico sono salvati in locale su questo dispositivo. " +
                        "Scansiona il codice con la fotocamera oppure digitalo qui sotto: " +
                        "la ricerca avviene solo in locale.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Cerca un codice", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { launchScanner() }) { Text("Scansiona con la fotocamera") }
                scanStatus?.let { msg ->
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = codeText, onValueChange = { codeText = it },
                    label = { Text("Codice a barre (EAN-8, UPC-A, EAN-13 o GTIN-14)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                Button(onClick = { onLookup(codeText) }) { Text("Cerca in locale") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Il codice viene validato con la cifra di controllo GS1: una lettura errata viene dichiarata, mai corretta in silenzio. La ricerca e' solo nel catalogo locale: nessuna ricerca in rete.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Esito della ricerca", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (lookup == null) {
                    Text("Nessun codice ancora cercato: digita un codice qui sopra",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text(lookup.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    val food = lookup.food
                    if (food != null) {
                        val n = food.nutrients
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        listOf(
                            "Energia per 100 g" to n.kcalPer100?.let { "${formatLabelNumber(it)} kcal" },
                            "Proteine" to n.proteinG?.let { "${formatLabelNumber(it)} g" },
                            "Carboidrati" to n.carbsG?.let { "${formatLabelNumber(it)} g" },
                            "di cui zuccheri" to n.sugarsG?.let { "${formatLabelNumber(it)} g" },
                            "Grassi" to n.fatG?.let { "${formatLabelNumber(it)} g" },
                            "di cui saturi" to n.saturatedFatG?.let { "${formatLabelNumber(it)} g" },
                            "Fibre" to n.fiberG?.let { "${formatLabelNumber(it)} g" },
                            "Sale" to n.saltG?.let { "${formatLabelNumber(it)} g" },
                            "Porzione" to n.portionGrams?.let { "${formatLabelNumber(it)} g" },
                        ).forEach { (label, valueText) ->
                            Text(
                                "$label: " + (valueText ?: "non dichiarato per questo alimento"),
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Associa un alimento al codice", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Usa il codice scritto nel campo di ricerca qui sopra. Nome e almeno un valore vanno dichiarati dall'etichetta: senza, l'associazione viene rifiutata con il motivo e non salva nulla. I campi vuoti restano non dichiarati, mai stimati ne' presi da database.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocName, onValueChange = { assocName = it },
                    label = { Text("Nome alimento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocKcal, onValueChange = { assocKcal = it },
                    label = { Text("Energia kcal per 100 g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocProtein, onValueChange = { assocProtein = it },
                    label = { Text("Proteine g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocCarbs, onValueChange = { assocCarbs = it },
                    label = { Text("Carboidrati g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocSugars, onValueChange = { assocSugars = it },
                    label = { Text("Zuccheri g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocFat, onValueChange = { assocFat = it },
                    label = { Text("Grassi g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocSaturated, onValueChange = { assocSaturated = it },
                    label = { Text("Grassi saturi g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocFiber, onValueChange = { assocFiber = it },
                    label = { Text("Fibre g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocSalt, onValueChange = { assocSalt = it },
                    label = { Text("Sale g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = assocPortion, onValueChange = { assocPortion = it },
                    label = { Text("Porzione g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                Button(onClick = {
                    fun opt(text: String): Double? =
                        if (text.isBlank()) null
                        else text.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
                    onAssociate(codeText, assocName, LabelNutrients(
                        opt(assocKcal), opt(assocProtein), opt(assocCarbs), opt(assocSugars),
                        opt(assocFat), opt(assocSaturated), opt(assocFiber), opt(assocSalt),
                        opt(assocPortion)))
                }) { Text("Associa al codice") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Catalogo locale", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.catalog.isEmpty()) {
                    Text("Nessun alimento associato: cerca un codice e associalo dichiarando nome e valori",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.catalog.forEach { food ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Text(
                            "${food.name} · ${food.gtin} · ${food.nutrients.presentCount} valori dichiarati",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.weight(1f))
                        Button(onClick = { onRemove(food.gtin) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Riassociare lo stesso codice sostituisce la voce precedente: mai duplicati nel catalogo.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Storico scansioni", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.history.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                state.scans.takeLast(10).reversed().forEach { scan ->
                    Text(
                        "${scan.gtin} · " + if (scan.found) "trovato in locale" else "senza riscontro locale",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Il barcode serve a ritrovare in fretta un alimento gia' noto: i valori sono solo quelli dichiarati da te dall'etichetta e salvati in locale. Un codice nuovo non viene cercato in rete in questo passo e nessun alimento viene inventato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
