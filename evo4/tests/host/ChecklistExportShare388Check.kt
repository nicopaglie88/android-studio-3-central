import it.evoluzione.evo4.ui.evoluzione.*

fun main() {
    val state = buildDeviceChecklist(ChecklistEvidence(hcImportOk = true, rawReadOk = true, freshnessRealOk = true, localDataPresent = true))
    val exp = buildChecklistEvidenceExport(state)
    val share = buildChecklistExportShare(exp)
    check(share.ready && share.fileName == "evo4-prove-checklist-" + exp.sha256Hex.take(8) + ".txt", "nome deterministico da checksum")
    check(share.shareText.startsWith(exp.text) && share.shareText.contains("SHA-256: " + exp.sha256Hex), "testo condivisione = artefatto + checksum")
    check(buildChecklistExportShare(exp).fileName == share.fileName, "stesso indice stesso nome")
    val bad = buildChecklistExportShare(exp.copy(text = exp.text + "x"))
    check(!bad.ready && bad.shareText.isEmpty() && bad.detail.contains("NON esportabile"), "checksum non riverificato mai esportabile")
    val empty = buildChecklistExportShare(ChecklistEvidenceExport("", sha256Hex(""), 0))
    check(!empty.ready, "indice vuoto mai esportabile")
    val line = checklistArtifactLine(ChecklistEvidence())
    check(line.contains("Artefatto prove:") && line.contains("esportabile"), "riga artefatto in vista")
    // Prossimo passo: primo in attesa nominato; tutti pronti = solo dispositivo
    val stepWaiting = deriveNextCollaudoStep(state)
    check(stepWaiting.contains("INC-01") && stepWaiting.contains("prossimo passo"), "primo in attesa nominato (INC-01): $stepWaiting")
    val full = buildDeviceChecklist(ChecklistEvidence(hcImportOk = true, rawReadOk = true, freshnessRealOk = true, localDataPresent = true, otaNextBuildAvailable = true, attachmentTransferOk = true, backupOk = true, storiciOk = true, inc09Ok = true))
    val stepFull = deriveNextCollaudoStep(full)
    check(stepFull.contains("dispositivo reale") && stepFull.contains("nessuna voce"), "tutti pronti: resta solo il collaudo reale, mai superato")
    println("ChecklistExportShare388Check OK")
}
