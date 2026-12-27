import it.evoluzione.evo4.ui.home.katchMcArdleBmr
import it.evoluzione.evo4.ui.home.mifflinStJeorBmr
import kotlin.math.abs

/**
 * Lotto 702 (fronte E47, STUDIO) — caratterizzazione delle formule
 * BMR sui dati reali di Nicola (pesata 2026-12-25: 88,85 kg, grasso
 * BIA 22,7%; 169 cm; nato gennaio 1988 -> 38 anni al 2026-12-27).
 * Mifflin-St Jeor = primario attuale del motore (I-DAT-05);
 * Katch-McArdle = riscontro esistente (lotto 546); Ten-Haaf =
 * termine di confronto dello studio (formula da audit numeri
 * 2026-12-27, calcolata qui, NON nel motore). Nessuna sostituzione
 * del primario in questo lotto: la decisione richiede l'evidenza
 * del diario 14 giorni (peso stabile a intake noto).
 */
private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (cond) println("OK  $name") else { println("FAIL $name"); failures++ }
}

/** Ten-Haaf (atleti): 11,936xpeso + 587,728xaltezza(m) - 8,129xeta' + 191,027xsesso(M=1) + 29,279. */
private fun tenHaafBmr(weightKg: Double, heightM: Double, ageYears: Int, male: Boolean): Double =
    11.936 * weightKg + 587.728 * heightM - 8.129 * ageYears + (if (male) 191.027 else 0.0) + 29.279

fun main() {
    val weight = 88.85
    val fat = 22.7
    val mifflin = mifflinStJeorBmr(weight, 169, 38, "M")
    check("Mifflin sui dati reali = 1759,75", mifflin != null && abs(mifflin - 1759.75) < 0.01)

    val katch = katchMcArdleBmr(weight, fat)
    // Massa magra = 88,85 x (1 - 0,227) = 68,681 kg; 370 + 21,6 x 68,681 = 1853,51.
    check("Katch sui dati reali = 1853,51 circa", katch != null && abs(katch - 1853.51) < 0.5)

    val tenHaaf = tenHaafBmr(weight, 1.69, 38, true)
    check("Ten-Haaf sui dati reali = 1965,18 circa", abs(tenHaaf - 1965.18) < 0.5)

    // Scarti dichiarati nello studio (riferimento: Zepp misura 1863-1878).
    check("Katch-Mifflin = +93,8 circa (+5,3%)", katch != null && mifflin != null && abs((katch - mifflin) - 93.76) < 0.6)
    check("Ten-Haaf-Mifflin = +205,4 circa (+11,7%)", mifflin != null && abs((tenHaaf - mifflin) - 205.43) < 0.6)
    check("Katch dentro la banda Zepp 1863-1878 a -10/-25", katch != null && (1863.0 - katch) in 5.0..30.0)

    if (failures > 0) { println("BmrStudioE47Check: $failures FAIL"); kotlin.system.exitProcess(1) }
    println("BmrStudioE47Check: ALL OK")
}
