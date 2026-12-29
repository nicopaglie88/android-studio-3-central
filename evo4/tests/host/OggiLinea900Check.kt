import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

private fun meal(id: String, type: String, createdAt: String?, kcal: Double): FoodMealRecord =
    FoodMealRecord(
        backendId = id, mealDate = "2026-12-29", mealType = type, source = "chat",
        externalRequestId = null,
        items = listOf(FoodItemRecord("alimento", 100.0, "g", kcal, 10.0, 20.0, 5.0, null, null)),
        createdAt = createdAt,
    )

fun main() {
    val snap = DaySnapshot.from(
        listOf(
            DailyValueRecord("sleep_duration_min", "2026-12-29", 221.0, null, "google_health"),
            DailyValueRecord("weight_kg", "2026-12-29", 88.8, null, "zepp"),
        ), "2026-12-29",
    )
    // Pasti registrati in ordine inverso rispetto ai pasti canonici:
    // dal lotto 956 l'ordine in linea segue gli ORARI FISSI C4 del tipo.
    val diary = DayDiary(
        "2026-12-29",
        listOf(
            meal("m2", "lunch", "2026-12-29T12:05:00Z", 890.0),
            meal("m1", "breakfast", "2026-12-29T05:55:00Z", 520.0),
        ),
    )
    val session = WorkoutSessionRecord(
        id = "s1", planId = "p1", planDayPosition = 0, planDayLabel = "Lunedì – gambe a",
        sessionDate = "2026-12-29", startedAt = "2026-12-29T06:02:00Z", endedAt = "2026-12-29T07:03:00Z",
        status = SessionStatus.COMPLETED, notes = null,
        exercises = listOf(
            SessionExerciseRecord(0, "Hack squat", 60, null, sets = listOf(
                ExerciseSetRecord(0, 8, 100.0, true, null),
                ExerciseSetRecord(1, 6, 100.0, true, null),
            )),
        ),
    )
    val summary = buildDaySummary(1410.0, 4060.0, MacroValues(120.0, 180.0, 50.0), MacroGoals())

    // --- Oggi in corso (mockup 39) ---
    val today = buildOggiLinea(OggiLineaInput(snap, diary, listOf(session), summary, isToday = true, nowMinutesOfDay = 15 * 60 + 40))
    val titles = today.events.map { it.title }
    check(titles.first() == "Sveglia", "sveglia prima: $titles")
    check(titles[1] == "Pesata", "pesata seconda: $titles")
    check(titles.indexOf("Colazione") < titles.indexOf("Pranzo"), "pasti ordinati da createdAt: $titles")
    check(titles.indexOf("Colazione") < titles.indexOf("Pesi · Lunedì – gambe a"), "colazione registrata 06:55 prima della seduta 07:02: $titles")
    check(titles.last() == "Riepilogo serale", "riepilogo ultimo: $titles")
    val lunch = today.events.first { it.title == "Pranzo" }
    // Lotto 956 (C4, scheda n. 28): ora del pasto = ORARIO FISSO del tipo
    // (Pranzo 13:30), MAI il createdAt di registrazione (13:05 Rome).
    check(lunch.timeLabel == "13:30", "ora fissa C4 del Pranzo, non il createdAt: ${lunch.timeLabel}")
    check(lunch.detail == "890 kcal", "dettaglio pasto: ${lunch.detail}")
    check(lunch.route == "diario", "tap pasto -> Diario")
    val sess = today.events.first { it.kind == OggiEventoKind.SESSIONE }
    check(sess.timeLabel == "07:02", "ora vera seduta Europe/Rome: ${sess.timeLabel}")
    check(sess.detail.contains("61 minuti"), "durata seduta: ${sess.detail}")
    check(sess.detail.contains("2 serie"), "serie seduta: ${sess.detail}")
    check(sess.route == "allenamento", "tap seduta -> Allenamento")
    val pesata = today.events.first { it.kind == OggiEventoKind.PESATA }
    check(pesata.detail.startsWith("88,8 kg"), "pesata del giorno: ${pesata.detail}")
    check(pesata.route == "misura", "tap pesata -> Misura")
    check(today.showNowMarker && today.nowLabel == "ADESSO · 15:40", "marcatore ADESSO: ${today.nowLabel}")
    check(today.events.last().future, "riepilogo di oggi e' futuro/segnaposto")
    check(today.emptyNote == null, "giornata piena: nessuna nota vuota")

    // --- Giorno passato (mockup 41): niente ADESSO, riepilogo coi totali ---
    val past = buildOggiLinea(OggiLineaInput(snap, diary, listOf(session), summary, isToday = false, nowMinutesOfDay = null))
    check(!past.showNowMarker && past.nowLabel == null, "giorno passato senza ADESSO")
    val rip = past.events.last()
    check(!rip.future, "riepilogo passato non e' futuro")
    check(rip.detail.contains("Assunte 1.410 kcal"), "riepilogo assunte: ${rip.detail}")
    check(rip.detail.contains("Consumo presunto 4.060 kcal"), "riepilogo consumo presunto: ${rip.detail}")
    check(rip.detail.contains("Delta +2.650 kcal"), "riepilogo Delta presunte-assunte: ${rip.detail}")
    check(rip.detail.contains("Proteine 120/170 g"), "riepilogo proteine: ${rip.detail}")

    // --- Giornata appena iniziata (mockup 40): solo Sveglia + frase onesta ---
    val early = buildOggiLinea(OggiLineaInput(snap, DayDiary("2026-12-29", emptyList()), emptyList(), null, isToday = true, nowMinutesOfDay = 7 * 60))
    check(early.emptyNote == OGGI_EMPTY_NOTE, "nota giornata appena iniziata")
    check(early.events.none { it.detail.contains("0 kcal") }, "nessuno zero finto")

    // --- Giorno passato vuoto: nota onesta, riepilogo non calcolabile ---
    val emptyPast = buildOggiLinea(OggiLineaInput(null, DayDiary("2026-12-28", emptyList()), emptyList(), null, isToday = false, nowMinutesOfDay = null))
    check(emptyPast.emptyNote == OGGI_PAST_EMPTY_NOTE, "nota giorno passato vuoto")
    check(emptyPast.events.last().detail.contains("non calcolabili"), "riepilogo passato senza dati onesto")

    // --- Lotto 902 (E89/T6-33): durata = derivazione unica del dettaglio ---
    // Seduta 07:03:50 -> 08:15:05 (Rome): durata vera 71'15" -> dettaglio 71'.
    // La vecchia formula (differenza dei minuti troncati) dava 72'.
    val sess902 = session.copy(
        id = "s902", startedAt = "2026-12-29T06:03:50Z", endedAt = "2026-12-29T07:15:05Z",
    )
    val linea902 = buildOggiLinea(OggiLineaInput(snap, diary, listOf(sess902), summary, isToday = true, nowMinutesOfDay = 15 * 60 + 40))
    val ev902 = linea902.events.first { it.kind == OggiEventoKind.SESSIONE }
    check(ev902.detail.contains("71 minuti"), "durata unica col dettaglio (71'): ${ev902.detail}")
    check(!ev902.detail.contains("72 minuti"), "mai il +1' della differenza dei floor: ${ev902.detail}")

    println("OggiLinea900Check OK")
}
