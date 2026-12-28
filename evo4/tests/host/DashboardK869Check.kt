import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.DashboardTilesLogic
import it.evoluzione.evo4.ui.home.buildWeekSparkline
import java.time.LocalDate

fun ck869(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardK869Check: $msg") }

/** Lotto 869 (pacchetto K, K5/K6/K7 — diagnosi chat 6 sulla 1075 e
 * mockup 35 della chat 4): variazione peso SCRITTA al posto della
 * sparkline illeggibile, tessere Peso/Passi/Distanza uniformi
 * (valore+unita' separati, riga di contesto), Minuti attivi in righe
 * separate con destinazioni distinte e ore attive inerti, segno
 * Bilancio coerente (fmtSignedKcal su entrambe le superfici). */
fun main() {
    val end = LocalDate.of(2026, 12, 28)
    // K5: variazione scritta, formato del mockup 35.
    val drop = buildWeekSparkline(end, listOf("2026-12-22" to 90.1, "2026-12-25" to 89.9, "2026-12-28" to 89.7))
    ck869(DashboardTilesLogic.weightVariationText(drop) == "−0,4 kg in 7 giorni",
        "calo scritto: ${DashboardTilesLogic.weightVariationText(drop)}")
    val rise = buildWeekSparkline(end, listOf("2026-12-22" to 88.8, "2026-12-25" to 89.2, "2026-12-28" to 89.7))
    ck869(DashboardTilesLogic.weightVariationText(rise) == "+0,9 kg in 7 giorni",
        "aumento scritto: ${DashboardTilesLogic.weightVariationText(rise)}")
    val flat = buildWeekSparkline(end, listOf("2026-12-22" to 88.8, "2026-12-25" to 88.8, "2026-12-28" to 88.8))
    ck869(DashboardTilesLogic.weightVariationText(flat) == "0 kg in 7 giorni",
        "pari scritto senza segno: ${DashboardTilesLogic.weightVariationText(flat)}")
    val scarce = buildWeekSparkline(end, listOf("2026-12-28" to 88.8))
    ck869(DashboardTilesLogic.weightVariationText(scarce) == null, "storico scarso = nessuna variazione inventata")
    ck869(DashboardTilesLogic.weightContextText(scarce) == "—", "contesto peso senza dato = trattino onesto")
    // K6: valore e unita' separati per la scrittura uniforme.
    ck869(DashboardTilesLogic.statValueParts("89,7 kg") == ("89,7" to "kg"), "peso: valore+kg")
    ck869(DashboardTilesLogic.statValueParts("19.982") == ("19.982" to null), "passi: solo valore, nessuna unita'")
    ck869(DashboardTilesLogic.statValueParts("13,9 km") == ("13,9" to "km"), "distanza: valore+km")
    ck869(DashboardTilesLogic.statValueParts("N/D") == ("N/D" to null), "N/D intatto")
    // K6: contesto passi = obiettivo dell'impostazione, check solo se raggiunto.
    ck869(DashboardTilesLogic.stepsContextText(19_982.0, 10_000) == "obiettivo 10.000 ✓", "obiettivo passi raggiunto con check")
    ck869(DashboardTilesLogic.stepsContextText(8_000.0, 10_000) == "obiettivo 10.000", "obiettivo passi non raggiunto, niente check")
    ck869(DashboardTilesLogic.stepsContextText(null, 10_000) == "—", "passi assenti = trattino, mai obiettivo di un altro giorno")
    ck869(DashboardTilesLogic.DISTANCE_CONTEXT_TEXT == "oggi", "contesto distanza = oggi")
    // K7: righe minuti con destinazioni distinte; ore attive inerti.
    ck869(DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.CARDIO) == "allenamento-cardio", "riga Cardio -> rotta cardio")
    ck869(DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.PESI) == "allenamento-pesi", "riga Pesi -> rotta pesi")
    ck869(DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.CARDIO) !=
        DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.PESI), "le due righe NON condividono la destinazione (difetto K7)")
    ck869(DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.ACTIVE_HOURS) == null, "ore attive inerti, nessuna destinazione")
    // K7/V4-02: segno Bilancio esplicito e coerente col tag.
    ck869(DashboardLogic.deltaText(4060.0) == "+4.060 kcal", "delta positivo con segno +: ${DashboardLogic.deltaText(4060.0)}")
    ck869(DashboardLogic.deltaText(-250.0) == "−250 kcal", "delta negativo con segno −")
    ck869(DashboardLogic.deltaTag(4060.0) == "DEFICIT ATTESO" && DashboardLogic.deltaText(4060.0).startsWith("+"),
        "segno e tag coerenti (deficit = +)")
    // Budget piano unico aggiornato alla nuova struttura: sotto bersaglio.
    val budget = DashboardLogic.facadeBudgetDp()
    ck869(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP, "budget facciata sotto bersaglio: $budget")
    println("DashboardK869Check OK: budget facciata $budget dp")
}
