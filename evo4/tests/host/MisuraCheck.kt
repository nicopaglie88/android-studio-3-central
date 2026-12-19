import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.misura.*

/**
 * Verifica host Misura/Acqua (foglio rapido «+»): peso -> record reale
 * weight_kg con virgola IT e range 30–300, sostituzione stesso giorno sulla
 * chiave naturale; acqua -> aggiunta ml sommata al totale water_liters di
 * oggi, range 50–3.000 ml; rifiuti senza scrittura; nota onesta.
 */
fun main() {
    val date = "2026-12-19"

    // Peso valido, virgola IT e punto.
    val w = weightRecord(date, "82,4")!!
    check(w.parameterCode == "weight_kg" && w.recordDate == date && w.valueNumeric == 82.4 &&
        w.unit == "kg" && w.source == "app") { "record peso: $w" }
    check(weightRecord(date, "82.4")!!.valueNumeric == 82.4) { "punto ammesso" }
    check(weightRecord(date, " 80 ")!!.valueNumeric == 80.0) { "spazi ripuliti" }

    // Sostituzione stesso giorno: stessa chiave naturale, un solo record.
    val w2 = weightRecord(date, "82,9")!!
    check(w.naturalKey == w2.naturalKey) { "stessa chiave naturale: ${w.naturalKey} vs ${w2.naturalKey}" }
    val store = mutableMapOf<String, DailyValueRecord>()
    store[w.naturalKey] = w; store[w2.naturalKey] = w2
    check(store.size == 1 && store.values.single().valueNumeric == 82.9) { "replay/correzione senza duplicati: $store" }

    // Peso rifiutato: vuoto, testo, fuori range, NaN.
    for (bad in listOf("", "abc", "29,9", "300,1", "NaN", "0")) {
        check(weightRecord(date, bad) == null) { "peso '$bad' doveva essere rifiutato" }
    }
    check(weightRecord("", "82,4") == null) { "data vuota rifiutata" }
    check(weightRecord(date, "30") != null && weightRecord(date, "300") != null) { "estremi inclusi" }

    // Acqua: aggiunta sommata all'esistente; senza esistente = sola aggiunta.
    val a1 = waterRecord(date, null, "250")!!
    check(a1.parameterCode == "water_liters" && a1.valueNumeric == 0.25 && a1.unit == "L" && a1.source == "app") {
        "prima aggiunta: $a1"
    }
    val a2 = waterRecord(date, a1.valueNumeric, "500")!!
    check(a2.valueNumeric == 0.75) { "somma al totale: $a2" }
    check(a2.naturalKey == a1.naturalKey) { "acqua stessa chiave naturale del giorno" }

    // Acqua rifiutata: non intera, fuori range, vuota.
    for (bad in listOf("", "abc", "49", "3001", "250,5", "-250")) {
        check(waterRecord(date, null, bad) == null) { "acqua '$bad' doveva essere rifiutata" }
    }
    check(waterRecord(date, null, "50") != null && waterRecord(date, null, "3000") != null) { "estremi acqua inclusi" }

    // Stato da snapshot reale: valori presenti e assenti onesti.
    val snap = DaySnapshot.from(listOf(w, a2), date)
    val state = buildMisuraState(snap)
    check(state.weightKg == 82.4 && state.waterLiters == 0.75) { "stato: $state" }
    check(state.weightLabel.contains("82,4 kg") && state.waterLabel.contains("0,75 L")) {
        "label: ${state.weightLabel} / ${state.waterLabel}"
    }
    val empty = buildMisuraState(DaySnapshot.from(emptyList(), date))
    check(empty.weightKg == null && empty.waterLiters == null &&
        empty.weightLabel.startsWith("Nessuna") && empty.waterLabel.startsWith("Nessuna")) {
        "vuoto onesto: $empty"
    }
    check(NOTE_UNAVAILABLE_TEXT.contains("non ancora disponibile")) { "nota dichiarata: $NOTE_UNAVAILABLE_TEXT" }

    println("MisuraCheck OK: peso weight_kg 82,4 con sostituzione stesso giorno senza duplicati, range 30-300 e rifiuti, acqua water_liters 250+500 ml = 0,75 L sommata, range 50-3000 ml e rifiuti, stato vuoto onesto, nota dichiarata non disponibile")
}
