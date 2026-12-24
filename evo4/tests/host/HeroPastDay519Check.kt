import it.evoluzione.evo4.ui.home.NextActionInput
import it.evoluzione.evo4.ui.home.heroFrom

/** Lotto 519: card Prossima azione riferita al giorno mostrato, mai a «oggi» per un giorno passato. */
fun main() {
    val past = heroFrom(NextActionInput(viewingPastDay = true, selectedDayLabel = "mer 23 dic 2026"))
    check(!past.title.contains("oggi", ignoreCase = true)) { "519: titolo giorno passato senza 'oggi': ${past.title}" }
    check(past.subtitle?.contains("23 dic 2026") == true) { "519: sottotitolo col giorno selezionato: ${past.subtitle}" }
    // Anche con un allenamento di oggi in input, la vista di un giorno passato vince.
    val pastBusy = heroFrom(NextActionInput(inProgressWorkout = "Pesi", viewingPastDay = true, selectedDayLabel = "mer 23 dic 2026"))
    check(pastBusy.title == past.title) { "519: giorno passato ha precedenza" }
    // Vista di oggi invariata.
    val today = heroFrom(NextActionInput())
    check(today.title == "Nessuna azione prevista oggi") { "519: oggi invariato: ${today.title}" }
    println("HeroPastDay519Check OK")
}
