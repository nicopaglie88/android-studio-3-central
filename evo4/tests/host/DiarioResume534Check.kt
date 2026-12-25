import it.evoluzione.evo4.ui.home.HomeDateLogic

fun main() {
    // Diario fermo su ieri, caricato ieri, oggi e' un nuovo giorno: reset
    check(HomeDateLogic.shouldResetToToday("2026-12-24", "2026-12-25", "2026-12-24"))
    // Diario gia' su oggi, caricato oggi: nessun reset
    check(!HomeDateLogic.shouldResetToToday("2026-12-25", "2026-12-25", "2026-12-25"))
    // Stato assente e mai caricato: nessun reset (il primo load copre)
    check(!HomeDateLogic.shouldResetToToday(null, "2026-12-25", null))
    // Giorno cambiato a stato invariato (app in memoria oltre mezzanotte)
    check(HomeDateLogic.shouldResetToToday("2026-12-25", "2026-12-26", "2026-12-25"))
    println("DiarioResume534Check OK")
}
