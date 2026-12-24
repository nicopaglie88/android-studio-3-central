import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
/** Passo 480: riga «Aggiorna» in Home — contorno verde/giallo/rosso dai due canali, geometria corta, freschezza canale dai LED. */
fun main() {
    check(HomeRefreshBarLogic.borderFor(true, true) == HomeRefreshBorder.GREEN) { "entrambi aggiornati = verde" }
    check(HomeRefreshBarLogic.borderFor(true, false) == HomeRefreshBorder.YELLOW) { "solo Zepp = giallo" }
    check(HomeRefreshBarLogic.borderFor(false, true) == HomeRefreshBorder.YELLOW) { "solo Health = giallo" }
    check(HomeRefreshBarLogic.borderFor(false, false) == HomeRefreshBorder.RED) { "nessuno = rosso, mai verde presunto" }
    check(HomeRefreshBarLogic.ROW_HEIGHT_DP in 36..48) { "riga piu' stretta in verticale: ${HomeRefreshBarLogic.ROW_HEIGHT_DP}dp" }
    check(HomeRefreshBarLogic.DIVIDER_HEIGHT_FRACTION < 1.0f && HomeRefreshBarLogic.DIVIDER_HEIGHT_FRACTION > 0.0f) { "barra verticale corta, mai intera" }
    check(HomeRefreshBarLogic.ZEPP_LABEL == "Zepp" && HomeRefreshBarLogic.HEALTH_LABEL == "Health") { "scritte dei due canali" }
    // Freschezza canale dai LED reali delle sezioni.
    val fresh = DashSection("CORPO", "Bilancia Zepp", big = listOf(DashMetric("Peso", "89,0 kg", FreshKind.FRESH)))
    val stale = DashSection("CORPO", "Bilancia Zepp", big = listOf(DashMetric("Peso", "89,0 kg", FreshKind.STALE)))
    val missing = DashSection("CORPO", "Bilancia Zepp", rows = listOf(DashMetric("Acqua", "N/D", FreshKind.MISSING)))
    check(HomeRefreshBarLogic.channelFresh(listOf(fresh))) { "LED verde = canale aggiornato" }
    check(!HomeRefreshBarLogic.channelFresh(listOf(stale))) { "LED rosso (fermo) = canale non aggiornato" }
    check(!HomeRefreshBarLogic.channelFresh(listOf(missing))) { "LED rosso (mai arrivato) = canale non aggiornato" }
    check(!HomeRefreshBarLogic.channelFresh(emptyList())) { "nessuna sezione = non aggiornato, mai presunto" }
    // Integrazione dashboard: stati canale calcolati da buildDashboard.
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    val todayIso = "2026-12-24"
    val zeppOld = snap("2026-12-23", "zepp", "weight_kg" to 89.3)
    val healthToday = snap(todayIso, "health_connect", "steps" to 21304.0)
    val diary = DayDiary(todayIso, emptyList())
    val dashYellow = buildDashboard(listOf(zeppOld, healthToday), todayIso, diary, null)
    check(!dashYellow.zeppFresh && dashYellow.healthFresh) { "Zepp fermo a ieri + Health di oggi = giallo" }
    check(HomeRefreshBarLogic.borderFor(dashYellow.zeppFresh, dashYellow.healthFresh) == HomeRefreshBorder.YELLOW) { "contorno giallo coerente" }
    val zeppToday = snap(todayIso, "zepp", "weight_kg" to 89.0)
    val dashGreen = buildDashboard(listOf(zeppToday, healthToday), todayIso, diary, null)
    check(dashGreen.zeppFresh && dashGreen.healthFresh) { "entrambi di oggi = verde" }
    val dashRed = buildDashboard(listOf(zeppOld), todayIso, diary, null)
    check(!dashRed.zeppFresh && !dashRed.healthFresh) { "nessun dato di oggi = rosso" }
    println("HomeRefreshBar480Check OK")
}
