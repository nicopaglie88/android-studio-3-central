import it.evoluzione.evo4.ui.misurepers.*

/**
 * Verifica host area Misure personalizzate (P1-09): definizione con
 * nome/codice/categoria/unita'/tipo, codice normalizzato e riservati
 * rifiutati, duplicato rifiutato, disattivazione senza cancellazione,
 * validazione valori per tipo/intervallo/decimali con rifiuti dichiarati,
 * filtro deterministico, persistenza roundtrip/tollerante.
 */
fun main() {
    val giro = CustomMeasureDef(" Giro_Vita ", "Giro vita", MeasureCategory.CORPO, "cm",
        MeasureValueType.DECIMALE, decimals = 1, minValue = 40.0, maxValue = 200.0)

    // Creazione: codice normalizzato minuscolo
    val r1 = addDefinition(emptyList(), giro)
    check(r1.reason == null && r1.defs.size == 1 && r1.defs[0].code == "giro_vita") { "creazione normalizzata: $r1" }

    // Rifiuti dichiarati
    check(addDefinition(r1.defs, giro.copy(code = "giro_vita")).reason!!.contains("gia' in uso")) { "duplicato rifiutato" }
    check(addDefinition(emptyList(), giro.copy(code = "weight_kg")).reason!!.contains("riservato")) { "codice riservato rifiutato" }
    check(addDefinition(emptyList(), giro.copy(code = "1bad")).reason!!.contains("Codice non valido")) { "codice con cifra iniziale rifiutato" }
    check(addDefinition(emptyList(), giro.copy(code = "ok_code", name = " ")).reason!!.contains("Nome mancante")) { "nome vuoto rifiutato" }
    check(addDefinition(emptyList(), giro.copy(code = "ok_code", unit = "")).reason!!.contains("Unita' mancante")) { "unita' vuota rifiutata" }
    check(addDefinition(emptyList(), giro.copy(code = "ok_code", minValue = 10.0, maxValue = 10.0)).reason!!.contains("minimo")) { "intervallo vuoto rifiutato" }
    check(addDefinition(emptyList(), giro.copy(code = "ok_code", valueType = MeasureValueType.PERCENTUALE, minValue = 0.0, maxValue = 120.0)).reason!!.contains("0-100")) { "percentuale oltre 100 rifiutata" }
    check(addDefinition(emptyList(), giro.copy(code = "ok_code", decimals = 9)).reason!!.contains("Decimali")) { "decimali eccessivi rifiutati" }

    // Intero: decimali forzati a 0 in normalizzazione
    val serie = addDefinition(r1.defs, CustomMeasureDef("serie_giorno", "Serie al giorno", MeasureCategory.PRESTAZIONE, "n",
        MeasureValueType.INTERO, decimals = 3, minValue = 0.0, maxValue = 50.0))
    check(serie.reason == null && serie.defs[1].decimals == 0) { "intero con decimali azzerati: $serie" }
    val defs = serie.defs

    // Validazione valori
    val vita = defs[0]
    check(validateMeasureValue(vita, "82,5").value == 82.5) { "virgola italiana accettata" }
    check(validateMeasureValue(vita, "82,55").reason!!.contains("Troppi decimali")) { "decimali eccessivi rifiutati, mai troncati" }
    check(validateMeasureValue(vita, "10").reason!!.contains("fuori intervallo")) { "sotto minimo rifiutato" }
    check(validateMeasureValue(vita, "abc").reason!!.contains("non numerico")) { "non numerico rifiutato" }
    check(validateMeasureValue(vita, " ").reason!!.contains("mancante")) { "vuoto rifiutato" }
    val intera = defs[1]
    check(validateMeasureValue(intera, "12").value == 12.0) { "intero accettato" }
    check(validateMeasureValue(intera, "12,5").reason!!.contains("intero")) { "decimale su misura intera rifiutato" }

    // Disattivazione: definizione conservata, nuovi valori rifiutati, codice ignoto dichiarato
    val dis = setDefinitionActive(defs, "GIRO_VITA", false)
    check(dis.reason == null && dis.defs.size == 2 && !dis.defs[0].active) { "disattivazione conserva la definizione: $dis" }
    check(validateMeasureValue(dis.defs[0], "80").reason!!.contains("disattivata")) { "valore su disattivata rifiutato" }
    check(setDefinitionActive(defs, "assente", true).reason!!.contains("non trovata")) { "codice ignoto dichiarato" }
    val riatt = setDefinitionActive(dis.defs, "giro_vita", true)
    check(riatt.defs[0].active) { "riattivazione possibile" }

    // Filtro deterministico: categoria, testo, solo attive, ordinamento per categoria/nome
    check(filterDefinitions(defs).size == 2) { "nessun filtro = tutte" }
    check(filterDefinitions(defs, MeasureCategory.CORPO).size == 1) { "filtro categoria" }
    check(filterDefinitions(defs, query = "SERIE").size == 1) { "filtro testo su nome" }
    check(filterDefinitions(dis.defs, activeOnly = true).size == 1) { "solo attive esclude le disattivate" }

    // Stato: vuoto onesto, conteggi, tutte disattivate dichiarato
    check(buildMisurePersState(emptyList()).statusText.contains("Nessuna misura")) { "vuoto onesto" }
    val stato = buildMisurePersState(defs)
    check(stato.totalCount == 2 && stato.activeCount == 2 && stato.countsByCategory[MeasureCategory.CORPO] == 1) { "conteggi stato: $stato" }
    val tutteOff = buildMisurePersState(setDefinitionActive(dis.defs, "serie_giorno", false).defs)
    check(tutteOff.activeCount == 0 && tutteOff.statusText.contains("tutte disattivate")) { "stato tutte disattivate dichiarato" }
    check(categoryLabel(MeasureCategory.RECUPERO) == "Recupero" && valueTypeLabel(MeasureValueType.PERCENTUALE) == "Percentuale") { "etichette" }

    // Persistenza: roundtrip esatto; corrotte/duplicate/riservate saltate, mai inventate
    val round = parseDefinitions(serializeDefinitions(defs))
    check(round == defs) { "roundtrip esatto: $round" }
    check(parseDefinitions(null).isEmpty() && parseDefinitions("").isEmpty()) { "assenza = nessuna definizione" }
    val tollerante = parseDefinitions("riga-corrotta\n" + serializeDefinitions(defs) + "\n" + serializeDefinitions(defs) +
        "\nweight_kg|Peso|CORPO|kg|DECIMALE|1|0.0|300.0|1" +
        "\nz9|Nome|CATEGORIA|u|DECIMALE|1|0.0|9.0|1")
    check(tollerante.size == 2) { "corrotte, duplicate, riservate e enum ignoti saltati: $tollerante" }

    // Schermata (passo 69): stato con filtro preservato e salvataggio via store in memoria
    val memStore = object : MisurePersStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val salvato = persistDefinitions(memStore, defs, MeasureCategory.CORPO, "giro", false, "salvato")
    check(salvato.savedMessage == "salvato" && salvato.filterCategory == MeasureCategory.CORPO && salvato.filterQuery == "giro" && salvato.visibleDefinitions.size == 1) { "stato schermata con filtro preservato: $salvato" }
    check(parseDefinitions(memStore.raw) == defs) { "store in memoria: rilettura = definizioni salvate" }
    val disattivato = persistDefinitions(memStore, dis.defs, message = "off")
    check(!parseDefinitions(memStore.raw)[0].active && disattivato.activeCount == 1) { "disattivazione persistita via store" }

    // Schermata valori (passo 73): stato con valori/storico, date e salvataggio via store valori
    val vals = listOf(
        CustomMeasureValue("v1", "giro_vita", 20434L, 82.5, 1000L),
        CustomMeasureValue("v2", "giro_vita", 20435L, 82.0, 2000L),
    )
    check(parseMeasureDay("2025-12-15") == 20437L) { "data ISO parsata: ${parseMeasureDay("2025-12-15")}" }
    check(parseMeasureDay("15/12/2025") == parseMeasureDay("2025-12-15")) { "data italiana = ISO stesso giorno" }
    check(parseMeasureDay("non-data") == null && parseMeasureDay("") == null) { "data invalida = null dichiarato" }
    check(formatMeasureDay(parseMeasureDay("2025-12-15")!!) == "15/12/2025") { "formattazione giorno dd/MM/yyyy" }
    check(formatMeasureValue(82.0) == "82" && formatMeasureValue(82.5) == "82,5") { "formattazione valore italiana" }
    val conValori = buildMisurePersState(defs, values = vals)
    check(conValori.valuesState.totalValues == 2 && conValori.valuesState.dailyPointCount == 2 &&
        conValori.selectedValueCode == "giro_vita" && conValori.historyValues.map { it.clientId } == listOf("v2", "v1")) {
        "stato schermata con valori e storico della selezionata: $conValori" }
    val memValues = object : MisurePersValuesStore {
        var raw: String? = null
        override fun readValuesRaw(): String? = raw
        override fun writeValuesRaw(raw: String) { this.raw = raw }
    }
    val salvatoVal = persistMeasureValues(memValues, vals, defs, selectedValueCode = "giro_vita", message = "valore salvato")
    check(salvatoVal.savedMessage == "valore salvato" && parseMeasureValues(memValues.raw) == vals &&
        salvatoVal.historyValues.size == 2) { "salvataggio valori via store: rilettura = valori salvati" }

    println("MisurePersCheck OK: definizione nome/codice/categoria/unita'/tipo con codice normalizzato, " +
        "riservati e duplicati rifiutati, disattivazione senza cancellazione, validazione valori per " +
        "tipo/intervallo/decimali con rifiuti dichiarati, filtro deterministico, persistenza roundtrip/tollerante e salvataggio via store")
}
