package it.evoluzione.evo4.ui.prove

/**
 * Logica pura della SESSIONE DI COLLAUDO SU DISPOSITIVO (passo 347,
 * fronte 4: chiusura del giro piano -> prontezza -> prove).
 * - combina SOLI dati dichiarati: i prerequisiti dichiarati
 *   (DeviceTestReadinessLogic) e i riferimenti-prova dichiarati
 *   (ChecklistEvidenceLogic, elenco atteso = voci del piano);
 * - per ogni voce del piano dichiara la FASE: NON_PRONTA (mancano
 *   prerequisiti dichiarati), PRONTA_SENZA_PROVE_COMPLETE (pronta
 *   ma manca almeno un TIPO prova richiesto dal piano tra quelli
 *   dichiarati), PRONTA_CON_PROVE_DICHIARATE (pronta e ogni tipo
 *   prova richiesto ha almeno un riferimento dichiarato);
 * - la copertura si misura sui TIPI richiesti dal piano, non su
 *   «una prova qualsiasi»: un riferimento di un tipo non richiesto
 *   non copre i tipi mancanti, mai mappato a indovinare;
 * - riferimenti rifiutati dalla tracciabilita' (voce fuori piano,
 *   tipo sconosciuto, riferimento invalido, duplicato) sono
 *   riportati nei conteggi e impediscono la completezza dichiarata;
 * - NESSUNA fase e' un collaudo: testedCount resta 0 per
 *   costruzione, anche con prove dichiarate complete per tipo —
 *   il collaudo e' l'esecuzione reale dei passi sul dispositivo
 *   concordato, mai nei run automatici.
 */

enum class DeviceTestSessionPhase(val id: String) {
    NON_PRONTA("non_pronta"),
    PRONTA_SENZA_PROVE_COMPLETE("pronta_senza_prove_complete"),
    PRONTA_CON_PROVE_DICHIARATE("pronta_con_prove_dichiarate"),
}

data class DeviceTestItemSession(
    val itemId: String,
    val ready: Boolean,
    val missingPrerequisites: List<String>,
    val coveredEvidenceKindIds: List<String>,
    val missingEvidenceKindIds: List<String>,
    val phase: DeviceTestSessionPhase,
    val statusText: String,
)

data class DeviceTestSessionState(
    val items: List<DeviceTestItemSession>,
    val planItems: Int,
    val readyItems: Int,
    val itemsWithCompleteDeclaredEvidence: Int,
    val evidenceRejectedTotal: Int,
    /** Per costruzione: la sessione dichiarata non collauda nessuna voce. */
    val testedCount: Int = 0,
    /** Tutte le voci pronte, prove dichiarate complete per tipo, zero rifiuti. Solo DICHIARATO. */
    val sessionDeclaredComplete: Boolean,
    val statusText: String,
)

fun buildDeviceTestSessionState(
    declaredPrerequisites: List<DeclaredPrerequisite>,
    declaredEvidence: List<DeclaredEvidence>,
): DeviceTestSessionState {
    val readiness = buildDeviceTestReadinessState(declaredPrerequisites)
    val traceability = buildChecklistEvidenceState(DeviceTestPlanItemIds, declaredEvidence)
    val readinessByItem = readiness.items.associateBy { it.itemId }
    val evidenceByItem = traceability.items.associateBy { it.itemId }

    val items = DeviceTestPlan.map { plan ->
        val r = readinessByItem.getValue(plan.itemId)
        val covered = plan.requiredEvidenceKindIds.filter { kind ->
            evidenceByItem[plan.itemId]?.evidence?.any { it.kindId == kind } == true
        }
        val missingKinds = plan.requiredEvidenceKindIds.filter { it !in covered }
        val phase = when {
            !r.ready -> DeviceTestSessionPhase.NON_PRONTA
            missingKinds.isNotEmpty() -> DeviceTestSessionPhase.PRONTA_SENZA_PROVE_COMPLETE
            else -> DeviceTestSessionPhase.PRONTA_CON_PROVE_DICHIARATE
        }
        DeviceTestItemSession(
            itemId = plan.itemId,
            ready = r.ready,
            missingPrerequisites = r.missingPrerequisites,
            coveredEvidenceKindIds = covered,
            missingEvidenceKindIds = missingKinds,
            phase = phase,
            statusText = when (phase) {
                DeviceTestSessionPhase.NON_PRONTA ->
                    "Voce ${plan.itemId}: NON pronta (prerequisiti mancanti dichiarati: ${r.missingPrerequisites.joinToString(", ")}), mai presunta collaudata"
                DeviceTestSessionPhase.PRONTA_SENZA_PROVE_COMPLETE ->
                    "Voce ${plan.itemId}: pronta da eseguire, ma tipi prova richiesti senza riferimento dichiarato: ${missingKinds.joinToString(", ")} (coperti: ${covered.joinToString(", ").ifEmpty { "nessuno" }}), NON collaudata"
                DeviceTestSessionPhase.PRONTA_CON_PROVE_DICHIARATE ->
                    "Voce ${plan.itemId}: pronta e tipi prova richiesti TUTTI con riferimento dichiarato (${covered.joinToString(", ")}); restano l'esecuzione reale dei passi e la verifica del contenuto delle prove, NON ancora collaudata"
            },
        )
    }
    val readyItems = items.count { it.ready }
    val completeEvidence = items.count { it.phase == DeviceTestSessionPhase.PRONTA_CON_PROVE_DICHIARATE }
    val rejected = traceability.unknownItemRejected + traceability.unknownKindRejected +
        traceability.invalidReferenceRejected + traceability.duplicateRejected +
        readiness.unknownItemRejected + readiness.unknownPrerequisiteRejected + readiness.duplicateRejected
    val complete = items.isNotEmpty() && completeEvidence == items.size && rejected == 0

    val statusText = buildString {
        append("Sessione di collaudo dai soli dati dichiarati (prerequisiti + riferimenti-prova per tipo richiesto): voci pronte $readyItems/${items.size}, voci con prove dichiarate complete per tipo $completeEvidence/${items.size}, voci collaudate 0 (nessuna dichiarazione e' un collaudo)")
        val notReady = items.filter { !it.ready }.map { it.itemId }
        if (notReady.isNotEmpty()) append("; voci non pronte: ${notReady.joinToString(", ")}")
        val lacking = items.filter { it.ready && it.missingEvidenceKindIds.isNotEmpty() }
            .map { "${it.itemId}(${it.missingEvidenceKindIds.joinToString(",")})" }
        if (lacking.isNotEmpty()) append("; pronte ma senza tutti i tipi prova dichiarati: ${lacking.joinToString(", ")}")
        if (rejected > 0) append("; $rejected dichiarazioni rifiutate tra prerequisiti e riferimenti (fuori piano/elenco, tipo sconosciuto, invalide o duplicate)")
        append(if (complete) "; sessione DICHIARATA completa: restano l'esecuzione reale dei passi sul dispositivo concordato e la verifica del contenuto delle prove"
        else "; sessione dichiarata NON completa")
        append("; backup delle prove NON eseguito e mai presunto; nessuna voce eseguibile nei run automatici")
    }
    return DeviceTestSessionState(
        items = items, planItems = items.size, readyItems = readyItems,
        itemsWithCompleteDeclaredEvidence = completeEvidence,
        evidenceRejectedTotal = rejected, testedCount = 0,
        sessionDeclaredComplete = complete, statusText = statusText,
    )
}
