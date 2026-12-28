import it.evoluzione.evo4.ui.allenamento.*

/** Lotto 883 (correzione K4): giornata Cardio/Camminata dai dati Health di oggi. */
fun main() {
    // Cardio: 129' Health (caso reale collaudo 1085) = fatto oggi.
    check(cardioDoneToday(129.0)) { "129 min deve essere fatto oggi" }
    check(!cardioDoneToday(0.0)) { "0 min non e' fatto" }
    check(!cardioDoneToday(null)) { "dato assente non e' fatto" }
    val rows = cardioDayRows(129.0)
    check(rows.size == 1 && rows[0].contains("129") && rows[0].contains("Health")) { "riga cardio Health: $rows" }
    check(cardioDayRows(0.0).isEmpty() && cardioDayRows(null).isEmpty()) { "senza cardio oggi niente righe" }
    // Camminata: passi di oggi dichiarati come passi, mai seduta inventata.
    val wrows = camminataDayRows(21300.0)
    check(wrows.size == 1 && wrows[0].contains("passi") && wrows[0].contains("Health")) { "riga camminata: $wrows" }
    check(!wrows[0].contains("Durata")) { "camminata senza durata inventata: $wrows" }
    check(camminataDayRows(0.0).isEmpty() && camminataDayRows(null).isEmpty()) { "senza passi niente righe" }
    // Lo stato porta i dati Health attraverso buildAllenamento.
    val st = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-28",
        todayCardioMin = 129.0, todaySteps = 21300.0))
    check(st.todayCardioMin == 129.0 && st.todaySteps == 21300.0) { "stato deve portare i dati Health" }
    println("AllenamentoK883Check OK: cardio fatto-oggi da Health, camminata passi, stato cablato")
}
