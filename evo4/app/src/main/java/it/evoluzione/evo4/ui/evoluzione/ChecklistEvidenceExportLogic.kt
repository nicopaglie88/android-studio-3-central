package it.evoluzione.evo4.ui.evoluzione

import java.security.MessageDigest

/**
 * Passo 387 (fronte 4, preparazione collaudo checklist):
 * ARTEFATTO DELLE PROVE per la parte INC-12 — finora dichiarata
 * «fuori da questa preparazione». Ora l'indice di prontezza puo'
 * essere esportato come artefatto testuale deterministico con
 * checksum SHA-256 riverificabile:
 *
 * - l'artefatto si costruisce SOLO da uno stato indice reale
 *   (voci con codice/stato/dettaglio): nessun contenuto inventato,
 *   l'intestazione dichiara che nessuna voce e' «superata»;
 * - il checksum e' calcolato sul testo esatto e riverificato con
 *   [verifyChecklistEvidenceExport]: artefatto alterato o checksum
 *   diverso = verifica fallita, mai un artefatto «valido» presunto;
 * - la derivazione INC-12 dichiara l'artefatto presente SOLO se
 *   costruito in questa sessione E checksum riverificato; la voce
 *   INC-12 resta comunque PARZIALE: il collaudo sul dispositivo
 *   reale resta da fare, l'artefatto prova la tracciabilita',
 *   non il superamento.
 * Nessuna rete, nessun file: solo logica pura sui fatti forniti.
 */

data class ChecklistEvidenceExport(
    val text: String,
    val sha256Hex: String,
    val itemCount: Int,
)

/** Testo deterministico dell'artefatto: stesso indice = stesso testo. */
fun buildChecklistEvidenceExport(state: DeviceChecklistState): ChecklistEvidenceExport {
    val sb = StringBuilder()
    sb.appendLine("EVO 4.0 — artefatto prove checklist dispositivo (INC-12, parte)")
    sb.appendLine("Nessuna voce dichiarata superata: il collaudo si passa solo sul dispositivo reale.")
    sb.appendLine(state.summaryText)
    for (item in state.items) {
        sb.appendLine("${item.code}|${item.readiness.name}|${item.subject}|${item.detail}")
    }
    val text = sb.toString()
    return ChecklistEvidenceExport(text, sha256Hex(text), state.items.size)
}

/** Riverifica integrita': checksum ricalcolato sul testo esatto. */
fun verifyChecklistEvidenceExport(export: ChecklistEvidenceExport): Boolean =
    export.itemCount > 0 && export.sha256Hex == sha256Hex(export.text)

fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/**
 * Dettaglio INC-12 con artefatto: presente solo se costruito in
 * sessione e checksum riverificato; altrimenti il pezzo mancante
 * e' nominato e vale il conteggio evidenze del passo 386.
 */
fun deriveTraceabilityArtifactDetail(
    exportBuilt: Boolean,
    checksumOk: Boolean,
    itemCount: Int,
    realEvidenceCount: Int,
): String = when {
    exportBuilt && checksumOk && itemCount > 0 ->
        "tracciabilita' dimostrata in questa sessione: artefatto delle prove costruito ($itemCount voci, $realEvidenceCount evidenze reali) con checksum SHA-256 riverificato; la voce resta parziale perche' il collaudo sul dispositivo reale resta da fare"
    exportBuilt && !checksumOk ->
        "artefatto delle prove costruito ma checksum SHA-256 NON riverificato: integrita' non dimostrata, tracciabilita' non dichiarata; vale il conteggio del passo 386 ($realEvidenceCount evidenze reali)"
    else ->
        deriveTraceabilityChecklistDetail(realEvidenceCount) +
            "; artefatto delle prove non costruito in questa sessione"
}
