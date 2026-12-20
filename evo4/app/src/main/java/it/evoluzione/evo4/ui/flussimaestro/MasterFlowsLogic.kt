package it.evoluzione.evo4.ui.flussimaestro

/**
 * Logica pura dei FLUSSI MAESTRO (checklist P1-48:
 * «Flussi maestro login/home/storici/pasto/seduta come casi dichiarati»).
 * - nessuna rete/Android API: l'esito di ogni passo di ogni flusso
 *   e' DICHIARATO dal chiamante (flusso, passo, esito); un passo
 *   assente resta NON dichiarato, mai presunto superato;
 * - STRUTTURA fissa di 5 flussi (login, home, storici, pasto,
 *   seduta — gli stessi 5 casi delle prove screenshot P1-47),
 *   ognuno con 4 passi dichiarati in sequenza, ancorati alle
 *   schermate reali esistenti (Account, Home, Storici, Diario
 *   pasto, Seduta): 20 passi totali;
 * - id flusso/passo sconosciuti alla struttura rifiutati
 *   conteggiati, mai mappati a indovinare; passo gia' dichiarato
 *   rifiutato come duplicato conteggiato (vale la prima
 *   dichiarazione), mai sovrascritto in silenzio;
 * - esito FALLITO dichiarato resta fallito conteggiato: mai
 *   convertito in superato, mai ritentato da questa logica;
 * - ORDINE: un flusso e' completo solo con tutti i suoi passi
 *   dichiarati SUPERATI in sequenza di struttura; i passi
 *   mancanti sono elencati, mai presunti;
 * - esecuzione reale dei flussi sull'app dichiarata NON collegata
 *   (flowRunnerConnected=false): questa logica aggrega solo gli
 *   esiti dichiarati dal chiamante, non naviga ne' tocca l'app;
 * - completezza solo con tutti i 20 passi dichiarati SUPERATI,
 *   zero falliti e zero rifiuti (sconosciuti/duplicati).
 */

data class MasterFlowStepSpec(
    val id: String,
    val label: String,
)

data class MasterFlowSpec(
    val id: String,
    val label: String,
    val steps: List<MasterFlowStepSpec>,
)

val MasterFlowsSpec: List<MasterFlowSpec> = listOf(
    MasterFlowSpec("login", "Login", listOf(
        MasterFlowStepSpec("credenziali", "Inserimento credenziali"),
        MasterFlowStepSpec("verifica_account", "Verifica dell'account"),
        MasterFlowStepSpec("sessione", "Sessione persistente"),
        MasterFlowStepSpec("arrivo_home", "Arrivo sulla Home"),
    )),
    MasterFlowSpec("home", "Home", listOf(
        MasterFlowStepSpec("apertura", "Apertura della Home"),
        MasterFlowStepSpec("dati_giornalieri", "Dati del giorno visibili"),
        MasterFlowStepSpec("prossima_azione", "Prossima azione proposta"),
        MasterFlowStepSpec("navigazione", "Navigazione dalle voci della Home"),
    )),
    MasterFlowSpec("storici", "Storici", listOf(
        MasterFlowStepSpec("apertura", "Apertura degli Storici"),
        MasterFlowStepSpec("selezione_tipo", "Selezione del tipo di storico"),
        MasterFlowStepSpec("elenco", "Elenco dei record"),
        MasterFlowStepSpec("dettaglio", "Dettaglio del record"),
    )),
    MasterFlowSpec("pasto", "Diario pasto", listOf(
        MasterFlowStepSpec("apertura_diario", "Apertura del Diario"),
        MasterFlowStepSpec("selezione_pasto", "Selezione del pasto"),
        MasterFlowStepSpec("aggiunta_alimento", "Aggiunta di un alimento"),
        MasterFlowStepSpec("salvataggio", "Salvataggio del pasto"),
    )),
    MasterFlowSpec("seduta", "Seduta di allenamento", listOf(
        MasterFlowStepSpec("apertura_scheda", "Apertura della scheda"),
        MasterFlowStepSpec("avvio", "Avvio della seduta"),
        MasterFlowStepSpec("registrazione_serie", "Registrazione delle serie"),
        MasterFlowStepSpec("chiusura", "Chiusura della seduta"),
    )),
)

enum class MasterFlowOutcome { PASSED, FAILED }

/** Esito dichiarato di un passo: ogni id sconosciuto lo rifiuta buildMasterFlowsState. */
data class DeclaredFlowStepResult(
    val flowId: String,
    val stepId: String,
    val outcome: MasterFlowOutcome,
)

data class MasterFlowStatus(
    val spec: MasterFlowSpec,
    val passedSteps: Int,
    val totalSteps: Int,
    val failedSteps: Int,
    val missingSteps: List<String>,
    val complete: Boolean,
    val statusText: String,
)

data class MasterFlowsState(
    val flows: List<MasterFlowStatus>,
    val declaredSteps: Int,
    val totalSteps: Int,
    val passedSteps: Int,
    val failedSteps: Int,
    val unknownRejected: Int,
    val duplicateRejected: Int,
    /** Esecuzione reale dei flussi sull'app NON collegata, dichiarata. */
    val flowRunnerConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

private fun stepKey(flowId: String, stepId: String): String = "$flowId|$stepId"

fun buildMasterFlowsState(
    declaredResults: List<DeclaredFlowStepResult>,
): MasterFlowsState {
    val stepsByFlow: Map<String, Set<String>> =
        MasterFlowsSpec.associate { f -> f.id to f.steps.map { it.id }.toSet() }

    var unknownRejected = 0
    var duplicateRejected = 0
    val accepted = LinkedHashMap<String, MasterFlowOutcome>()
    for (r in declaredResults) {
        val steps = stepsByFlow[r.flowId]
        if (steps == null || r.stepId !in steps) { unknownRejected++; continue }
        val key = stepKey(r.flowId, r.stepId)
        if (key in accepted) { duplicateRejected++; continue }
        accepted[key] = r.outcome
    }

    val totalSteps = MasterFlowsSpec.sumOf { it.steps.size }
    val flows = MasterFlowsSpec.map { spec ->
        var passed = 0
        var failed = 0
        val missing = ArrayList<String>()
        for (step in spec.steps) {
            when (accepted[stepKey(spec.id, step.id)]) {
                MasterFlowOutcome.PASSED -> passed++
                MasterFlowOutcome.FAILED -> failed++
                null -> missing.add(step.id)
            }
        }
        val flowComplete = passed == spec.steps.size
        MasterFlowStatus(
            spec = spec,
            passedSteps = passed,
            totalSteps = spec.steps.size,
            failedSteps = failed,
            missingSteps = missing,
            complete = flowComplete,
            statusText = when {
                flowComplete -> "Flusso ${spec.label}: $passed/${spec.steps.size} passi dichiarati superati in sequenza"
                else -> "Flusso ${spec.label}: $passed/${spec.steps.size} passi dichiarati superati" +
                    (if (failed > 0) ", $failed falliti dichiarati mai convertiti in superati" else "") +
                    (if (missing.isNotEmpty()) ", mancanti mai presunti superati: ${missing.joinToString(", ")}" else "")
            },
        )
    }
    val passedSteps = flows.sumOf { it.passedSteps }
    val failedSteps = flows.sumOf { it.failedSteps }

    val complete = passedSteps == totalSteps && failedSteps == 0 &&
        unknownRejected == 0 && duplicateRejected == 0

    val statusText = buildString {
        append("Flussi maestro dai soli esiti dichiarati: passi superati $passedSteps/$totalSteps")
        if (failedSteps > 0) append("; $failedSteps passi falliti dichiarati, mai convertiti in superati")
        if (unknownRejected > 0) append("; $unknownRejected esiti con flusso/passo sconosciuti rifiutati")
        if (duplicateRejected > 0) append("; $duplicateRejected passi duplicati rifiutati (vale la prima dichiarazione)")
        append(if (complete) "; tutti i 5 flussi maestro completi dichiarati: login, home, storici, pasto, seduta"
        else "; flussi maestro completi NON dichiarati")
        append("; esecuzione reale dei flussi sull'app NON collegata, dichiarata: nessun flusso eseguito da questa logica")
    }
    return MasterFlowsState(
        flows = flows, declaredSteps = accepted.size, totalSteps = totalSteps,
        passedSteps = passedSteps, failedSteps = failedSteps,
        unknownRejected = unknownRejected, duplicateRejected = duplicateRejected,
        flowRunnerConnected = false, complete = complete, statusText = statusText,
    )
}

// ---------- Persistenza tollerante ----------

/** Una riga per esito: flusso|passo|PASSED|FAILED. */
fun serializeFlowStepResults(results: List<DeclaredFlowStepResult>): String =
    results.joinToString("\n") { "${it.flowId}|${it.stepId}|${it.outcome.name}" }

/**
 * Parse tollerante: righe corrotte o con flusso/passo/esito
 * sconosciuti saltate, mai corrette ne' mappate; i duplicati
 * restano e li conta buildMasterFlowsState.
 */
fun parseFlowStepResults(raw: String?): List<DeclaredFlowStepResult> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredFlowStepResult>()
    for (line in raw.split("\n")) {
        val f = line.split("|")
        if (f.size != 3) continue
        val flowId = f[0].trim()
        val stepId = f[1].trim()
        val outcome = runCatching { MasterFlowOutcome.valueOf(f[2].trim()) }.getOrNull() ?: continue
        val spec = MasterFlowsSpec.firstOrNull { it.id == flowId } ?: continue
        if (spec.steps.none { it.id == stepId }) continue
        out.add(DeclaredFlowStepResult(flowId, stepId, outcome))
    }
    return out
}

// ---------- Stato schermata (passo 181) ----------

data class MasterFlowsUiState(
    val declaredResults: List<DeclaredFlowStepResult>,
    val flows: MasterFlowsState,
    /** Esecuzione reale dei flussi sull'app NON collegata, dichiarata. */
    val flowRunnerConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = flows.statusText
}

fun buildMasterFlowsUiState(
    declaredResults: List<DeclaredFlowStepResult>,
): MasterFlowsUiState = MasterFlowsUiState(
    declaredResults = declaredResults,
    flows = buildMasterFlowsState(declaredResults),
    flowRunnerConnected = false,
)

data class FlowStepOpResult(val results: List<DeclaredFlowStepResult>, val reason: String?)

/** Dichiara un esito: flusso/passo sconosciuti o passo gia' dichiarato = rifiuto senza modifiche, mai mappati ne' sovrascritti. */
fun addDeclaredFlowStepResult(
    declared: List<DeclaredFlowStepResult>,
    result: DeclaredFlowStepResult,
): FlowStepOpResult {
    val spec = MasterFlowsSpec.firstOrNull { it.id == result.flowId }
        ?: return FlowStepOpResult(declared, "Flusso \u00ab${result.flowId}\u00bb sconosciuto alla struttura: rifiutato, mai mappato a indovinare")
    if (spec.steps.none { it.id == result.stepId })
        return FlowStepOpResult(declared, "Passo \u00ab${result.stepId}\u00bb sconosciuto al flusso ${result.flowId}: rifiutato, mai mappato a indovinare")
    if (declared.any { it.flowId == result.flowId && it.stepId == result.stepId })
        return FlowStepOpResult(declared, "Passo ${result.flowId}/${result.stepId} gia' dichiarato: rifiutato, vale la prima dichiarazione mai sovrascritta")
    return FlowStepOpResult(declared + result, null)
}

/** Rimozione di un passo non dichiarato = rifiuto senza modifiche. */
fun removeDeclaredFlowStepResult(
    declared: List<DeclaredFlowStepResult>,
    flowId: String,
    stepId: String,
): FlowStepOpResult {
    if (declared.none { it.flowId == flowId && it.stepId == stepId })
        return FlowStepOpResult(declared, "Passo $flowId/$stepId non dichiarato: rimozione rifiutata")
    return FlowStepOpResult(declared.filterNot { it.flowId == flowId && it.stepId == stepId }, null)
}

interface MasterFlowsStore {
    fun readResultsRaw(): String?
    fun writeResultsRaw(raw: String)
}

fun persistMasterFlowsData(
    store: MasterFlowsStore,
    declaredResults: List<DeclaredFlowStepResult>,
    message: String = "Flussi maestro salvati su questo dispositivo",
): MasterFlowsUiState {
    store.writeResultsRaw(serializeFlowStepResults(declaredResults))
    return buildMasterFlowsUiState(declaredResults).copy(savedMessage = message)
}
