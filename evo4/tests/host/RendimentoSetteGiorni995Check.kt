import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.ui.diario.RendimentoDayInput
import it.evoluzione.evo4.ui.diario.buildDiario
import it.evoluzione.evo4.ui.diario.buildRendimentoWeek
import it.evoluzione.evo4.ui.diario.rendimentoDayLine
import it.evoluzione.evo4.ui.diario.rendimentoWeekEmptyText
import it.evoluzione.evo4.ui.diario.rendimentoWeekSummaryLine
import it.evoluzione.evo4.ui.diario.rendimentoWeekTitle

/**
 * Test del lotto 995 (programma priorità 18:51 punto 4; fronte E125)
 * — scritto PRIMA dell'implementazione. Regola: «Rendimento» ultimi
 * 7 giorni nel Diario = per giorno assunte/presunte/Delta del motore
 * unico (I-DAT-05, Delta = presunte − assunte); medie SOLO sui
 * giorni con presunte valide, numero dichiarato; presunte assenti
 * -> N/D onesto, nessun Delta e nessun punteggio composito.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // 1) Settimana completa: medie su 7 giorni, Delta coerente.
    val piena = (0..6).map { i ->
        RendimentoDayInput("2026-12-2${5 + i}", 2000.0 + i * 100, 3000.0)
    }
    val w = buildRendimentoWeek(piena)
    ck(w.days.size == 7 && w.validDays == 7, "settimana piena: 7 giorni validi: ${w.validDays}")
    ck(w.avgIntakeKcal == 2300.0, "media assunte 2.300: ${w.avgIntakeKcal}")
    ck(w.avgProjectedKcal == 3000.0, "media presunte 3.000: ${w.avgProjectedKcal}")
    ck(w.avgDeltaKcal == 700.0, "Delta medio = presunte - assunte = +700: ${w.avgDeltaKcal}")
    val linea = rendimentoDayLine(w.days[0])
    ck(linea.contains("assunte 2.000") && linea.contains("presunte 3.000") &&
        linea.contains("Delta +1.000 kcal"), "riga giorno con segno: $linea")
    val sintesi = rendimentoWeekSummaryLine(w)
    ck(sintesi != null && sintesi.contains("Media su 7 giorni con presunte") &&
        sintesi.contains("Delta medio +700 kcal"), "sintesi dichiarata: $sintesi")
    ck(rendimentoWeekTitle() == "RENDIMENTO · ULTIMI 7 GIORNI", "titolo blocco")

    // 2) Giorni senza presunte: esclusi dalle medie, N/D in riga.
    val mista = listOf(
        RendimentoDayInput("2026-12-29", 2000.0, 3000.0),
        RendimentoDayInput("2026-12-30", 2500.0, null),
        RendimentoDayInput("2026-12-31", 1000.0, 2000.0),
    )
    val wm = buildRendimentoWeek(mista)
    ck(wm.validDays == 2, "mista: 2 giorni validi: ${wm.validDays}")
    ck(wm.avgIntakeKcal == 1500.0 && wm.avgProjectedKcal == 2500.0 &&
        wm.avgDeltaKcal == 1000.0, "medie solo sui validi: ${wm.avgIntakeKcal}/${wm.avgProjectedKcal}/${wm.avgDeltaKcal}")
    val lineaNd = rendimentoDayLine(wm.days[1])
    ck(lineaNd.contains("presunte N/D") && !lineaNd.contains("Delta"),
        "riga N/D senza Delta inventato: $lineaNd")
    ck(rendimentoWeekSummaryLine(wm)?.contains("Media su 2 giorni") == true,
        "sintesi dichiara 2 giorni: ${rendimentoWeekSummaryLine(wm)}")

    // 3) Nessun giorno valido: tutto N/D, sintesi assente.
    val vuota = buildRendimentoWeek(listOf(
        RendimentoDayInput("2026-12-31", 0.0, null),
        RendimentoDayInput("2026-12-30", 500.0, 0.0),
    ))
    ck(vuota.validDays == 0 && vuota.avgDeltaKcal == null &&
        rendimentoWeekSummaryLine(vuota) == null, "vuota: medie null e sintesi assente")
    ck(rendimentoWeekEmptyText().contains("N/D"), "testo vuoto dichiarato: ${rendimentoWeekEmptyText()}")

    // 4) Integrazione buildDiario: campo popolato; default invariato.
    val st = buildDiario("2026-12-31", DayDiary("2026-12-31", emptyList()), 3000.0,
        rendimentoInputs = piena)
    ck(st.rendimentoWeek?.validDays == 7, "buildDiario popola rendimentoWeek")
    val stDefault = buildDiario("2026-12-31", DayDiary("2026-12-31", emptyList()), 3000.0)
    ck(stDefault.rendimentoWeek == null, "senza input: rendimentoWeek null (comportamento invariato)")

    println("RendimentoSetteGiorni995Check OK: 7 giorni assunte/presunte/Delta, medie solo sui validi, N/D onesti")
}
