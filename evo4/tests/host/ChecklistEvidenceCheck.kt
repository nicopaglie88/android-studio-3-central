import it.evoluzione.evo4.ui.prove.ChecklistEvidenceExpectedItems
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceStore
import it.evoluzione.evo4.ui.prove.DeclaredEvidence
import it.evoluzione.evo4.ui.prove.EvidenceKind
import it.evoluzione.evo4.ui.prove.addDeclaredEvidence
import it.evoluzione.evo4.ui.prove.buildChecklistEvidenceState
import it.evoluzione.evo4.ui.prove.buildChecklistEvidenceUiState
import it.evoluzione.evo4.ui.prove.parseEvidence
import it.evoluzione.evo4.ui.prove.persistChecklistEvidenceData
import it.evoluzione.evo4.ui.prove.removeDeclaredEvidence
import it.evoluzione.evo4.ui.prove.serializeEvidence

private val expected = listOf("P0-01", "P1-49", "INC-12")

fun main() {
    check(EvidenceKind.entries.map { it.id } == listOf("build", "dispositivo", "artefatto", "dati_reali")) {
        "tipi prova fissi: build, dispositivo, artefatto, dati_reali" }

    val fullEvidence = listOf(
        DeclaredEvidence("P0-01", "build", "EVO4-176"),
        DeclaredEvidence("P1-49", "dispositivo", "collaudo-lab-2026-12-20"),
        DeclaredEvidence("INC-12", "artefatto", "inventario-residuo-passo190"),
    )
    val full = buildChecklistEvidenceState(expected, fullEvidence)
    check(full.traceabilityDeclaredComplete && !full.evidenceBackupExecuted) {
        "completo dichiarato: tracciabilita' dichiarata completa ma backup prove mai presunto eseguito: ${full.statusText}" }
    check(full.itemsWithEvidence == 3 && full.expectedItems == 3 && full.totalEvidence == 3 && full.missingItems.isEmpty()) {
        "3/3 voci con prova dichiarata" }
    check(full.statusText.contains("backup delle prove NON eseguito")) {
        "lo stato dichiara che il backup prove non e' eseguito" }

    val mixed = buildChecklistEvidenceState(expected, listOf(
        DeclaredEvidence("P0-01", "build", "EVO4-176"),
        DeclaredEvidence("P0-01", "build", "EVO4-176"),
        DeclaredEvidence("P9-99", "build", "EVO4-176"),
        DeclaredEvidence("P1-49", "magia", "bacchetta"),
        DeclaredEvidence("INC-12", "artefatto", "riferimento|rotto"),
        DeclaredEvidence("INC-12", "artefatto", "  "),
    ))
    check(!mixed.traceabilityDeclaredComplete && mixed.itemsWithEvidence == 1 && mixed.totalEvidence == 1) {
        "misto: solo 1 voce con prova valida dichiarata: ${mixed.statusText}" }
    check(mixed.duplicateRejected == 1 && mixed.unknownItemRejected == 1 &&
        mixed.unknownKindRejected == 1 && mixed.invalidReferenceRejected == 2) {
        "misto: duplicato, voce sconosciuta, tipo sconosciuto e 2 riferimenti non validi rifiutati conteggiati" }
    check(mixed.missingItems == listOf("P1-49", "INC-12")) {
        "misto: voci senza prova valida elencate mancanti, mai presunte collaudate" }

    val empty = buildChecklistEvidenceState(expected, emptyList())
    check(!empty.traceabilityDeclaredComplete && !empty.evidenceBackupExecuted &&
        empty.itemsWithEvidence == 0 && empty.missingItems == expected) {
        "vuoto onesto: nessuna voce provata, tutte mancanti: ${empty.statusText}" }

    val kindCase = buildChecklistEvidenceState(expected, listOf(DeclaredEvidence("P0-01", " BUILD ", "EVO4-176")))
    check(kindCase.totalEvidence == 1 && kindCase.items.first().evidence.first().kindId == "build") {
        "tipo prova normalizzato (spazi/maiuscole) senza mappare sconosciuti" }

    check(parseEvidence(serializeEvidence(fullEvidence)) == fullEvidence) { "roundtrip riferimenti esatto" }
    check(parseEvidence("P0-01|build|EVO4-176\nP1-49|magia|x\nriga-corrotta\nINC-12|artefatto|\nP1-49|dispositivo|lab") ==
        listOf(DeclaredEvidence("P0-01", "build", "EVO4-176"), DeclaredEvidence("P1-49", "dispositivo", "lab"))) {
        "parse tollerante: sconosciuti/corrotti/vuoti saltati, mai corretti ne' mappati" }
    check(parseEvidence(null).isEmpty() && parseEvidence("").isEmpty()) { "parse vuoto onesto" }

    println("ChecklistEvidenceCheck OK: tracciabilita' prove checklist INC-12 dai soli riferimenti dichiarati per voce attesa (build/dispositivo/artefatto/dati_reali), voci senza prova elencate mai presunte collaudate, voce fuori elenco/tipo sconosciuto/riferimento vuoto o con separatore/duplicato rifiutati conteggiati, backup delle prove dichiarato NON eseguito e mai presunto, contenuto delle prove mai verificato, roundtrip e parse tollerante")

    // --- Stato schermata (passo 192) ---
    check(ChecklistEvidenceExpectedItems == listOf("INC-01", "INC-03", "INC-04", "INC-09", "INC-10", "INC-12")) {
        "schermata: elenco atteso dichiarato = le 6 voci INC da collaudare dell'inventario passo 190" }
    val screenFull = ChecklistEvidenceExpectedItems.map { DeclaredEvidence(it, "build", "EVO4-176") }
    val uiFull = buildChecklistEvidenceUiState(ChecklistEvidenceExpectedItems, screenFull)
    check(uiFull.traceability.traceabilityDeclaredComplete && !uiFull.evidenceBackupExecuted && !uiFull.traceability.evidenceBackupExecuted) {
        "schermata: tracciabilita' dichiarata completa sulle 6 voci INC con backup prove dichiarato NON eseguito" }
    val addOk = addDeclaredEvidence(emptyList(), ChecklistEvidenceExpectedItems, "INC-01", "build", "EVO4-176")
    check(addOk.reason == null && addOk.evidence == listOf(DeclaredEvidence("INC-01", "build", "EVO4-176"))) {
        "schermata: riferimento valido dichiarato aggiunto" }
    val addOut = addDeclaredEvidence(emptyList(), ChecklistEvidenceExpectedItems, "INC-02", "build", "EVO4-176")
    check(addOut.reason != null && addOut.evidence.isEmpty()) {
        "schermata: voce legacy fuori elenco (INC-02) rifiutata senza modifiche, mai aggiunta" }
    val addKind = addDeclaredEvidence(emptyList(), ChecklistEvidenceExpectedItems, "INC-01", "magia", "x")
    check(addKind.reason != null && addKind.evidence.isEmpty()) { "schermata: tipo sconosciuto rifiutato senza modifiche, mai mappato" }
    val addRef = addDeclaredEvidence(emptyList(), ChecklistEvidenceExpectedItems, "INC-01", "build", "a|b")
    check(addRef.reason != null && addRef.evidence.isEmpty()) { "schermata: riferimento con separatore rifiutato senza modifiche, mai riscritto" }
    val addDup = addDeclaredEvidence(addOk.evidence, ChecklistEvidenceExpectedItems, "INC-01", "build", "EVO4-176")
    check(addDup.reason != null && addDup.evidence == addOk.evidence) { "schermata: duplicato esatto rifiutato senza modifiche" }
    val remOk = removeDeclaredEvidence(addOk.evidence, "INC-01", "build", "EVO4-176")
    check(remOk.reason == null && remOk.evidence.isEmpty()) { "schermata: riferimento dichiarato rimosso" }
    val remAbsent = removeDeclaredEvidence(emptyList(), "INC-01", "build", "EVO4-176")
    check(remAbsent.reason != null && remAbsent.evidence.isEmpty()) { "schermata: rimozione con assente rifiutata" }
    var storedEvidence: String? = null
    val fakeStore = object : ChecklistEvidenceStore {
        override fun readEvidenceRaw(): String? = storedEvidence
        override fun writeEvidenceRaw(raw: String) { storedEvidence = raw }
    }
    val persisted = persistChecklistEvidenceData(fakeStore, ChecklistEvidenceExpectedItems, screenFull)
    check(persisted.savedMessage != null && parseEvidence(fakeStore.readEvidenceRaw()) == screenFull) {
        "schermata: salvataggio via store con rilettura esatta dei riferimenti" }
    println("ChecklistEvidenceScreenCheck OK: stato schermata con tracciabilita' derivata dai soli riferimenti dichiarati per le 6 voci INC attese e backup prove dichiarato NON eseguito e mai presunto, aggiunte con fuori elenco/tipo sconosciuto/separatore/duplicato rifiutate senza modifiche, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")
}
