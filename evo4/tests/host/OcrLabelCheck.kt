import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Verifica host OCR etichette pasti/misure (P1-14): interpretazione
 * solo di cio' che e' scritto, campi assenti mai inventati, energia
 * solo kJ non convertita, incoerenze dichiarate, importazione solo
 * dopo conferma/correzione in revisione, persistenza tollerante.
 */
fun main() {
    val parsed = parseLabelLines(
        listOf(
            "Barretta proteica cioccolato",
            "Energia 850 kJ / 203 kcal",
            "Proteine 20 g",
            "Carboidrati 22,5 g",
            "di cui zuccheri 8 g",
            "Grassi 7 g",
            "di cui saturi 3,5 g",
            "Fibre 4 g",
            "Sale 0,4 g",
            "Porzione 60 g",
            "### ///",
            "",
        )
    )
    val c = parsed.candidate ?: error("candidato atteso: ${parsed.note}")
    check(c.name == "Barretta proteica cioccolato") { "nome: $c" }
    check(c.nutrients.kcalPer100 == 203.0) { "kcal accanto a kcal, non kJ: ${c.nutrients}" }
    check(c.nutrients.proteinG == 20.0 && c.nutrients.carbsG == 22.5 && c.nutrients.sugarsG == 8.0) { "macro: ${c.nutrients}" }
    check(c.nutrients.fatG == 7.0 && c.nutrients.saturatedFatG == 3.5 && c.nutrients.fiberG == 4.0 && c.nutrients.saltG == 0.4) { "grassi/fibre/sale: ${c.nutrients}" }
    check(c.nutrients.portionGrams == 60.0 && c.nutrients.presentCount == 8) { "porzione e conteggio: ${c.nutrients}" }
    check(c.status == LabelReviewStatus.PROPOSTA && parsed.unrecognizedLines == listOf("### ///")) { "stato/righe: $parsed" }

    // Nulla e' importabile prima della revisione
    check(importableLabelFood(c) == null) { "importabile senza revisione" }
    val confirmed = confirmLabelCandidate(c)
    check(confirmed.reason == null && confirmed.candidate!!.status == LabelReviewStatus.CONFERMATA) { "conferma: $confirmed" }
    check(importableLabelFood(confirmed.candidate)?.name == "Barretta proteica cioccolato") { "importabile dopo conferma" }
    check(confirmLabelCandidate(confirmed.candidate).reason != null) { "doppia conferma rifiutata" }

    // Campi assenti mai inventati; energia solo in kJ non convertita
    val kjOnly = parseLabelLines(listOf("Muesli", "Energia 1700 kJ", "Proteine 10 g"))
    check(kjOnly.candidate!!.nutrients.kcalPer100 == null && kjOnly.candidate.nutrients.proteinG == 10.0) { "kJ non convertito: $kjOnly" }
    check(kjOnly.unrecognizedLines == listOf("Energia 1700 kJ")) { "riga kJ conservata: $kjOnly" }
    check(parseLabelLines(listOf("Solo testo", "###")).candidate == null) { "nessun nutriente = nessun candidato" }
    check(buildLabelReviewState(null, emptyList()).statusText.contains("Nessuna etichetta letta")) { "vuoto onesto" }

    // Nome non letto: conferma rifiutata, correzione lo dichiara
    val noName = parseLabelLines(listOf("Energia 400 kcal", "Grassi 10 g")).candidate
    check(noName!!.name == null && confirmLabelCandidate(noName).reason!!.contains("correggi prima di confermare")) { "conferma senza nome rifiutata: $noName" }
    val named = correctLabelCandidate(noName, "Snack salato", noName.nutrients)
    check(named.reason == null && named.candidate!!.status == LabelReviewStatus.CORRETTA && importableLabelFood(named.candidate)?.name == "Snack salato") { "correzione con nome: $named" }
    check(correctLabelCandidate(noName, " ", noName.nutrients).reason != null) { "correzione senza nome rifiutata" }
    check(correctLabelCandidate(noName, "X", noName.nutrients.copy(kcalPer100 = 1200.0)).reason != null) { "correzione fuori intervallo rifiutata" }

    // Incoerenza dichiarata: zuccheri oltre i carboidrati blocca conferma e importazione
    val incoherent = parseLabelLines(listOf("Dolce", "Carboidrati 10 g", "Zuccheri 25 g")).candidate!!
    check(labelIncoherence(incoherent.nutrients)!!.contains("incoerente")) { "incoerenza rilevata" }
    check(confirmLabelCandidate(incoherent).reason!!.contains("incoerente") && importableLabelFood(incoherent) == null) { "incoerente non importabile" }
    val fixed = correctLabelCandidate(incoherent, "Dolce", incoherent.nutrients.copy(sugarsG = 5.0))
    check(fixed.reason == null && importableLabelFood(fixed.candidate) != null) { "incoerenza corretta in revisione: $fixed" }

    // Sale in mg: conversione di unita' scritta, dichiarata non stimata
    val saltMg = parseLabelLines(listOf("Cracker", "Sale 500 mg", "Energia 450 kcal")).candidate!!
    check(saltMg.nutrients.saltG == 0.5) { "sale mg->g: ${saltMg.nutrients}" }

    // Scarto: mai importato
    val discarded = discardLabelCandidate(c)
    check(discarded.candidate!!.status == LabelReviewStatus.SCARTATA && importableLabelFood(discarded.candidate) == null) { "scarto mai importato" }
    check(buildLabelReviewState(discarded.candidate, emptyList()).statusText.contains("scartata")) { "stato scarto" }

    // Persistenza roundtrip/tollerante
    check(parseLabelCandidate(serializeLabelCandidate(confirmed.candidate))?.nutrients == c.nutrients) { "roundtrip valori" }
    check(parseLabelCandidate(serializeLabelCandidate(confirmed.candidate))?.name == c.name) { "roundtrip nome" }
    check(parseLabelCandidate(serializeLabelCandidate(null)) == null && parseLabelCandidate(null) == null) { "parse vuoto" }
    check(parseLabelCandidate("riga-corrotta") == null && parseLabelCandidate("X|9999|0|0|0|0|0|0|0||PROPOSTA") == null) { "parse tollerante" }

    // Stato schermata (passo 96): revisione + importabile derivato, formattazione italiana
    val ui = buildOcrLabelUiState(confirmed.candidate, parsed.unrecognizedLines)
    check(ui.candidate == confirmed.candidate && ui.unrecognizedLines == parsed.unrecognizedLines) { "stato schermata espone candidato e righe" }
    check(ui.importable?.name == "Barretta proteica cioccolato" && ui.savedMessage == null) { "stato schermata importabile: $ui" }
    check(buildOcrLabelUiState(c, emptyList()).importable == null) { "stato schermata: proposta non importabile" }
    check(buildOcrLabelUiState(null, emptyList()).review.statusText.contains("Nessuna etichetta letta")) { "stato schermata vuoto onesto" }
    check(formatLabelNumber(203.0) == "203" && formatLabelNumber(22.5) == "22,5" && formatLabelNumber(0.4) == "0,4") { "formattazione numeri italiana" }

    // Salvataggio via store (passo 96): rilettura esatta di candidato e righe
    var storedCandidate: String? = null
    var storedLines: String? = null
    val store = object : OcrLabelStore {
        override fun readRaw(): String? = storedCandidate
        override fun writeRaw(raw: String) { storedCandidate = raw }
    }
    val linesStore = object : OcrLabelLinesStore {
        override fun readLinesRaw(): String? = storedLines
        override fun writeLinesRaw(raw: String) { storedLines = raw }
    }
    val persisted = persistLabelReview(store, linesStore, confirmed.candidate, parsed.unrecognizedLines, "salvato")
    check(persisted.savedMessage == "salvato" && parseLabelCandidate(store.readRaw())?.nutrients == c.nutrients) { "store candidato: rilettura valori" }
    check(parseLabelCandidate(store.readRaw())?.status == LabelReviewStatus.CONFERMATA) { "store candidato: rilettura stato" }
    check(parseLabelUnrecognized(linesStore.readLinesRaw()) == parsed.unrecognizedLines) { "store righe: rilettura esatta" }
    check(parseLabelUnrecognized(null).isEmpty() && parseLabelUnrecognized("").isEmpty()) { "righe vuote tolleranti" }

    println("OcrLabelCheck OK: interpretazione solo di cio' che e' scritto con campi assenti mai inventati e kJ non convertito, nome mancante e incoerenze dichiarate con rifiuti, importazione solo dopo conferma/correzione in revisione, persistenza roundtrip/tollerante")
    println("OcrLabelCheck OK: stato schermata con revisione e importabile derivato, numeri in formato italiano, salvataggio via store con rilettura di candidato e righe non riconosciute")
}
