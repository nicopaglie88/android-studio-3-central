package it.evoluzione.evo4.ui.accessibilita

import kotlin.math.pow

/**
 * Logica pura dell'ACCESSIBILITA' (checklist P1-27: «Accessibilita':
 * tema/icona, contrasto AA, font 130%, target 48 dp»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API in questo file: tema, icona, coppie di
 *   colori, target toccabili, campioni di testo e scala font sono
 *   DICHIARATI dal chiamante; la lettura del tema/scala di sistema
 *   reale NON e' collegata (systemReadConnected=false dichiarato),
 *   quindi nessun valore di sistema viene letto, presunto o inventato;
 * - CONTRASTO AA: rapporto calcolato con la formula WCAG 2.x
 *   (luminanza relativa) dai soli esadecimali dichiarati #RRGGBB;
 *   soglie dichiarate: testo normale >= [AA_NORMAL_TEXT_RATIO] (4.5),
 *   testo grande >= [AA_LARGE_TEXT_RATIO] (3.0); un esadecimale non
 *   valido = coppia rifiutata e conteggiata, mai corretta a indovinare
 *   e mai contata come conforme;
 * - TARGET: ogni target dichiarato passa solo se ENTRAMBE le
 *   dimensioni sono >= [MIN_TARGET_DP] dp (48); dimensioni non
 *   positive = target non valido dichiarato, mai arrotondato a 48;
 * - FONT 130%: lo scenario richiesto e' coperto solo se la scala
 *   font DICHIARATA raggiunge almeno [REQUIRED_FONT_SCALE_PERCENT]%
 *   (130); le dimensioni scalate sono calcolate dai soli campioni
 *   dichiarati (base sp x scala / 100), mai da una scala di sistema
 *   presunta; scala fuori da 50..400 o campione non positivo =
 *   rifiutati conteggiati;
 * - TEMA/ICONA: contano solo se dichiarati (modo tema presente e
 *   nome icona non vuoto); assenti = non dichiarati nel riepilogo,
 *   mai un tema o un'icona di sistema presunti;
 * - CONFORMITA' COMPLETA solo con tema+icona dichiarati, almeno una
 *   coppia e un target dichiarati, tutte le coppie AA conformi,
 *   tutti i target >= 48 dp, scenario font 130% coperto e nessun
 *   rifiuto: ogni mancanza resta elencata nel riepilogo, mai nascosta.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class A11yThemeMode(val label: String) {
    CHIARO("Tema chiaro"),
    SCURO("Tema scuro"),
    SISTEMA("Tema di sistema dichiarato"),
}

/** Soglia WCAG AA dichiarata per il testo normale: rapporto >= 4.5. */
const val AA_NORMAL_TEXT_RATIO: Double = 4.5

/** Soglia WCAG AA dichiarata per il testo grande: rapporto >= 3.0. */
const val AA_LARGE_TEXT_RATIO: Double = 3.0

/** Dimensione minima dichiarata di un target toccabile, in dp, su entrambi i lati. */
const val MIN_TARGET_DP: Int = 48

/** Scenario font richiesto dalla checklist: scala font almeno al 130%. */
const val REQUIRED_FONT_SCALE_PERCENT: Int = 130

data class A11yColorPair(
    val name: String,
    /** Colore del testo/primo piano dichiarato, formato #RRGGBB o RRGGBB. */
    val foregroundHex: String,
    /** Colore dello sfondo dichiarato, formato #RRGGBB o RRGGBB. */
    val backgroundHex: String,
    /** true = testo grande (soglia AA 3.0); false = testo normale (soglia AA 4.5). */
    val largeText: Boolean = false,
)

data class A11yTarget(
    val name: String,
    val widthDp: Int,
    val heightDp: Int,
)

data class A11yTextSample(
    val name: String,
    /** Dimensione base dichiarata in sp, deve essere positiva. */
    val baseSizeSp: Double,
)

/** Esadecimale #RRGGBB/RRGGBB -> RGB intero; altro formato = null, mai corretto. */
fun parseHexColor(raw: String?): Int? {
    if (raw.isNullOrBlank()) return null
    val t = raw.trim().removePrefix("#")
    if (t.length != 6 || t.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return t.toIntOrNull(16)
}

/** Luminanza relativa WCAG 2.x di un RGB intero (0xRRGGBB). */
fun relativeLuminance(rgb: Int): Double {
    fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel((rgb shr 16) and 0xFF) +
        0.7152 * channel((rgb shr 8) and 0xFF) +
        0.0722 * channel(rgb and 0xFF)
}

/** Rapporto di contrasto WCAG tra due colori dichiarati; null se uno non e' valido. */
fun contrastRatio(foregroundHex: String, backgroundHex: String): Double? {
    val fg = parseHexColor(foregroundHex) ?: return null
    val bg = parseHexColor(backgroundHex) ?: return null
    val lf = relativeLuminance(fg)
    val lb = relativeLuminance(bg)
    val hi = maxOf(lf, lb)
    val lo = minOf(lf, lb)
    return (hi + 0.05) / (lo + 0.05)
}

/** Rapporto formattato a 2 decimali con virgola italiana, es. «12,21». */
fun formatContrastRatio(ratio: Double): String {
    val rounded = Math.round(ratio * 100) / 100.0
    return rounded.toString().replace('.', ',')
}

/** Dimensione scalata dichiarata: base sp x scala% / 100, arrotondata a 1 decimale. */
fun scaledTextSizeSp(baseSizeSp: Double, fontScalePercent: Int): Double =
    Math.round(baseSizeSp * fontScalePercent / 100.0 * 10) / 10.0

data class A11yPairResult(
    val pair: A11yColorPair,
    /** Rapporto calcolato; null = esadecimale non valido, coppia rifiutata. */
    val ratio: Double?,
    /** Soglia AA applicata secondo il tipo di testo dichiarato. */
    val threshold: Double,
    val passes: Boolean,
    val statusText: String,
)

data class A11yTargetResult(
    val target: A11yTarget,
    val passes: Boolean,
    val statusText: String,
)

data class A11yTextResult(
    val sample: A11yTextSample,
    /** Dimensione alla scala dichiarata; null = campione o scala non validi, rifiutato. */
    val scaledSizeSp: Double?,
    val statusText: String,
)

data class AccessibilityAudit(
    /** Modo tema dichiarato; null = tema non dichiarato, mai presunto di sistema. */
    val themeMode: A11yThemeMode?,
    /** Nome icona dichiarato normalizzato; null = icona non dichiarata. */
    val iconName: String?,
    /** Lettura reale di tema/scala di sistema: mai, per ora (dichiarato). */
    val systemReadConnected: Boolean = false,
    val pairResults: List<A11yPairResult>,
    /** Coppie rifiutate per esadecimale non valido, mai contate come conformi. */
    val rejectedPairs: Int,
    val targetResults: List<A11yTargetResult>,
    val textResults: List<A11yTextResult>,
    /** Campioni di testo rifiutati (base non positiva o scala non valida). */
    val rejectedTextSamples: Int,
    /** Scala font dichiarata in %; null = non dichiarata o fuori da 50..400. */
    val fontScalePercent: Int?,
    /** Scenario 130% coperto: la scala dichiarata raggiunge almeno il 130% richiesto. */
    val fontScenarioCovered: Boolean,
    val passingPairs: Int,
    val failingPairs: Int,
    val passingTargets: Int,
    val failingTargets: Int,
    /** Conformita' completa dichiarata: tutte le condizioni in testata soddisfatte. */
    val fullyCompliant: Boolean,
    val statusText: String,
)

/**
 * Audit di accessibilita' dai soli dati dichiarati dal chiamante:
 * tema/icona, coppie di colori, target e scala font con campioni.
 */
fun buildAccessibilityAudit(
    themeMode: A11yThemeMode?,
    iconName: String?,
    pairs: List<A11yColorPair>,
    targets: List<A11yTarget>,
    textSamples: List<A11yTextSample>,
    fontScalePercent: Int,
): AccessibilityAudit {
    val icon = iconName?.trim()?.takeIf { it.isNotEmpty() }
    val scale = fontScalePercent.takeIf { it in 50..400 }

    var rejectedPairs = 0
    val pairResults = pairs.map { pair ->
        val threshold = if (pair.largeText) AA_LARGE_TEXT_RATIO else AA_NORMAL_TEXT_RATIO
        val ratio = contrastRatio(pair.foregroundHex, pair.backgroundHex)
        if (ratio == null) {
            rejectedPairs++
            A11yPairResult(pair, null, threshold, false,
                "${pair.name}: colori «${pair.foregroundHex}» su «${pair.backgroundHex}» non validi (serve #RRGGBB): coppia rifiutata, mai corretta e mai contata come conforme")
        } else {
            val passes = ratio >= threshold
            A11yPairResult(pair, ratio, threshold, passes,
                "${pair.name}: contrasto ${formatContrastRatio(ratio)} vs soglia AA ${formatContrastRatio(threshold)} " +
                    (if (pair.largeText) "(testo grande) " else "(testo normale) ") +
                    (if (passes) "conforme" else "NON conforme dichiarato, mai nascosto"))
        }
    }

    val targetResults = targets.map { target ->
        when {
            target.widthDp <= 0 || target.heightDp <= 0 ->
                A11yTargetResult(target, false,
                    "${target.name}: dimensioni ${target.widthDp}x${target.heightDp} dp non valide: target non valido dichiarato, mai arrotondato a $MIN_TARGET_DP dp")
            target.widthDp >= MIN_TARGET_DP && target.heightDp >= MIN_TARGET_DP ->
                A11yTargetResult(target, true,
                    "${target.name}: target ${target.widthDp}x${target.heightDp} dp conforme (>= $MIN_TARGET_DP dp su entrambi i lati)")
            else ->
                A11yTargetResult(target, false,
                    "${target.name}: target ${target.widthDp}x${target.heightDp} dp NON conforme dichiarato: serve almeno $MIN_TARGET_DP dp su entrambi i lati")
        }
    }

    var rejectedText = 0
    val textResults = textSamples.map { sample ->
        if (scale == null || sample.baseSizeSp <= 0.0 || !sample.baseSizeSp.isFinite()) {
            rejectedText++
            A11yTextResult(sample, null,
                "${sample.name}: campione o scala font dichiarata non validi: rifiutato, mai corretto")
        } else {
            val scaled = scaledTextSizeSp(sample.baseSizeSp, scale)
            A11yTextResult(sample, scaled,
                "${sample.name}: ${sample.baseSizeSp} sp alla scala dichiarata $scale% = $scaled sp")
        }
    }

    val fontCovered = scale != null && scale >= REQUIRED_FONT_SCALE_PERCENT
    val passingPairs = pairResults.count { it.passes }
    val failingPairs = pairResults.size - passingPairs
    val passingTargets = targetResults.count { it.passes }
    val failingTargets = targetResults.size - passingTargets
    val fully = themeMode != null && icon != null &&
        pairResults.isNotEmpty() && failingPairs == 0 && rejectedPairs == 0 &&
        targetResults.isNotEmpty() && failingTargets == 0 &&
        fontCovered && rejectedText == 0

    val statusText = buildString {
        append("Accessibilita' dichiarata: ")
        append(if (themeMode != null) "tema ${themeMode.label}" else "tema NON dichiarato, mai presunto")
        append(if (icon != null) ", icona «$icon» dichiarata" else ", icona NON dichiarata, mai presunta")
        append("; coppie AA conformi $passingPairs su ${pairResults.size}")
        if (rejectedPairs > 0) append(" ($rejectedPairs rifiutate per colori non validi)")
        append("; target >= $MIN_TARGET_DP dp conformi $passingTargets su ${targetResults.size}")
        append(if (fontCovered) "; scenario font $REQUIRED_FONT_SCALE_PERCENT% coperto dalla scala dichiarata $scale%"
               else "; scenario font $REQUIRED_FONT_SCALE_PERCENT% NON coperto: scala dichiarata ${scale?.toString() ?: "non valida"}, mai presunta")
        if (rejectedText > 0) append("; $rejectedText campioni di testo rifiutati")
        append(if (fully) "; conformita' completa sui dati dichiarati" else "; conformita' completa NON dichiarata: restano i punti elencati sopra")
        append("; lettura di tema/scala di sistema NON collegata, dichiarata")
    }
    return AccessibilityAudit(
        themeMode = themeMode,
        iconName = icon,
        systemReadConnected = false,
        pairResults = pairResults,
        rejectedPairs = rejectedPairs,
        targetResults = targetResults,
        textResults = textResults,
        rejectedTextSamples = rejectedText,
        fontScalePercent = scale,
        fontScenarioCovered = fontCovered,
        passingPairs = passingPairs,
        failingPairs = failingPairs,
        passingTargets = passingTargets,
        failingTargets = failingTargets,
        fullyCompliant = fully,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante (dichiarazioni salvate in locale) ----------

/** Una riga per coppia: nome|testo|sfondo|GRANDE o NORMALE. */
fun serializeA11yPairs(pairs: List<A11yColorPair>): String =
    pairs.joinToString("\n") { "${it.name}|${it.foregroundHex}|${it.backgroundHex}|${if (it.largeText) "GRANDE" else "NORMALE"}" }

/** Parse tollerante: righe corrotte o con colori non validi saltate, mai corrette. */
fun parseA11yPairs(raw: String?): List<A11yColorPair> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<A11yColorPair>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 4) continue
        val name = f[0].trim()
        if (name.isEmpty()) continue
        if (parseHexColor(f[1]) == null || parseHexColor(f[2]) == null) continue
        val large = when (f[3].trim()) {
            "GRANDE" -> true
            "NORMALE" -> false
            else -> continue
        }
        out.add(A11yColorPair(name, f[1].trim(), f[2].trim(), large))
    }
    return out
}

/** Una riga per target: nome|larghezzaDp|altezzaDp. */
fun serializeA11yTargets(targets: List<A11yTarget>): String =
    targets.joinToString("\n") { "${it.name}|${it.widthDp}|${it.heightDp}" }

/** Parse tollerante: righe corrotte o con dimensioni non positive saltate, mai corrette. */
fun parseA11yTargets(raw: String?): List<A11yTarget> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<A11yTarget>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 3) continue
        val name = f[0].trim()
        val w = f[1].trim().toIntOrNull() ?: continue
        val h = f[2].trim().toIntOrNull() ?: continue
        if (name.isEmpty() || w <= 0 || h <= 0) continue
        out.add(A11yTarget(name, w, h))
    }
    return out
}

// ---------- Schermata (passo 153): stato, operazioni dichiarate, store ----------

data class AccessibilityUiState(
    val themeMode: A11yThemeMode?,
    val iconName: String?,
    val pairs: List<A11yColorPair>,
    val targets: List<A11yTarget>,
    val textSamples: List<A11yTextSample>,
    /** Scala font dichiarata in %; null = non dichiarata/valida, mai presunta di sistema. */
    val fontScalePercent: Int?,
    val audit: AccessibilityAudit,
    val systemReadConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = audit.statusText
}

fun buildAccessibilityUiState(
    themeMode: A11yThemeMode?,
    iconName: String?,
    pairs: List<A11yColorPair>,
    targets: List<A11yTarget>,
    textSamples: List<A11yTextSample>,
    fontScalePercent: Int?,
): AccessibilityUiState {
    val scale = fontScalePercent?.takeIf { it in 50..400 }
    return AccessibilityUiState(
        themeMode = themeMode,
        iconName = iconName?.trim()?.takeIf { it.isNotEmpty() },
        pairs = pairs,
        targets = targets,
        textSamples = textSamples,
        fontScalePercent = scale,
        audit = buildAccessibilityAudit(themeMode, iconName, pairs, targets, textSamples, scale ?: 0),
        systemReadConnected = false,
    )
}

data class A11yPairsResult(val pairs: List<A11yColorPair>, val reason: String?)
data class A11yTargetsResult(val targets: List<A11yTarget>, val reason: String?)
data class A11ySamplesResult(val samples: List<A11yTextSample>, val reason: String?)

fun addA11yPair(pairs: List<A11yColorPair>, pair: A11yColorPair): A11yPairsResult {
    if (pair.name.isBlank()) return A11yPairsResult(pairs, "Nome coppia vuoto: rifiutata, mai inventata")
    if (parseHexColor(pair.foregroundHex) == null || parseHexColor(pair.backgroundHex) == null)
        return A11yPairsResult(pairs, "Coppia «${pair.name}»: colori non validi (serve #RRGGBB): rifiutata, mai corretta")
    if (pairs.any { it.name.equals(pair.name.trim(), ignoreCase = true) })
        return A11yPairsResult(pairs, "Coppia «${pair.name}» gia' presente: duplicato rifiutato")
    return A11yPairsResult(pairs + A11yColorPair(pair.name.trim(), pair.foregroundHex.trim(), pair.backgroundHex.trim(), pair.largeText), null)
}

fun removeA11yPair(pairs: List<A11yColorPair>, name: String): A11yPairsResult {
    if (pairs.none { it.name == name }) return A11yPairsResult(pairs, "Nessuna coppia «$name» dichiarata: rimozione rifiutata")
    return A11yPairsResult(pairs.filterNot { it.name == name }, null)
}

fun addA11yTarget(targets: List<A11yTarget>, target: A11yTarget): A11yTargetsResult {
    if (target.name.isBlank()) return A11yTargetsResult(targets, "Nome target vuoto: rifiutato, mai inventato")
    if (target.widthDp <= 0 || target.heightDp <= 0)
        return A11yTargetsResult(targets, "Target «${target.name}»: dimensioni ${target.widthDp}x${target.heightDp} dp non positive: rifiutato, mai arrotondato a $MIN_TARGET_DP dp")
    if (targets.any { it.name.equals(target.name.trim(), ignoreCase = true) })
        return A11yTargetsResult(targets, "Target «${target.name}» gia' presente: duplicato rifiutato")
    return A11yTargetsResult(targets + A11yTarget(target.name.trim(), target.widthDp, target.heightDp), null)
}

fun removeA11yTarget(targets: List<A11yTarget>, name: String): A11yTargetsResult {
    if (targets.none { it.name == name }) return A11yTargetsResult(targets, "Nessun target «$name» dichiarato: rimozione rifiutata")
    return A11yTargetsResult(targets.filterNot { it.name == name }, null)
}

fun addA11yTextSample(samples: List<A11yTextSample>, sample: A11yTextSample): A11ySamplesResult {
    if (sample.name.isBlank()) return A11ySamplesResult(samples, "Nome campione vuoto: rifiutato, mai inventato")
    if (sample.baseSizeSp <= 0.0 || !sample.baseSizeSp.isFinite())
        return A11ySamplesResult(samples, "Campione «${sample.name}»: dimensione ${sample.baseSizeSp} sp non positiva: rifiutato, mai corretto")
    if (samples.any { it.name.equals(sample.name.trim(), ignoreCase = true) })
        return A11ySamplesResult(samples, "Campione «${sample.name}» gia' presente: duplicato rifiutato")
    return A11ySamplesResult(samples + A11yTextSample(sample.name.trim(), sample.baseSizeSp), null)
}

fun removeA11yTextSample(samples: List<A11yTextSample>, name: String): A11ySamplesResult {
    if (samples.none { it.name == name }) return A11ySamplesResult(samples, "Nessun campione «$name» dichiarato: rimozione rifiutata")
    return A11ySamplesResult(samples.filterNot { it.name == name }, null)
}

interface AccessibilityStore {
    fun readThemeRaw(): String?
    fun writeThemeRaw(raw: String)
    fun readIconRaw(): String?
    fun writeIconRaw(raw: String)
    fun readPairsRaw(): String?
    fun writePairsRaw(raw: String)
    fun readTargetsRaw(): String?
    fun writeTargetsRaw(raw: String)
    fun readSamplesRaw(): String?
    fun writeSamplesRaw(raw: String)
    fun readScaleRaw(): String?
    fun writeScaleRaw(raw: String)
}

fun persistAccessibilityData(
    store: AccessibilityStore,
    themeMode: A11yThemeMode?,
    iconName: String?,
    pairs: List<A11yColorPair>,
    targets: List<A11yTarget>,
    textSamples: List<A11yTextSample>,
    fontScalePercent: Int?,
    message: String = "Dati accessibilita' salvati su questo dispositivo",
): AccessibilityUiState {
    store.writeThemeRaw(themeMode?.name ?: "")
    store.writeIconRaw(iconName ?: "")
    store.writePairsRaw(serializeA11yPairs(pairs))
    store.writeTargetsRaw(serializeA11yTargets(targets))
    store.writeSamplesRaw(serializeA11yTextSamples(textSamples))
    store.writeScaleRaw(fontScalePercent?.toString() ?: "")
    return buildAccessibilityUiState(themeMode, iconName, pairs, targets, textSamples, fontScalePercent).copy(savedMessage = message)
}

fun parseA11yTheme(raw: String?): A11yThemeMode? =
    A11yThemeMode.entries.firstOrNull { it.name == raw?.trim() }

fun parseA11yIcon(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

fun parseA11yScale(raw: String?): Int? = raw?.trim()?.toIntOrNull()?.takeIf { it in 50..400 }

fun serializeA11yTextSamples(samples: List<A11yTextSample>): String =
    samples.joinToString("\n") { "${it.name}|${it.baseSizeSp}" }

fun parseA11yTextSamples(raw: String?): List<A11yTextSample> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<A11yTextSample>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        val name = f[0].trim()
        val base = f[1].trim().toDoubleOrNull() ?: continue
        if (name.isEmpty() || base <= 0.0 || !base.isFinite()) continue
        out.add(A11yTextSample(name, base))
    }
    return out
}
