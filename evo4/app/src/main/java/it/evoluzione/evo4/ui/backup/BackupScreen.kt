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
                 onApplyImport: (String, (String) -> Unit) -> Unit = { _, _ -> }) {
    var importText by remember { mutableStateOf("") }
    var verifyMessage by remember { mutableStateOf<String?>(null) }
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
