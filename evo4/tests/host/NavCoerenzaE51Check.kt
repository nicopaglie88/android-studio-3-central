import java.io.File

fun ck51(cond: Boolean, msg: String) { if (!cond) throw AssertionError("NavCoerenzaE51Check: $msg") }

/** Lotto 769 (E51, T6-04+T6-05): (a) la barra non deve sopprimere il
 * tap sulla voce selezionata (dalle figlie di Altro il tap «Altro»
 * era inerte); (b) l'Indietro in-app di Evoluzione torna all'hub
 * Altro come tutte le sue sorelle; (c) BackHandler di sistema per
 * Evoluzione/Storici/Impostazioni con lo stesso esito. */
fun main() {
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    ck51(!bar.contains("if (!selected)"), "tap sulla voce selezionata non piu' soppresso")
    ck51(bar.contains("onNavigate(item.destination.route)"), "tap barra sempre navigante")
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    ck51(!main.contains("onBack = { showEvoluzione = false; viewModel.load() }"), "onBack Evoluzione non torna piu' a Oggi")
    ck51(main.contains("showEvoluzione = false; altroViewModel.load(); showAltro = true"), "onBack Evoluzione torna ad Altro")
    ck51(main.contains("BackHandler(enabled = showEvoluzione)"), "BackHandler di sistema per Evoluzione")
    ck51(main.contains("BackHandler(enabled = showStorici)"), "BackHandler di sistema per Storici")
    ck51(main.contains("BackHandler(enabled = showImpostazioni)"), "BackHandler di sistema per Impostazioni")
    println("NavCoerenzaE51Check OK")
}
