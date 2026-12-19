package it.evoluzione.evo4.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Schermata di dettaglio generica (passi/corpo/diario/andamento): testata con
 * il riepilogo e una riga per dato. Tutta la logica/testi in DetailLogic.kt,
 * verificati su host; qui solo rendering con i token SPEC-HOME.
 */
@Composable
fun DetailScreen(state: DetailState, onBack: () -> Unit) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text(state.title, style = MaterialTheme.typography.headlineSmall, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.SurfaceAlt).padding(18.dp),
            ) {
                Text(state.header, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
            }
            state.emptyText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            state.rows.forEach { row ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.label, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Text(row.value, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    }
                    row.note?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
            }
        }
    }
}
