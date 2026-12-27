import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.allenamento.*

/** E54 (quadro C.3): con seduta in corso la proposta non compete con «Riprendi»; quadrati compatti. */
fun main() {
    check(GymHomeLogic.SQUARE_ICON_DP == 28) { "icona quadrati compatta: ${GymHomeLogic.SQUARE_ICON_DP}" }
    check(GymHomeLogic.SQUARE_V_PADDING_DP == 10) { "padding verticale quadrati: ${GymHomeLogic.SQUARE_V_PADDING_DP}" }
    val base = AllenamentoState("h", null, emptyList(), emptyList(), emptyList(), null)
    check(!GymHomeLogic.proposalBlockedByActive(base)) { "senza seduta attiva la proposta deve restare libera" }
    val rec = WorkoutSessionRecord(id = "s1", planId = null, planDayPosition = null,
        planDayLabel = "Giorno A", sessionDate = "2026-12-27", startedAt = null, endedAt = null,
        status = SessionStatus.ACTIVE, notes = null)
    val row = SessionRow(rec, "Giorno A", "3/10 serie", null)
    val conAttiva = base.copy(active = row)
    check(GymHomeLogic.proposalBlockedByActive(conAttiva)) { "con seduta attiva la proposta deve essere bloccata" }
    check(GymHomeLogic.proposalBlockedText(conAttiva).contains("Seduta in corso")) { "testo blocco: ${GymHomeLogic.proposalBlockedText(conAttiva)}" }
    println("AllenamentoPrimariaE54Check OK: primaria unica con seduta attiva, quadrati 28/10")
}
