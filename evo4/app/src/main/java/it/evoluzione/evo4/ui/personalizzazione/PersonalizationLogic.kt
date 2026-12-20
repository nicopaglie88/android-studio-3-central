package it.evoluzione.evo4.ui.personalizzazione

/**
 * Logica pura della PERSONALIZZAZIONE (checklist P1-29: «Haptics,
 * densita', tema/chiaro-scuro e riordino Home»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API in questo file: preferenza tema, modo
 *   densita', interruttori haptics per categoria e ordine delle
 *   sezioni Home sono DICHIARATI dal chiamante;
 * - TEMA: la preferenza (chiaro/scuro/sistema) conta solo se
 *   dichiarata; l'applicazione reale al tema dell'app NON e'
 *   collegata (themeApplicationConnected=false dichiarato: EvoTheme
 *   resta il tema scuro fisso SPEC-HOME) e il seguire il tema di
 *   sistema NON e' collegato (systemFollowConnected=false): mai un
 *   tema effettivo presunto diverso da quello dichiarato;
 * - DENSITA': modi dichiarati con fattore esplicito (STANDARD 100%,
 *   COMPATTA 90%, DENSA 80%); le spaziature scalate sono calcolate
 *   dai soli campioni dichiarati (base dp x fattore/100); campione
 *   non positivo = rifiutato conteggiato, mai corretto; modo assente
 *   = densita' NON dichiarata, mai presunta standard;
 * - HAPTICS: ogni categoria dichiara il proprio interruttore; una
 *   categoria non dichiarata resta NON dichiarata (mai presunta
 *   attiva o spenta); dichiarazione duplicata di una categoria =
 *   rifiutata e conteggiata, vale la prima dichiarata; la vibrazione
 *   reale del dispositivo NON e' collegata
 *   (hapticsDeviceConnected=false dichiarato);
 * - RIORDINO HOME: le sezioni note sono le 6 di SPEC-HOME
 *   ([HOME_SECTION_IDS], barra di navigazione a 5 voci esclusa
 *   perche' fissa); l'ordine dichiarato e' completo solo se e' una
 *   permutazione esatta delle sezioni note: id sconosciuti e
 *   duplicati = rifiutati conteggiati, sezioni mancanti elencate,
 *   mai un ordine efficace inventato (effectiveOrder=null se non
 *   completo; l'ordine di riferimento resta quello SPEC-HOME,
 *   dichiarato come tale);
 * - COMPLETEZZA solo con tema dichiarato, densita' dichiarata,
 *   tutte le categorie haptics dichiarate e ordine Home completo,
 *   con zero rifiuti: ogni mancanza resta nel riepilogo.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class ThemePreference(val label: String) {
    CHIARO("Tema chiaro"),
    SCURO("Tema scuro"),
    SISTEMA("Segui sistema"),
}

enum class DensityMode(val label: String, val factorPercent: Int) {
    STANDARD("Densita' standard", 100),
    COMPATTA("Densita' compatta", 90),
    DENSA("Densita' densa", 80),
}

enum class HapticCategory(val label: String) {
    NAVIGAZIONE("Navigazione"),
    SELEZIONE("Selezione"),
    CONFERMA("Conferma"),
    ERRORE("Errore"),
}

/** Sezioni Home riordinabili, nell'ordine SPEC-HOME (barra a 5 voci fissa, esclusa). */
val HOME_SECTION_IDS: List<String> = listOf("stato", "hero", "bilancio", "passi-corpo", "diario", "trend")

val HOME_SECTION_LABELS: Map<String, String> = mapOf(
    "stato" to "Striscia stato",
    "hero" to "Hero prossima azione",
    "bilancio" to "Card Bilancio",
    "passi-corpo" to "Passi e Corpo/Recupero",
    "diario" to "Card Diario oggi",
    "trend" to "Card Trend 7 giorni",
)

data class HapticPreference(
    val category: HapticCategory,
    val enabled: Boolean,
)

data class DensitySample(
    val name: String,
    /** Spaziatura base dichiarata in dp, deve essere positiva. */
    val baseSpacingDp: Double,
)

/** Spaziatura scalata dichiarata: base dp x fattore% / 100, arrotondata a 1 decimale. */
fun scaledSpacingDp(baseSpacingDp: Double, mode: DensityMode): Double =
    Math.round(baseSpacingDp * mode.factorPercent / 100.0 * 10) / 10.0

data class DensitySampleResult(
    val sample: DensitySample,
    /** Spaziatura scalata; null = campione non valido o densita' non dichiarata, rifiutato. */
    val scaledDp: Double?,
    val statusText: String,
)

data class PersonalizationState(
    val themePreference: ThemePreference?,
    /** Applicazione reale della preferenza al tema dell'app: mai, per ora (dichiarato). */
    val themeApplicationConnected: Boolean = false,
    /** Seguire il tema di sistema reale: mai, per ora (dichiarato). */
    val systemFollowConnected: Boolean = false,
    val densityMode: DensityMode?,
    val densityResults: List<DensitySampleResult>,
    val rejectedDensitySamples: Int,
    /** Interruttori haptics dichiarati, al piu' uno per categoria (il primo dichiarato). */
    val haptics: List<HapticPreference>,
    /** Categorie haptics mai dichiarate, elencate e mai presunte attive/spente. */
    val undeclaredHapticCategories: List<HapticCategory>,
    /** Dichiarazioni haptics duplicate rifiutate e conteggiate. */
    val rejectedHapticDuplicates: Int,
    /** Vibrazione reale del dispositivo: mai, per ora (dichiarato). */
    val hapticsDeviceConnected: Boolean = false,
    /** Ordine Home dichiarato, come fornito dal chiamante. */
    val declaredHomeOrder: List<String>,
    /** Ordine efficace: la permutazione dichiarata solo se completa, altrimenti null. */
    val effectiveHomeOrder: List<String>?,
    /** Id sconosciuti nell'ordine dichiarato, rifiutati e conteggiati. */
    val rejectedHomeIds: List<String>,
    /** Id duplicati nell'ordine dichiarato, rifiutati e conteggiati. */
    val duplicateHomeIds: List<String>,
    /** Sezioni note mancanti nell'ordine dichiarato, elencate mai inventate. */
    val missingHomeIds: List<String>,
    /** Completezza dichiarata: tutte le condizioni in testata soddisfatte. */
    val complete: Boolean,
    val statusText: String,
)

fun buildPersonalizationState(
    themePreference: ThemePreference?,
    densityMode: DensityMode?,
    haptics: List<HapticPreference>,
    densitySamples: List<DensitySample>,
    declaredHomeOrder: List<String>,
): PersonalizationState {
    var rejectedSamples = 0
    val densityResults = densitySamples.map { sample ->
        if (densityMode == null || sample.baseSpacingDp <= 0.0 || !sample.baseSpacingDp.isFinite()) {
            rejectedSamples++
            DensitySampleResult(sample, null,
                "${sample.name}: campione non valido o densita' non dichiarata: rifiutato, mai corretto")
        } else {
            val scaled = scaledSpacingDp(sample.baseSpacingDp, densityMode)
            DensitySampleResult(sample, scaled,
                "${sample.name}: ${sample.baseSpacingDp} dp alla densita' dichiarata ${densityMode.label} (${densityMode.factorPercent}%) = $scaled dp")
        }
    }

    val seenCategories = HashSet<HapticCategory>()
    var rejectedDuplicates = 0
    val keptHaptics = ArrayList<HapticPreference>()
    for (pref in haptics) {
        if (!seenCategories.add(pref.category)) {
            rejectedDuplicates++
        } else {
            keptHaptics.add(pref)
        }
    }
    val undeclared = HapticCategory.entries.filter { it !in seenCategories }

    val known = HOME_SECTION_IDS.toSet()
    val rejectedIds = ArrayList<String>()
    val duplicateIds = ArrayList<String>()
    val seenIds = HashSet<String>()
    for (id in declaredHomeOrder) {
        when {
            id !in known -> rejectedIds.add(id)
            !seenIds.add(id) -> duplicateIds.add(id)
        }
    }
    val missing = HOME_SECTION_IDS.filter { it !in seenIds }
    val orderComplete = declaredHomeOrder.isNotEmpty() && rejectedIds.isEmpty() && duplicateIds.isEmpty() && missing.isEmpty()
    val effective = if (orderComplete) declaredHomeOrder.toList() else null

    val complete = themePreference != null && densityMode != null &&
        undeclared.isEmpty() && rejectedDuplicates == 0 &&
        orderComplete && rejectedSamples == 0

    val statusText = buildString {
        append("Personalizzazione dichiarata: ")
        append(if (themePreference != null) "tema ${themePreference.label}" else "tema NON dichiarato, mai presunto")
        append(if (densityMode != null) "; densita' ${densityMode.label} (${densityMode.factorPercent}%)" else "; densita' NON dichiarata, mai presunta standard")
        if (rejectedSamples > 0) append(" ($rejectedSamples campioni di spaziatura rifiutati)")
        append("; haptics dichiarati per ${keptHaptics.size} su ${HapticCategory.entries.size} categorie")
        if (undeclared.isNotEmpty()) append(" (non dichiarate, mai presunte: ${undeclared.joinToString(", ") { it.label }})")
        if (rejectedDuplicates > 0) append(" ($rejectedDuplicates dichiarazioni haptics duplicate rifiutate)")
        append(if (orderComplete) "; ordine Home completo sulle 6 sezioni SPEC-HOME" else "; ordine Home NON completo: nessun ordine efficace presunto, resta il riferimento SPEC-HOME")
        if (rejectedIds.isNotEmpty()) append(" (id sconosciuti rifiutati: ${rejectedIds.joinToString(", ")})")
        if (duplicateIds.isNotEmpty()) append(" (id duplicati rifiutati: ${duplicateIds.joinToString(", ")})")
        if (missing.isNotEmpty()) append(" (sezioni mancanti: ${missing.joinToString(", ")})")
        append(if (complete) "; personalizzazione completa sui dati dichiarati" else "; personalizzazione completa NON dichiarata: restano i punti elencati sopra")
        append("; applicazione tema, seguire-sistema, vibrazione reale e applicazione ordine alla Home reale NON collegati, dichiarati")
    }
    return PersonalizationState(
        themePreference = themePreference,
        themeApplicationConnected = false,
        systemFollowConnected = false,
        densityMode = densityMode,
        densityResults = densityResults,
        rejectedDensitySamples = rejectedSamples,
        haptics = keptHaptics,
        undeclaredHapticCategories = undeclared,
        rejectedHapticDuplicates = rejectedDuplicates,
        hapticsDeviceConnected = false,
        declaredHomeOrder = declaredHomeOrder,
        effectiveHomeOrder = effective,
        rejectedHomeIds = rejectedIds,
        duplicateHomeIds = duplicateIds,
        missingHomeIds = missing,
        complete = complete,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante (dichiarazioni salvate in locale) ----------

/** Ordine Home su una riga: id separati da virgola, nell'ordine dichiarato. */
fun serializeHomeOrder(order: List<String>): String = order.joinToString(",")

/** Parse tollerante: id sconosciuti e duplicati saltati, mai corretti o inventati. */
fun parseHomeOrder(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val known = HOME_SECTION_IDS.toSet()
    val out = ArrayList<String>()
    for (part in raw.split(",")) {
        val id = part.trim()
        if (id.isEmpty() || id !in known || id in out) continue
        out.add(id)
    }
    return out
}

/** Una riga per categoria haptics: CATEGORIA|ON oppure CATEGORIA|OFF. */
fun serializeHaptics(haptics: List<HapticPreference>): String =
    haptics.joinToString("\n") { "${it.category.name}|${if (it.enabled) "ON" else "OFF"}" }

/** Parse tollerante: righe corrotte, categorie sconosciute e duplicate saltate, mai corrette. */
fun parseHaptics(raw: String?): List<HapticPreference> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<HapticPreference>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        val category = HapticCategory.entries.firstOrNull { it.name == f[0].trim() } ?: continue
        val enabled = when (f[1].trim()) {
            "ON" -> true
            "OFF" -> false
            else -> continue
        }
        if (out.any { it.category == category }) continue
        out.add(HapticPreference(category, enabled))
    }
    return out
}

fun parseThemePreference(raw: String?): ThemePreference? =
    ThemePreference.entries.firstOrNull { it.name == raw?.trim() }

fun parseDensityMode(raw: String?): DensityMode? =
    DensityMode.entries.firstOrNull { it.name == raw?.trim() }

/** Una riga per campione densita': nome|baseDp. */
fun serializeDensitySamples(samples: List<DensitySample>): String =
    samples.joinToString("\n") { "${it.name}|${it.baseSpacingDp}" }

/** Parse tollerante: righe corrotte, non positive o duplicate saltate, mai corrette. */
fun parseDensitySamples(raw: String?): List<DensitySample> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DensitySample>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        val name = f[0].trim()
        val base = f[1].trim().toDoubleOrNull() ?: continue
        if (name.isEmpty() || base <= 0.0 || !base.isFinite()) continue
        if (out.any { it.name.equals(name, ignoreCase = true) }) continue
        out.add(DensitySample(name, base))
    }
    return out
}

// ---------- Schermata (passo 158): stato, operazioni dichiarate, store ----------

data class PersonalizationUiState(
    val themePreference: ThemePreference?,
    val densityMode: DensityMode?,
    val haptics: List<HapticPreference>,
    val densitySamples: List<DensitySample>,
    val declaredHomeOrder: List<String>,
    val personalization: PersonalizationState,
    val themeApplicationConnected: Boolean = false,
    val systemFollowConnected: Boolean = false,
    val hapticsDeviceConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = personalization.statusText
}

fun buildPersonalizationUiState(
    themePreference: ThemePreference?,
    densityMode: DensityMode?,
    haptics: List<HapticPreference>,
    densitySamples: List<DensitySample>,
    declaredHomeOrder: List<String>,
): PersonalizationUiState = PersonalizationUiState(
    themePreference = themePreference,
    densityMode = densityMode,
    haptics = haptics,
    densitySamples = densitySamples,
    declaredHomeOrder = declaredHomeOrder,
    personalization = buildPersonalizationState(themePreference, densityMode, haptics, densitySamples, declaredHomeOrder),
    themeApplicationConnected = false,
    systemFollowConnected = false,
    hapticsDeviceConnected = false,
)

data class PersSamplesResult(val samples: List<DensitySample>, val reason: String?)
data class PersHapticsResult(val haptics: List<HapticPreference>, val reason: String?)
data class PersOrderResult(val order: List<String>, val reason: String?)

fun addDensitySample(samples: List<DensitySample>, sample: DensitySample): PersSamplesResult {
    if (sample.name.isBlank()) return PersSamplesResult(samples, "Nome campione vuoto: rifiutato, mai inventato")
    if (sample.baseSpacingDp <= 0.0 || !sample.baseSpacingDp.isFinite())
        return PersSamplesResult(samples, "Campione «${sample.name}»: spaziatura ${sample.baseSpacingDp} dp non positiva: rifiutata, mai corretta")
    if (samples.any { it.name.equals(sample.name.trim(), ignoreCase = true) })
        return PersSamplesResult(samples, "Campione «${sample.name}» gia' presente: duplicato rifiutato")
    return PersSamplesResult(samples + DensitySample(sample.name.trim(), sample.baseSpacingDp), null)
}

fun removeDensitySample(samples: List<DensitySample>, name: String): PersSamplesResult {
    if (samples.none { it.name == name }) return PersSamplesResult(samples, "Nessun campione «$name» dichiarato: rimozione rifiutata")
    return PersSamplesResult(samples.filterNot { it.name == name }, null)
}

/** Imposta la dichiarazione di una categoria: aggiunge o sostituisce in loco, mai un duplicato. */
fun setHapticPreference(haptics: List<HapticPreference>, pref: HapticPreference): PersHapticsResult {
    val idx = haptics.indexOfFirst { it.category == pref.category }
    return if (idx < 0) PersHapticsResult(haptics + pref, null)
    else PersHapticsResult(haptics.mapIndexed { i, p -> if (i == idx) pref else p }, null)
}

fun removeHapticPreference(haptics: List<HapticPreference>, category: HapticCategory): PersHapticsResult {
    if (haptics.none { it.category == category }) return PersHapticsResult(haptics, "Categoria «${category.label}» non dichiarata: rimozione rifiutata")
    return PersHapticsResult(haptics.filterNot { it.category == category }, null)
}

/** Sposta una sezione dichiarata su (up=true) o giu' di una posizione; bordo o id assente = rifiuto. */
fun moveHomeSection(order: List<String>, id: String, up: Boolean): PersOrderResult {
    val idx = order.indexOf(id)
    if (idx < 0) return PersOrderResult(order, "Sezione «$id» non presente nell'ordine dichiarato: spostamento rifiutato")
    val other = if (up) idx - 1 else idx + 1
    if (other !in order.indices) return PersOrderResult(order, "Sezione «$id» gia' al bordo dell'ordine dichiarato: spostamento rifiutato")
    val out = order.toMutableList()
    val tmp = out[idx]; out[idx] = out[other]; out[other] = tmp
    return PersOrderResult(out, null)
}

interface PersonalizationStore {
    fun readThemeRaw(): String?
    fun writeThemeRaw(raw: String)
    fun readDensityRaw(): String?
    fun writeDensityRaw(raw: String)
    fun readHapticsRaw(): String?
    fun writeHapticsRaw(raw: String)
    fun readSamplesRaw(): String?
    fun writeSamplesRaw(raw: String)
    fun readOrderRaw(): String?
    fun writeOrderRaw(raw: String)
}

fun persistPersonalizationData(
    store: PersonalizationStore,
    themePreference: ThemePreference?,
    densityMode: DensityMode?,
    haptics: List<HapticPreference>,
    densitySamples: List<DensitySample>,
    declaredHomeOrder: List<String>,
    message: String = "Dati personalizzazione salvati su questo dispositivo",
): PersonalizationUiState {
    store.writeThemeRaw(themePreference?.name ?: "")
    store.writeDensityRaw(densityMode?.name ?: "")
    store.writeHapticsRaw(serializeHaptics(haptics))
    store.writeSamplesRaw(serializeDensitySamples(densitySamples))
    store.writeOrderRaw(serializeHomeOrder(declaredHomeOrder))
    return buildPersonalizationUiState(themePreference, densityMode, haptics, densitySamples, declaredHomeOrder).copy(savedMessage = message)
}
