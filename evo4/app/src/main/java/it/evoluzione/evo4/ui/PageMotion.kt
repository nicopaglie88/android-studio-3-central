package it.evoluzione.evo4.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Ingresso morbido di pagina: dissolvenza + lieve salita. Il
 * modifier e' solo grafico (graphicsLayer): non altera layout,
 * padding ne' inset di sistema (I-APP-01). Ogni superficie
 * principale monta fresca al cambio pagina (stati show* in
 * MainActivity), quindi l'animazione parte a ogni navigazione.
 */
@Composable
fun Modifier.pageEntryMotion(): Modifier {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(PageMotionLogic.ENTRY_MS), label = "pageEntryAlpha")
    val shiftDp by animateFloatAsState(
        targetValue = if (entered) 0f else PageMotionLogic.ENTRY_SHIFT_DP.toFloat(),
        animationSpec = tween(PageMotionLogic.ENTRY_MS), label = "pageEntryShift")
    return this.graphicsLayer {
        this.alpha = alpha
        translationY = shiftDp * density
    }
}
