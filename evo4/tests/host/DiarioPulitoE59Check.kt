import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.diario.*
import it.evoluzione.evo4.ui.foodchat.CHAT_INPUT_PLACEHOLDER

fun ck59(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DiarioPulitoE59Check: $msg") }

/**
 * E59 (lotto 787, quadro C.10): (a) segnaposto della pillola corto, su una
 * riga (la pillola vuota non si gonfia); (b) ad assunte 0 il Residuo NON
 * ridice l'obiettivo gia' in testata; (c) a Diario vuoto lo stato vuoto
 * invita alla forma scritta «come ieri» (I-DIA-02, mai chip).
 */
fun main() {
    ck59(CHAT_INPUT_PLACEHOLDER.length <= 16, "segnaposto corto: '$CHAT_INPUT_PLACEHOLDER'")
    ck59(!CHAT_INPUT_PLACEHOLDER.contains(","), "segnaposto senza esempi lunghi: '$CHAT_INPUT_PLACEHOLDER'")

    val empty = buildDiario("2026-12-27", DayDiary("2026-12-27", emptyList()), 2700.0)
    ck59(empty.emptyText != null && empty.emptyText.contains("come ieri"),
        "invito come ieri a diario vuoto: ${empty.emptyText}")
    ck59(empty.residualText == null, "niente residuo a diario vuoto: ${empty.residualText}")

    // Pasto presente ma 0 kcal (proposta non salvata / voci a zero):
    // il Residuo resterebbe l'intero obiettivo = doppione della testata.
    val zeroMeal = createMeal("z1", "2026-12-27", "lunch")!!
    val zeroDiary = DayDiary("2026-12-27", listOf(zeroMeal))
    ck59(buildDiario("2026-12-27", zeroDiary, 2700.0).residualText == null,
        "residuo soppresso ad assunte 0")

    val meal = addItem(createMeal("m1", "2026-12-27", "lunch")!!, "Riso", 100.0, "g", 500.0, 10.0, 60.0, 5.0)
    val diary = DayDiary("2026-12-27", listOf(meal))
    val st = buildDiario("2026-12-27", diary, 2700.0)
    ck59(st.residualText != null && st.residualText.contains("2.200"),
        "residuo vero con assunte > 0: ${st.residualText}")
    println("DiarioPulitoE59Check OK: pillola, residuo non doppione, come ieri visibile")
}
