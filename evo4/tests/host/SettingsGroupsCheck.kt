import it.evoluzione.evo4.ui.impostazioni.SettingsEntryState
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsSpec
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsStore
import it.evoluzione.evo4.ui.impostazioni.buildSettingsGroupsState
import it.evoluzione.evo4.ui.impostazioni.buildSettingsGroupsUiState
import it.evoluzione.evo4.ui.impostazioni.parseEntryStates
import it.evoluzione.evo4.ui.impostazioni.parseSavedQuery
import it.evoluzione.evo4.ui.impostazioni.persistSettingsGroupsData
import it.evoluzione.evo4.ui.impostazioni.removeEntryState
import it.evoluzione.evo4.ui.impostazioni.searchSettingsGroups
import it.evoluzione.evo4.ui.impostazioni.serializeEntryStates
import it.evoluzione.evo4.ui.impostazioni.setEntryState

class MemGroupsStore(var states: String? = null, var query: String? = null) : SettingsGroupsStore {
    override fun readStatesRaw(): String? = states
    override fun writeStatesRaw(raw: String) { states = raw }
    override fun readQueryRaw(): String? = query
    override fun writeQueryRaw(raw: String) { query = raw }
}

fun main() {
    check(SettingsGroupsSpec.size == 7) { "sette gruppi dichiarati P1-35" }
    check(SettingsGroupsSpec.map { it.checklistId } == listOf("P1-36", "P1-37", "P1-38", "P1-39", "P1-40", "P1-41", "P1-43")) { "gruppi in sequenza P1-36..P1-43" }
    val allKeys = SettingsGroupsSpec.flatMap { g -> g.entries.map { "${g.id}/${it.id}" } }
    check(allKeys.size == 22 && allKeys.toSet().size == 22) { "22 voci di struttura, id univoci: ${allKeys.size}" }

    val fullDeclared = allKeys.map { it to SettingsEntryState.CONFIGURED }
    val full = buildSettingsGroupsState(fullDeclared)
    check(full.complete && full.declaredEntries == 22 && full.undeclaredEntries.isEmpty() && full.unknownEntryIds == 0 && full.duplicateEntryIds == 0) { "scenario completo: ${full.statusText}" }

    val partial = buildSettingsGroupsState(listOf(
        "obiettivi_calcoli/obiettivi" to SettingsEntryState.CONFIGURED,
        "account_sicurezza/blocco_app" to SettingsEntryState.DEFAULT,
    ))
    check(!partial.complete && partial.declaredEntries == 2 && partial.undeclaredEntries.size == 20 && partial.statusText.contains("voci senza stato")) { "parziale onesto: ${partial.statusText}" }
    check(partial.groups.first { it.group.id == "app_aggiornamenti" }.entries.all { it.state == null && it.statusText.contains("stato non impostato") }) { "gruppo senza dichiarazioni: voci mai presunte" }

    val mixed = buildSettingsGroupsState(listOf(
        "account_sicurezza/accesso" to SettingsEntryState.CONFIGURED,
        "account_sicurezza/accesso" to SettingsEntryState.NOT_CONFIGURED,
        "gruppo_inventato/voce" to SettingsEntryState.CONFIGURED,
        "account_sicurezza/voce_inventata" to SettingsEntryState.CONFIGURED,
    ))
    check(!mixed.complete && mixed.duplicateEntryIds == 1 && mixed.unknownEntryIds == 2 && mixed.declaredEntries == 1) { "misto: duplicati e sconosciuti rifiutati conteggiati: ${mixed.statusText}" }
    check(mixed.groups.first { it.group.id == "account_sicurezza" }.entries.first { it.entry.id == "accesso" }.state == SettingsEntryState.CONFIGURED) { "vale la prima dichiarazione" }

    val empty = buildSettingsGroupsState(emptyList())
    check(!empty.complete && empty.declaredEntries == 0 && empty.undeclaredEntries.size == 22) { "vuoto onesto: nessuna voce presunta" }

    val searchAll = searchSettingsGroups("  ", fullDeclared)
    check(searchAll.groups.size == 7 && searchAll.matchedEntries == 22) { "ricerca vuota = struttura intera" }
    val searchGroup = searchSettingsGroups("ASPETTO", fullDeclared)
    check(searchGroup.groups.size == 1 && searchGroup.groups[0].group.id == "aspetto_accessibilita" && searchGroup.matchedEntries == 3) { "titolo gruppo corrispondente = gruppo intero: ${searchGroup.statusText}" }
    val searchEntry = searchSettingsGroups("delta", fullDeclared)
    check(searchEntry.matchedEntries == 1 && searchEntry.groups[0].entries[0].entry.id == "delta") { "ricerca per voce singola: ${searchEntry.statusText}" }
    val searchBackup = searchSettingsGroups("backup", partial.groups.flatMap { gr -> gr.entries.filter { it.state != null }.map { "${gr.group.id}/${it.entry.id}" to it.state!! } })
    check(searchBackup.groups.size == 1 && searchBackup.groups[0].group.id == "backup_export_offline" && searchBackup.matchedEntries == 4) { "ricerca gruppo backup intero anche con stati parziali" }
    val searchNone = searchSettingsGroups("parolaassente", fullDeclared)
    check(searchNone.matchedEntries == 0 && searchNone.groups.isEmpty() && searchNone.statusText.contains("nessuna voce inventata")) { "nessun risultato dichiarato, mai inventato: ${searchNone.statusText}" }

    check(parseEntryStates(serializeEntryStates(fullDeclared)) == fullDeclared) { "roundtrip stati esatto" }
    check(parseEntryStates("account_sicurezza/accesso|CONFIGURED\nRotta senza stato\naccount_sicurezza/accesso|DEFAULT\nsconosciuto/x|CONFIGURED\naspetto_accessibilita/tema|STATO_INVENTATO\naspetto_accessibilita/tema|NOT_CONFIGURED") ==
        listOf("account_sicurezza/accesso" to SettingsEntryState.CONFIGURED, "aspetto_accessibilita/tema" to SettingsEntryState.NOT_CONFIGURED)) { "parse tollerante: corrotti/sconosciuti/duplicati saltati, mai corretti" }
    check(parseEntryStates(null).isEmpty() && parseEntryStates("").isEmpty()) { "parse vuoto onesto" }
    check(parseEntryStates("fonti_autorizzazioni/fitbit|CONFIGURED") == listOf("fonti_autorizzazioni/google_health" to SettingsEntryState.CONFIGURED)) { "alias legacy: stato salvato come fitbit riletto come google_health, mai perso" }
    check(allKeys.contains("fonti_autorizzazioni/google_health") && !allKeys.contains("fonti_autorizzazioni/fitbit")) { "struttura: voce google_health presente, fitbit legacy fuori struttura" }

    println("SettingsGroupsCheck OK: sette gruppi P1-35 in sequenza P1-36..P1-43 (senza P1-42 Notifiche, rimossa lotto 937) con 22 voci di struttura, stato per voce solo dichiarato e non dichiarato mai presunto, id sconosciuti e duplicati rifiutati conteggiati con prima dichiarazione che vale, ricerca su titolo gruppo intero o singole voci con risultato vuoto dichiarato e mai voci inventate, persistenza roundtrip/tollerante")

    // --- Passo 166: stato schermata Gruppi Impostazioni ---
    var declared = emptyList<Pair<String, SettingsEntryState>>()
    val unknownSet = setEntryState(declared, "gruppo_inventato/voce", SettingsEntryState.CONFIGURED)
    check(unknownSet.reason != null && unknownSet.declared.isEmpty()) { "chiave sconosciuta rifiutata senza modifiche: ${unknownSet.reason}" }
    declared = setEntryState(declared, "aspetto_accessibilita/tema", SettingsEntryState.CONFIGURED).declared
    declared = setEntryState(declared, "account_sicurezza/accesso", SettingsEntryState.DEFAULT).declared
    check(declared.size == 2) { "due dichiarazioni aggiunte: $declared" }
    declared = setEntryState(declared, "aspetto_accessibilita/tema", SettingsEntryState.NOT_CONFIGURED).declared
    check(declared.size == 2 && declared.first { it.first == "aspetto_accessibilita/tema" }.second == SettingsEntryState.NOT_CONFIGURED) { "sostituzione in loco senza duplicati: $declared" }
    val absentRemove = removeEntryState(declared, "aspetto_accessibilita/densita")
    check(absentRemove.reason != null && absentRemove.declared == declared) { "rimozione assente rifiutata senza modifiche" }
    declared = removeEntryState(declared, "account_sicurezza/accesso").declared
    check(declared.size == 1) { "rimozione dichiarata applicata: $declared" }

    val ui = buildSettingsGroupsUiState("delta", declared)
    check(!ui.realSettingsConnected && ui.groups.declaredEntries == 1 && ui.search.matchedEntries == 1 && ui.search.groups[0].entries[0].entry.id == "delta") { "stato schermata derivato dai soli dati dichiarati, ricerca applicata, impostazioni reali dichiarate non collegate: ${ui.statusText}" }
    val uiEmpty = buildSettingsGroupsUiState("", emptyList())
    check(uiEmpty.groups.declaredEntries == 0 && uiEmpty.search.matchedEntries == 22 && !uiEmpty.groups.complete) { "stato schermata vuoto onesto: nessuna voce presunta" }

    val store = MemGroupsStore()
    val persisted = persistSettingsGroupsData(store, "backup", declared)
    check(persisted.savedMessage != null && parseEntryStates(store.states) == declared && parseSavedQuery(store.query) == "backup") { "salvataggio via store con rilettura esatta di stati e query" }
    check(parseSavedQuery(null).isEmpty()) { "query assente = vuota, mai inventata" }

    println("SettingsGroupsCheck OK (passo 166): stato schermata con gruppi e ricerca derivati dai soli dati dichiarati e impostazioni reali dichiarate non collegate, dichiarazione con chiave sconosciuta rifiutata senza modifiche e sostituzione in loco senza duplicati, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")
}
