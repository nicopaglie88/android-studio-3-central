import it.evoluzione.evo4.ui.widget.*

/**
 * Lotto 557 — propagazione della regola bozza locale del lotto 554
 * (guasto provato sul campo 2026-12-25 sulla build 852) alla schermata
 * «Widget e scorciatoie»: gli 8 campi «Dati dichiarati» erano legati a
 * remember(state.data) sull'intero oggetto, cosi' qualsiasi
 * ripubblicazione dei dati salvati (dichiarare/rimuovere una rotta)
 * cancellava tutti i testi non salvati.
 * Sequenza guida: apri con dati salvati -> digita delta e fonte ->
 * dichiara una rotta (stato ripubblicato con dati diversi) -> i testi
 * digitati RESTANO -> il salvataggio applica la bozza con il parse
 * esistente (serialize/parse invariati).
 */
fun main() {
    val saved = DeclaredWidgetData(
        deltaKcal = -120.0, totalSteps = 21000L, cardioSteps = 8000L, dailySteps = 13000L,
        stepsSource = "Fitbit Air", stepsTimeLabel = "08:10", nextActionTitle = "Allenamento",
        nextActionRoute = "allenamento",
    )
    val draft0 = draftsFromDeclaredData(saved)
    check(draft0.delta == "-120.0" && draft0.totalSteps == "21000" && draft0.cardioSteps == "8000") {
        "bozza iniziale passi/delta errata: $draft0"
    }
    check(draft0.stepsSource == "Fitbit Air" && draft0.actionRoute == "allenamento") {
        "bozza iniziale fonte/azione errata: $draft0"
    }

    // Bozza da dati mai dichiarati: campi vuoti, rotta null (mai inventati).
    val empty = draftsFromDeclaredData(DeclaredWidgetData())
    check(empty.delta == "" && empty.totalSteps == "" && empty.actionRoute == null) {
        "bozza da dati vuoti deve restare vuota: $empty"
    }

    // Digita, poi lo stato viene ripubblicato con dati diversi: bozza vince.
    val typed = draft0.copy(delta = "-95,5", stepsSource = "Health Connect")
    val after = widgetDraftsAfterSavedState(typed, saved.copy(deltaKcal = 0.0, stepsSource = "Altro"))
    check(after == typed) { "bozza Widget sovrascritta dai dati ripubblicati: $after" }

    // Il salvataggio applica la bozza tramite la serializzazione esistente.
    val roundTrip = parseWidgetData(
        serializeWidgetData(
            DeclaredWidgetData(
                deltaKcal = parseWidgetDouble(after.delta),
                totalSteps = parseWidgetLong(after.totalSteps),
                cardioSteps = parseWidgetLong(after.cardioSteps),
                dailySteps = parseWidgetLong(after.dailySteps),
                stepsSource = after.stepsSource,
                stepsTimeLabel = after.stepsTime,
                nextActionTitle = after.actionTitle,
                nextActionRoute = after.actionRoute,
            )
        )
    )
    check(roundTrip.deltaKcal == -95.5 && roundTrip.stepsSource == "Health Connect") {
        "salvataggio da bozza errato: $roundTrip"
    }
    check(roundTrip.totalSteps == 21000L && roundTrip.nextActionRoute == "allenamento") {
        "salvataggio da bozza ha perso i campi invariati: $roundTrip"
    }

    println("WIDGET-DRAFT-557 OK")
}
