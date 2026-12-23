import it.evoluzione.evo4.ui.evoluzione.ChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.ChecklistReadiness
import it.evoluzione.evo4.ui.evoluzione.buildDeviceChecklist
import it.evoluzione.evo4.ui.evoluzione.deriveAttachmentChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.deriveOtaChecklistEvidence

fun chk(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // INC-01: versione dichiarata ma canale NON collegato = mai evidenza.
    val declaredOnly = deriveOtaChecklistEvidence(false, 999L, 100L)
    chk(!declaredOnly.ok && declaredOnly.missingDetail!!.contains("canale OTA non collegato"), "dichiarata senza canale mai ok: $declaredOnly")
    chk(declaredOnly.missingDetail!!.contains("solo dichiarata"), "il dettaglio dichiara la natura dichiarata")

    // INC-01: canale collegato + build superiore = ok; pari/inferiore = no, nominati.
    chk(deriveOtaChecklistEvidence(true, 101L, 100L).ok, "canale + superiore = ok")
    val notNewer = deriveOtaChecklistEvidence(true, 100L, 100L)
    chk(!notNewer.ok && notNewer.missingDetail!!.contains("non superiore"), "pari non e' successiva: $notNewer")
    val noCheck = deriveOtaChecklistEvidence(true, null, 100L)
    chk(!noCheck.ok && noCheck.missingDetail!!.contains("nessun controllo"), "nessun controllo nominato")
    val unreadable = deriveOtaChecklistEvidence(true, 101L, 0L)
    chk(!unreadable.ok && unreadable.missingDetail!!.contains("non leggibile"), "installata illeggibile nominata")

    // INC-10: upload disabilitati = mai ok, blocco backend nominato, locali conteggiati.
    val disabled = deriveAttachmentChecklistEvidence(false, 0, 2, 0)
    chk(!disabled.ok && disabled.missingDetail!!.contains("disabilitato sul backend"), "blocco backend nominato: $disabled")
    chk(disabled.missingDetail!!.contains("2 allegati solo locali"), "locali conteggiati nel dettaglio")
    // Solo locali/in coda con upload attivi = mai ok.
    val onlyLocal = deriveAttachmentChecklistEvidence(true, 0, 1, 3)
    chk(!onlyLocal.ok && onlyLocal.missingDetail!!.contains("in coda 3"), "solo locali/coda mai ok: $onlyLocal")
    // Un allegato davvero caricato = ok.
    chk(deriveAttachmentChecklistEvidence(true, 1, 0, 0).ok, "un caricato = ok")
    chk(deriveAttachmentChecklistEvidence(false, 1, 0, 0).ok, "caricato conta anche se poi disabilitati")

    // Integrazione indice 383: i dettagli derivati arrivano alle voci.
    val state = buildDeviceChecklist(
        ChecklistEvidence(
            otaMissingDetail = declaredOnly.missingDetail,
            attachmentMissingDetail = disabled.missingDetail,
        )
    )
    chk(state.items.first { it.code == "INC-01" }.detail.contains("canale OTA non collegato"), "INC-01 mostra il mancante derivato")
    chk(state.items.first { it.code == "INC-10" }.detail.contains("disabilitato sul backend"), "INC-10 mostra il blocco derivato")
    chk(state.readyCount == 0 && state.waitingCount == 5, "nessuna voce accesa dalle derivazioni negative")
    val okState = buildDeviceChecklist(
        ChecklistEvidence(
            otaNextBuildAvailable = deriveOtaChecklistEvidence(true, 5L, 4L).ok,
            attachmentTransferOk = deriveAttachmentChecklistEvidence(true, 1, 0, 0).ok,
        )
    )
    chk(okState.items.first { it.code == "INC-01" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-01 ok solo da canale reale")
    chk(okState.items.first { it.code == "INC-10" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-10 ok solo da caricato reale")
    println("ChecklistSessionEvidence384Check OK")
}
