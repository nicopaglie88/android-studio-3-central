import it.evoluzione.evo4.data.pdf.ascii85Decode
import it.evoluzione.evo4.data.pdf.extractPdfText
import it.evoluzione.evo4.data.pdf.pdfFontsWithoutToUnicode
import it.evoluzione.evo4.ui.scheda.parsePlanText
import it.evoluzione.evo4.ui.scheda.pdfImportSummary
import java.io.File

private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (!cond) { failures++; println("FAIL: $name") } else println("OK: $name")
}

/**
 * Lotto 520+521 — correzione import PDF sui file VERI di Nicola.
 * Il check FALLISCE se l'estrazione torna vuota/spazzatura: e' il
 * buco di sonda del lotto 495 (check solo su PDF sintetico) chiuso
 * qui sui due file esatti che Nicola ha sul telefono.
 */
private fun realPdf(name: String): ByteArray {
    val candidates = listOf(
        File("tests/host/fixtures/$name"),
        File(System.getProperty("user.home") + "/workspace/evo4/tests/host/fixtures/$name"),
        File(System.getProperty("user.home") + "/workspace/user/files/$name"),
    )
    val f = candidates.firstOrNull { it.exists() }
        ?: error("fixture PDF reale non trovata: $name")
    return f.readBytes()
}

fun main() {
    // ASCII85: vettore noto "Man " -> 9jqo^
    check(
        "ascii85: vettore noto",
        ascii85Decode("9jqo^".toByteArray(Charsets.ISO_8859_1)).toString(Charsets.ISO_8859_1) == "Man ",
    )

    val ott = realPdf("Scheda-Paglietta-Gennaio-2027-Ottimizzata_15_l3nc.pdf")
    val textOtt = extractPdfText(ott)
    check("ottimizzata: testo estratto non vuoto", textOtt.length > 2000)
    check("ottimizzata: intestazione atleta", textOtt.contains("NICOLA PAGLIETTA"))
    check("ottimizzata: accenti dalla CMap (LUNEDÌ)", textOtt.contains("LUNEDÌ"))
    check("ottimizzata: trattino dalla CMap (6–10 o 6-10)", textOtt.contains("6–10") || textOtt.contains("6-10"))
    check("ottimizzata: nessun carattere di controllo nel testo", textOtt.none { it.code in 1..8 || it.code in 14..31 })
    val parsedOtt = parsePlanText(textOtt, "po", "Ottimizzata", "2026-12-24T00:00:00Z")
    check("ottimizzata: import riuscito", parsedOtt != null)
    if (parsedOtt != null) {
        check("ottimizzata: 4 giornate (era ${parsedOtt.daysFound})", parsedOtt.daysFound == 4)
        check("ottimizzata: 30 esercizi (era ${parsedOtt.exercisesFound})", parsedOtt.exercisesFound == 30)
        val hack = parsedOtt.plan.days[0].exercises.firstOrNull { it.exerciseName == "Hack squat" }
        check("ottimizzata: Hack squat presente", hack != null)
        if (hack != null) {
            check("ottimizzata: Hack squat reps 6-10", hack.targetReps == "6-10")
            check("ottimizzata: Hack squat pausa 150s", hack.restSeconds == 150)
            check("ottimizzata: Hack squat serie regime pieno = 3 (era ${hack.targetSets})", hack.targetSets == 3)
            check(
                "ottimizzata: progressione serie dichiarata nelle note",
                hack.notes?.contains("2/3/3/3") == true,
            )
        }
        val bulgaro = parsedOtt.plan.days.flatMap { it.exercises }.firstOrNull { it.exerciseName == "Squat bulgaro" }
        check("ottimizzata: Squat bulgaro con nota per lato", bulgaro?.notes?.contains("per lato") == true)
        val panca = parsedOtt.plan.days.flatMap { it.exercises }
            .firstOrNull { it.exerciseName == "Panca inclinata con manubri" }
        check("ottimizzata: marcatore S tolto dal nome, nota spinta", panca?.notes?.contains("spinta") == true)
        check(
            "ottimizzata: riepilogo dice giornate ed esercizi creati",
            pdfImportSummary(parsedOtt).contains("4 giornate · 30 esercizi"),
        )
    }
    check(
        "ottimizzata: font senza mappa dichiarati (solo form Helvetica, se usati)",
        pdfFontsWithoutToUnicode(ott).all { it.contains("Helvetica") },
    )

    val ipe = realPdf("Scheda-Paglietta-Ipertrofia-Gennaio-2027_16_8n9z.pdf")
    val textIpe = extractPdfText(ipe)
    check("ipertrofia: testo estratto non vuoto", textIpe.length > 2000)
    check("ipertrofia: nessun carattere di controllo nel testo", textIpe.none { it.code in 1..8 || it.code in 14..31 })
    val parsedIpe = parsePlanText(textIpe, "pi", "Ipertrofia", "2026-12-24T00:00:00Z")
    check("ipertrofia: import riuscito", parsedIpe != null)
    if (parsedIpe != null) {
        check("ipertrofia: 4 giornate (era ${parsedIpe.daysFound})", parsedIpe.daysFound == 4)
        check("ipertrofia: 30 esercizi (era ${parsedIpe.exercisesFound})", parsedIpe.exercisesFound == 30)
        check(
            "ipertrofia: nessun esercizio dalle righe di esempio",
            parsedIpe.plan.days.flatMap { it.exercises }.none { it.exerciseName.contains("Esempio", ignoreCase = true) },
        )
        check(
            "ipertrofia: riepilogo coerente",
            pdfImportSummary(parsedIpe).contains("${parsedIpe.daysFound} giornate · ${parsedIpe.exercisesFound} esercizi"),
        )
    }

    if (failures > 0) { println("FAILURES=$failures"); kotlin.system.exitProcess(1) }
    println("ALL520DONE")
}
