import it.evoluzione.evo4.ui.misura.*

/**
 * Lotto 556 — propagazione della regola bozza locale del lotto 554
 * (guasto provato sul campo 2026-12-25 sulla build 852: i campi
 * cancellavano il testo non salvato quando lo stato salvato veniva
 * ripubblicato) alle altre due schermate con la stessa classe di guasto:
 * - Misura/Acqua: campi legati a remember(state.weightKg/waterLiters) —
 *   sequenza guida: digita il peso -> il salvataggio dell'acqua ricarica
 *   lo snapshot e ripubblica lo stato -> il peso digitato RESTA; poi
 *   «Salva pesata» produce il record reale dai valori della bozza.
 */
fun main() {
    // --- Misura: bozza iniziale vuota, come da disegno schermata ---
    val misura0 = draftsFromMisuraState(MisuraState("2026-12-25", 88.8, 1.25))
    check(misura0.weight == "" && misura0.waterMl == "") { "bozza Misura iniziale deve essere vuota: $misura0" }

    // Digita peso e acqua, poi lo stato salvato viene ripubblicato
    // (snapshot ricaricato con valori diversi): la bozza vince.
    val misuraTyped = misura0.copy(weight = "88,4", waterMl = "250")
    val misuraAfter = misuraDraftsAfterSavedState(misuraTyped, MisuraState("2026-12-25", 90.1, 1.5))
    check(misuraAfter == misuraTyped) { "bozza Misura sovrascritta dallo stato ripubblicato: $misuraAfter" }

    // Il salvataggio usa la bozza: record reali con la semantica esistente.
    val wRec = weightRecord("2026-12-25", misuraAfter.weight)
    check(wRec != null && wRec.valueNumeric == 88.4 && wRec.parameterCode == WEIGHT_CODE) { "record peso da bozza errato: $wRec" }
    val aRec = waterRecord("2026-12-25", 1.25, misuraAfter.waterMl)
    check(aRec != null && aRec.valueNumeric == 1.5 && aRec.parameterCode == WATER_CODE) { "record acqua da bozza errato: $aRec" }

    // Sezione orari silenziosi rimossa col lotto 937 (area rimossa, scheda n. 24).

    println("FIELD-DRAFT-556 OK")
}
