package it.evoluzione.evo4.ui.formule

/**
 * Logica pura di FORMULE E COEFFICIENTI (checklist P1-44:
 * «Formule/coefficienti modificabili con anteprima effetto delta»).
 * - nessuna rete/Android API: coefficienti e dati del giorno di
 *   anteprima sono DICHIARATI dal chiamante;
 * - STRUTTURA fissa di 3 coefficienti con intervallo dichiarato:
 *   kcal per 1.000 passi quotidiani (0..200), kcal per minuto di
 *   cardio (0..30), aggiustamento fabbisogno in kcal (-1000..1000);
 *   valore fuori intervallo o non finito = dichiarazione rifiutata
 *   e conteggiata, mai limitata (clamp) in silenzio all'intervallo;
 * - coefficiente senza dichiarazione (base o modificata) = elencato
 *   NON dichiarato, mai presunto a un valore predefinito;
 * - id sconosciuti e duplicati rifiutati conteggiati (vale la prima
 *   dichiarazione), mai mappati a indovinare su un altro coefficiente;
 * - ANTEPRIMA EFFETTO DELTA: calcolata solo se TUTTI i coefficienti
 *   base e modificati sono dichiarati validi e TUTTI i dati del
 *   giorno (introiti, fabbisogno base, passi quotidiani, minuti
 *   cardio) sono dichiarati non negativi e finiti; altrimenti
 *   anteprima nulla dichiarata, mai un delta inventato;
 * - modello di anteprima dichiarato e trasparente:
 *   fabbisogno = fabbisognoBase + passi/1000 * kcalPer1000Passi
 *              + minutiCardio * kcalPerMinutoCardio + aggiustamento;
 *   delta = introiti - fabbisogno; effetto = deltaModificato -
 *   deltaBase (segno unico, come in Home: negativo = deficit);
 * - applicazione reale ai calcoli dell'app dichiarata NON collegata
 *   (applicationConnected=false): questa logica calcola solo
 *   l'anteprima dai dati dichiarati, il fabbisogno reale resta
 *   quello del backend (total_calories_kcal);
 * - completezza solo con anteprima calcolabile e zero dichiarazioni
 *   rifiutate (sconosciute/duplicate/fuori intervallo).
 */

data class FormulaCoefficientSpec(
    val id: String,
    val label: String,
    val minValue: Double,
    val maxValue: Double,
    val unit: String,
)

val FormulaCoefficientsSpec: List<FormulaCoefficientSpec> = listOf(
    FormulaCoefficientSpec("kcal_1000_passi", "Kcal per 1.000 passi quotidiani", 0.0, 200.0, "kcal/1.000 passi"),
    FormulaCoefficientSpec("kcal_minuto_cardio", "Kcal per minuto di cardio", 0.0, 30.0, "kcal/min"),
    FormulaCoefficientSpec("aggiustamento_fabbisogno", "Aggiustamento fabbisogno", -1000.0, 1000.0, "kcal"),
)

data class DeclaredCoefficient(
    val id: String,
    val value: Double,
)

data class CoefficientResult(
    val spec: FormulaCoefficientSpec,
    /** Valore base dichiarato valido; null = NON dichiarato, mai presunto. */
    val baselineValue: Double?,
    /** Valore modificato dichiarato valido; null = NON dichiarato, mai presunto. */
    val modifiedValue: Double?,
    val changed: Boolean,
    val statusText: String,
)

data class DeltaPreviewInputs(
    val intakeKcal: Double,
    val baseRequirementKcal: Double,
    val dailySteps: Int,
    val cardioMinutes: Int,
)

data class DeltaPreview(
    val baselineRequirementKcal: Double,
    val modifiedRequirementKcal: Double,
    val baselineDeltaKcal: Double,
    val modifiedDeltaKcal: Double,
    /** deltaModificato - deltaBase: negativo = deficit piu' ampio. */
    val effectOnDeltaKcal: Double,
    val statusText: String,
)

data class FormulasState(
    val coefficients: List<CoefficientResult>,
    val declaredBaseline: Int,
    val declaredModified: Int,
    val totalCoefficients: Int,
    val unknownIds: Int,
    val duplicateIds: Int,
    val outOfRangeValues: Int,
    val preview: DeltaPreview?,
    val previewBlockedReason: String?,
    val applicationConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

private class CoefficientSetResult(
    val values: Map<String, Double>,
    val unknown: Int,
    val duplicates: Int,
    val outOfRange: Int,
)

private fun resolveCoefficientSet(declared: List<DeclaredCoefficient>): CoefficientSetResult {
    val specById = FormulaCoefficientsSpec.associateBy { it.id }
    val values = LinkedHashMap<String, Double>()
    var unknown = 0
    var duplicates = 0
    var outOfRange = 0
    for (d in declared) {
        val spec = specById[d.id]
        if (spec == null) { unknown++; continue }
        if (values.containsKey(d.id)) { duplicates++; continue }
        if (!d.value.isFinite() || d.value < spec.minValue || d.value > spec.maxValue) { outOfRange++; continue }
        values[d.id] = d.value
    }
    return CoefficientSetResult(values, unknown, duplicates, outOfRange)
}

private fun requirementKcal(inputs: DeltaPreviewInputs, values: Map<String, Double>): Double =
    inputs.baseRequirementKcal +
        inputs.dailySteps / 1000.0 * values.getValue("kcal_1000_passi") +
        inputs.cardioMinutes * values.getValue("kcal_minuto_cardio") +
        values.getValue("aggiustamento_fabbisogno")

fun buildFormulasState(
    baseline: List<DeclaredCoefficient>,
    modified: List<DeclaredCoefficient>,
    inputs: DeltaPreviewInputs?,
): FormulasState {
    val baseSet = resolveCoefficientSet(baseline)
    val modSet = resolveCoefficientSet(modified)
    val unknown = baseSet.unknown + modSet.unknown
    val duplicates = baseSet.duplicates + modSet.duplicates
    val outOfRange = baseSet.outOfRange + modSet.outOfRange

    val results = FormulaCoefficientsSpec.map { spec ->
        val b = baseSet.values[spec.id]
        val m = modSet.values[spec.id]
        val changed = b != null && m != null && b != m
        CoefficientResult(spec, b, m, changed, when {
            b == null && m == null -> "${spec.label}: base e modificato NON dichiarati, mai presunti"
            b == null -> "${spec.label}: base NON dichiarata, mai presunta (modificato dichiarato $m ${spec.unit})"
            m == null -> "${spec.label}: modificato NON dichiarato, mai presunto (base dichiarata $b ${spec.unit})"
            changed -> "${spec.label}: da $b a $m ${spec.unit} (modificato dichiarato)"
            else -> "${spec.label}: $b ${spec.unit}, invariato tra base e modificato dichiarati"
        })
    }

    val inputsValid = inputs != null && inputs.intakeKcal.isFinite() && inputs.baseRequirementKcal.isFinite() &&
        inputs.intakeKcal >= 0.0 && inputs.baseRequirementKcal >= 0.0 && inputs.dailySteps >= 0 && inputs.cardioMinutes >= 0
    val allDeclared = baseSet.values.size == FormulaCoefficientsSpec.size && modSet.values.size == FormulaCoefficientsSpec.size
    val blockedReason = when {
        inputs == null -> "dati del giorno di anteprima NON dichiarati: anteprima mai inventata"
        !inputsValid -> "dati del giorno di anteprima non validi (negativi o non finiti): anteprima mai calcolata su dati corretti in silenzio"
        !allDeclared -> "coefficienti base ${baseSet.values.size}/${FormulaCoefficientsSpec.size} e modificati ${modSet.values.size}/${FormulaCoefficientsSpec.size} dichiarati: anteprima solo con tutti i coefficienti dichiarati, mai presunti"
        else -> null
    }
    val preview = if (blockedReason == null && inputs != null) {
        val baseReq = requirementKcal(inputs, baseSet.values)
        val modReq = requirementKcal(inputs, modSet.values)
        val baseDelta = inputs.intakeKcal - baseReq
        val modDelta = inputs.intakeKcal - modReq
        DeltaPreview(baseReq, modReq, baseDelta, modDelta, modDelta - baseDelta,
            "Anteprima dai soli dati dichiarati: fabbisogno base $baseReq kcal -> modificato $modReq kcal; " +
                "delta (introiti - fabbisogno) $baseDelta -> $modDelta kcal; effetto sul delta ${modDelta - baseDelta} kcal")
    } else null

    val complete = preview != null && unknown == 0 && duplicates == 0 && outOfRange == 0
    val statusText = buildString {
        append("Formule e coefficienti dichiarati: base ${baseSet.values.size}/${FormulaCoefficientsSpec.size}, ")
        append("modificati ${modSet.values.size}/${FormulaCoefficientsSpec.size}")
        append(" (${results.count { it.changed }} modificati rispetto alla base)")
        if (unknown > 0) append("; $unknown id sconosciuti rifiutati")
        if (duplicates > 0) append("; $duplicates duplicati rifiutati (vale la prima dichiarazione)")
        if (outOfRange > 0) append("; $outOfRange valori fuori intervallo rifiutati, mai limitati in silenzio")
        if (preview != null) append("; ").append(preview.statusText)
        else append("; anteprima NON calcolata: $blockedReason")
        append(if (complete) "; formule complete sui dati dichiarati" else "; formule complete NON dichiarate: restano i punti elencati sopra")
        append("; applicazione reale ai calcoli dell'app NON collegata, dichiarata: il fabbisogno reale resta quello del backend")
    }
    return FormulasState(results, baseSet.values.size, modSet.values.size, FormulaCoefficientsSpec.size,
        unknown, duplicates, outOfRange, preview, blockedReason, false, complete, statusText)
}

// ---------- Persistenza tollerante ----------

/** Una riga per coefficiente dichiarato: id|valore. */
fun serializeCoefficients(declared: List<DeclaredCoefficient>): String =
    declared.joinToString("\n") { "${it.id}|${it.value}" }

/** Parse tollerante: righe corrotte, id sconosciuti, fuori intervallo o duplicati saltati, mai corretti. */
fun parseCoefficients(raw: String?): List<DeclaredCoefficient> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredCoefficient>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        val id = f[0].trim()
        val value = f[1].trim().replace(',', '.').toDoubleOrNull() ?: continue
        val parsed = DeclaredCoefficient(id, value)
        // la validazione completa (intervallo/duplicati) la fa buildFormulasState;
        // qui si conservano solo id noti con valori finiti, mai corretti
        if (FormulaCoefficientsSpec.none { it.id == id } || !value.isFinite()) continue
        if (out.any { it.id == id }) continue
        out.add(parsed)
    }
    return out
}

/** Parse di un singolo valore dichiarato dal chiamante: non finito = null (rifiutato, mai corretto). */
fun parseCoefficientValue(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

// ---------- Schermata (passo 170): stato, operazioni dichiarate, store ----------

data class FormulasUiState(
    val baseline: List<DeclaredCoefficient>,
    val modified: List<DeclaredCoefficient>,
    val inputs: DeltaPreviewInputs?,
    val formulas: FormulasState,
    /** Applicazione reale ai calcoli dell'app NON collegata, dichiarata. */
    val applicationConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = formulas.statusText
}

fun buildFormulasUiState(
    baseline: List<DeclaredCoefficient>,
    modified: List<DeclaredCoefficient>,
    inputs: DeltaPreviewInputs?,
): FormulasUiState = FormulasUiState(
    baseline = baseline,
    modified = modified,
    inputs = inputs,
    formulas = buildFormulasState(baseline, modified, inputs),
    applicationConnected = false,
)

data class CoefficientsResult(val declared: List<DeclaredCoefficient>, val reason: String?)

/**
 * Dichiara o sostituisce in loco un coefficiente: id sconosciuto =
 * rifiuto senza modifiche, mai mappato a indovinare; valore non
 * finito o fuori dall'intervallo dichiarato della struttura =
 * rifiuto, mai limitato (clamp) in silenzio; gia' dichiarato =
 * sostituito in loco, mai duplicato.
 */
fun setDeclaredCoefficient(
    declared: List<DeclaredCoefficient>,
    coefficient: DeclaredCoefficient,
): CoefficientsResult {
    val spec = FormulaCoefficientsSpec.firstOrNull { it.id == coefficient.id.trim() }
        ?: return CoefficientsResult(declared, "Coefficiente «${coefficient.id}» sconosciuto alla struttura: rifiutato, mai mappato a indovinare")
    if (!coefficient.value.isFinite() || coefficient.value < spec.minValue || coefficient.value > spec.maxValue)
        return CoefficientsResult(declared, "${spec.label}: valore ${coefficient.value} fuori dall'intervallo dichiarato ${spec.minValue}..${spec.maxValue} ${spec.unit}: rifiutato, mai limitato in silenzio")
    val clean = DeclaredCoefficient(spec.id, coefficient.value)
    val idx = declared.indexOfFirst { it.id == spec.id }
    return if (idx >= 0) CoefficientsResult(declared.toMutableList().also { it[idx] = clean }, null)
    else CoefficientsResult(declared + clean, null)
}

/** Rimozione di un coefficiente non dichiarato = rifiuto senza modifiche. */
fun removeDeclaredCoefficient(
    declared: List<DeclaredCoefficient>,
    id: String,
): CoefficientsResult {
    val k = id.trim()
    if (declared.none { it.id == k }) return CoefficientsResult(declared, "Coefficiente «$k» non dichiarato in questa lista: rimozione rifiutata")
    return CoefficientsResult(declared.filterNot { it.id == k }, null)
}

/** Dati del giorno di anteprima: negativi o non finiti = rifiuto, mai corretti in silenzio. */
fun validatedPreviewInputs(inputs: DeltaPreviewInputs): DeltaPreviewInputs? =
    if (inputs.intakeKcal.isFinite() && inputs.baseRequirementKcal.isFinite() &&
        inputs.intakeKcal >= 0.0 && inputs.baseRequirementKcal >= 0.0 &&
        inputs.dailySteps >= 0 && inputs.cardioMinutes >= 0) inputs else null

/** Una riga: introiti|fabbisognoBase|passi|minutiCardio. Assente = null, mai inventato. */
fun serializePreviewInputs(inputs: DeltaPreviewInputs?): String =
    if (inputs == null) "" else "${inputs.intakeKcal}|${inputs.baseRequirementKcal}|${inputs.dailySteps}|${inputs.cardioMinutes}"

/** Parse tollerante: corrotto, negativo o non finito = null (non dichiarato), mai corretto. */
fun parsePreviewInputs(raw: String?): DeltaPreviewInputs? {
    if (raw.isNullOrBlank()) return null
    val f = raw.trim().split("|")
    if (f.size < 4) return null
    val intake = f[0].trim().replace(',', '.').toDoubleOrNull() ?: return null
    val baseReq = f[1].trim().replace(',', '.').toDoubleOrNull() ?: return null
    val steps = f[2].trim().toIntOrNull() ?: return null
    val cardio = f[3].trim().toIntOrNull() ?: return null
    return validatedPreviewInputs(DeltaPreviewInputs(intake, baseReq, steps, cardio))
}

interface FormulasStore {
    fun readBaselineRaw(): String?
    fun writeBaselineRaw(raw: String)
    fun readModifiedRaw(): String?
    fun writeModifiedRaw(raw: String)
    fun readInputsRaw(): String?
    fun writeInputsRaw(raw: String)
}

fun persistFormulasData(
    store: FormulasStore,
    baseline: List<DeclaredCoefficient>,
    modified: List<DeclaredCoefficient>,
    inputs: DeltaPreviewInputs?,
    message: String = "Formule e coefficienti dichiarati salvati su questo dispositivo",
): FormulasUiState {
    store.writeBaselineRaw(serializeCoefficients(baseline))
    store.writeModifiedRaw(serializeCoefficients(modified))
    store.writeInputsRaw(serializePreviewInputs(inputs))
    return buildFormulasUiState(baseline, modified, inputs).copy(savedMessage = message)
}
