package it.evoluzione.evo4.ui.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Backup / Export» (SPEC-HOME §2.8): documento JSON completo dei
 * dati locali con checksum SHA-256, selezionabile per copiarlo; verifica
 * di integrita' e import con merge idempotente di un backup incollato
 * (BackupImportLogic, host-verificata: nessun duplicato al replay).
 * Rendering da BackupLogic/BackupViewModel (logica host-verificata).
 */
@Composable
fun BackupScreen(state: BackupUiState, onBack: () -> Unit = {}, onVerify: (String) -> BackupVerifyResult,
                 onApplyImport: (String, (String) -> Unit) -> Unit = { _, _ -> },
                 excelState: ExcelExportUiState? = null,
                 onAddExcelSheet: (String, String, String) -> Unit = { _, _, _ -> },
                 onRemoveExcelSheet: (String) -> Unit = {},
                 jsonSchemaState: JsonSchemaUiState? = null,
                 onSetJsonSchemaDocument: (String) -> Unit = {},
                 onClearJsonSchemaDocument: () -> Unit = {},
                 importPreflightState: ImportPreflightUiState? = null,
                 onSetImportDocument: (String) -> Unit = {},
                 onClearImportDocument: () -> Unit = {},
                 onSetImportResolution: (String, ImportConflictResolution) -> Unit = { _, _ -> },
                 onRemoveImportResolution: (String) -> Unit = {},
                 onSetImportConfirmed: (Boolean) -> Unit = {}) {
    var importText by remember { mutableStateOf("") }
    var verifyMessage by remember { mutableStateOf<String?>(null) }
    var sheetName by remember { mutableStateOf("") }
    var sheetHeaders by remember { mutableStateOf("") }
    var sheetRows by remember { mutableStateOf("") }
    var schemaDocText by remember { mutableStateOf("") }
    var importDocText by remember { mutableStateOf("") }
    var conflictKey by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Backup / Export", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
            if (state.localOnlyExportJson.isNotEmpty()) {
                Text("SOLO SU QUESTO TELEFONO (${state.localOnlyMeals} pasti, non sul server)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Text("Questi pasti esistono solo in questa installazione: prima di disinstallare l'app, conserva questo documento — dopo la reinstallazione potrai reimportarlo da «Applica import» qui sotto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    SelectionContainer {
                        Text(state.localOnlyExportJson, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                }
            }
            if (state.exportJson.isNotEmpty()) {
                Text("EXPORT COMPLETO (JSON, con checksum)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    SelectionContainer {
                        Text(state.exportJson, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                }
            }
            if (excelState != null) {
                Text("EXPORT EXCEL MULTISCHEDA (PIANO DICHIARATO)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                ) {
                    Text(excelState.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text("Generazione del file .xlsx reale: NON ancora collegata (dichiarato) — qui dichiari i fogli e vedi il piano e l'anteprima; nessun file viene generato o condiviso da questa schermata.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    if (excelState.plan.rejectedRows > 0 || excelState.plan.neutralizedCells > 0) {
                        Text("Righe rifiutate nel piano: ${excelState.plan.rejectedRows} · Celle formula neutralizzate come testo: ${excelState.plan.neutralizedCells}",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    excelState.plan.rejectedSheets.forEach {
                        Text("Foglio rifiutato: $it", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
                excelState.plan.sheets.forEach { sheet ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                        verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                    ) {
                        Text(sheet.name, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text(
                            if (sheet.emptyDeclared) "Foglio dichiarato senza righe: vuoto dichiarato, mai nascosto o riempito"
                            else "${sheet.rows.size} righe dichiarate · colonne: ${sheet.headers.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        SelectionContainer {
                            Text(sheet.tsvPreview, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                        }
                        Button(onClick = { onRemoveExcelSheet(sheet.name) }) { Text("Rimuovi foglio dichiarato") }
                    }
                }
                OutlinedTextField(
                    value = sheetName,
                    onValueChange = { sheetName = it },
                    label = { Text("Nome del foglio (regole Excel: 1–31 caratteri, senza \\ / ? * [ ] :)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sheetHeaders,
                    onValueChange = { sheetHeaders = it },
                    label = { Text("Intestazioni separate da ; (es. Data;Pasto;Kcal)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sheetRows,
                    onValueChange = { sheetRows = it },
                    label = { Text("Righe: una per riga, celle separate da ; (stesso numero delle intestazioni)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onAddExcelSheet(sheetName, sheetHeaders, sheetRows) }) {
                    Text("Dichiara foglio")
                }
                excelState.savedMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
            }
            if (jsonSchemaState != null) {
                Text("SCHEMA JSON DEL BACKUP (DOCUMENTO DICHIARATO)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                ) {
                    Text(jsonSchemaState.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text("Validazione solo STRUTTURALE contro lo schema dichiarato: l'integrita' del checksum resta alla verifica backup qui sotto, mai presunta da questa sezione.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Text("Documento schema dichiarato (evo4-backup-schema v1, deterministico):",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    SelectionContainer {
                        Text(jsonSchemaState.schemaDocument, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                    val validation = jsonSchemaState.validation
                    if (validation != null) {
                        Text("Record controllati: ${validation.checkedRecords} · Campi non dichiarati nello schema v1: ${validation.unknownFields} (segnalati, mai trattati come noti)",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        validation.errors.forEach {
                            Text("Errore dichiarato: $it", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                    }
                }
                if (jsonSchemaState.hasDeclaredDocument) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                        verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                    ) {
                        Text("Documento dichiarato da validare (testo esatto, mai corretto)", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        SelectionContainer {
                            Text(jsonSchemaState.declaredDocument, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                        }
                        Button(onClick = { onClearJsonSchemaDocument() }) { Text("Rimuovi documento dichiarato") }
                    }
                }
                OutlinedTextField(
                    value = schemaDocText,
                    onValueChange = { schemaDocText = it },
                    label = { Text("Incolla qui il documento JSON da dichiarare e validare contro lo schema") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onSetJsonSchemaDocument(schemaDocText) }) {
                    Text("Dichiara e valida documento")
                }
                jsonSchemaState.savedMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
            }
            if (importPreflightState != null) {
                Text("IMPORT EXCEL/JSON (PREFLIGHT, ANTEPRIMA, CONFLITTI, CONFERMA)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                ) {
                    Text(importPreflightState.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text("Questa sezione NON applica nulla: mostra preflight e anteprima contro l'archivio locale e produce solo la decisione con le liste finali secondo le risoluzioni dichiarate. L'applicazione reale resta il pulsante «Applica import» qui sotto. Import Excel: lettore XLSX e conversione in record NON collegati (dichiarato) — il preflight Excel e' solo strutturale e non e' mai confermabile.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    val preflight = importPreflightState.preflight
                    if (preflight != null && preflight.ok) {
                        Text("Nuovi: ${preflight.newCount} · Gia' presenti: ${preflight.alreadyPresentCount} · Conflitti: ${preflight.conflicts.size} · Duplicati nel documento rifiutati: ${preflight.duplicateRecordsRejected}",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    val decision = importPreflightState.decision
                    if (decision != null) {
                        Text(decision.summaryText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        decision.blockedReasons.forEach {
                            Text("Blocco dichiarato: $it", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                        if (decision.canApply) {
                            Text("Liste finali (non applicate da questa sezione): valori ${decision.dailyToWrite.size} · pasti ${decision.mealsToWrite.size} · id pasti locali da rimuovere ${decision.mealIdsToDelete.size} · schede ${decision.plansToWrite.size} · sedute ${decision.sessionsToWrite.size}",
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                    }
                    Text(if (importPreflightState.explicitlyConfirmed) "Conferma esplicita: PRESENTE (dichiarata)" else "Conferma esplicita: ASSENTE — senza conferma dichiarata la decisione resta bloccata",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                importPreflightState.preflight?.entries?.forEach { entry ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                        verticalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp),
                    ) {
                        Text("${entry.section} · ${entry.key} · ${entry.action}", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text("In arrivo: ${entry.incomingSummary}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        Text("Esistente: ${entry.existingSummary ?: "nessuno (chiave assente in locale)"}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        if (entry.action == ImportEntryAction.CONFLICT) {
                            val resolution = importPreflightState.resolutions[entry.key]
                            Text("Risoluzione dichiarata: ${resolution?.name ?: "NESSUNA — conflitto irrisolto, blocca la conferma"}",
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            Button(onClick = { onSetImportResolution(entry.key, ImportConflictResolution.KEEP_EXISTING) }) { Text("Risolvi: mantieni esistente") }
                            Button(onClick = { onSetImportResolution(entry.key, ImportConflictResolution.USE_INCOMING) }) { Text("Risolvi: usa in arrivo") }
                            if (resolution != null) {
                                Button(onClick = { onRemoveImportResolution(entry.key) }) { Text("Rimuovi risoluzione") }
                            }
                        }
                    }
                }
                if (importPreflightState.hasDeclaredDocument) {
                    Button(onClick = { onClearImportDocument() }) { Text("Rimuovi documento import dichiarato") }
                }
                OutlinedTextField(
                    value = importDocText,
                    onValueChange = { importDocText = it },
                    label = { Text("Incolla qui il backup JSON da dichiarare per preflight e anteprima") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onSetImportDocument(importDocText) }) {
                    Text("Dichiara documento e mostra anteprima")
                }
                OutlinedTextField(
                    value = conflictKey,
                    onValueChange = { conflictKey = it },
                    label = { Text("Chiave di un conflitto da risolvere (come elencata sopra)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onSetImportResolution(conflictKey, ImportConflictResolution.KEEP_EXISTING) }) {
                    Text("Risolvi chiave: mantieni esistente")
                }
                Button(onClick = { onSetImportResolution(conflictKey, ImportConflictResolution.USE_INCOMING) }) {
                    Text("Risolvi chiave: usa in arrivo")
                }
                Button(onClick = { onSetImportConfirmed(!importPreflightState.explicitlyConfirmed) }) {
                    Text(if (importPreflightState.explicitlyConfirmed) "Revoca conferma esplicita" else "Conferma esplicitamente la decisione")
                }
                importPreflightState.savedMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
            }
            Text("VERIFICA UN BACKUP", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it; verifyMessage = null },
                label = { Text("Incolla qui il testo del backup") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { verifyMessage = onVerify(importText).message }) {
                Text("Verifica integrità")
            }
            Button(onClick = { onApplyImport(importText) { verifyMessage = it } }) {
                Text("Applica import (senza duplicati)")
            }
            verifyMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            Text("L'import applica solo backup integri e di EVO 4.0 (checksum verificato) e fonde i dati con quelli già presenti: record uguali saltati, diversi aggiornati, mai duplicati.",
                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
    }
}
