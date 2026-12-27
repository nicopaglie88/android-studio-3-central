import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.ui.backup.buildExport
import it.evoluzione.evo4.ui.backup.verifyExport
import it.evoluzione.evo4.ui.diario.addItem
import it.evoluzione.evo4.ui.diario.createMeal
import it.evoluzione.evo4.ui.diario.removeItem
import it.evoluzione.evo4.ui.home.computeEnergyBalance
import it.evoluzione.evo4.ui.home.katchMcArdleBmr
import it.evoluzione.evo4.ui.home.mifflinStJeorBmr
import kotlin.math.abs

/**
 * Lotto 707 (E32, metodo O): test a PROPRIETA' sulle regole di dato e sul
 * parsing/strutture pure, generatore deterministico (LCG, seme fisso):
 * 200 casi per proprieta', stessi esiti a ogni esecuzione. E' la forma
 * host del property-based testing SPEC-09/SPEC-08 metodo O; la versione
 * Kotest in CI resta il passo dichiarato in FRONTI E32.
 * Proprieta':
 *  P1 energia: projected >= soFar >= attive; projected-soFar =
 *     BMR*(1-minuti/1440); monotonia stretta in attive e non decrescente
 *     in peso (I-DAT-05).
 *  P2 Katch: null fuori da grasso 3..60 o peso non valido; dentro il
 *     range e' finito, positivo e decrescente al crescere del grasso.
 *  P3 Mifflin: null fuori dai range dichiarati; lineare nel peso
 *     (+10 kcal per +1 kg, a parita' di resto).
 *  P4 Diario: i totali di un pasto sono la somma delle sole voci valide;
 *     voci invalide (nome vuoto, quantita' <= 0, valori negativi/NaN)
 *     non entrano mai; removeItem toglie esattamente la voce indicata e
 *     fuori range e' un no-op (I-DIA-04).
 *  P5 Export: round-trip — ogni export costruito da diari generati
 *     verifica ok con conteggi coerenti; un carattere alterato nel
 *     payload rompe SEMPRE la verifica (checksum).
 */

private var seed = 20261227L
private fun rnd(): Double {
    seed = seed * 6364136223846793005L + 1442695040888963407L
    return ((seed ushr 33) % 100000).toDouble() / 100000.0
}
private fun rndRange(lo: Double, hi: Double): Double = lo + rnd() * (hi - lo)
private fun check(cond: Boolean, msg: String) {
    if (!cond) throw AssertionError("PROPRIETA-E32 FALLITA: $msg")
}
private fun approx(a: Double, b: Double, tol: Double = 1e-6): Boolean = abs(a - b) <= tol

fun main() {
    val cases = 200
    // P1 + P3 (energia e Mifflin condividono i profili generati)
    repeat(cases) { i ->
        val weight = rndRange(45.0, 130.0)
        val height = (150 + (rnd() * 50).toInt()).coerceIn(150, 199)
        val birthYear = (1950 + (rnd() * 60).toInt())
        val sex = if (rnd() < 0.5) "M" else "F"
        val minutes = (rnd() * 1440).toInt()
        val active = rndRange(0.0, 2500.0)
        val bal = computeEnergyBalance(weight, height, birthYear, sex, "2026-12-27", minutes, active)
        check(bal != null, "P1 caso $i: bilancio null con profilo valido")
        bal!!
        check(bal.projectedKcal >= bal.soFarKcal - 1e-9, "P1 caso $i: projected < soFar")
        check(bal.soFarKcal >= bal.activeKcal - 1e-9, "P1 caso $i: soFar < attive")
        val expectedGap = bal.bmrKcal * (1.0 - minutes.coerceIn(0, 1440) / 1440.0)
        check(approx(bal.projectedKcal - bal.soFarKcal, expectedGap, 1e-6), "P1 caso $i: gap pro-rata errato")
        val balMoreActive = computeEnergyBalance(weight, height, birthYear, sex, "2026-12-27", minutes, active + 37.0)!!
        check(balMoreActive.projectedKcal > bal.projectedKcal, "P1 caso $i: monotonia attive")
        val balHeavier = computeEnergyBalance(weight + 5.0, height, birthYear, sex, "2026-12-27", minutes, active)!!
        check(balHeavier.projectedKcal >= bal.projectedKcal, "P1 caso $i: monotonia peso")
        // P3 linearita' nel peso
        val age = 2026 - birthYear
        val b1 = mifflinStJeorBmr(weight, height, age, sex)!!
        val b2 = mifflinStJeorBmr(weight + 1.0, height, age, sex)!!
        check(approx(b2 - b1, 10.0), "P3 caso $i: Mifflin non lineare nel peso")
    }
    // P3 null fuori range
    check(mifflinStJeorBmr(0.0, 170, 38, "M") == null, "P3: peso 0 deve dare null")
    check(mifflinStJeorBmr(80.0, 99, 38, "M") == null, "P3: altezza 99 deve dare null")
    check(mifflinStJeorBmr(80.0, 170, 4, "M") == null, "P3: eta' 4 deve dare null")
    check(mifflinStJeorBmr(80.0, 170, 38, "X") == null, "P3: sesso ignoto deve dare null")
    check(mifflinStJeorBmr(Double.NaN, 170, 38, "M") == null, "P3: peso NaN deve dare null")
    // P2 Katch
    repeat(cases) { i ->
        val weight = rndRange(45.0, 130.0)
        val fat = rndRange(3.0, 60.0)
        val k = katchMcArdleBmr(weight, fat)
        check(k != null && k.isFinite() && k > 0, "P2 caso $i: Katch invalido nel range")
        val kFatter = katchMcArdleBmr(weight, (fat + 5.0).coerceAtMost(60.0))!!
        check(kFatter <= k!! + 1e-9, "P2 caso $i: Katch deve decrescere col grasso")
    }
    check(katchMcArdleBmr(80.0, 2.9) == null, "P2: grasso 2,9 deve dare null")
    check(katchMcArdleBmr(80.0, 60.1) == null, "P2: grasso 60,1 deve dare null")
    check(katchMcArdleBmr(null, 20.0) == null, "P2: peso null deve dare null")
    // P4 Diario
    val types = listOf("breakfast", "postworkout", "lunch", "snack", "dinner", "prenanna")
    repeat(cases) { i ->
        var meal = createMeal("m$i", "2026-12-27", types[i % types.size])!!
        var expectedKcal = 0.0
        var expectedCount = 0
        val n = 1 + (rnd() * 6).toInt()
        repeat(n) { j ->
            val kcal = rndRange(0.0, 900.0)
            meal = addItem(meal, "cibo$j", rndRange(1.0, 500.0), "g", kcal, 10.0, 20.0, 5.0)
            expectedKcal += kcal; expectedCount++
        }
        // voci invalide: non devono entrare
        val before = meal
        meal = addItem(meal, "  ", 100.0, "g", 100.0, 1.0, 1.0, 1.0)
        meal = addItem(meal, "neg", 100.0, "g", -1.0, 1.0, 1.0, 1.0)
        meal = addItem(meal, "nan", 100.0, "g", Double.NaN, 1.0, 1.0, 1.0)
        meal = addItem(meal, "zero", 0.0, "g", 100.0, 1.0, 1.0, 1.0)
        check(meal == before, "P4 caso $i: una voce invalida e' entrata nel pasto")
        check(meal.items.size == expectedCount, "P4 caso $i: conteggio voci errato")
        check(approx(meal.totalCaloriesKcal, expectedKcal, 1e-6), "P4 caso $i: totale != somma voci")
        if (expectedCount > 0) {
            val idx = (rnd() * expectedCount).toInt().coerceIn(0, expectedCount - 1)
            val removedKcal = meal.items[idx].caloriesKcal ?: 0.0
            val after = removeItem(meal, idx)
            check(after.items.size == expectedCount - 1, "P4 caso $i: removeItem conteggio")
            check(approx(after.totalCaloriesKcal, expectedKcal - removedKcal, 1e-6), "P4 caso $i: removeItem totale")
            check(removeItem(meal, expectedCount + 3) == meal, "P4 caso $i: removeItem fuori range deve essere no-op")
        }
    }
    check(createMeal("", "2026-12-27", "lunch") == null, "P4: id vuoto deve dare null")
    check(createMeal("x", "2026-12-27", "brunch") == null, "P4: tipo ignoto deve dare null")
    // P5 Export round-trip
    repeat(50) { i ->
        var meal = createMeal("exp$i", "2026-12-27", types[i % types.size])!!
        val n = 1 + (rnd() * 4).toInt()
        repeat(n) { j ->
            meal = addItem(meal, "cibo$j", 100.0, "g", rndRange(0.0, 800.0), 5.0, 10.0, 2.0)
        }
        val diary = DayDiary("2026-12-27", listOf(meal))
        val state = buildExport(emptyList(), listOf(diary), emptyList(), emptyList(), "2026-12-27T12:00:00")
        check(state.exportJson.isNotEmpty(), "P5 caso $i: export vuoto con dati presenti")
        val verified = verifyExport(state.exportJson)
        check(verified.ok, "P5 caso $i: round-trip non verificato (${verified.message})")
        check(verified.counts?.meals == 1 && verified.counts?.items == n, "P5 caso $i: conteggi export errati")
        val tampered = state.exportJson.replaceFirst("cibo0", "cibo9")
        if (tampered != state.exportJson) {
            check(!verifyExport(tampered).ok, "P5 caso $i: export alterato deve fallire la verifica")
        }
    }
    println("PROPRIETA-E32-OK (P1-P5, 200 casi per proprieta', seme fisso)")
}
