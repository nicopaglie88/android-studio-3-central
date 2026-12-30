package it.yoghi.control

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.yoghi.control.core.Fascia

// YOGHI — struttura di navigazione (lotti L2b/L2/L4, costruzione in corso).
// Regole applicate:
// - Apertura = HOME-CRUSCOTTO (SPECIFICHE §8, direzione Nicola 09:44, forma approvata 09:47).
// - Barra di scelta SEMPRE SOTTO, stile EVO, in TUTTE le schermate (SPECIFICHE §0,
//   requisito Nicola 2026-12-30 10:00). Nessuna barra di scelta in alto.
// - Insets di sistema SEMPRE al contenitore radice (targetSdk 35+ edge-to-edge).
// - LED onesti: finché una fonte vera non è collegata, il LED è GRIGIO
//   («stato non ancora letto») — mai verde/rosso dipinti (SPECIFICHE §8, semantica R1).
// Codice scritto, NON compilato: la compilazione è affidata alla prima build CI (L0).

private enum class Schermata { HOME, REMOTE, AGGIORNAMENTI, PRESIDI, SVILUPPATORE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) { YoghiApp() }
                }
            }
        }
    }
}

@Composable
private fun YoghiApp() {
    var schermata by remember { mutableStateOf(Schermata.HOME) }
    Scaffold(
        bottomBar = {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                NavigationBar(modifier = Modifier.weight(1f)) {
                    NavigationBarItem(
                        selected = schermata == Schermata.HOME,
                        onClick = { schermata = Schermata.HOME },
                        icon = { Text("⌂") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = schermata == Schermata.AGGIORNAMENTI,
                        onClick = { schermata = Schermata.AGGIORNAMENTI },
                        icon = { Text("↓") },
                        label = { Text("Aggiornamenti") }
                    )
                    NavigationBarItem(
                        selected = schermata == Schermata.PRESIDI,
                        onClick = { schermata = Schermata.PRESIDI },
                        icon = { Text("●") },
                        label = { Text("Presidi") }
                    )
                }
                // Accesso sviluppatore: icona separata, in grigio a riposo (R1).
                IconButton(onClick = { schermata = Schermata.SVILUPPATORE }) {
                    Text("🔧", color = Color.Gray)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when (schermata) {
                Schermata.HOME -> HomeCruscotto(onOpen = { schermata = it })
                Schermata.REMOTE -> TestoFonteNonCollegata(
                    "Yoghi Remote",
                    "Stato da /presidi (Guardia: ultimo contatto e fascia) finché il canale locale L-EXT4 non è consegnato; schermata completa a canale presente (SPECIFICHE §8)."
                )
                Schermata.AGGIORNAMENTI -> TestoFonteNonCollegata(
                    "Aggiornamenti",
                    "Elenco dal manifesto GET /aggiornamenti (L-EXT1 attivo); collegamento lettura in costruzione (L2). Nessun dato mostrato finché non è letto dalla fonte."
                )
                Schermata.PRESIDI -> TestoFonteNonCollegata(
                    "Presidi",
                    "Voci da GET /presidi (L-EXT2 attivo); collegamento lettura in costruzione (L4). Nessun dato mostrato finché non è letto dalla fonte."
                )
                Schermata.SVILUPPATORE -> TestoFonteNonCollegata(
                    "Sviluppatore",
                    "Accesso PIN/biometria e tab per sistema: lotto L5. Nessuna funzione attiva in questa build di costruzione."
                )
            }
        }
    }
}

/** Quadrone home: tutta larghezza, ~72 dp (misura tecnica mockup 47), LED + nome + stato in parole. */
@Composable
private fun Quadrone(nome: String, statoTesto: String, fascia: Fascia, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clickable(onClick = onClick),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(
                        when (fascia) {
                            Fascia.VERDE -> Color(0xFF2E7D32)
                            Fascia.AMBRA -> Color(0xFFF9A825)
                            Fascia.ROSSO -> Color(0xFFC62828)
                            Fascia.GRIGIO -> Color.Gray
                        }
                    )
            )
            Spacer(Modifier.size(12.dp))
            Column {
                Text(nome, style = MaterialTheme.typography.titleMedium)
                Text(statoTesto, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            }
        }
    }
}

@Composable
private fun HomeCruscotto(onOpen: (Schermata) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Componenti v1 (SPECIFICHE §8): elenco estendibile come il registro app.
        Quadrone("Yoghi Remote", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.REMOTE) }
        Quadrone("Aggiornamenti", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.AGGIORNAMENTI) }
        Quadrone("Presidi", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.PRESIDI) }
    }
}

@Composable
private fun TestoFonteNonCollegata(titolo: String, dettaglio: String) {
    Column {
        Text(titolo, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(8.dp))
        Text(dettaglio)
    }
}
