package it.evoluzione.evo4.ui.evoluzione

/**
 * Passo 388 (fronte 4, preparazione collaudo checklist):
 * l'artefatto delle prove del passo 387 era costruito a ogni
 * refresh ma MAI esposto: restava interno al dettaglio INC-12.
 * Ora l'artefatto ha una forma condivisibile onesta:
 *
 * (A) CONDIVISIONE ARTEFATTO — nome file deterministico derivato
 * dal checksum (stesso indice = stesso nome), testo di condivisione
 * = testo esatto dell'artefatto + riga checksum; la condivisione
 * e' dichiarata pronta SOLO con checksum riverificato e almeno
 * una voce: un artefatto non riverificato non si presenta mai
 * come esportabile.
 * (B) PROSSIMO PASSO DI COLLAUDO — dal solo stato indice reale:
 * il primo prerequisito in attesa viene nominato (codice + pezzo
 * mancante) come prossimo passo; se tutti i prerequisiti sono
 * presenti, il prossimo passo dichiarato e' il solo collaudo sul
 * dispositivo reale (mai un «superato» anticipato).
 * Nessuna rete, nessun file: solo logica pura sui fatti forniti.
 */

data class ChecklistExportShare(
    val fileName: String,
    val shareText: String,
    val ready: Boolean,
    val detail: String,
)

fun buildChecklistExportShare(export: ChecklistEvidenceExport): ChecklistExportShare {
    val ok = verifyChecklistEvidenceExport(export)
    val name = "evo4-prove-checklist-" + export.sha256Hex.take(8) + ".txt"
    return if (ok) {
        ChecklistExportShare(
            fileName = name,
            shareText = export.text + "SHA-256: ${export.sha256Hex}\n",
            ready = true,
            detail = "artefatto esportabile: $name (${export.itemCount} voci, checksum SHA-256 riverificato)",
        )
    } else {
        ChecklistExportShare(
            fileName = name,
            shareText = "",
            ready = false,
            detail = "artefatto NON esportabile: checksum non riverificato o indice vuoto (${export.itemCount} voci); nessuna condivisione dichiarata",
        )
    }
}

/** Riga per la vista: dettaglio condivisione dell'artefatto reale di sessione. */
fun checklistArtifactLine(baseEvidence: ChecklistEvidence): String {
    val export = buildChecklistEvidenceExport(buildDeviceChecklist(baseEvidence))
    return "Artefatto prove: " + buildChecklistExportShare(export).detail
}

/**
 * Prossimo passo onesto: primo IN_ATTESA nominato; PARZIALE non
 * blocca la nomina (INC-12 resta parziale finche' il collaudo
 * reale non avviene); tutti pronti = resta solo il dispositivo.
 */
fun deriveNextCollaudoStep(state: DeviceChecklistState): String {
    val waiting = state.items.firstOrNull { it.readiness == ChecklistReadiness.IN_ATTESA }
    return if (waiting != null) {
        "prossimo passo di collaudo: ${waiting.code} — ${waiting.detail}"
    } else {
        "prossimo passo di collaudo: tutti i prerequisiti risultano presenti in questa sessione; resta il collaudo sul dispositivo reale (nessuna voce e' superata finche' non avviene li')"
    }
}
