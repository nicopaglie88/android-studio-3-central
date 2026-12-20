package it.evoluzione.evo4.ui.screenshotqa

/**
 * Logica pura delle PROVE SCREENSHOT JVM (checklist P1-47:
 * «Screenshot JVM (View), Paparazzi o Roborazzi, due font e due temi»).
 * - nessuna rete/Android API: i risultati delle prove screenshot
 *   sono DICHIARATI dal chiamante (schermata, variante font, tema,
 *   esito) insieme allo strumento dichiarato; un risultato assente
 *   resta NON dichiarato, mai presunto superato;
 * - STRUTTURA fissa di 5 casi schermata (i flussi maestro della
 *   checklist P1-48: login, home, storici, pasto, seduta), ognuno
 *   da provare in 4 combinazioni dichiarate: 2 font (normale 1.0,
 *   grande 1.3) x 2 temi (chiaro, scuro) = 20 combinazioni totali;
 * - STRUMENTO ammesso solo tra quelli nominati dalla checklist
 *   (paparazzi, roborazzi): strumento sconosciuto rifiutato
 *   conteggiato, mai mappato a indovinare su uno ammesso;
 * - id schermata/font/tema sconosciuti alla struttura rifiutati
 *   conteggiati, mai mappati; combinazione gia' dichiarata
 *   rifiutata come duplicato conteggiato (vale la prima
 *   dichiarazione), mai sovrascritta in silenzio;
 * - esito FALLITO dichiarato resta fallito conteggiato: mai
 *   convertito in superato, mai ritentato da questa logica;
 * - runner screenshot JVM reale (Paparazzi/Roborazzi sul codice
 *   View/Compose) dichiarato NON collegato
 *   (screenshotRunnerConnected=false): questa logica aggrega solo
 *   i risultati dichiarati dal chiamante, non esegue screenshot;
 * - completezza solo con strumento ammesso dichiarato, tutte le
 *   20 combinazioni dichiarate SUPERATE, zero falliti e zero
 *   rifiuti (sconosciuti/duplicati/strumento).
 */

data class ScreenshotCaseSpec(
    val id: String,
    val label: String,
)

val ScreenshotQaCasesSpec: List<ScreenshotCaseSpec> = listOf(
    ScreenshotCaseSpec("login", "Login"),
    ScreenshotCaseSpec("home", "Home"),
    ScreenshotCaseSpec("storici", "Storici"),
    ScreenshotCaseSpec("pasto", "Diario pasto"),
    ScreenshotCaseSpec("seduta", "Seduta di allenamento"),
)

data class ScreenshotFontSpec(
    val id: String,
    val label: String,
    val scale: Double,
)

val ScreenshotQaFontsSpec: List<ScreenshotFontSpec> = listOf(
    ScreenshotFontSpec("font_normale", "Font normale", 1.0),
    ScreenshotFontSpec("font_grande", "Font grande", 1.3),
)

data class ScreenshotThemeSpec(
    val id: String,
    val label: String,
)

val ScreenshotQaThemesSpec: List<ScreenshotThemeSpec> = listOf(
    ScreenshotThemeSpec("chiaro", "Tema chiaro"),
    ScreenshotThemeSpec("scuro", "Tema scuro"),
)

/** Strumenti nominati dalla checklist P1-47: gli unici ammessi, mai mappati da altri nomi. */
val ScreenshotQaTools: List<String> = listOf("paparazzi", "roborazzi")

enum class ScreenshotOutcome { PASSED, FAILED }

/** Risultato dichiarato di una combinazione: ogni campo sconosciuto lo rifiuta buildScreenshotQaState. */
data class DeclaredScreenshotResult(
    val caseId: String,
    val fontId: String,
    val themeId: String,
    val outcome: ScreenshotOutcome,
)

data class ScreenshotCaseStatus(
    val spec: ScreenshotCaseSpec,
    val passedCombinations: Int,
    val totalCombinations: Int,
    val failedCombinations: Int,
    val missingCombinations: List<String>,
    val complete: Boolean,
    val statusText: String,
)

data class ScreenshotQaState(
    val tool: String?,
    val toolValid: Boolean,
    val toolRejected: Boolean,
    val cases: List<ScreenshotCaseStatus>,
    val declaredCombinations: Int,
    val totalCombinations: Int,
    val passedCombinations: Int,
    val failedCombinations: Int,
    val unknownRejected: Int,
    val duplicateRejected: Int,
    /** Runner screenshot JVM reale NON collegato, dichiarato. */
    val screenshotRunnerConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

private fun comboKey(caseId: String, fontId: String, themeId: String): String = "$caseId|$fontId|$themeId"

fun buildScreenshotQaState(
    declaredTool: String?,
    declaredResults: List<DeclaredScreenshotResult>,
): ScreenshotQaState {
    val tool = declaredTool?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val toolValid = tool != null && tool in ScreenshotQaTools
    val toolRejected = tool != null && !toolValid

    val caseIds = ScreenshotQaCasesSpec.map { it.id }
    val fontIds = ScreenshotQaFontsSpec.map { it.id }
    val themeIds = ScreenshotQaThemesSpec.map { it.id }

    var unknownRejected = 0
    var duplicateRejected = 0
    val accepted = LinkedHashMap<String, ScreenshotOutcome>()
    for (r in declaredResults) {
        if (r.caseId !in caseIds || r.fontId !in fontIds || r.themeId !in themeIds) { unknownRejected++; continue }
        val key = comboKey(r.caseId, r.fontId, r.themeId)
        if (key in accepted) { duplicateRejected++; continue }
        accepted[key] = r.outcome
    }

    val totalCombinations = ScreenshotQaCasesSpec.size * ScreenshotQaFontsSpec.size * ScreenshotQaThemesSpec.size
    val cases = ScreenshotQaCasesSpec.map { spec ->
        var passed = 0
        var failed = 0
        val missing = ArrayList<String>()
        for (font in ScreenshotQaFontsSpec) for (theme in ScreenshotQaThemesSpec) {
            when (accepted[comboKey(spec.id, font.id, theme.id)]) {
                ScreenshotOutcome.PASSED -> passed++
                ScreenshotOutcome.FAILED -> failed++
                null -> missing.add("${font.id}/${theme.id}")
            }
        }
        val total = ScreenshotQaFontsSpec.size * ScreenshotQaThemesSpec.size
        val caseComplete = passed == total
        ScreenshotCaseStatus(
            spec = spec,
            passedCombinations = passed,
            totalCombinations = total,
            failedCombinations = failed,
            missingCombinations = missing,
            complete = caseComplete,
            statusText = when {
                caseComplete -> "Caso ${spec.label}: $passed/$total combinazioni dichiarate superate (due font, due temi)"
                else -> "Caso ${spec.label}: $passed/$total combinazioni dichiarate superate" +
                    (if (failed > 0) ", $failed fallite dichiarate mai convertite in superate" else "") +
                    (if (missing.isNotEmpty()) ", mancanti mai presunte superate: ${missing.joinToString(", ")}" else "")
            },
        )
    }
    val passedCombinations = cases.sumOf { it.passedCombinations }
    val failedCombinations = cases.sumOf { it.failedCombinations }

    val complete = toolValid && passedCombinations == totalCombinations && failedCombinations == 0 &&
        unknownRejected == 0 && duplicateRejected == 0

    val statusText = buildString {
        append("Prove screenshot JVM dai soli risultati dichiarati: combinazioni superate $passedCombinations/$totalCombinations")
        append(when {
            toolValid -> "; strumento dichiarato ammesso: $tool"
            toolRejected -> "; strumento dichiarato «$tool» sconosciuto rifiutato, mai mappato a indovinare su uno ammesso"
            else -> "; strumento NON dichiarato, mai presunto"
        })
        if (failedCombinations > 0) append("; $failedCombinations combinazioni fallite dichiarate, mai convertite in superate")
        if (unknownRejected > 0) append("; $unknownRejected risultati con schermata/font/tema sconosciuti rifiutati")
        if (duplicateRejected > 0) append("; $duplicateRejected combinazioni duplicate rifiutate (vale la prima dichiarazione)")
        append(if (complete) "; copertura screenshot completa dichiarata: 5 casi, due font e due temi, tutte superate"
        else "; copertura screenshot completa NON dichiarata")
        append("; runner screenshot JVM reale NON collegato, dichiarato: nessun screenshot eseguito da questa logica")
    }
    return ScreenshotQaState(
        tool = tool, toolValid = toolValid, toolRejected = toolRejected,
        cases = cases, declaredCombinations = accepted.size, totalCombinations = totalCombinations,
        passedCombinations = passedCombinations, failedCombinations = failedCombinations,
        unknownRejected = unknownRejected, duplicateRejected = duplicateRejected,
        screenshotRunnerConnected = false, complete = complete, statusText = statusText,
    )
}

// ---------- Persistenza tollerante ----------

/** Una riga per risultato: schermata|font|tema|PASSED|FAILED. */
fun serializeScreenshotResults(results: List<DeclaredScreenshotResult>): String =
    results.joinToString("\n") { "${it.caseId}|${it.fontId}|${it.themeId}|${it.outcome.name}" }

/**
 * Parse tollerante: righe corrotte o con schermata/font/tema/esito
 * sconosciuti saltate, mai corrette ne' mappate; i duplicati restano
 * e li conta buildScreenshotQaState.
 */
fun parseScreenshotResults(raw: String?): List<DeclaredScreenshotResult> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredScreenshotResult>()
    for (line in raw.split("\n")) {
        val f = line.split("|")
        if (f.size != 4) continue
        val caseId = f[0].trim()
        val fontId = f[1].trim()
        val themeId = f[2].trim()
        val outcome = runCatching { ScreenshotOutcome.valueOf(f[3].trim()) }.getOrNull() ?: continue
        if (ScreenshotQaCasesSpec.none { it.id == caseId }) continue
        if (ScreenshotQaFontsSpec.none { it.id == fontId }) continue
        if (ScreenshotQaThemesSpec.none { it.id == themeId }) continue
        out.add(DeclaredScreenshotResult(caseId, fontId, themeId, outcome))
    }
    return out
}

/** Strumento dichiarato da testo: vuoto = NON dichiarato (null); il nome resta com'e', lo valida buildScreenshotQaState. */
fun parseDeclaredScreenshotTool(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() }

// ---------- Stato schermata (passo 179) ----------

data class ScreenshotQaUiState(
    val declaredTool: String?,
    val declaredResults: List<DeclaredScreenshotResult>,
    val qa: ScreenshotQaState,
    /** Runner screenshot JVM reale NON collegato, dichiarato. */
    val screenshotRunnerConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = qa.statusText
}

fun buildScreenshotQaUiState(
    declaredTool: String?,
    declaredResults: List<DeclaredScreenshotResult>,
): ScreenshotQaUiState = ScreenshotQaUiState(
    declaredTool = declaredTool,
    declaredResults = declaredResults,
    qa = buildScreenshotQaState(declaredTool, declaredResults),
    screenshotRunnerConnected = false,
)

data class ScreenshotToolResult(val tool: String?, val reason: String?)

/**
 * Sostituisce lo strumento dichiarato: nome con separatori di
 * persistenza (| o a capo) = rifiuto senza modifiche, mai riscritto
 * in silenzio; il nome resta dichiarato com'e' e lo valida
 * buildScreenshotQaState (sconosciuto rifiutato conteggiato, mai
 * mappato su uno ammesso; vuoto = NON dichiarato, mai presunto).
 */
fun setDeclaredScreenshotTool(
    declared: String?,
    tool: String?,
): ScreenshotToolResult {
    if (tool != null && (tool.contains('|') || tool.contains('\n')))
        return ScreenshotToolResult(declared, "Strumento con separatori non ammessi (| o a capo): rifiutato, mai riscritto in silenzio")
    return ScreenshotToolResult(tool?.trim()?.takeIf { it.isNotEmpty() }, null)
}

data class ScreenshotResultOpResult(val results: List<DeclaredScreenshotResult>, val reason: String?)

/** Dichiara un risultato: schermata/font/tema sconosciuti o combinazione gia' dichiarata = rifiuto senza modifiche, mai mappati ne' sovrascritti. */
fun addDeclaredScreenshotResult(
    declared: List<DeclaredScreenshotResult>,
    result: DeclaredScreenshotResult,
): ScreenshotResultOpResult {
    if (ScreenshotQaCasesSpec.none { it.id == result.caseId })
        return ScreenshotResultOpResult(declared, "Schermata \u00ab${result.caseId}\u00bb sconosciuta alla struttura: rifiutata, mai mappata a indovinare")
    if (ScreenshotQaFontsSpec.none { it.id == result.fontId })
        return ScreenshotResultOpResult(declared, "Font \u00ab${result.fontId}\u00bb sconosciuto alla struttura: rifiutato, mai mappato a indovinare")
    if (ScreenshotQaThemesSpec.none { it.id == result.themeId })
        return ScreenshotResultOpResult(declared, "Tema \u00ab${result.themeId}\u00bb sconosciuto alla struttura: rifiutato, mai mappato a indovinare")
    if (declared.any { it.caseId == result.caseId && it.fontId == result.fontId && it.themeId == result.themeId })
        return ScreenshotResultOpResult(declared, "Combinazione ${result.caseId}/${result.fontId}/${result.themeId} gia' dichiarata: rifiutata, vale la prima dichiarazione mai sovrascritta")
    return ScreenshotResultOpResult(declared + result, null)
}

/** Rimozione di una combinazione non dichiarata = rifiuto senza modifiche. */
fun removeDeclaredScreenshotResult(
    declared: List<DeclaredScreenshotResult>,
    caseId: String,
    fontId: String,
    themeId: String,
): ScreenshotResultOpResult {
    if (declared.none { it.caseId == caseId && it.fontId == fontId && it.themeId == themeId })
        return ScreenshotResultOpResult(declared, "Combinazione $caseId/$fontId/$themeId non dichiarata: rimozione rifiutata")
    return ScreenshotResultOpResult(declared.filterNot { it.caseId == caseId && it.fontId == fontId && it.themeId == themeId }, null)
}

interface ScreenshotQaStore {
    fun readToolRaw(): String?
    fun writeToolRaw(raw: String)
    fun readResultsRaw(): String?
    fun writeResultsRaw(raw: String)
}

fun persistScreenshotQaData(
    store: ScreenshotQaStore,
    declaredTool: String?,
    declaredResults: List<DeclaredScreenshotResult>,
    message: String = "Prove screenshot salvate su questo dispositivo",
): ScreenshotQaUiState {
    store.writeToolRaw(declaredTool ?: "")
    store.writeResultsRaw(serializeScreenshotResults(declaredResults))
    return buildScreenshotQaUiState(declaredTool, declaredResults).copy(savedMessage = message)
}
