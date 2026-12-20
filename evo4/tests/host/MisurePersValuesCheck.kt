import it.evoluzione.evo4.ui.misurepers.*

/**
 * Verifica host valori misure personalizzate: registrazione solo via
 * definizione attiva e validazione dichiarata, idempotenza per
 * clientId, vista giornaliera deterministica (ultimo registrato),
 * payload motore dati ordinato, persistenza roundtrip/tollerante.
 */
fun main() {
    val defs = parseDefinitions(serializeDefinitions(listOf(
        CustomMeasureDef("giro_vita", "Giro vita", MeasureCategory.CORPO, "cm",
            MeasureValueType.DECIMALE, decimals = 1, minValue = 40.0, maxValue = 200.0),
        CustomMeasureDef("serie_giorno", "Serie al giorno", MeasureCategory.PRESTAZIONE, "n",
            MeasureValueType.INTERO, decimals = 0, minValue = 0.0, maxValue = 50.0),
    )))
    check(defs.size == 2) { "definizioni di prova: $defs" }
    val day = 20434L // 2025-12-15 circa, solo valore di prova > 0

    // Registrazione valida con virgola italiana
    val r1 = addMeasureValue(emptyList(), defs, "v1", "GIRO_VITA", day, "82,5", 1000L)
    check(r1.added && r1.reason == null && r1.values.size == 1 && r1.values[0].value == 82.5 && r1.values[0].code == "giro_vita") { "registrazione valida: $r1" }

    // Replay stesso clientId: nessun duplicato, dichiarato
    val replay = addMeasureValue(r1.values, defs, "v1", "giro_vita", day, "83,0", 2000L)
    check(!replay.added && replay.values.size == 1 && replay.reason!!.contains("nessun duplicato")) { "replay idempotente: $replay" }

    // Rifiuti dichiarati
    check(addMeasureValue(r1.values, defs, " ", "giro_vita", day, "80", 1L).reason!!.contains("Identificativo")) { "clientId vuoto rifiutato" }
    check(addMeasureValue(r1.values, defs, "v2", "assente", day, "80", 1L).reason!!.contains("non trovata")) { "codice sconosciuto rifiutato" }
    check(addMeasureValue(r1.values, defs, "v2", "giro_vita", 0L, "80", 1L).reason!!.contains("Giorno")) { "giorno invalido rifiutato" }
    check(addMeasureValue(r1.values, defs, "v2", "giro_vita", day, "80", 0L).reason!!.contains("Istante")) { "istante invalido rifiutato" }
    check(addMeasureValue(r1.values, defs, "v2", "giro_vita", day, "300", 1L).reason!!.contains("fuori intervallo")) { "fuori intervallo rifiutato dalla definizione" }
    check(addMeasureValue(r1.values, defs, "v2", "giro_vita", day, "82,55", 1L).reason!!.contains("Troppi decimali")) { "decimali eccessivi rifiutati" }
    val off = setDefinitionActive(defs, "giro_vita", false).defs
    check(addMeasureValue(r1.values, off, "v2", "giro_vita", day, "80", 1L).reason!!.contains("disattivata")) { "definizione disattivata rifiuta nuovi valori" }

    // Stesso giorno, secondo valore: storico completo, giornaliero = ultimo registrato
    val r2 = addMeasureValue(r1.values, defs, "v2", "giro_vita", day, "82,0", 3000L)
    check(r2.added && r2.values.size == 2) { "secondo valore stesso giorno: $r2" }
    check(historyFor(r2.values, "giro_vita").map { it.clientId } == listOf("v2", "v1")) { "storico ordinato per registrazione decrescente" }
    check(latestValue(r2.values, "giro_vita")!!.clientId == "v2") { "ultimo valore = piu' recente" }
    check(latestValue(r2.values, "serie_giorno") == null) { "nessun valore = null, mai inventato" }
    val daily = dailyPoints(r2.values)
    check(daily.size == 1 && daily[0].value == 82.0) { "vista giornaliera: un punto, ultimo registrato: $daily" }

    // Giorno diverso + altra misura: payload deterministico per codice/giorno
    val r3 = addMeasureValue(r2.values, defs, "v3", "serie_giorno", day + 1, "12", 4000L)
    val r4 = addMeasureValue(r3.values, defs, "v4", "giro_vita", day + 1, "81,5", 5000L)
    val payload = buildSyncPayload(r4.values)
    check(payload == listOf(
        MeasureSyncPoint("giro_vita", day, 82.0),
        MeasureSyncPoint("giro_vita", day + 1, 81.5),
        MeasureSyncPoint("serie_giorno", day + 1, 12.0),
    )) { "payload motore dati deterministico: $payload" }

    // Stato onesto
    check(buildValuesState(emptyList()).statusText.contains("Nessun valore")) { "stato vuoto onesto" }
    val stato = buildValuesState(r4.values)
    check(stato.totalValues == 4 && stato.codesWithValues == 2 && stato.dailyPointCount == 3 && stato.syncNote.contains("non e' ancora attiva")) { "stato valori: $stato" }

    // Persistenza: roundtrip esatto; corrotte/duplicate/codici invalidi saltati
    val round = parseMeasureValues(serializeMeasureValues(r4.values))
    check(round == r4.values) { "roundtrip esatto: $round" }
    check(parseMeasureValues(null).isEmpty() && parseMeasureValues("").isEmpty()) { "assenza = nessun valore" }
    val tollerante = parseMeasureValues("riga-corrotta\n" + serializeMeasureValues(r4.values) + "\n" +
        serializeMeasureValues(r4.values) + "\nv9|BAD CODE|1|1.0|1\nv8|giro_vita|0|80.0|1\nv7|giro_vita|10|abc|1")
    check(tollerante.size == 4) { "corrotte, duplicate, codici/giorni/valori invalidi saltati: $tollerante" }

    println("MisurePersValuesCheck OK: registrazione solo via definizione attiva con validazione dichiarata, " +
        "idempotenza per clientId senza duplicati, storico completo con vista giornaliera deterministica, " +
        "payload motore dati ordinato, persistenza roundtrip/tollerante")
}
