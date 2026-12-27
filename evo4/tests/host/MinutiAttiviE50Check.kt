import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck50(cond: Boolean, msg: String) { if (!cond) throw AssertionError("MinutiAttiviE50Check: $msg") }

/** Lotto 768 (E50, quadro C.1): sulla 986 la terza voce della tessera
 * MINUTI ATTIVI («Ore attive», es. «2h48») veniva tagliata a «2h»:
 * riga unica con gap 18dp, testi bodyLarge e freccia in coda.
 * La riga deve stare in 3 gruppi a peso uguale, senza coda. */
fun main() {
    ck50(DashboardLogic.activeHoursText(168.0) == "2h48", "formato ore attive intero: ${DashboardLogic.activeHoursText(168.0)}")
    ck50(DashboardLogic.activeHoursText(220.0) == "3h40", "secondo caso chat 6: ${DashboardLogic.activeHoursText(220.0)}")
    ck50(DashboardLogic.MINUTES_ROW_GAP_DP <= 10, "gap riga minuti contenuto: ${DashboardLogic.MINUTES_ROW_GAP_DP}")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    val minutes = screen.substringAfter("MINUTI ATTIVI a tutta larghezza").substringBefore("SONNO · SALUTE a tutta larghezza")
    ck50(minutes.contains("Modifier.weight(1f)"), "gruppi minuti a peso uguale")
    ck50(!minutes.contains("Text(\"›\""), "nessuna freccia in coda alla tessera minuti (rimozione dichiarata)")
    ck50(!minutes.contains("spacedBy(18.dp)"), "gap 18dp rimosso")
    ck50(minutes.contains("softWrap = false"), "testi minuti senza a capo")
    println("MinutiAttiviE50Check OK")
}
