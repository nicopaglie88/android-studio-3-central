import it.evoluzione.evo4.ui.sessioni.CardioModeChoice
import it.evoluzione.evo4.ui.sessioni.CardioStartMode
import it.evoluzione.evo4.ui.sessioni.ManualControlState
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.cardioModeActiveLine
import it.evoluzione.evo4.ui.sessioni.cardioModeOptions
import it.evoluzione.evo4.ui.sessioni.parseCardioChoice
import it.evoluzione.evo4.ui.sessioni.parseManualControl
import it.evoluzione.evo4.ui.sessioni.serializeCardioChoice
import it.evoluzione.evo4.ui.sessioni.serializeManualControl
import it.evoluzione.evo4.ui.sessioni.startManual
import it.evoluzione.evo4.ui.sessioni.validateCardioChoice
import java.io.File

// Lotto 914 (E96, scheda n. 18): avvio Cardio con scelta modalita' —
// Minuti / Chilometri / Intensita' (solo predisposizione) / Libero.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Opzioni: 4 modi, Intensita' NON avviabile e dichiarata da studiare.
    val opts = cardioModeOptions()
    check(opts.size == 4, "opzioni attese 4, trovate ${opts.size}")
    val inten = opts.first { it.mode == CardioStartMode.INTENSITA }
    check(!inten.startable && inten.detail.contains("Da studiare con Nicola"),
        "Intensita' deve restare predisposizione dichiarata: $inten")
    check(opts.filter { it.startable }.size == 3, "avviabili attesi 3")

    // Validazioni obiettivi.
    check(validateCardioChoice(CardioStartMode.MINUTI, "30").first == CardioModeChoice(CardioStartMode.MINUTI, 30.0),
        "minuti 30 deve validare")
    check(validateCardioChoice(CardioStartMode.MINUTI, "0").first == null, "minuti 0 rifiutato")
    check(validateCardioChoice(CardioStartMode.MINUTI, "1441").first == null, "minuti 1441 rifiutato")
    check(validateCardioChoice(CardioStartMode.MINUTI, "abc").first == null, "minuti testo rifiutato")
    check(validateCardioChoice(CardioStartMode.CHILOMETRI, "5,5").first == CardioModeChoice(CardioStartMode.CHILOMETRI, 5.5),
        "km 5,5 deve validare")
    check(validateCardioChoice(CardioStartMode.CHILOMETRI, "0").first == null, "km 0 rifiutato")
    check(validateCardioChoice(CardioStartMode.CHILOMETRI, "201").first == null, "km 201 rifiutato")
    check(validateCardioChoice(CardioStartMode.LIBERO, null).first == CardioModeChoice(CardioStartMode.LIBERO),
        "libero senza obiettivo")
    check(validateCardioChoice(CardioStartMode.INTENSITA, null).first == null, "intensita' mai avviabile")

    // Serializzazione scelta: round-trip e parse tollerante.
    check(parseCardioChoice(serializeCardioChoice(CardioModeChoice(CardioStartMode.MINUTI, 30.0))) ==
        CardioModeChoice(CardioStartMode.MINUTI, 30.0), "round-trip minuti")
    check(parseCardioChoice(serializeCardioChoice(CardioModeChoice(CardioStartMode.CHILOMETRI, 5.5))) ==
        CardioModeChoice(CardioStartMode.CHILOMETRI, 5.5), "round-trip km")
    check(parseCardioChoice(serializeCardioChoice(CardioModeChoice(CardioStartMode.LIBERO))) ==
        CardioModeChoice(CardioStartMode.LIBERO), "round-trip libero")
    check(parseCardioChoice("INTENSITA|") == null, "intensita' non deve mai rientrare da persistenza")
    check(parseCardioChoice("MINUTI|9999") == null, "obiettivo fuori range scartato")
    check(parseCardioChoice("boh") == null && parseCardioChoice(null) == null, "parse tollerante")

    // Riga obiettivo in sessione: i km dichiarano la fonte a fine sessione.
    val kmLine = cardioModeActiveLine(CardioModeChoice(CardioStartMode.CHILOMETRI, 5.0))
    check(kmLine != null && kmLine.contains("a fine sessione"), "riga km deve dichiarare la fonte: $kmLine")
    check(cardioModeActiveLine(CardioModeChoice(CardioStartMode.MINUTI, 45.0))!!.contains("45 min"),
        "riga minuti")
    check(cardioModeActiveLine(null) == null, "nessuna scelta = nessuna riga inventata")

    // Stato sessione: avvio Cardio con scelta persiste e si rilegge;
    // la forma storica a 3 campi resta leggibile; la scelta NON si applica ai Pesi.
    val started = startManual(ManualControlState(), ManualSessionType.CARDIO, 1000,
        cardio = CardioModeChoice(CardioStartMode.MINUTI, 30.0))
    check(started.reason == null && started.state.activeCardio == CardioModeChoice(CardioStartMode.MINUTI, 30.0),
        "stato attivo senza scelta: ${started.state}")
    val raw = serializeManualControl(started.state)
    check(raw == "A|CARDIO|1000|MINUTI|30", "serializzazione attiva estesa: '$raw'")
    check(parseManualControl(raw).activeCardio == CardioModeChoice(CardioStartMode.MINUTI, 30.0),
        "rilettura scelta da persistenza")
    check(parseManualControl("A|CARDIO|1000").activeCardio == null, "forma storica a 3 campi leggibile")
    val pesi = startManual(ManualControlState(), ManualSessionType.PESI, 1000,
        cardio = CardioModeChoice(CardioStartMode.MINUTI, 30.0))
    check(pesi.state.activeCardio == null, "la scelta cardio non deve applicarsi ai Pesi")

    // Cablaggio superficie.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(screen.contains("onCardioStart: (it.evoluzione.evo4.ui.sessioni.CardioModeChoice) -> Unit"),
        "AllenamentoScreen senza onCardioStart")
    check(screen.contains("Avvia CARDIO — scegli la modalità") && screen.contains("cardioModeActiveLine"),
        "dialogo modalita' o riga obiettivo assenti")
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/sessioni/ManualSessionViewModel.kt").readText()
    check(vm.contains("fun startCardio(choice: CardioModeChoice, nowSec: Long)"), "VM senza startCardio")
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("onCardioStart = { choice -> manualSessionViewModel.startCardio(choice,"),
        "MainActivity non cabla onCardioStart")
    println("CardioModo914 OK: modalita' validate, Intensita' predisposta, persistenza retrocompatibile")
}
