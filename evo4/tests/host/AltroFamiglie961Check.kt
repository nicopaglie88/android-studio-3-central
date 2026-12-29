import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 961 (D4, dossier unico): pagina Altro in TRE FAMIGLIE compatte.
 * Famiglie e voci esatte del dossier; «Tutti gli allenamenti» (residuo
 * C2/955) porta alla vista 955 (rotta «storici», sezione in testa a
 * StoriciScreen); «Rilevamento automatico» ha la sua rotta; nessuna
 * voce del catalogo persa: famiglie + contenitore coprono le 22 voci.
 */
fun main() {
    val state = buildAltroState(localDays = 5, planCount = 1)
    check(state.families.map { it.name } == listOf("Dati", "Allenamenti", "Account e app")) {
        "famiglie D4 in ordine: ${state.families.map { it.name }}"
    }
    check(state.families[0].entries.map { it.label } == listOf("Storici", "Evoluzione e fonti")) {
        "famiglia Dati: ${state.families[0].entries.map { it.label }}"
    }
    check(state.families[1].entries.map { it.label } == listOf("Tutti gli allenamenti", "Rilevamento automatico")) {
        "famiglia Allenamenti: ${state.families[1].entries.map { it.label }}"
    }
    check(state.families[2].entries.map { it.label } == listOf("Account", "Impostazioni e obiettivi", "Aggiornamenti")) {
        "famiglia Account e app: ${state.families[2].entries.map { it.label }}"
    }
    check(state.families.flatMap { it.entries }.all { routeFor(it) != null }) {
        "ogni voce di famiglia ha una rotta reale"
    }
    check(routeFor(state.families[1].entries[0]) == "storici") {
        "Tutti gli allenamenti -> vista 955 in Storici: ${routeFor(state.families[1].entries[0])}"
    }
    check(routeFor(state.families[1].entries[1]) == "rilevamento") {
        "Rilevamento automatico -> rotta rilevamento: ${routeFor(state.families[1].entries[1])}"
    }
    check(routeFor(state.families[0].entries[1]) == "evoluzione" &&
        routeFor(state.families[2].entries[1]) == "impostazioni") {
        "alias di famiglia sulle rotte esistenti"
    }
    // Nessuna voce persa (R19): le 22 del catalogo sono tutte o
    // rappresentate in famiglia (per rotta) o nel contenitore.
    val familyRoutes = state.families.flatMap { it.entries }.map { it.route }.toSet()
    val covered = state.entries.filter { it.route in familyRoutes || it in state.groupedEntries }
    check(covered.size == state.entries.size && state.entries.size == 22) {
        "copertura catalogo: ${covered.size}/${state.entries.size}"
    }
    check(state.groupedEntries.size == 17) {
        "contenitore con le 17 voci non di famiglia: ${state.groupedEntries.size}"
    }
    check(state.groupedEntries.none { it.label in listOf("Evoluzione", "Storici", "Impostazioni", "Account", "Aggiornamenti") }) {
        "niente doppioni tra famiglie e contenitore"
    }
    println("AltroFamiglie961Check OK: tre famiglie D4 (Dati/Allenamenti/Account e app), 7 voci con rotta reale, Tutti gli allenamenti -> storici (vista 955), contenitore 17 voci, catalogo 22 coperto senza perdite")
}
