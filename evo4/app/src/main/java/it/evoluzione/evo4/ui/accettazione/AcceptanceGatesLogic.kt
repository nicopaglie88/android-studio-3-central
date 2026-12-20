package it.evoluzione.evo4.ui.accettazione

/**
 * Logica pura delle PORTE DI ACCETTAZIONE FINALE (checklist P1-49:
 * «Accettazione finale su Android LAB, poi cambio telefono»).
 * - nessuna rete/Android API: l'esito di ogni porta e' DICHIARATO
 *   dal chiamante (porta, esito); una porta assente resta NON
 *   dichiarata, mai presunta superata;
 * - STRUTTURA fissa di 5 porte in sequenza, ancorate ai
 *   prerequisiti reali del progetto: build CI verde con release
 *   APK (P1-45..P1-48 verificati in CI), flussi maestro dichiarati
 *   completi (P1-48), prove screenshot dichiarate complete
 *   (P1-47), collaudo su Android LAB, cambio telefono con
 *   installazione/login e storico completo (criterio finale
 *   dichiarato da Nicola il 2026-12-17);
 * - id porta sconosciuti alla struttura rifiutati conteggiati, mai
 *   mappati a indovinare; porta gia' dichiarata rifiutata come
 *   duplicato conteggiato (vale la prima dichiarazione), mai
 *   sovrascritta in silenzio;
 * - esito FALLITO dichiarato resta fallito conteggiato: mai
 *   convertito in superato, mai ritentato da questa logica;
 * - SEQUENZA: la prima porta non dichiarata superata e' la porta
 *   bloccante dichiarata; le porte successive, anche se dichiarate
 *   superate, non rimuovono il blocco e non valgono come
 *   accettazione;
 * - ACCETTAZIONE REALE dichiarata NON eseguita
 *   (realAcceptanceExecuted=false): questa logica aggrega solo
 *   esiti dichiarati, non esegue build, collaudi o cambi telefono
 *   e non presume MAI l'accettazione finale di Nicola, che resta
 *   un atto reale esterno a questa logica;
 * - porte dichiarate complete solo con tutte le 5 porte dichiarate
 *   SUPERATE, zero falliti e zero rifiuti (sconosciuti/duplicati);
 *   anche in quel caso lo stato parla di sole PORTE DICHIARATE,
 *   mai di accettazione reale avvenuta.
 */

data class AcceptanceGateSpec(
    val id: String,
    val label: String,
    val prerequisite: String,
)

val AcceptanceGatesSpec: List<AcceptanceGateSpec> = listOf(
    AcceptanceGateSpec("ci_release", "Build CI verde e release APK",
        "Run GitHub Actions verde sul ramo evo4 con release APK pubblicata"),
    AcceptanceGateSpec("flussi_maestro", "Flussi maestro completi dichiarati",
        "P1-48: i 5 flussi maestro dichiarati completi con esiti dichiarati"),
    AcceptanceGateSpec("prove_screenshot", "Prove screenshot complete dichiarate",
        "P1-47: copertura screenshot dichiarata completa per schermate, font e temi"),
    AcceptanceGateSpec("collaudo_lab", "Collaudo su Android LAB",
        "Installazione e collaudo dell'APK su dispositivo Android LAB"),
    AcceptanceGateSpec("cambio_telefono", "Cambio telefono con storico completo",
        "Installazione su un altro telefono, login con le credenziali di Nicola e storico completo presente senza copia manuale del backup"),
)

enum class AcceptanceGateOutcome { PASSED, FAILED }

/** Esito dichiarato di una porta: ogni id sconosciuto lo rifiuta buildAcceptanceGatesState. */
data class DeclaredGateResult(
    val gateId: String,
    val outcome: AcceptanceGateOutcome,
)

data class AcceptanceGateStatus(
    val spec: AcceptanceGateSpec,
    val declared: Boolean,
    val passed: Boolean,
    val failed: Boolean,
    val statusText: String,
)

data class AcceptanceGatesState(
    val gates: List<AcceptanceGateStatus>,
    val declaredGates: Int,
    val totalGates: Int,
    val passedGates: Int,
    val failedGates: Int,
    val missingGates: List<String>,
    /** Prima porta in sequenza non dichiarata superata: blocca l'accettazione dichiarata. */
    val blockingGateId: String?,
    val unknownRejected: Int,
    val duplicateRejected: Int,
    /** Accettazione reale NON eseguita, dichiarata: mai presunta da questa logica. */
    val realAcceptanceExecuted: Boolean = false,
    /** Solo porte dichiarate: tutte superate dichiarate, zero falliti, zero rifiuti. */
    val gatesDeclaredComplete: Boolean,
    val statusText: String,
)

fun buildAcceptanceGatesState(
    declaredResults: List<DeclaredGateResult>,
): AcceptanceGatesState {
    val gateIds: Set<String> = AcceptanceGatesSpec.map { it.id }.toSet()

    var unknownRejected = 0
    var duplicateRejected = 0
    val accepted = LinkedHashMap<String, AcceptanceGateOutcome>()
    for (r in declaredResults) {
        if (r.gateId !in gateIds) { unknownRejected++; continue }
        if (r.gateId in accepted) { duplicateRejected++; continue }
        accepted[r.gateId] = r.outcome
    }

    val gates = AcceptanceGatesSpec.map { spec ->
        val outcome = accepted[spec.id]
        AcceptanceGateStatus(
            spec = spec,
            declared = outcome != null,
            passed = outcome == AcceptanceGateOutcome.PASSED,
            failed = outcome == AcceptanceGateOutcome.FAILED,
            statusText = when (outcome) {
                AcceptanceGateOutcome.PASSED ->
                    "Porta ${spec.label}: superata DICHIARATA (prerequisito: ${spec.prerequisite})"
                AcceptanceGateOutcome.FAILED ->
                    "Porta ${spec.label}: FALLITA dichiarata, mai convertita in superata (prerequisito: ${spec.prerequisite})"
                null ->
                    "Porta ${spec.label}: NON dichiarata, mai presunta superata (prerequisito: ${spec.prerequisite})"
            },
        )
    }
    val passedGates = gates.count { it.passed }
    val failedGates = gates.count { it.failed }
    val missingGates = gates.filter { !it.declared }.map { it.spec.id }
    val blockingGateId = gates.firstOrNull { !it.passed }?.spec?.id

    val gatesDeclaredComplete = passedGates == AcceptanceGatesSpec.size && failedGates == 0 &&
        unknownRejected == 0 && duplicateRejected == 0

    val statusText = buildString {
        append("Porte di accettazione finale dai soli esiti dichiarati: porte superate dichiarate $passedGates/${AcceptanceGatesSpec.size}")
        if (failedGates > 0) append("; $failedGates porte fallite dichiarate, mai convertite in superate")
        if (missingGates.isNotEmpty()) append("; porte NON dichiarate mai presunte superate: ${missingGates.joinToString(", ")}")
        if (unknownRejected > 0) append("; $unknownRejected esiti con porta sconosciuta rifiutati")
        if (duplicateRejected > 0) append("; $duplicateRejected porte duplicate rifiutate (vale la prima dichiarazione)")
        if (blockingGateId != null) append("; prima porta bloccante in sequenza: $blockingGateId")
        append(if (gatesDeclaredComplete) "; tutte le porte DICHIARATE superate"
        else "; porte di accettazione complete NON dichiarate")
        append("; accettazione reale NON eseguita e mai presunta da questa logica: resta un atto reale esterno (collaudo e cambio telefono di Nicola)")
    }
    return AcceptanceGatesState(
        gates = gates, declaredGates = accepted.size, totalGates = AcceptanceGatesSpec.size,
        passedGates = passedGates, failedGates = failedGates, missingGates = missingGates,
        blockingGateId = blockingGateId,
        unknownRejected = unknownRejected, duplicateRejected = duplicateRejected,
        realAcceptanceExecuted = false, gatesDeclaredComplete = gatesDeclaredComplete,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante ----------

/** Una riga per esito: porta|PASSED|FAILED. */
fun serializeGateResults(results: List<DeclaredGateResult>): String =
    results.joinToString("\n") { "${it.gateId}|${it.outcome.name}" }

/**
 * Parse tollerante: righe corrotte o con porta/esito sconosciuti
 * saltate, mai corrette ne' mappate; i duplicati restano e li
 * conta buildAcceptanceGatesState.
 */
fun parseGateResults(raw: String?): List<DeclaredGateResult> {
    if (raw.isNullOrBlank()) return emptyList()
    val gateIds: Set<String> = AcceptanceGatesSpec.map { it.id }.toSet()
    val out = ArrayList<DeclaredGateResult>()
    for (line in raw.split("\n")) {
        val f = line.split("|")
        if (f.size != 2) continue
        val gateId = f[0].trim()
        val outcome = runCatching { AcceptanceGateOutcome.valueOf(f[1].trim()) }.getOrNull() ?: continue
        if (gateId !in gateIds) continue
        out.add(DeclaredGateResult(gateId, outcome))
    }
    return out
}

// ---------- Stato schermata (passo 185) ----------

data class AcceptanceGatesUiState(
    val declaredResults: List<DeclaredGateResult>,
    val gates: AcceptanceGatesState,
    /** Accettazione reale NON eseguita, dichiarata: mai presunta da questa schermata. */
    val realAcceptanceExecuted: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = gates.statusText
}

fun buildAcceptanceGatesUiState(
    declaredResults: List<DeclaredGateResult>,
): AcceptanceGatesUiState = AcceptanceGatesUiState(
    declaredResults = declaredResults,
    gates = buildAcceptanceGatesState(declaredResults),
    realAcceptanceExecuted = false,
)

data class GateOpResult(val results: List<DeclaredGateResult>, val reason: String?)

/** Dichiara un esito: porta sconosciuta o gia' dichiarata = rifiuto senza modifiche, mai mappata ne' sovrascritta. */
fun addDeclaredGateResult(
    declared: List<DeclaredGateResult>,
    result: DeclaredGateResult,
): GateOpResult {
    if (AcceptanceGatesSpec.none { it.id == result.gateId })
        return GateOpResult(declared, "Porta «${result.gateId}» sconosciuta alla struttura: rifiutata, mai mappata a indovinare")
    if (declared.any { it.gateId == result.gateId })
        return GateOpResult(declared, "Porta ${result.gateId} gia' dichiarata: rifiutata, vale la prima dichiarazione mai sovrascritta")
    return GateOpResult(declared + result, null)
}

/** Rimozione di una porta non dichiarata = rifiuto senza modifiche. */
fun removeDeclaredGateResult(
    declared: List<DeclaredGateResult>,
    gateId: String,
): GateOpResult {
    if (declared.none { it.gateId == gateId })
        return GateOpResult(declared, "Porta $gateId non dichiarata: rimozione rifiutata")
    return GateOpResult(declared.filterNot { it.gateId == gateId }, null)
}

interface AcceptanceGatesStore {
    fun readResultsRaw(): String?
    fun writeResultsRaw(raw: String)
}

fun persistAcceptanceGatesData(
    store: AcceptanceGatesStore,
    declaredResults: List<DeclaredGateResult>,
    message: String = "Porte di accettazione salvate su questo dispositivo",
): AcceptanceGatesUiState {
    store.writeResultsRaw(serializeGateResults(declaredResults))
    return buildAcceptanceGatesUiState(declaredResults).copy(savedMessage = message)
}
