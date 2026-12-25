import it.evoluzione.evo4.ui.formule.DeclaredCoefficient
import it.evoluzione.evo4.ui.formule.DeltaPreviewInputs
import it.evoluzione.evo4.ui.formule.FormulaCoefficientsSpec
import it.evoluzione.evo4.ui.formule.FormulasStore
import it.evoluzione.evo4.ui.formule.buildFormulasState
import it.evoluzione.evo4.ui.formule.buildFormulasUiState
import it.evoluzione.evo4.ui.formule.parseCoefficientValue
import it.evoluzione.evo4.ui.formule.parseCoefficients
import it.evoluzione.evo4.ui.formule.parsePreviewInputs
import it.evoluzione.evo4.ui.formule.persistFormulasData
import it.evoluzione.evo4.ui.formule.removeDeclaredCoefficient
import it.evoluzione.evo4.ui.formule.serializeCoefficients
import it.evoluzione.evo4.ui.formule.serializePreviewInputs
import it.evoluzione.evo4.ui.formule.setDeclaredCoefficient
import it.evoluzione.evo4.ui.formule.validatedPreviewInputs

fun main() {
    check(FormulaCoefficientsSpec.size == 3 && FormulaCoefficientsSpec.map { it.id }.distinct().size == 3) { "struttura: 3 coefficienti a id univoci" }
    val inputs = DeltaPreviewInputs(2000.0, 1800.0, 8000, 30)
    val baseline = listOf(
        DeclaredCoefficient("kcal_1000_passi", 40.0),
        DeclaredCoefficient("kcal_minuto_cardio", 8.0),
        DeclaredCoefficient("aggiustamento_fabbisogno", 0.0),
    )
    val modified = listOf(
        DeclaredCoefficient("kcal_1000_passi", 50.0),
        DeclaredCoefficient("kcal_minuto_cardio", 10.0),
        DeclaredCoefficient("aggiustamento_fabbisogno", -100.0),
    )
    // base: 1800 + 8*40 + 30*8 + 0 = 2360, delta -360; modificato: 1800 + 8*50 + 30*10 - 100 = 2400, delta -400; effetto -40
    val full = buildFormulasState(baseline, modified, inputs)
    check(full.complete && !full.applicationConnected && full.preview != null) { "scenario completo: ${full.statusText}" }
    check(full.preview!!.baselineRequirementKcal == 2360.0 && full.preview.modifiedRequirementKcal == 2400.0) { "fabbisogni anteprima calcolati a mano" }
    check(full.preview.baselineDeltaKcal == -360.0 && full.preview.modifiedDeltaKcal == -400.0 && full.preview.effectOnDeltaKcal == -40.0) { "effetto sul delta con segno unico" }
    check(full.coefficients.count { it.changed } == 3 && full.declaredBaseline == 3 && full.declaredModified == 3) { "tre coefficienti modificati dichiarati" }

    val same = buildFormulasState(baseline, baseline, inputs)
    check(same.complete && same.preview!!.effectOnDeltaKcal == 0.0 && same.coefficients.none { it.changed }) { "invariati: effetto zero dichiarato, mai nascosto" }

    val mixed = buildFormulasState(
        baseline + DeclaredCoefficient("kcal_1000_passi", 99.0) + DeclaredCoefficient("sconosciuto", 1.0),
        listOf(DeclaredCoefficient("kcal_1000_passi", 250.0), DeclaredCoefficient("kcal_minuto_cardio", 10.0)),
        inputs)
    check(!mixed.complete && mixed.duplicateIds == 1 && mixed.unknownIds == 1 && mixed.outOfRangeValues == 1) { "misto: duplicato/sconosciuto/fuori intervallo conteggiati: ${mixed.statusText}" }
    check(mixed.preview == null && mixed.coefficients.first { it.spec.id == "kcal_1000_passi" }.baselineValue == 40.0) { "misto: prima dichiarazione che vale, fuori intervallo mai limitato, anteprima bloccata dichiarata" }
    check(mixed.coefficients.first { it.spec.id == "kcal_1000_passi" }.modifiedValue == null) { "valore fuori intervallo = modificato NON dichiarato, mai clampato a 200" }

    val empty = buildFormulasState(emptyList(), emptyList(), null)
    check(!empty.complete && empty.preview == null && empty.coefficients.all { it.baselineValue == null && it.modifiedValue == null }) { "vuoto onesto: ${empty.statusText}" }
    val noInputs = buildFormulasState(baseline, modified, null)
    check(noInputs.preview == null && noInputs.previewBlockedReason!!.contains("dati del giorno mancanti")) { "senza dati del giorno: nessuna anteprima inventata" }
    val badInputs = buildFormulasState(baseline, modified, DeltaPreviewInputs(-1.0, 1800.0, 8000, 30))
    check(badInputs.preview == null && badInputs.previewBlockedReason!!.contains("non validi")) { "dati del giorno negativi: anteprima mai calcolata" }
    val partial = buildFormulasState(baseline, modified.drop(1), inputs)
    check(partial.preview == null && partial.declaredModified == 2 && partial.statusText.contains("l'anteprima richiede tutti i coefficienti")) { "parziale onesto 2/3 modificati: ${partial.statusText}" }

    check(parseCoefficients(serializeCoefficients(modified)) == modified) { "roundtrip coefficienti esatto" }
    check(parseCoefficients("Rotto|x\nkcal_1000_passi|50\nkcal_1000_passi|60\nsconosciuto|1\nkcal_minuto_cardio|10,5") ==
        listOf(DeclaredCoefficient("kcal_1000_passi", 50.0), DeclaredCoefficient("kcal_minuto_cardio", 10.5))) { "parse tollerante: corrotti/sconosciuti/duplicati saltati, virgola accettata, mai corretti" }
    check(parseCoefficients(null).isEmpty() && parseCoefficients("").isEmpty()) { "parse vuoto onesto" }
    check(parseCoefficientValue(" 12,5 ") == 12.5 && parseCoefficientValue("abc") == null && parseCoefficientValue("NaN") == null) { "parse singolo valore tollerante" }

    println("FormulasCheck OK: struttura 3 coefficienti con intervalli dichiarati, anteprima effetto delta calcolata a mano (fabbisogno 2360->2400, delta -360->-400, effetto -40) dai soli dati dichiarati e applicazione reale dichiarata non collegata, fuori intervallo/duplicati/sconosciuti rifiutati conteggiati mai limitati ne' mappati, vuoto e parziale onesti senza anteprime inventate, roundtrip e parse tollerante")

    // --- Passo 170: stato schermata, operazioni dichiarate, store ---
    val uiFull = buildFormulasUiState(baseline, modified, inputs)
    check(uiFull.formulas.complete && !uiFull.applicationConnected && uiFull.formulas.preview!!.effectOnDeltaKcal == -40.0) { "stato schermata completo dai soli dati dichiarati: ${uiFull.statusText}" }
    val uiEmpty = buildFormulasUiState(emptyList(), emptyList(), null)
    check(uiEmpty.formulas.preview == null && uiEmpty.inputs == null && !uiEmpty.applicationConnected) { "stato schermata vuoto onesto, mai anteprime presunte" }

    val setOk = setDeclaredCoefficient(emptyList(), DeclaredCoefficient("kcal_1000_passi", 40.0))
    check(setOk.reason == null && setOk.declared == listOf(DeclaredCoefficient("kcal_1000_passi", 40.0))) { "dichiarazione coefficiente accettata" }
    val setReplace = setDeclaredCoefficient(setOk.declared, DeclaredCoefficient("kcal_1000_passi", 45.0))
    check(setReplace.declared.size == 1 && setReplace.declared[0].value == 45.0) { "sostituzione in loco senza duplicati" }
    val setUnknown = setDeclaredCoefficient(setOk.declared, DeclaredCoefficient("sconosciuto", 1.0))
    check(setUnknown.reason != null && setUnknown.declared == setOk.declared) { "id sconosciuto rifiutato senza modifiche" }
    val setOut = setDeclaredCoefficient(setOk.declared, DeclaredCoefficient("kcal_minuto_cardio", 250.0))
    check(setOut.reason != null && setOut.declared == setOk.declared) { "fuori intervallo rifiutato senza modifiche, mai limitato" }
    val remAbsent = removeDeclaredCoefficient(setOk.declared, "kcal_minuto_cardio")
    check(remAbsent.reason != null && remAbsent.declared == setOk.declared) { "rimozione assente rifiutata" }
    val remOk = removeDeclaredCoefficient(setOk.declared, "kcal_1000_passi")
    check(remOk.reason == null && remOk.declared.isEmpty()) { "rimozione dichiarata accettata" }

    check(validatedPreviewInputs(inputs) == inputs && validatedPreviewInputs(DeltaPreviewInputs(2000.0, 1800.0, -1, 30)) == null) { "validazione dati del giorno: negativi rifiutati" }
    check(parsePreviewInputs(serializePreviewInputs(inputs)) == inputs && parsePreviewInputs(null) == null && parsePreviewInputs("rotto") == null && parsePreviewInputs("-1|1800|8000|30") == null) { "roundtrip dati del giorno e parse tollerante" }
    check(serializePreviewInputs(null) == "") { "serializzazione assente = vuota, mai inventata" }

    val mem = object : FormulasStore {
        var b: String? = null; var m: String? = null; var i: String? = null
        override fun readBaselineRaw(): String? = b
        override fun writeBaselineRaw(raw: String) { b = raw }
        override fun readModifiedRaw(): String? = m
        override fun writeModifiedRaw(raw: String) { m = raw }
        override fun readInputsRaw(): String? = i
        override fun writeInputsRaw(raw: String) { i = raw }
    }
    val persisted = persistFormulasData(mem, baseline, modified, inputs, "salvato di prova")
    check(persisted.savedMessage == "salvato di prova" && parseCoefficients(mem.readBaselineRaw()) == baseline &&
        parseCoefficients(mem.readModifiedRaw()) == modified && parsePreviewInputs(mem.readInputsRaw()) == inputs) { "salvataggio via store con rilettura esatta" }

    println("FormulasCheck OK (passo 170): stato schermata con anteprima derivata dai soli dati dichiarati e applicazione reale dichiarata non collegata, dichiarazioni con sconosciuto/fuori intervallo rifiutate senza modifiche e sostituzione in loco senza duplicati, rimozione con assente rifiutata, dati del giorno negativi rifiutati, salvataggio via store con rilettura esatta")
}
