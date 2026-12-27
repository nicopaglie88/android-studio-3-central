import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients
import it.evoluzione.evo4.ui.ocrlabel.parseLabelLines
import it.evoluzione.evo4.ui.ocrlabel.validateLabelNutrients
import kotlin.math.abs

/**
 * Lotto 710 (E32, metodo O): test a PROPRIETA' sul parsing etichette
 * (I-DAT-06), generatore deterministico (LCG, seme fisso), 200 casi:
 *  P-L1 tabelle IT generate (valori in range) -> parseLabelLines
 *     recupera ESATTAMENTE i valori scritti;
 *  P-L2 mescolare le righe nutriente non cambia i nutrienti letti;
 *  P-L3 la virgola decimale vale come il punto;
 *  P-L4 forma frammentata (nutriente e valore su righe separate,
 *     forma reale ML Kit dei vasetti curvi) = forma unita;
 *  P-L5 validateLabelNutrients: valori in range -> null; un valore
 *     fuori range (proteine > 100 g) -> rifiuto dichiarato.
 */
private var seed = 20261227L
private fun rnd(): Double {
    seed = seed * 6364136223846793005L + 1442695040888963407L
    return ((seed ushr 33) % 100000).toDouble() / 100000.0
}
private fun check(cond: Boolean, msg: String) {
    if (!cond) throw AssertionError("PROPRIETA-ETICHETTE FALLITA: $msg")
}
private fun eq(a: Double?, b: Double?) =
    (a == null && b == null) || (a != null && b != null && abs(a - b) < 1e-9)

fun main() {
    val cases = 200
    repeat(cases) { i ->
        val kcal = (50 + rnd() * 800).toInt().toDouble()
        val prot = (rnd() * 400).toInt() / 10.0
        val carbs = (rnd() * 700).toInt() / 10.0
        val fat = (rnd() * 600).toInt() / 10.0
        val salt = (rnd() * 50).toInt() / 10.0
        fun fmt(v: Double, comma: Boolean): String {
            val s = if (v == v.toInt().toDouble()) v.toInt().toString()
                    else String.format(java.util.Locale.US, "%.1f", v)
            return if (comma) s.replace('.', ',') else s
        }
        fun lines(comma: Boolean, fragmented: Boolean): List<String> {
            val rows = mutableListOf<String>()
            fun row(name: String, value: String) {
                if (fragmented) { rows += name; rows += value } else rows += "$name $value"
            }
            row("Energia", "${fmt(kcal, comma)} kcal")
            row("Proteine", "${fmt(prot, comma)} g")
            row("Carboidrati", "${fmt(carbs, comma)} g")
            row("Grassi", "${fmt(fat, comma)} g")
            row("Sale", "${fmt(salt, comma)} g")
            return listOf("Prodotto Prova") + rows
        }
        val base = parseLabelLines(lines(comma = false, fragmented = false)).candidate?.nutrients
        check(base != null, "P-L1 caso $i: nessun candidato")
        check(eq(base!!.kcalPer100, kcal) && eq(base.proteinG, prot) && eq(base.carbsG, carbs) &&
              eq(base.fatG, fat) && eq(base.saltG, salt),
              "P-L1 caso $i: valori diversi dagli scritti: $base vs $kcal/$prot/$carbs/$fat/$salt")
        // P-L2 ordine delle righe nutriente (il nome resta in testa)
        val src = lines(false, false)
        val shuffled = listOf(src.first()) + src.drop(1).shuffled(java.util.Random(1000L + i))
        val n2 = parseLabelLines(shuffled).candidate?.nutrients
        check(n2 == base, "P-L2 caso $i: ordine cambia i nutrienti: $n2 vs $base")
        // P-L3 virgola decimale
        val n3 = parseLabelLines(lines(comma = true, fragmented = false)).candidate?.nutrients
        check(n3 == base, "P-L3 caso $i: virgola != punto: $n3 vs $base")
        // P-L4 frammentata = unita
        val n4 = parseLabelLines(lines(comma = false, fragmented = true)).candidate?.nutrients
        check(n4 == base, "P-L4 caso $i: frammentata != unita: $n4 vs $base")
        // P-L5 validazione
        check(validateLabelNutrients(base) == null, "P-L5 caso $i: in-range rifiutato")
        check(validateLabelNutrients(LabelNutrients(kcal, 150.0, carbs, null, fat, null, null, salt, null)) != null,
              "P-L5 caso $i: proteine 150 g non rifiutate")
    }
    println("ProprietaEtichetteE32Check OK ($cases casi x P-L1..P-L5)")
}
