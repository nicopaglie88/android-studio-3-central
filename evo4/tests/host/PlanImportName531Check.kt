import it.evoluzione.evo4.ui.scheda.importedPlanName

private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (!cond) { failures++; println("FAIL: $name") } else println("OK: $name")
}

/**
 * Lotto 531 — nome scheda importata dal nome reale del file.
 * Rilievo run 2026-12-25 07:03: il picker passava sempre il nome
 * fisso «Scheda importata», schede importate indistinguibili.
 */
fun main() {
    check(
        "nome reale dei PDF di Nicola, estensione tolta",
        importedPlanName("Scheda-Paglietta-Gennaio-2027-Ottimizzata_15_l3nc.pdf") ==
            "Scheda-Paglietta-Gennaio-2027-Ottimizzata_15_l3nc",
    )
    check(
        "estensione maiuscola tolta",
        importedPlanName("Scheda Ipertrofia.PDF") == "Scheda Ipertrofia",
    )
    check(
        "spazi ai bordi ripuliti prima e dopo l'estensione",
        importedPlanName("  Mia scheda .pdf ") == "Mia scheda",
    )
    check("null -> ripiego", importedPlanName(null) == "Scheda importata")
    check("vuoto -> ripiego", importedPlanName("") == "Scheda importata")
    check("solo spazi -> ripiego", importedPlanName("   ") == "Scheda importata")
    check("solo estensione -> ripiego", importedPlanName(".pdf") == "Scheda importata")
    check(
        "nome senza estensione resta com'e'",
        importedPlanName("Scheda forza") == "Scheda forza",
    )
    check(
        "pdf nel mezzo del nome non viene toccato",
        importedPlanName("scheda.pdf vecchia.pdf") == "scheda.pdf vecchia",
    )
    check(
        "nome lunghissimo tagliato a 80 caratteri",
        importedPlanName("a".repeat(120) + ".pdf").length == 80,
    )

    if (failures > 0) { println("FAILURES=$failures"); kotlin.system.exitProcess(1) }
    println("ALL531DONE")
}
