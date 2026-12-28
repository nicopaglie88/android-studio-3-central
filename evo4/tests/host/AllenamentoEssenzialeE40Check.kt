import java.io.File

fun ckE40b(cond: Boolean, msg: String) { if (!cond) throw AssertionError("AllenamentoEssenzialeE40Check: $msg") }

/**
 * Lotto 729 (fronte E40-b, direttiva di Nicola 2026-12-27 15:43,
 * piano RICERCA-E40-ESSENZIALE): Allenamento essenziale —
 * in facciata restano ripresa, tre quadrati, proposta e
 * monitoraggio; «LE ALTRE GIORNATE», «Ultime sedute» e «Gestione»
 * stanno dietro UNA voce «Altro ›» (spostati, non rimossi, R2);
 * il dialogo «Iniziare la giornata?» è UNO solo, condiviso da
 * proposta e altre giornate (prima due copie identiche).
 */
fun main() {
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    // Facciata essenziale: gli elementi quotidiani restano.
    ckE40b(screen.contains("▶ AVVIA"), "proposta con AVVIA in facciata")
    ckE40b(screen.contains("Cambia giornata"), "Cambia giornata in facciata")
    ckE40b(screen.contains("TipoSelector") && screen.contains("selectedTipo"), "selettore tipo in facciata (lotto 871 K3/K4: sostituisce i tre quadrati, R19 in manifesto 871-872)")
    ckE40b(screen.contains("GymHomeLogic.monitorRowText"), "monitoraggio compatto in facciata")
    ckE40b(screen.contains("Tocca per riprendere"), "ripresa seduta in facciata")
    // Progressive disclosure: UNA voce Altro, sezioni dietro showMore.
    ckE40b(screen.contains("var showMore by remember"), "stato showMore presente")
    ckE40b(screen.contains("\"Tutti gli allenamenti ›\""), "voce Tutti gli allenamenti presente (lotto 871: rinomina di Altro, mockup 34)")
    ckE40b(screen.contains("if (showMore && others.isNotEmpty())"), "altre giornate dietro Altro")
    ckE40b(screen.contains("if (showMore && state.recentCompleted.isNotEmpty())"), "ultime sedute dietro Altro")
    ckE40b(screen.contains("if (showMore) {"), "gestione dietro Altro")
    // Nulla rimosso: le sezioni spostate esistono ancora nel codice.
    ckE40b(screen.contains("LE ALTRE GIORNATE"), "altre giornate conservate")
    ckE40b(screen.contains("Ultime sedute"), "ultime sedute conservate")
    ckE40b(screen.contains("Gestione: Schede e esercizi ›"), "gestione conservata")
    ckE40b(screen.contains("onEditPlans()"), "rotta gestione invariata")
    ckE40b(screen.contains("onStartDay(theo.planId, day.position)"), "avvio giornata invariato")
    // Dialogo di conferma giornata UNICO (dedup lotto 729).
    val dialogs = screen.split("Iniziare la giornata?").size - 1
    ckE40b(dialogs == 1, "un solo dialogo 'Iniziare la giornata?' (trovati $dialogs)")
    ckE40b(!screen.contains("var confirmStart"), "stato confirmStart rimosso (dedup)")
    ckE40b(!screen.contains("var confirmOther"), "stato confirmOther rimosso (dedup)")
    ckE40b(!screen.contains("confirmOther = day") && !screen.contains("confirmOther = null"), "nessun uso dello stato confirmOther")
    ckE40b(screen.contains("var confirmDay by remember"), "stato unico confirmDay")
    println("AllenamentoEssenzialeE40Check OK")
}
