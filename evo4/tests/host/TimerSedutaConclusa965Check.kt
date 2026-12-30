import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*
import java.io.File

/**
 * Lotto 965 (E109/T6-43, ricollaudo chat 6 sulla 1167, osservazione 3):
 * nella vista in sola lettura di una seduta CONCLUSa il giorno prima
 * compariva «⏱ 18:31:49» che continuava a scorrere (nowMs − startedAt,
 * ticker da 1 s incondizionato in SedutaScreen).
 * Regola: il timer vive solo a seduta attiva; a seduta conclusa si
 * mostra la durata finale FERMA (endedAt − startedAt); senza endedAt
 * la riga si omette (mai un conteggio vivo inventato).
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-29T08:00:00Z", updatedAt = "2026-12-29T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 2, "8-10", 60.0, 90, null)))),
    )
    var s = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-29", "2026-12-29T07:12:00Z")
    s = toggleSet(s, 0, 0)
    val closed = closeSession(s, "2026-12-29T08:12:00Z") // durata vera: 1 ora esatta

    // Caso reale del report: lettura il 30/12 alle 01:47 -> durata FERMA 3600 s,
    // indipendente dall'istante di lettura (prima: ~18:31:49 e crescente).
    val read1 = java.time.Instant.parse("2026-12-30T00:47:00Z").toEpochMilli()
    val read2 = java.time.Instant.parse("2026-12-30T00:47:01Z").toEpochMilli()
    check(GymSessionLogic.sessionElapsedSec(closed, read1) == 3600L) { "COMPLETED: durata finale ferma 3600 s" }
    check(GymSessionLogic.sessionElapsedSec(closed, read2) == 3600L) { "COMPLETED: il valore NON scorre col tempo di lettura" }
    check(GymSessionLogic.elapsedText(3600L) == "1:00:00") { "testo durata ferma 1:00:00" }

    // COMPLETED senza endedAt: nessun conteggio vivo inventato -> riga omessa.
    val closedNoEnd = closed.copy(endedAt = null)
    check(GymSessionLogic.sessionElapsedSec(closedNoEnd, read1) == null) { "COMPLETED senza endedAt: null (riga omessa)" }

    // Seduta NON conclusa: conteggio vivo invariato.
    val active = s.copy(status = SessionStatus.ACTIVE)
    val t0 = java.time.Instant.parse("2026-12-29T07:12:00Z").toEpochMilli()
    check(GymSessionLogic.sessionElapsedSec(active, t0 + 754_000L) == 754L) { "ACTIVE: conteggio vivo now-inizio" }
    check(GymSessionLogic.sessionElapsedSec(s, t0 + 60_000L) == 60L) { "DRAFT: conteggio vivo now-inizio" }

    // startedAt assente: null in ogni stato.
    val noStart = active.copy(startedAt = null)
    check(GymSessionLogic.sessionElapsedSec(noStart, read1) == null) { "senza startedAt: null" }

    // Guardia sorgente: SedutaScreen rende via sessionElapsedSec e il
    // ticker da 1 s parte solo a seduta NON conclusa.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaScreen.kt").readText()
    check(screen.contains("sessionElapsedSec")) { "SedutaScreen deve usare sessionElapsedSec" }
    check(!screen.contains("(nowMs - it) / 1000")) { "SedutaScreen non deve piu' calcolare now-inizio inline" }
    check(screen.contains("!state.isClosed")) { "il ticker deve essere gated su seduta non conclusa" }

    println("TimerSedutaConclusa965Check OK: conclusa=durata ferma endedAt-startedAt, senza endedAt riga omessa, attiva=conteggio vivo invariato, ticker gated")
}
