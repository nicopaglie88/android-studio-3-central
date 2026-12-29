import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.misura.buildMisuraState

/**
 * Lotto 789 (E61, quadro C.11): (1) il tap sulla tessera Peso della
 * Dashboard porta al DETTAGLIO/andamento, non alla schermata di
 * inserimento Misura (regola tap-to-detail); Misura resta dal «+».
 * (2) Misura senza pesata di oggi ma con una pesata precedente SPIEGA
 * il ripiego che la Dashboard mostra, invece del secco «Nessuna pesata
 * registrata oggi» che contraddiceva il valore in Dashboard.
 *
 * AGGIORNAMENTO lotto 894 (scheda n. 6/V4-01, decisione principale
 * 2026-12-29, posteriore): il tap Peso apre il DETTAGLIO MISURA
 * (rotta «misura») — resta la guardia del principio E61 (mai un
 * tocco morto che cade su Oggi); la parte (2) resta invariata.
 */
fun main() {
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT) == "misura") {
        "Peso -> dettaglio misura (scheda n. 6), trovato ${DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT)}" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE) == "diario") { "Bilancio invariato" }
    val today = DaySnapshot("2026-12-27", emptyMap())
    val st = buildMisuraState(today, lastWeight = "2026-12-25" to 88.8)
    check(st.weightKg == null && st.lastWeightKg == 88.8) { "stato ripiego: $st" }
    check(st.weightLabel.contains("88,8 kg") && st.weightLabel.contains("25 dic 2026")) {
        "etichetta ripiego spiegata con valore e data IT: ${st.weightLabel}" }
    val none = buildMisuraState(today)
    check(none.weightLabel == "Nessuna pesata registrata oggi") {
        "senza alcuna pesata resta l'onesto secco: ${none.weightLabel}" }
    val withToday = buildMisuraState(DaySnapshot.from(listOf(
        DailyValueRecord("weight_kg", "2026-12-27", 88.5, "kg", "zepp")), "2026-12-27"),
        lastWeight = "2026-12-25" to 88.8)
    check(withToday.weightLabel.contains("88,5 kg registrati oggi")) {
        "pesata di oggi vince sul ripiego: ${withToday.weightLabel}" }
    println("PesoDettaglioE61Check OK: Peso->misura (scheda n. 6), ripiego Misura spiegato (88,8 kg del 25 dic 2026)")
}
