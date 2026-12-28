package it.evoluzione.evo4.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Lotto 808 (E68, V4-03): azione primaria di salvataggio con un CORPO
 * da pulsante — prima «Salva», «Salva obiettivi» e i fratelli erano
 * testo-link (Text + clickable, nessun fondo ne' area di tocco da
 * pulsante) e la chat 4 li ha misurati deboli/sotto la piega sulla
 * 1017. Un solo componente per tutte le superfici: pulsante Material3
 * a tutta larghezza, etichetta invariata, callback del chiamante.
 */
@Composable
fun SaveActionButton(label: String, fillWidth: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier) {
        Text(label)
    }
}
