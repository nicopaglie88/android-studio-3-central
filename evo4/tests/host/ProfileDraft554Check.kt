import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 554 (guasto provato sul campo 2026-12-25 12:27-12:35, build 852):
 * i campi del Profilo CANCELLAVANO il testo non salvato al cambio di
 * focus («1987» svanito toccando Sesso). Regola: bozza locale nata dai
 * valori salvati, mai sovrascritta da una ripubblicazione dello stato,
 * applicata solo a «Salva». Sequenza guida: digita anno -> cambia campo
 * (stato ripubblicato) -> digita sesso -> Salva -> entrambi persistiti.
 */
fun main() {
    val store = object : SettingsStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    // Bozza iniziale: altezza 169 precompilata (lotto 550), resto vuoto.
    var draft = draftsFromSettings(parseSettings(store.raw))
    check(draft.height == "169" && draft.birthYear == "" && draft.sex == "" && draft.waist == "") {
        "bozza iniziale dai salvati: $draft" }

    // Nicola digita l'anno, poi tocca il campo Sesso: lo stato salvato
    // viene ripubblicato (buildImpostazioni/load) -> la bozza NON cambia.
    draft = draft.copy(birthYear = "1987")
    val republished = parseSettings(store.raw)
    draft = draftsAfterSavedState(draft, republished)
    check(draft.birthYear == "1987") { "anno NON cancellato al cambio campo: $draft" }

    // Digita il sesso, altra ripubblicazione, poi UN solo Salva profilo.
    draft = draft.copy(sex = "M")
    draft = draftsAfterSavedState(draft, parseSettings(store.raw))
    check(draft.birthYear == "1987" && draft.sex == "M") { "entrambi i campi vivi prima del salva: $draft" }
    val (ok, _) = saveProfileFromDrafts(store, draft)
    check(ok) { "salvataggio dalla bozza riuscito" }
    val saved = parseSettings(store.raw)
    check(saved.heightCm == 169 && saved.birthYear == 1987 && saved.sex == "M") {
        "entrambi persistiti con un solo Salva: $saved" }

    // Obiettivi: stessa regola (digita, ripubblicazione, salva).
    var g = draftsFromSettings(saved)
    g = g.copy(stepGoal = "12000", weightGoal = "85,5")
    g = draftsAfterSavedState(g, parseSettings(store.raw))
    check(g.stepGoal == "12000" && g.weightGoal == "85,5") { "bozza obiettivi intatta: $g" }
    val (okG, _) = saveGoalsFromDrafts(store, g)
    val savedG = parseSettings(store.raw)
    check(okG && savedG.stepGoal == 12000 && savedG.weightGoalKg == 85.5) { "obiettivi persistiti: $savedG" }
    check(savedG.birthYear == 1987 && savedG.sex == "M") { "salva obiettivi non tocca il profilo: $savedG" }

    // Bozza nuova dopo il salvataggio = valori salvati (riapertura schermata).
    val reopened = draftsFromSettings(parseSettings(store.raw))
    check(reopened.birthYear == "1987" && reopened.sex == "M" && reopened.stepGoal == "12000") {
        "riapertura dai salvati: $reopened" }

    println("ProfileDraft554Check OK: bozza locale Impostazioni/Profilo mai cancellata da ripubblicazioni di stato, un solo Salva persiste anno+sesso insieme, obiettivi con la stessa regola")
}
