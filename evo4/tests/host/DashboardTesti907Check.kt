import it.evoluzione.evo4.ui.home.DashboardTilesLogic
import it.evoluzione.evo4.ui.home.buildWeekSparkline
import java.time.LocalDate

/** Lotto 907 (E92, scheda n. 14): contesti Dashboard in forma BREVE —
 *  stessi numeri della forma lunga, dicitura abbreviata dichiarata,
 *  lunghezza sotto il tetto della tessera (niente ellissi a metà parola). */
fun main() {
    val end = LocalDate.of(2026, 12, 29)
    val rise = buildWeekSparkline(end, listOf("2026-12-23" to 88.8, "2026-12-26" to 89.2, "2026-12-29" to 89.7))
    val drop = buildWeekSparkline(end, listOf("2026-12-23" to 90.1, "2026-12-26" to 89.9, "2026-12-29" to 89.7))
    val flat = buildWeekSparkline(end, listOf("2026-12-23" to 88.8, "2026-12-26" to 88.8, "2026-12-29" to 88.8))
    val scarce = buildWeekSparkline(end, listOf("2026-12-29" to 88.8))
    // Forma breve esatta.
    check(DashboardTilesLogic.weightContextText(rise) == "+0,9 kg · 7 gg") { "aumento breve: ${DashboardTilesLogic.weightContextText(rise)}" }
    check(DashboardTilesLogic.weightContextText(drop) == "−0,4 kg · 7 gg") { "calo breve: ${DashboardTilesLogic.weightContextText(drop)}" }
    check(DashboardTilesLogic.weightContextText(flat) == "0 kg · 7 gg") { "pari breve: ${DashboardTilesLogic.weightContextText(flat)}" }
    check(DashboardTilesLogic.weightContextText(scarce) == "—") { "storico scarso = trattino onesto" }
    // Numeri invariati: la cifra della forma breve e' quella della lunga.
    listOf(rise, drop, flat).forEach { s ->
        val numLong = DashboardTilesLogic.weightVariationText(s)!!.split(" ").first { it.first().isDigit() }
        val numShort = DashboardTilesLogic.weightVariationShortText(s)!!.split(" ").first { it.first().isDigit() }
        check(numLong == numShort) { "numero invariato: lunga=$numLong breve=$numShort" }
    }
    // Passi: obiettivo abbreviato, stesso numero formattato, check solo se raggiunto.
    check(DashboardTilesLogic.stepsContextText(19_982.0, 10_000) == "ob. 10.000 ✓") { "passi raggiunti: ${DashboardTilesLogic.stepsContextText(19_982.0, 10_000)}" }
    check(DashboardTilesLogic.stepsContextText(8_000.0, 10_000) == "ob. 10.000") { "passi non raggiunti, niente check" }
    check(DashboardTilesLogic.stepsContextText(null, 10_000) == "—") { "passi assenti = trattino" }
    check(DashboardTilesLogic.stepsContextText(25_000.0, 20_000) == "ob. 20.000 ✓") { "obiettivo 20.000 formattato uguale" }
    // Lunghezza: TUTTI i contesti prodotti stanno sotto il tetto dichiarato.
    val contexts = listOf(
        DashboardTilesLogic.weightContextText(rise), DashboardTilesLogic.weightContextText(drop),
        DashboardTilesLogic.weightContextText(flat), DashboardTilesLogic.weightContextText(scarce),
        DashboardTilesLogic.stepsContextText(19_982.0, 10_000), DashboardTilesLogic.stepsContextText(8_000.0, 10_000),
        DashboardTilesLogic.stepsContextText(25_000.0, 20_000), DashboardTilesLogic.DISTANCE_CONTEXT_TEXT)
    contexts.forEach { c -> check(c.length <= DashboardTilesLogic.TILE_CONTEXT_MAX_CHARS) { "contesto troppo lungo (${c.length}): «$c»" } }
    // Nessuna dicitura lunga residua nei contesti.
    contexts.forEach { c -> check(!c.contains("giorni") && !c.contains("obiettivo")) { "dicitura lunga residua: «$c»" } }
    println("DashboardTesti907Check OK: contesti brevi, numeri invariati, lunghezza <= ${DashboardTilesLogic.TILE_CONTEXT_MAX_CHARS}")
}
