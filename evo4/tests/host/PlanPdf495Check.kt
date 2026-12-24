import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.pdf.extractPdfText
import it.evoluzione.evo4.ui.scheda.parsePlanText
import it.evoluzione.evo4.ui.scheda.pdfImportSummary
import it.evoluzione.evo4.ui.seduta.previousLine
import it.evoluzione.evo4.ui.seduta.previousSessionFor
import it.evoluzione.evo4.ui.seduta.previousWeightFor
import it.evoluzione.evo4.ui.seduta.quickAdjustWeight
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (!cond) { failures++; println("FAIL: $name") } else println("OK: $name")
}

/** PDF sintetico con due flussi FlateDecode e run posizionate stile generatore reale. */
private fun syntheticPdf(): ByteArray {
    fun stream(content: String): ByteArray {
        val raw = content.toByteArray(Charsets.ISO_8859_1)
        val deflater = Deflater()
        deflater.setInput(raw); deflater.finish()
        val buf = ByteArray(raw.size + 64)
        val n = deflater.deflate(buf); deflater.end()
        return buf.copyOf(n)
    }
    val page1 = "BT 31.0 550.0 Td (LUNEDI - GAMBE A) Tj ET\n" +
        "BT 31.0 520.0 Td (Hack squat) Tj ET BT 200.0 520.0 Td (3 x 6-10) Tj ET BT 300.0 520.0 Td (150'') Tj ET\n" +
        "BT 31.0 500.0 Td (Leg curl da seduto) Tj ET BT 200.0 500.0 Td (3 x 8-12) Tj ET BT 300.0 500.0 Td (120'') Tj ET\n"
    // Pagina 2 con le STESSE coordinate y della pagina 1: non deve fondersi con essa.
    val page2 = "BT 31.0 550.0 Td (MARTEDI - PARTE SUPERIORE A) Tj ET\n" +
        "BT 31.0 520.0 Td (Panca piana) Tj ET BT 200.0 520.0 Td (3 x 6-10) Tj ET BT 300.0 520.0 Td (150'') Tj ET\n"
    val out = ByteArrayOutputStream()
    out.write("%PDF-1.4\n".toByteArray(Charsets.ISO_8859_1))
    for (page in listOf(page1, page2)) {
        val s = stream(page)
        out.write("stream\n".toByteArray(Charsets.ISO_8859_1))
        out.write(s)
        out.write("\nendstream\n".toByteArray(Charsets.ISO_8859_1))
    }
    return out.toByteArray()
}

fun main() {
    // --- Estrattore PDF su documento sintetico ---
    val text = extractPdfText(syntheticPdf())
    check("estrattore: intestazione giornata presente", text.contains("LUNEDI - GAMBE A"))
    check("estrattore: riga esercizio ricostruita", text.lines().any { it.contains("Hack squat") && it.contains("3 x 6-10") && it.contains("150''") })

    // --- Parser sul testo estratto ---
    val parsed = parsePlanText(text, "p1", "Scheda prova", "2026-12-24T00:00:00Z")
    check("parser: import riuscito", parsed != null)
    if (parsed != null) {
        check("parser: 2 giornate (pagine separate)", parsed.daysFound == 2)
        check("parser: 3 esercizi", parsed.exercisesFound == 3)
        val ex = parsed.plan.days[0].exercises[0]
        check("parser: serie/reps/pausa", ex.targetSets == 3 && ex.targetReps == "6-10" && ex.restSeconds == 150)
        check("parser: etichetta giornata", parsed.plan.days[0].label == "Lunedi - gambe a")
    }

    // --- Parser su testo realistico (formato scheda reale di Nicola) ---
    val real = """
        ATLETA PAGLIETTA NICOLA Ipertrofia Gennaio 2027
        ESERCIZIO SERIE x RIP PAUSA NOTA PESI
        LUNEDI - GAMBE A
        Hack squat 3 x 6-10 150''
        Leg extension * 2 x 10-15 90'' schienale reclinato
        Hip thrust 3 x 8-12 2'
        MARTEDI - PARTE SUPERIORE A
        Panca inclinata con manubri 3 x 6-10 150''
        Pushdown con corda * 1 x 10-15 90'' solo 1: grosso martedi
        MARGINE (RIR): settimana 1 lascia 3 ripetizioni in riserva
        PROGRESSIONE: quando fai il massimo aumenta il carico
    """.trimIndent()
    val r2 = parsePlanText(real, "p2", "Ipertrofia", "2026-12-24T00:00:00Z")
    check("reale: import riuscito", r2 != null)
    if (r2 != null) {
        check("reale: 2 giornate", r2.daysFound == 2)
        check("reale: 5 esercizi", r2.exercisesFound == 5)
        val legExt = r2.plan.days[0].exercises[1]
        check("reale: asterisco tolto e nota", legExt.exerciseName == "Leg extension" && (legExt.notes?.contains("schienale reclinato") == true))
        check("reale: pausa minuti convertita", r2.plan.days[0].exercises[2].restSeconds == 120)
        check("reale: riepilogo onesto con saltate", pdfImportSummary(r2).contains("ignorate"))
    }
    check("rifiuto: testo senza esercizi = null", parsePlanText("solo testo libero\naltra riga", "p3", "X", "2026-12-24T00:00:00Z") == null)
    check("rifiuto: riepilogo dichiara il fallimento", pdfImportSummary(null).contains("nessun esercizio riconosciuto"))

    // --- Pesi precedenti e inserimento rapido ---
    fun session(id: String, date: String, status: SessionStatus, planDay: Int?, weights: List<Double>) =
        WorkoutSessionRecord(
            id = id, planId = "plan1", planDayPosition = planDay, planDayLabel = "Gambe A",
            sessionDate = date, startedAt = null, endedAt = null, status = status, notes = null,
            exercises = listOf(SessionExerciseRecord(0, "Hack squat", 150, null,
                weights.mapIndexed { i, w -> ExerciseSetRecord(i, 8, w, completed = true, rpe = null) })),
        )
    val prev = session("s-old", "2026-12-15", SessionStatus.COMPLETED, 0, listOf(40.0, 40.0, 37.5))
    val draft = session("s-draft", "2026-12-20", SessionStatus.DRAFT, 0, listOf(99.0))
    val current = session("s-now", "2026-12-24", SessionStatus.ACTIVE, 0, listOf())
    val found = previousSessionFor(current, listOf(prev, draft, current))
    check("precedente: completata scelta, bozza ignorata", found?.id == "s-old")
    check("precedente: riga a fianco", previousLine("Hack squat", found) == "Prec. 15/12: 40 · 40 · 37,5 kg")
    check("precedente: peso per serie", previousWeightFor("Hack squat", 2, found) == 37.5)
    check("rapido: da precedente +1 passo", quickAdjustWeight(null, 40.0, null, +1) == 42.5)
    check("rapido: da attuale -1 passo", quickAdjustWeight(40.0, 99.0, null, -1) == 37.5)
    check("rapido: mai sotto zero", quickAdjustWeight(0.0, null, null, -1) == 0.0)
    check("rapido: da zero primo passo", quickAdjustWeight(null, null, null, +1) == 2.5)

    if (failures > 0) { println("FAILURES=$failures"); kotlin.system.exitProcess(1) }
    println("ALL495DONE")
}
