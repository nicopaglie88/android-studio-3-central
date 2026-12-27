import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.PageMotionLogic

/**
 * Lotto 790+791 (E62, quadro C.12): costanti di dinamica dichiarate e
 * coerenti — il Bilancio animato atterra ESATTAMENTE sul testo reale
 * (deltaText del valore finale), la pagina resta non scorrevole e la
 * transizione d'ingresso e' breve (mai un'attesa percepita).
 */
fun main() {
    check(DashboardLogic.BALANCE_ANIM_MS in 300..900) {
        "durata animazione Bilancio fuori banda: ${DashboardLogic.BALANCE_ANIM_MS}" }
    check(DashboardLogic.VOID_SPACERS == 2) {
        "il vuoto Dashboard va distribuito in 2 spacer a peso, trovato ${DashboardLogic.VOID_SPACERS}" }
    check(!DashboardLogic.PAGE_SCROLLS) { "la Dashboard non deve scorrere (I-DAS-01)" }
    check(DashboardLogic.deltaText(420.0).contains("420")) {
        "il conteggio animato deve atterrare sul testo reale del delta: ${DashboardLogic.deltaText(420.0)}" }
    check(PageMotionLogic.ENTRY_MS in 150..400) {
        "transizione d'ingresso fuori banda: ${PageMotionLogic.ENTRY_MS}" }
    check(PageMotionLogic.ENTRY_SHIFT_DP in 4..24) {
        "salita d'ingresso fuori banda: ${PageMotionLogic.ENTRY_SHIFT_DP}" }
    println("DinamicaE62Check OK: Bilancio animato ${DashboardLogic.BALANCE_ANIM_MS}ms, vuoto x${DashboardLogic.VOID_SPACERS}, ingresso ${PageMotionLogic.ENTRY_MS}ms/${PageMotionLogic.ENTRY_SHIFT_DP}dp")
}
