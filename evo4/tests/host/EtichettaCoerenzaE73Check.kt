// Lotto 814 (E73 T6-17 + E74 T6-19, collaudo chat 6 su 1031,
// 2026-12-28): test di regressione scritto PRIMA della correzione
// (metodo N; fughe registrate in REGISTRO-FUGHE il 2026-12-28).
// T6-17: numero OCR spezzato («Proteine 1» + «1,0 g») -> P 1,0
// salvato in silenzio. Contromisura: coerenza energetica Atwater —
// la tabella incoerente NON viene proposta (stop onesto).
// T6-19: riga orario/simboli («22:21», «O°») diventata nome alimento.
import it.evoluzione.evo4.ui.foodchat.*
import it.evoluzione.evo4.ui.ocrlabel.*

fun main() {
    // Caso di campo: skyr Milbona, valori veri per 100 g:
    // 62 kcal - P 11,0 - C 4,0 - G 0,2 (Atwater: 61,8 ≈ 62).
    val goodLines = listOf(
        "Skyr Milbona", "Valori nutrizionali",
        "Energia 259 kJ / 62 kcal", "Grassi 0,2 g", "Proteine 11,0 g", "Carboidrati 4,0 g",
    )
    val good = classifyPhotoBlocks(goodLines)
    check(good.kind == PhotoPhotoKind.LABEL) { "tabella corretta deve essere LABEL: ${good.kind}" }
    check(good.label!!.nutrients.proteinG == 11.0) { "proteine corrette: ${good.label!!.nutrients}" }
    check(good.label!!.name == "Skyr Milbona") { "nome vero conservato: ${good.label!!.name}" }
    check(labelEnergyIncoherence(good.label!!.nutrients) == null) {
        "tabella corretta non incoerente: ${labelEnergyIncoherence(good.label!!.nutrients)}" }

    // Parse spezzato di campo: il numero «11,0» arriva come
    // «Proteine 1» + riga «1,0 g» -> P 1,0, energia incoerente.
    val brokenLines = listOf(
        "Valori nutrizionali",
        "Energia 259 kJ / 62 kcal", "Grassi 0,2 g", "Proteine 1", "1,0 g", "Carboidrati 4,0 g",
    )
    val brokenParsed = parseLabelLines(brokenLines)
    check(brokenParsed.candidate!!.nutrients.proteinG == 1.0) {
        "premessa del guasto: P spezzate = 1,0: ${brokenParsed.candidate!!.nutrients}" }
    check(labelEnergyIncoherence(brokenParsed.candidate!!.nutrients) != null) {
        "energia incoerente deve essere dichiarata: ${brokenParsed.candidate!!.nutrients}" }
    check(labelIncoherence(brokenParsed.candidate!!.nutrients) != null) {
        "la revisione OCR deve bloccare l'import incoerente" }
    val broken = classifyPhotoBlocks(brokenLines)
    check(broken.kind == PhotoPhotoKind.LABEL_UNREADABLE) {
        "tabella incoerente NON proposta in chat (stop onesto): ${broken.kind}" }

    // T6-19: le righe orario/simboli non sono un nome.
    val tsLines = listOf(
        "22:21", "O°", "Valori nutrizionali",
        "Energia 259 kJ / 62 kcal", "Grassi 0,2 g", "Proteine 11,0 g", "Carboidrati 4,0 g",
    )
    val tsParsed = parseLabelLines(tsLines)
    check(tsParsed.candidate!!.name == null) {
        "nome da orario/simboli deve essere null: ${tsParsed.candidate!!.name}" }
    val tsCls = classifyPhotoBlocks(tsLines)
    check(tsCls.kind == PhotoPhotoKind.LABEL && tsCls.label!!.name == null) {
        "classificazione senza nome spurio: ${tsCls.label}" }
    check(!isPlausibleNameLine("O°")) { "«O°» non e' un nome" }
    check(!isPlausibleNameLine("22:21")) { "un orario non e' un nome" }
    check(isPlausibleNameLine("Skyr Milbona")) { "nome vero plausibile" }
    check(isPlausibleNameLine("Farina avena")) { "nome vero plausibile" }
    check(packagingNameFromLines(listOf("22:21 O°", "Skyr")) == "Skyr") {
        "nome confezione salta la riga orario: ${packagingNameFromLines(listOf("22:21 O°", "Skyr"))}" }

    // Energia: tolleranza non deve bocciare etichette normali con
    // arrotondamenti (es. 100 kcal dichiarate, Atwater 92).
    val rounded = LabelNutrients(100.0, 10.0, 10.0, null, 1.3, null, null, null, null)
    check(labelEnergyIncoherence(rounded) == null) {
        "arrotondamenti normali non incoerenti: ${labelEnergyIncoherence(rounded)}" }
    // Senza tutti i macro o senza kcal: nessun giudizio inventato.
    val partial = LabelNutrients(62.0, 11.0, null, null, null, null, null, null, null)
    check(labelEnergyIncoherence(partial) == null) { "dati parziali: nessun giudizio" }
    println("EtichettaCoerenzaE73Check OK: coerenza energetica + nome plausibile (T6-17/T6-19)")
}
