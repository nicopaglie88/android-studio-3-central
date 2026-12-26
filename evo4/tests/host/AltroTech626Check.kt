import it.evoluzione.evo4.ui.altro.ALTRO_GROUP_LABEL
import it.evoluzione.evo4.ui.altro.ALTRO_PRIMARY_LABELS
import it.evoluzione.evo4.ui.altro.buildAltroState
import it.evoluzione.evo4.ui.altro.routeFor
import java.io.File

fun ck626(cond: Boolean, msg: String) { if (!cond) throw AssertionError("AltroTech626Check: $msg") }

/**
 * Lotto 626 (audit ottimizzazioni 2026-12-26 13:51, voce 3): il
 * catalogo secondario di Altro (35 voci-strumento) vive sotto UNA
 * sola area «Strumenti e diagnostica»; davanti restano solo le 4
 * voci d'uso vero; nessuna voce eliminata, tutte con rotta reale.
 */
fun main() {
    ck626(ALTRO_GROUP_LABEL == "Strumenti e diagnostica", "etichetta area tecnica: $ALTRO_GROUP_LABEL")
    val state = buildAltroState(localDays = 3, planCount = 2)
    ck626(state.primaryEntries.map { it.label } == ALTRO_PRIMARY_LABELS,
        "davanti solo le voci d'uso: ${state.primaryEntries.map { it.label }}")
    ck626(state.primaryEntries.size == 4, "4 voci davanti: ${state.primaryEntries.size}")
    ck626(state.groupedEntries.size == 35, "35 voci in area tecnica: ${state.groupedEntries.size}")
    ck626(state.entries.size == 39, "catalogo completo invariato: ${state.entries.size}")
    ck626(state.groupedEntries.all { routeFor(it) != null }, "ogni voce tecnica ha la sua schermata")
    ck626(state.groupedEntries.map { it.label }.toSet().size == 35, "nessun doppione in area tecnica")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/altro/AltroScreen.kt").readText()
    ck626(screen.contains("ALTRO_GROUP_LABEL"), "la schermata usa l'etichetta di logica")
    ck626(!screen.contains("Altre sezioni"), "vecchia etichetta sparita dalla schermata")
    println("AltroTech626Check OK")
}
