import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.buildWeekSparkline
import java.time.LocalDate

fun ck596(cond: Boolean, msg: String) { if (!cond) throw AssertionError("Dashboard596Check: $msg") }

fun main() {
    val end = LocalDate.of(2026, 12, 25)
    // Chip: pari = NEUTRO (la 876 la mostrava rossa), calo verde, aumento rosso.
    val flat = buildWeekSparkline(end, listOf("2026-12-20" to 88.8, "2026-12-22" to 88.8, "2026-12-25" to 88.8))
    ck596(DashboardLogic.weightDeltaChipKind(flat) == DashboardLogic.WeightChipKind.FLAT, "delta 0 = FLAT neutro")
    val drop = buildWeekSparkline(end, listOf("2026-12-20" to 89.4, "2026-12-22" to 89.0, "2026-12-25" to 88.8))
    ck596(DashboardLogic.weightDeltaChipKind(drop) == DashboardLogic.WeightChipKind.DROP, "calo = DROP")
    val rise = buildWeekSparkline(end, listOf("2026-12-20" to 88.2, "2026-12-22" to 88.6, "2026-12-25" to 88.9))
    ck596(DashboardLogic.weightDeltaChipKind(rise) == DashboardLogic.WeightChipKind.RISE, "aumento = RISE")
    val scarce = buildWeekSparkline(end, listOf("2026-12-25" to 88.8))
    ck596(DashboardLogic.weightDeltaChipKind(scarce) == null, "storico scarso = nessuna chip")
    // Budget facciata unica (D1): anello e spaziature ridotti rispetto alla 876 (100/11/12/9).
    ck596(DashboardLogic.RING_SIZE_DP <= 84 && DashboardLogic.RING_SIZE_DP < 100, "anello ridotto (84 al 596, ulteriormente ridotto al 600)")
    ck596(DashboardLogic.BILANCIO_V_PADDING_DP < 11 && DashboardLogic.TILE_PADDING_DP < 12, "padding ridotti")
    ck596(DashboardLogic.SECTION_GAP_DP < 9 && DashboardLogic.PAGE_V_PADDING_DP <= 8, "spaziature ridotte")
    // D3: didascalia anello una sola parola corta.
    ck596(DashboardLogic.RING_CAPTION == "dispendio" && !DashboardLogic.RING_CAPTION.contains(' '), "didascalia anello corta")
    // Sparkline: punti isolati presenti come slot (il disegno li rende come punti).
    val sparse = buildWeekSparkline(end, listOf("2026-12-20" to 89.0, "2026-12-23" to 88.7, "2026-12-25" to 88.5))
    ck596(sparse.normalizedY.count { it != null } == 3, "tre pesate sparse tutte presenti")
    println("Dashboard596Check OK")
}
