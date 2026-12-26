import it.evoluzione.evo4.ui.allenamento.AllenamentoState
import it.evoluzione.evo4.ui.allenamento.nextActionText
import it.evoluzione.evo4.ui.impostazioni.SettingsStore
import it.evoluzione.evo4.ui.impostazioni.buildImpostazioni
import it.evoluzione.evo4.ui.impostazioni.draftsFromSettings
import it.evoluzione.evo4.ui.impostazioni.parseSettings
import it.evoluzione.evo4.ui.impostazioni.saveMacroGoals
import it.evoluzione.evo4.ui.impostazioni.saveMacroGoalsFromDrafts
import java.io.File

private class MemStore583(var raw: String? = null) : SettingsStore {
    override fun readRaw(): String? = raw
    override fun writeRaw(value: String) { raw = value }
}

fun main() {
    // Obiettivi macro: salvataggio valido, round-trip, rifiuto fuori range.
    val store = MemStore583()
    val (ok, state) = saveMacroGoals(store, "180", "300", "70")
    check(ok) { "salvataggio macro valido" }
    val saved = parseSettings(store.raw)
    check(saved.proteinGoalG == 180 && saved.carbsGoalG == 300 && saved.fatGoalG == 70) { "macro persistiti: $saved" }
    check(state.macroGoalsText.contains("proteine 180 g")) { "testo macro: ${state.macroGoalsText}" }
    check(state.macroGoalsText.contains("kcal: automatico")) { "kcal resta automatico" }
    val before = store.raw
    val (okBad, _) = saveMacroGoals(store, "180", "9999", "70")
    check(!okBad && store.raw == before) { "fuori range rifiutato, nulla scritto" }
    // Dalla bozza: i campi macro nascono dai valori salvati (lotto 554).
    val drafts = draftsFromSettings(saved)
    check(drafts.proteinGoal == "180" && drafts.carbsGoal == "300" && drafts.fatGoal == "70") { "bozza macro: $drafts" }
    val store2 = MemStore583()
    val (ok2, _) = saveMacroGoalsFromDrafts(store2, drafts.copy(proteinGoal = "190"))
    check(ok2 && parseSettings(store2.raw).proteinGoalG == 190) { "salva macro da bozza" }
    check(buildImpostazioni(saved).macroGoalsText.startsWith("Obiettivi macro Diario:")) { "build macro text" }

    // Prossima azione in Allenamento: rami onesti.
    val empty = AllenamentoState(header = "Nessuna scheda", active = null, resumableDrafts = emptyList(),
        plans = emptyList(), recentCompleted = emptyList(), emptyText = "vuoto")
    check(nextActionText(empty) == "Crea la tua prima scheda per iniziare") { "azione senza schede" }
    check(nextActionText(empty.copy(plans = listOf())) == "Crea la tua prima scheda per iniziare") { "ancora senza schede" }

    // Sorgenti: la card NON e' piu' renderizzata in Home; vive in Allenamento.
    val homeSrc = File("app/src/main/java/it/evoluzione/evo4/ui/home/HomeScreen.kt").readText()
    check(!homeSrc.contains("HeroCard(")) { "Home senza HeroCard" }
    val allSrc = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    // Lotto 607 (ridisegno palestra, G7): la card «PROSSIMA AZIONE» e'
    // sostituita dalla card PROPOSTA unica a rotazione di GymHomeLogic.
    check(allSrc.contains("GymHomeLogic.proposalLabel") && !allSrc.contains("PROSSIMA AZIONE")) { "Allenamento con proposta unica palestra" }
    val impSrc = File("app/src/main/java/it/evoluzione/evo4/ui/impostazioni/ImpostazioniScreen.kt").readText()
    check(impSrc.contains("Salva obiettivi macro") && impSrc.contains("onSaveMacroGoals")) { "Impostazioni con campi macro" }
    println("Dashboard583Check OK")
}
