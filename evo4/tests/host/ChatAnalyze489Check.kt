import it.evoluzione.evo4.ui.foodchat.*

/** Passo 489: tasto «Analizza» nella chat alimenti —
 *  (a) scritta «Analizza» invariata, (b) CENTRATO orizzontalmente,
 *  (c) in GRASSETTO, (d) resta un'azione testuale di conferma
 *  (non un'icona, non un ingresso della mappa icone del 487). */
fun main() {
    check(CHAT_ANALYZE_SPEC.label == "Analizza") { "etichetta: ${CHAT_ANALYZE_SPEC.label}" }
    check(CHAT_ANALYZE_SPEC.label == CHAT_ANALYZE_LABEL) { "etichetta coerente con la costante" }
    check(CHAT_ANALYZE_SPEC.centered) { "Analizza deve essere centrato" }
    check(CHAT_ANALYZE_SPEC.bold) { "Analizza deve essere in grassetto" }
    check(CHAT_ANALYZE_SPEC.isTextAction) { "Analizza resta una scritta/azione testuale" }
    check(CHAT_INPUT_ICON_SPECS.none { it.contentDescription == CHAT_ANALYZE_LABEL }) {
        "Analizza non deve comparire tra gli ingressi icona" }
    println("ChatAnalyze489Check OK")
}
