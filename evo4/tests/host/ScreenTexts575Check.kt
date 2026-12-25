import java.io.File

/**
 * Lotto 575 — audit A11 residuo, strato Screen: i lotti 569/570 avevano
 * ripulito i testi di stato della LOGICA di Accessibilita',
 * Personalizzazione e Carico, ma gli Screen (e i messaggi salvati dei
 * ViewModel, mostrati in schermata) contenevano ancora le formule
 * interne «mai presunto / NON dichiarato». Questo check legge i sorgenti
 * (precedente AggiornamentiText517Check) e verifica che nei testi
 * VISIBILI di quelle tre aree le formule non compaiano piu' e che le
 * diciture utente ci siano. I commenti KDoc non sono testi visibili:
 * le frasi vietate sono quelle delle stringhe mostrate.
 */
fun main() {
    val base = "app/src/main/java/it/evoluzione/evo4/ui"
    val files = listOf(
        "accessibilita/AccessibilityScreen.kt", "accessibilita/AccessibilityViewModel.kt",
        "personalizzazione/PersonalizationScreen.kt", "personalizzazione/PersonalizationViewModel.kt",
        "carico/PerceivedLoadScreen.kt", "carico/PerceivedLoadViewModel.kt",
    )
    val banned = listOf("mai presunto", "mai presunta", "NON dichiarato", "NON dichiarata", "mai inventato")
    files.forEach { rel ->
        val src = File("$base/$rel").readText()
        // Solo le righe con stringhe mostrate/messaggi: esclude i commenti.
        val visible = src.lines().filter { line ->
            val t = line.trim()
            !t.startsWith("*") && !t.startsWith("//") && !t.startsWith("/*")
        }.joinToString("\n")
        banned.forEach { b ->
            check(!visible.contains(b)) { "$rel contiene ancora «$b» nei testi visibili" }
        }
    }
    val a11y = File("$base/accessibilita/AccessibilityScreen.kt").readText()
    check(a11y.contains("nessuno impostato")) { "Accessibilita': dicitura utente tema assente" }
    val pers = File("$base/personalizzazione/PersonalizationScreen.kt").readText()
    check(pers.contains("nessuna impostata") && pers.contains("non impostata")) { "Personalizzazione: diciture utente assenti" }
    check(!pers.contains("passo 343") && !pers.contains("EvoWidgetProvider")) { "Personalizzazione: nessun riferimento interno" }
    val load = File("$base/carico/PerceivedLoadScreen.kt").readText()
    check(load.contains("nessuna impostata") && load.contains("non impostato")) { "Carico: diciture utente assenti" }
    println("ScreenTexts575Check OK: testi visibili di Accessibilita', Personalizzazione e Carico senza formule interne (Screen e messaggi ViewModel), diciture utente presenti")
}
