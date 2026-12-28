import it.evoluzione.evo4.ui.allenamento.AllenamentoInput
import it.evoluzione.evo4.ui.allenamento.buildAllenamento
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneCatalog
import it.evoluzione.evo4.evoluzione.DataSource

// Lotto 865 (E77 voce 2): testi delle superfici quotidiane in parole semplici.
// Il catalogo Evoluzione non deve usare gergo tecnico (fetcher/Neon/API/webhook/
// Restricted-scope) e lo stato vuoto di Allenamento non deve parlare di
// «sync server»: i fatti restano gli stessi, detti da utente medio.
fun main() {
    var fails = 0
    fun ck(cond: Boolean, label: String) {
        if (cond) println("OK  $label") else { println("FAIL $label"); fails++ }
    }
    val gh = EvoluzioneCatalog.first { it.source == DataSource.GOOGLE_HEALTH }
    ck(gh.howItConnects.contains("anche a telefono spento"), "Google Health: fatto telefono spento dichiarato")
    ck(!gh.howItConnects.contains("Fetcher") && !gh.howItConnects.contains("Neon") &&
        !gh.howItConnects.contains("webhook") && !gh.howItConnects.contains("API"),
        "Google Health: niente gergo nel come-si-collega")
    val note = gh.note ?: ""
    ck(note.contains("rinnovato"), "Google Health: nota rinnovo presente")
    ck(!note.contains("Restricted"), "Google Health: niente Restricted-scope in facciata")
    val empty = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-28"))
    val et = empty.emptyText ?: ""
    ck(et.contains("restano su questo telefono"), "Allenamento vuoto: sedute locali in parole semplici")
    ck(!et.contains("sync"), "Allenamento vuoto: niente gergo sync")
    if (fails > 0) { println("FAILURES: $fails"); kotlin.system.exitProcess(1) }
    println("ALL TESTI CHIARI E77 OK")
}
