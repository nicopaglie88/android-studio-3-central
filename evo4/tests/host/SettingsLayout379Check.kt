import it.evoluzione.evo4.ui.impostazioni.*
import it.evoluzione.evo4.ui.theme.TextWrapPolicy

fun main() {
    val l = buildSettingsLayout()
    check(l.complete) { "partizione incompleta" }
    check(l.dailyGroups.map { it.id } == listOf("aspetto_accessibilita", "notifiche", "obiettivi_calcoli")) { "quotidiani: ${l.dailyGroups.map { it.id }}" }
    check(l.otherGroups.size == 5 && l.dailyGroups.size == 3) { "gruppi ${l.dailyGroups.size}/${l.otherGroups.size}" }
    check(l.dailyEntries + l.otherEntries == l.totalEntries && l.totalEntries == 27) { "voci ${l.dailyEntries}+${l.otherEntries}!=${l.totalEntries}" }
    check(l.otherHeaderText == "Altre impostazioni (18 voci)") { l.otherHeaderText }
    val full = buildSettingsGroupsState(emptyList())
    check(dailyGroupResults(l, full.groups).size == 3)
    check(otherGroupResults(l, full.groups).size == 5)
    check(dailyGroupResults(l, full.groups).flatMap { it.entries }.size + otherGroupResults(l, full.groups).flatMap { it.entries }.size == 27)
    // leggibilita': testi accorciati
    val imp = buildImpostazioni(EvoSettings())
    check(imp.noteText.length <= 60) { imp.noteText }
    // politica a-capo
    check(TextWrapPolicy.LINE_BREAK_STRATEGY == "PARAGRAPH" && TextWrapPolicy.HYPHENATION == "NONE" && TextWrapPolicy.WORDS_NEVER_SPLIT)
    println("SettingsLayout379Check OK: quotidiani ${l.dailyEntries} voci, altre ${l.otherEntries} voci, totale ${l.totalEntries}, nessuna voce eliminata; nota breve; a-capo PARAGRAPH/no-sillabazione")
}
