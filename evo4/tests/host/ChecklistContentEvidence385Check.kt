import it.evoluzione.evo4.ui.evoluzione.ChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.ChecklistReadiness
import it.evoluzione.evo4.ui.evoluzione.buildDeviceChecklist
import it.evoluzione.evo4.ui.evoluzione.deriveBackupChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.deriveStoriciChecklistEvidence

fun chk385(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // INC-03: export mai costruito = mai evidenza, pezzo nominato.
    val notBuilt = deriveBackupChecklistEvidence(false, false, false)
    chk385(!notBuilt.ok && notBuilt.missingDetail!!.contains("non costruito"), "export non costruito mai ok: $notBuilt")
    chk385(notBuilt.missingDetail!!.contains("non sono un backup"), "i giorni locali non sono un backup, dichiarato")
    // Export vuoto = mai ok.
    val empty = deriveBackupChecklistEvidence(true, true, true)
    chk385(!empty.ok && empty.missingDetail!!.contains("vuoto"), "export vuoto mai ok: $empty")
    // Checksum non riverificato = mai ok, nominato.
    val noChecksum = deriveBackupChecklistEvidence(true, false, false)
    chk385(!noChecksum.ok && noChecksum.missingDetail!!.contains("non riverificato"), "checksum mancante nominato: $noChecksum")
    // Export non vuoto + checksum riverificato = ok.
    chk385(deriveBackupChecklistEvidence(true, false, true).ok, "export reale + checksum = ok")

    // INC-04: vista non costruita / storico vuoto = mai ok, nominati.
    val notRead = deriveStoriciChecklistEvidence(false, 3, 2, 1)
    chk385(!notRead.ok && notRead.missingDetail!!.contains("non costruita"), "storici non letti mai ok: $notRead")
    val emptyHistory = deriveStoriciChecklistEvidence(true, 0, 0, 0)
    chk385(!emptyHistory.ok && emptyHistory.missingDetail!!.contains("vuoto"), "storico vuoto mai ok: $emptyHistory")
    chk385(deriveStoriciChecklistEvidence(true, 1, 0, 0).ok, "una pesata reale = ok")
    chk385(deriveStoriciChecklistEvidence(true, 0, 0, 2).ok, "allenamenti reali = ok")

    // Integrazione indice: le derivazioni negative NON accendono le voci
    // nemmeno con giorni locali presenti (il ripiego 383 non deve vincere).
    val neg = buildDeviceChecklist(
        ChecklistEvidence(
            localDataPresent = true,
            backupOk = notBuilt.ok, backupMissingDetail = notBuilt.missingDetail,
            storiciOk = emptyHistory.ok, storiciMissingDetail = emptyHistory.missingDetail,
        )
    )
    chk385(neg.items.first { it.code == "INC-03" }.readiness == ChecklistReadiness.IN_ATTESA, "INC-03 resta in attesa con derivazione negativa")
    chk385(neg.items.first { it.code == "INC-03" }.detail.contains("non costruito"), "INC-03 mostra il mancante derivato")
    chk385(neg.items.first { it.code == "INC-04" }.detail.contains("vuoto"), "INC-04 mostra il mancante derivato")
    // Derivazioni positive accendono; ripiego 383 invariato senza derivazioni.
    val pos = buildDeviceChecklist(
        ChecklistEvidence(
            backupOk = true, storiciOk = true,
        )
    )
    chk385(pos.items.first { it.code == "INC-03" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-03 ok solo da export+checksum")
    chk385(pos.items.first { it.code == "INC-04" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-04 ok solo da storico reale")
    val legacy = buildDeviceChecklist(ChecklistEvidence(localDataPresent = true))
    chk385(legacy.items.first { it.code == "INC-03" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "riapiego 383 INC-03 invariato senza derivazione")
    println("ChecklistContentEvidence385Check OK")
}
