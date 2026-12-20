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
                 onClearJsonSchemaDocument: () -> Unit = {}) {
    var importText by remember { mutableStateOf("") }
    var verifyMessage by remember { mutableStateOf<String?>(null) }
    var sheetName by remember { mutableStateOf("") }
    var sheetHeaders by remember { mutableStateOf("") }
    var sheetRows by remember { mutableStateOf("") }
    var schemaDocText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Backup / Export", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
            if (state.exportJson.isNotEmpty()) {
                Text("EXPORT COMPLETO (JSON, con checksum)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    SelectionContainer {
                        Text(state.exportJson, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                }
            }
            if (excelState != null) {
                Text("EXPORT EXCEL MULTISCHEDA (PIANO DICHIARATO)", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
