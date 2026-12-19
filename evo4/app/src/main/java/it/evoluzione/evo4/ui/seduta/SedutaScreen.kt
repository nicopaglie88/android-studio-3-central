package it.evoluzione.evo4.ui.seduta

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
 * Dettaglio seduta in corso: esercizi con le serie; tocco su una serie =
 * completata/non completata (persistito subito dal ViewModel in Room);
 * pulsante di chiusura attivo solo con almeno una serie completata.
 * Solo rendering: testi/stati da SedutaLogic (verificata su host), token SPEC.
 */
@Composable
fun SedutaScreen(
    state: SedutaState,
    onBack: () -> Unit = {},
    onToggleSet: (exercisePosition: Int, setPosition: Int) -> Unit = { _, _ -> },
    onClose: () -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text(state.header, style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.SurfaceAlt).padding(18.dp),
            ) {
                Text(state.progressText, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                state.volumeText?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            state.exercises.forEach { block ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(block.name, style = MaterialTheme.typography.titleMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text(block.progressText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    block.restText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    block.sets.forEach { row ->
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !state.isClosed) {
                                onToggleSet(row.exercisePosition, row.setPosition)
                            },
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (row.completed) "✓ ${row.label}" else "○ ${row.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (row.completed) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = if (row.completed) FontWeight.Bold else FontWeight.Normal)
                            Text(row.detailText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
                        }
                    }
                    block.volumeText?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
            }
            if (state.exercises.isEmpty()) {
                Text("Seduta senza esercizi", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (state.canClose) EvoTokens.Primary else EvoTokens.Surface)
                    .clickable(enabled = state.canClose) { onClose() }.padding(18.dp),
            ) {
                Text(if (state.isClosed) "Seduta completata" else "Chiudi seduta",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.canClose) EvoTokens.Bg else EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(state.closeHint, style = MaterialTheme.typography.bodySmall,
                    color = if (state.canClose) EvoTokens.Bg else EvoTokens.SilverDim)
            }
        }
    }
}
