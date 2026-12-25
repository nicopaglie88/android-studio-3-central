import it.evoluzione.evo4.ui.screenshotqa.*

/**
 * Lotto 579 — audit A11 residuo, strato LOGICA di Prove screenshot:
 * i testi di stato mostrati in schermata (per caso e complessivo) e
 * il motivo di rifiuto dello strumento sono in linguaggio utente,
 * senza le formule interne «mai presunto / NON dichiarato» e senza
 * riferimenti al runner JVM. Conteggi, esiti e complete invariati.
 */
fun main() {
    val banned = listOf("mai presunto", "mai presunta", "mai presunte", "NON dichiarato", "NON dichiarata",
        "mai mappato", "mai convertite", "runner screenshot JVM", "Paparazzi")
    val results = ArrayList<DeclaredScreenshotResult>()
    for (c in ScreenshotQaCasesSpec) for (f in ScreenshotQaFontsSpec) for (t in ScreenshotQaThemesSpec) {
        if (!(c.id == "home" && f.id == "font_grande" && t.id == "scuro") && !(c.id == "home" && f.id == "font_normale" && t.id == "chiaro"))
            results.add(DeclaredScreenshotResult(c.id, f.id, t.id, ScreenshotOutcome.PASSED))
    }
    results.add(DeclaredScreenshotResult("home", "font_normale", "chiaro", ScreenshotOutcome.FAILED))
    val st = buildScreenshotQaState("strumento-x", results)
    val allTexts = st.cases.map { it.statusText } + listOf(st.statusText)
    allTexts.forEach { txt -> banned.forEach { b -> check(!txt.contains(b)) { "testo prove screenshot contiene ancora «$b»: $txt" } } }
    check(st.statusText.contains("strumento") && st.statusText.contains("non riconosciuto")) { "strumento sconosciuto detto in chiaro" }
    check(st.statusText.contains("copertura non ancora completa")) { "copertura incompleta detta in chiaro" }
    check(st.statusText.contains("gli screenshot non vengono eseguiti da questa pagina")) { "limite della pagina detto in chiaro" }
    check(st.cases.first { it.spec.id == "home" }.statusText.contains("mancanti: font_grande/scuro")) { "combinazione mancante elencata in chiaro" }
    val empty = buildScreenshotQaState(null, emptyList())
    check(empty.statusText.contains("strumento non indicato")) { "vuoto: strumento non indicato in chiaro" }
    check(st.passedCombinations == 18 && st.failedCombinations == 1 && !st.complete) { "conteggi ed esiti invariati dopo la pulizia testi" }
    val badTool = setDeclaredScreenshotTool(null, "a|b")
    check(badTool.reason != null && !badTool.reason!!.contains("mai")) { "motivo rifiuto strumento in linguaggio utente: ${badTool.reason}" }
    println("UserTexts579Check OK: testi di stato della logica Prove screenshot in linguaggio utente, conteggi ed esiti invariati")
}
