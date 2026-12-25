import it.evoluzione.evo4.ui.guidachat.*

/**
 * Lotto 580 — audit A11 residuo, strato LOGICA di Guida chat:
 * i testi di stato mostrati in schermata (passi, bozza, testo
 * complessivo) e i motivi di rifiuto sono in linguaggio utente,
 * senza le formule interne «mai presunto / NON dichiarato /
 * mai inventato» e senza «NON completo / NON collegato».
 * Conteggi, esiti e completezza invariati.
 */
fun main() {
    val banned = listOf("mai presunto", "mai presunta", "mai inventat", "mai stimat", "mai corrett",
        "mai mappat", "NON dichiarato", "NON dichiarata", "NON completo", "NON collegato", "N/D onesti")
    val empty = buildChatGuideState(DeclaredChatProposal(), emptyList())
    val full = buildChatGuideState(
        DeclaredChatProposal("lunch", "Riso", 200.0, "g", 700.0, 12.0, 90.0, 20.0, reviewConfirmed = true),
        listOf("etichette_campi", "target_48dp", "conferma_esplicita"))
    val mixed = buildChatGuideState(
        DeclaredChatProposal("xyz", "", -5.0, "g", -1.0, null, null, null, reviewConfirmed = false),
        listOf("etichette_campi", "etichette_campi", "sconosciuto"))
    val texts = empty.steps.map { it.statusText } + full.steps.map { it.statusText } + mixed.steps.map { it.statusText } +
        listOf(empty.statusText, full.statusText, mixed.statusText,
            full.draft?.statusText ?: "", empty.draftBlockedReason ?: "", mixed.draftBlockedReason ?: "")
    texts.forEach { txt -> banned.forEach { b -> check(!txt.contains(b)) { "testo guida chat contiene ancora «$b»: $txt" } } }
    check(empty.statusText.contains("guida non ancora completa")) { "vuoto: incompletezza detta in chiaro" }
    check(mixed.steps.first { it.spec.id == "pasto" }.statusText.contains("sconosciuto, non accettato")) { "pasto sconosciuto detto in chiaro" }
    check(mixed.steps.first { it.spec.id == "valori" }.statusText.contains("non valide")) { "kcal non valide dette in chiaro" }
    check(full.draft != null && full.draft!!.statusText.contains("non entra da sola")) { "limite inserimento Diario detto in chiaro" }
    check(full.complete && !full.diaryInsertionConnected && empty.steps.none { it.complete }) { "conteggi ed esiti invariati dopo la pulizia testi" }
    val sep = setDeclaredChatProposal(DeclaredChatProposal(), DeclaredChatProposal(foodName = "a|b"))
    check(sep.reason != null && !sep.reason!!.contains("mai")) { "motivo rifiuto campo in linguaggio utente: ${sep.reason}" }
    val unk = addDeclaredA11y(emptyList(), "xyz")
    check(unk.reason != null && !unk.reason!!.contains("mai")) { "motivo rifiuto requisito in linguaggio utente: ${unk.reason}" }
    println("UserTexts580Check OK: testi di stato della logica Guida chat in linguaggio utente, conteggi ed esiti invariati")
}
