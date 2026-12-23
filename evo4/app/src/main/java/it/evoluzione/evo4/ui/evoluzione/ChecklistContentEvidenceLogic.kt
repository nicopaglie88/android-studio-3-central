package it.evoluzione.evo4.ui.evoluzione

/**
 * Passo 385 (fronte 4, preparazione collaudo checklist):
 * derivazione ONESTA delle due evidenze che i passi 383/384
 * alimentavano con la sola presenza di giorni locali — INC-03
 * (backup gestito) e INC-04 (storici/parita').
 *
 * Regole, mai derogate:
 * - INC-03: giorni locali presenti NON sono un backup. Il
 *   prerequisito e' presente solo se in questa sessione e' stato
 *   costruito un documento di export NON vuoto e il suo checksum
 *   SHA-256 e' stato riverificato (verifyExport ok). Export mai
 *   costruito, export vuoto e checksum non verificato sono assenti
 *   col pezzo mancante NOMINATO.
 * - INC-04: il prerequisito e' presente solo se la vista Storici
 *   e' stata costruita in questa sessione con almeno una riga
 *   reale (pesate, pasti o allenamenti completati). La parita' col
 *   legacy resta comunque da collaudare sul dispositivo: qui si
 *   dichiara solo che esiste uno storico locale reale da
 *   confrontare, mai che la parita' sia verificata.
 * Nessuna rete, nessuna presunzione: solo i fatti forniti contano.
 */

fun deriveBackupChecklistEvidence(
    exportBuilt: Boolean,
    countsEmpty: Boolean,
    checksumOk: Boolean,
): ChecklistDerivation = when {
    !exportBuilt -> ChecklistDerivation(
        false,
        "documento di export non costruito in questa sessione: i soli giorni locali non sono un backup — prerequisito assente",
    )
    countsEmpty -> ChecklistDerivation(
        false,
        "export costruito ma vuoto (0 valori, 0 pasti, 0 schede, 0 sedute): nessun contenuto reale da sottoporre a backup gestito",
    )
    !checksumOk -> ChecklistDerivation(
        false,
        "checksum SHA-256 dell'export non riverificato in questa sessione: integrita' del backup non dimostrata, mai presunta",
    )
    else -> ChecklistDerivation(true, null)
}

fun deriveStoriciChecklistEvidence(
    built: Boolean,
    weightRows: Int,
    mealRows: Int,
    workoutRows: Int,
): ChecklistDerivation = when {
    !built -> ChecklistDerivation(
        false,
        "vista Storici non costruita in questa sessione: nessuno storico locale letto, confronto di parita' non preparabile",
    )
    weightRows + mealRows + workoutRows == 0 -> ChecklistDerivation(
        false,
        "storico locale letto ma vuoto (0 pesate, 0 pasti, 0 allenamenti completati): nessun contenuto reale per il confronto di parita'",
    )
    else -> ChecklistDerivation(true, null)
}
