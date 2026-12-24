import it.evoluzione.evo4.ui.home.HomeDateLogic

/** Lotto 518: reset della data Home a oggi al resume / cambio giorno. */
fun main() {
    val today = "2026-12-24"
    val yesterday = "2026-12-23"
    // Selezionato ieri, resume oggi -> reset.
    check(HomeDateLogic.shouldResetToToday(yesterday, today, today)) { "518: ieri selezionato deve resettare" }
    check(HomeDateLogic.dateToLoadOnResume(yesterday, today, today) == today) { "518: carica oggi" }
    // Stesso giorno, selezionato oggi -> nessun reset, navigazione libera in sessione.
    check(!HomeDateLogic.shouldResetToToday(today, today, today)) { "518: oggi resta" }
    check(HomeDateLogic.dateToLoadOnResume(today, today, today) == today) { "518: resta oggi" }
    // Selezionato un giorno passato nella stessa sessione SENZA resume: la logica
    // di resume e' l'unico punto di reset; qui verifichiamo solo che a parita' di
    // giorno di caricamento il reset scatti per selezionato != oggi.
    check(HomeDateLogic.shouldResetToToday("2026-12-20", today, today)) { "518: giorno vecchio resetta" }
    // Cambio giorno con app in memoria: caricata per ieri, selezionato era ieri
    // (= "oggi" di allora), ora e' oggi -> reset.
    check(HomeDateLogic.shouldResetToToday(yesterday, today, yesterday)) { "518: cambio giorno resetta" }
    check(HomeDateLogic.dateToLoadOnResume(yesterday, today, yesterday) == today) { "518: cambio giorno carica oggi" }
    // Nessuno stato ancora: nessun reset forzato oltre oggi.
    check(!HomeDateLogic.shouldResetToToday(null, today, null)) { "518: stato nullo nessun reset" }
    check(HomeDateLogic.dateToLoadOnResume(null, today, null) == today) { "518: nullo -> oggi" }
    println("HomeDateReset518Check OK")
}
