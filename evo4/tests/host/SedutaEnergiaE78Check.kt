import it.evoluzione.evo4.ui.seduta.*
import kotlin.math.abs

/**
 * Lotto 830 (E78, metodo chat 5 2026-12-28 09:58 — vincolante):
 * test scritti PRIMA della logica.
 * - Cardio Keytel 2005 minuto-per-minuto, FLEX sotto 90 bpm, copertura;
 * - TRIMP Banister (mai sui Pesi: qui solo la funzione cardio);
 * - Pesi MET Compendium 2024 con scelta codice dichiarata;
 * - etichette oneste: «presunte ±30%» / «stima Fitbit», mai «bruciate».
 * Riscontri veri dal metodo (FC media come approssimazione):
 * Nicola 88,8 kg, 38 anni, M, BMR Mifflin 1.759.
 */
fun main() {
    val w = 88.8; val age = 38; val bmr = 1759.0

    // KEYTEL a FC costante 150 per 60 min: EE/min = (-55,0969 + 0,6309*150
    // + 0,1988*88,8 + 0,2017*38) / 4,184 = 64,8385/4,184 ≈ 15,497 kcal/min
    // → ~930 kcal in 60 min; copertura 1,0; metodo Keytel.
    val r1 = cardioKeytel(CardioKeytelInput(List(60) { 150.0 }, w, age, true, bmr, null))
    check(r1 != null && r1.metodo == "Keytel") { "r1 metodo: $r1" }
    check(abs(r1!!.kcal - 929.8) < 3.0) { "r1 kcal: ${r1.kcal}" }
    check(abs(r1.copertura - 1.0) < 1e-9) { "r1 copertura: ${r1.copertura}" }
    check(r1.testo.contains("presunte ±30%")) { "r1 etichetta: ${r1.testo}" }
    check(!r1.testo.contains("bruciate", ignoreCase = true)) { "r1 mai bruciate" }

    // FLEX: FC 80 (<90) per 30 min → sola quota basale 1759/1440*30 ≈ 36,6.
    val r2 = cardioKeytel(CardioKeytelInput(List(30) { 80.0 }, w, age, true, bmr, null))
    check(r2 != null && abs(r2.kcal - 36.65) < 0.6) { "r2 basale: $r2" }

    // COPERTURA <50%: 10 minuti reali su 60 → niente Keytel; con stima
    // Fitbit 357 → ripiego dichiarato «stima Fitbit»; senza → null.
    val serie = List(60) { if (it < 10) 150.0 else null }
    val r3 = cardioKeytel(CardioKeytelInput(serie, w, age, true, bmr, 357.0))
    check(r3 != null && r3.metodo == "Fitbit" && r3.kcal == 357.0) { "r3 ripiego: $r3" }
    check(r3!!.testo.contains("stima Fitbit")) { "r3 etichetta: ${r3.testo}" }
    check(cardioKeytel(CardioKeytelInput(serie, w, age, true, bmr, null)) == null) { "r3 senza ripiego = null" }

    // BUCO <=3 min interpolato (copertura resta calcolata sui reali);
    // buco >3 min: minuti stimati alla FC media, copertura dichiarata.
    val buco = MutableList<Double?>(20) { 140.0 }; buco[5] = null; buco[6] = null
    val r4 = cardioKeytel(CardioKeytelInput(buco, w, age, true, bmr, null))
    check(r4 != null && abs(r4.copertura - 0.9) < 1e-9 && r4.kcal > 0) { "r4 buco: $r4" }

    // Punti fuori fascia (30 bpm, 250 bpm) scartati: non contano copertura.
    val sporca = List(10) { 150.0 } + listOf(30.0, 250.0)
    val r5 = cardioKeytel(CardioKeytelInput(sporca, w, age, true, bmr, null))
    check(r5 != null && abs(r5.copertura - 10.0 / 12.0) < 1e-9) { "r5 scarti: $r5" }

    // TRIMP: cresce con FC e durata; FCmax Tanaka(38) = 181.
    check(abs(fcMaxTanaka(38) - 181.4) < 0.01) { "tanaka: ${fcMaxTanaka(38)}" }
    val tLow = cardioTrimp(List(30) { 120.0 }, 60.0, null, 38)
    val tHigh = cardioTrimp(List(30) { 160.0 }, 60.0, null, 38)
    check(tHigh > tLow && tLow > 0) { "trimp monotono: $tLow vs $tHigh" }

    // PESI MET: esempio del metodo — 88,8 kg, 61 min, default 3,5 MET
    // → 3,5*3,5*88,8/200*61 ≈ 331,8 kcal, codice 02054, «presunte ±30%».
    val p1 = pesiMet(PesiMetInput(61.0, w, 12886.0, listOf("Hack squat", "Leg press"), false))
    check(p1.codice == "02054" && abs(p1.met - 3.5) < 1e-9) { "p1 codice: $p1" }
    check(abs(p1.kcal - 331.8) < 1.5) { "p1 kcal: ${p1.kcal}" }
    check(p1.testo.contains("presunte ±30%")) { "p1 etichetta: ${p1.testo}" }

    // Dominanti squat/stacco (>=50% del volume) → 02052 5,0 MET.
    val p2 = pesiMet(PesiMetInput(60.0, w, 10000.0, listOf("Squat", "Stacco"), false,
        volumePerEsercizio = mapOf("Squat" to 6000.0, "Stacco" to 4000.0)))
    check(p2.codice == "02052" && abs(p2.met - 5.0) < 1e-9) { "p2 codice: $p2" }

    // Circuito dichiarato → 02055 5,8 MET. Senza kg → default con nota.
    val p3 = pesiMet(PesiMetInput(45.0, w, 0.0, listOf("Circuito"), true))
    check(p3.codice == "02055" && abs(p3.met - 5.8) < 1e-9) { "p3 codice: $p3" }
    val p4 = pesiMet(PesiMetInput(60.0, w, null, listOf("Panca"), false))
    check(p4.codice == "02054" && p4.testo.contains("senza carichi")) { "p4 nota: $p4" }

    // SFORZO PESI: volume + densita; sRPE solo se RPE presente.
    val s1 = pesiSforzoLines(12886.0, 61.0, null)
    check(s1.any { it.contains("12.886 kg") } && s1.any { it.contains("densità") }) { "sforzo: $s1" }
    check(s1.none { it.contains("sRPE") }) { "sRPE assente senza RPE: $s1" }
    val s2 = pesiSforzoLines(12886.0, 61.0, 7.0)
    check(s2.any { it.contains("sRPE") && it.contains("427") }) { "sRPE 7*61=427: $s2" }
    println("SEDUTA-ENERGIA-E78-OK")
}
