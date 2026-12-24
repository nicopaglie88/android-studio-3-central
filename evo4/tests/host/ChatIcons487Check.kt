import it.evoluzione.evo4.ui.foodchat.*

/** Passo 487: ingressi chat alimenti come ICONE SENZA SCRITTE —
 *  (a) esattamente tre ingressi icona (fotocamera, immagine, microfono),
 *  (b) nessuna etichetta di testo visibile, nome solo in contentDescription,
 *  (c) area di tocco >= 48dp, (d) azioni invariate dal passo 485
 *  (un tap = l'azione parte), (e) «Analizza» resta una scritta. */
fun main() {
    check(CHAT_INPUT_ICON_SPECS.size == 3) { "tre ingressi icona: ${CHAT_INPUT_ICON_SPECS.size}" }
    check(CHAT_INPUT_ICON_SPECS.map { it.iconName } == listOf("PhotoCamera", "Image", "Mic")) {
        "icone Material attese: ${CHAT_INPUT_ICON_SPECS.map { it.iconName }}" }
    check(CHAT_INPUT_ICON_SPECS.map { it.contentDescription } ==
        listOf("Fotocamera", "Foto / screen", "Microfono")) {
        "descrizioni accessibili conservano il nome: ${CHAT_INPUT_ICON_SPECS.map { it.contentDescription }}" }
    CHAT_INPUT_ICON_SPECS.forEach { spec ->
        check(!spec.showsTextLabel) { "nessuna scritta visibile per ${spec.source}" }
        check(spec.touchTargetDp >= 48) { "area di tocco >= 48dp per ${spec.source}: ${spec.touchTargetDp}" }
        check(spec.action == chatInputActionFor(spec.source)) {
            "azione invariata per ${spec.source}: ${spec.action} vs ${chatInputActionFor(spec.source)}" }
        check(spec.action != ChatInputAction.NONE) { "azione reale per ${spec.source}" }
    }
    check(CHAT_ANALYZE_LABEL == "Analizza") { "Analizza resta una scritta" }
    println("ChatIcons487Check OK")
}
