package it.evoluzione.evo4.ui.storici

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Storici» (SPEC-HOME §2.8): misure, pasti e allenamenti completati
 * dai dati locali. Solo rendering: testi e righe da StoriciLogic (host-verificata).
 */
@Composable
fun StoriciScreen(state: StoriciUiState, onBack: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Storici", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
            state.sections.forEach { section ->
                Text(section.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim)
                if (section.rows.isEmpty()) {
                    Text(section.emptyText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
                } else {
                    section.rows.forEach { row ->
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
    }
}
