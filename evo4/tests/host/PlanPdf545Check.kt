import it.evoluzione.evo4.data.pdf.extractPdfText
import it.evoluzione.evo4.data.pdf.pdfContentStreams
import it.evoluzione.evo4.ui.scheda.parsePlanText
import java.io.File

private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (!cond) { failures++; println("FAIL: $name") } else println("OK: $name")
}

/**
 * Lotto 545 — correzione raddoppio import PDF sul file VERO di Nicola
 * «nuova.pdf» (reportlab, 5.192 byte, fixture nuova-drive.pdf):
 * l'estrattore emetteva il testo DUE volte (ogni flusso di contenuto
 * raccolto come oggetto numerato E come anonimo) -> 8 giornate/60
 * esercizi invece di 4/30. Fix: copertura per offset esatto in
 * parseObjects + difesa anti-giornate-identiche nel parser.
 */
private fun realPdf(name: String): ByteArray {
    val candidates = listOf(
        File("tests/host/fixtures/$name"),
        File("/home/hatch/workspace/evo4/tests/host/fixtures/$name"),
        File(System.getProperty("user.home") + "/workspace/evo4/tests/host/fixtures/$name"),
    )
    val f = candidates.firstOrNull { it.exists() }
        ?: error("fixture PDF reale non trovata: $name")
    return f.readBytes()
}

fun main() {
    val nuova = realPdf("nuova-drive.pdf")
    val contentStreams = pdfContentStreams(nuova).filter { it.contains("Tj") || it.contains("TJ") }
    check("nuova: 2 soli flussi di contenuto (era ${contentStreams.size})", contentStreams.size == 2)

    val text = extractPdfText(nuova)
    check("nuova: testo estratto non vuoto", text.length > 1500)
    for (day in listOf("LUNEDI", "MARTEDI", "GIOVEDI", "VENERDI")) {
        val count = text.lines().count { it.uppercase().startsWith(day) }
        check("nuova: intestazione $day una sola volta (era $count)", count == 1)
    }
    val parsed = parsePlanText(text, "pn", "nuova", "2026-12-25T00:00:00Z")
    check("nuova: import riuscito", parsed != null)
    if (parsed != null) {
        check("nuova: 4 giornate (era ${parsed.daysFound})", parsed.daysFound == 4)
        check("nuova: 30 esercizi (era ${parsed.exercisesFound})", parsed.exercisesFound == 30)
        val hack = parsed.plan.days[0].exercises.firstOrNull { it.exerciseName == "Hack squat" }
        check("nuova: Hack squat prima giornata, 3x6-10 pausa 150", hack != null && hack.targetSets == 3 && hack.targetReps == "6-10" && hack.restSeconds == 150)
    }

    // Difesa parser: anche con testo raddoppiato in ingresso, le
    // giornate identiche non vengono duplicate.
    val doubled = parsePlanText(text + "\n" + text, "pd", "nuova", "2026-12-25T00:00:00Z")
    check("difesa: import da testo doppio riuscito", doubled != null)
    if (doubled != null) {
        check("difesa: testo doppio -> 4 giornate (era ${doubled.daysFound})", doubled.daysFound == 4)
        check("difesa: testo doppio -> 30 esercizi (era ${doubled.exercisesFound})", doubled.exercisesFound == 30)
    }

    if (failures > 0) { println("FAILURES=$failures"); kotlin.system.exitProcess(1) }
    println("ALL545DONE")
}
