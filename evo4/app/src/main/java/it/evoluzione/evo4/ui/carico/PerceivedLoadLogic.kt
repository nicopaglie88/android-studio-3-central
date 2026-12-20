package it.evoluzione.evo4.ui.carico

/**
 * Logica pura del CARICO PERCEPITO (checklist P1-30: «Skeleton,
 * animazioni brevi, carico percepito e layout stabile»).
 * - nessuna rete/Android API: schermate, segnaposto skeleton,
 *   dimensioni finali e animazioni sono DICHIARATI dal chiamante;
 * - SKELETON: un segnaposto e' stabile solo se larghezza e altezza
 *   dichiarate sono positive e UGUALI alle dimensioni finali
 *   dichiarate della stessa sezione (layout stabile: nessun salto
 *   al caricamento); dimensioni diverse o non positive = segnaposto
 *   instabile conteggiato, mai corretto/arrotondato alle finali;
 * - ANIMAZIONI BREVI: durata dichiarata ammessa solo 1..300 ms;
 *   0, negativa o >300 = animazione NON breve conteggiata, mai
 *   accorciata in silenzio a 300;
 * - CARICO PERCEPITO: lo stato di caricamento conta solo se
 *   dichiarato per la schermata; senza dichiarazione, skeleton e
 *   animazioni restano NON dichiarati, mai presunti presenti;
 * - duplicati di sezione o di nome animazione = rifiutati
 *   conteggiati, vale la prima dichiarazione;
 * - rendering reale skeleton/animazioni NON collegato
 *   (renderingConnected=false dichiarato);
 * - completezza solo con caricamento dichiarato, almeno un
 *   segnaposto stabile, almeno un'animazione breve, zero
 *   instabili/non brevi/duplicati.
 */

const val MAX_BRIEF_ANIMATION_MS: Int = 300

enum class AnimationKind(val label: String) {
    FADE("Dissolvenza"),
    SLIDE("Scorrimento"),
    SCALE("Scala"),
    NONE("Nessuna"),
}

data class SkeletonPlaceholder(
    val sectionId: String,
    val widthDp: Double,
    val heightDp: Double,
    val finalWidthDp: Double,
    val finalHeightDp: Double,
)

data class SkeletonResult(
    val placeholder: SkeletonPlaceholder,
    val stable: Boolean,
    val statusText: String,
)

data class AnimationSpec(
    val name: String,
    val kind: AnimationKind,
    val durationMs: Int,
)

data class AnimationResult(
    val spec: AnimationSpec,
    val brief: Boolean,
    val statusText: String,
)

data class PerceivedLoadState(
    val screenId: String?,
    val loadingDeclared: Boolean,
    val skeletonResults: List<SkeletonResult>,
    val unstablePlaceholders: Int,
    val duplicateSections: Int,
    val animationResults: List<AnimationResult>,
    val nonBriefAnimations: Int,
    val duplicateAnimations: Int,
    val renderingConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

fun buildPerceivedLoadState(
    screenId: String?,
    loadingDeclared: Boolean,
    placeholders: List<SkeletonPlaceholder>,
    animations: List<AnimationSpec>,
): PerceivedLoadState {
    val seenSections = HashSet<String>()
    var duplicateSections = 0
    var unstable = 0
    val skeletonResults = ArrayList<SkeletonResult>()
    for (p in placeholders) {
        if (!seenSections.add(p.sectionId)) { duplicateSections++; continue }
        val positive = p.widthDp > 0.0 && p.heightDp > 0.0 && p.finalWidthDp > 0.0 && p.finalHeightDp > 0.0 &&
            p.widthDp.isFinite() && p.heightDp.isFinite() && p.finalWidthDp.isFinite() && p.finalHeightDp.isFinite()
        val stable = loadingDeclared && positive && p.widthDp == p.finalWidthDp && p.heightDp == p.finalHeightDp
        if (!stable) unstable++
        skeletonResults.add(SkeletonResult(p, stable, when {
            !loadingDeclared -> "${p.sectionId}: caricamento NON dichiarato per la schermata: skeleton mai presunto"
            !positive -> "${p.sectionId}: dimensioni non positive dichiarate: segnaposto instabile, mai corretto"
            !stable -> "${p.sectionId}: segnaposto ${p.widthDp}x${p.heightDp} dp diverso dal finale ${p.finalWidthDp}x${p.finalHeightDp} dp: layout instabile dichiarato, mai arrotondato"
            else -> "${p.sectionId}: segnaposto ${p.widthDp}x${p.heightDp} dp uguale al finale dichiarato: layout stabile"
        }))
    }
    val seenNames = HashSet<String>()
    var duplicateAnimations = 0
    var nonBrief = 0
    val animationResults = ArrayList<AnimationResult>()
    for (a in animations) {
        if (!seenNames.add(a.name.lowercase())) { duplicateAnimations++; continue }
        val brief = a.durationMs in 1..MAX_BRIEF_ANIMATION_MS
        if (!brief) nonBrief++
        animationResults.add(AnimationResult(a, brief,
            if (brief) "${a.name}: animazione ${a.kind.label} di ${a.durationMs} ms entro il limite breve dichiarato di $MAX_BRIEF_ANIMATION_MS ms"
            else "${a.name}: animazione di ${a.durationMs} ms NON breve (limite $MAX_BRIEF_ANIMATION_MS ms): dichiarata, mai accorciata in silenzio"))
    }
    val complete = loadingDeclared && !screenId.isNullOrBlank() && skeletonResults.isNotEmpty() &&
        animationResults.isNotEmpty() && unstable == 0 && nonBrief == 0 && duplicateSections == 0 && duplicateAnimations == 0
    val statusText = buildString {
        append("Carico percepito dichiarato: ")
        append(if (!screenId.isNullOrBlank()) "schermata «$screenId»" else "schermata NON dichiarata, mai presunta")
        append(if (loadingDeclared) "; caricamento dichiarato" else "; caricamento NON dichiarato: skeleton mai presunto")
        append("; segnaposto stabili ${skeletonResults.count { it.stable }} su ${skeletonResults.size}")
        if (unstable > 0) append(" ($unstable instabili)")
        if (duplicateSections > 0) append(" ($duplicateSections sezioni duplicate rifiutate)")
        append("; animazioni brevi ${animationResults.count { it.brief }} su ${animationResults.size} (limite $MAX_BRIEF_ANIMATION_MS ms)")
        if (nonBrief > 0) append(" ($nonBrief non brevi)")
        if (duplicateAnimations > 0) append(" ($duplicateAnimations animazioni duplicate rifiutate)")
        append(if (complete) "; carico percepito completo sui dati dichiarati" else "; carico percepito completo NON dichiarato: restano i punti elencati sopra")
        append("; rendering reale di skeleton e animazioni NON collegato, dichiarato")
    }
    return PerceivedLoadState(screenId?.takeIf { it.isNotBlank() }, loadingDeclared, skeletonResults, unstable,
        duplicateSections, animationResults, nonBrief, duplicateAnimations, false, complete, statusText)
}

// ---------- Persistenza tollerante ----------

/** Una riga per segnaposto: sezione|larghezza|altezza|larghezzaFinale|altezzaFinale. */
fun serializePlaceholders(placeholders: List<SkeletonPlaceholder>): String =
    placeholders.joinToString("\n") { "${it.sectionId}|${it.widthDp}|${it.heightDp}|${it.finalWidthDp}|${it.finalHeightDp}" }

/** Parse tollerante: righe corrotte, non positive o duplicate saltate, mai corrette. */
fun parsePlaceholders(raw: String?): List<SkeletonPlaceholder> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<SkeletonPlaceholder>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 5) continue
        val id = f[0].trim()
        val w = f[1].trim().toDoubleOrNull() ?: continue
        val h = f[2].trim().toDoubleOrNull() ?: continue
        val fw = f[3].trim().toDoubleOrNull() ?: continue
        val fh = f[4].trim().toDoubleOrNull() ?: continue
        if (id.isEmpty() || w <= 0.0 || h <= 0.0 || fw <= 0.0 || fh <= 0.0) continue
        if (out.any { it.sectionId == id }) continue
        out.add(SkeletonPlaceholder(id, w, h, fw, fh))
    }
    return out
}

/** Una riga per animazione: nome|TIPO|durataMs. */
fun serializeAnimations(animations: List<AnimationSpec>): String =
    animations.joinToString("\n") { "${it.name}|${it.kind.name}|${it.durationMs}" }

/** Parse tollerante: righe corrotte, tipi sconosciuti, durate non valide o duplicate saltate, mai corrette. */
fun parseAnimations(raw: String?): List<AnimationSpec> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<AnimationSpec>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 3) continue
        val name = f[0].trim()
        val kind = AnimationKind.entries.firstOrNull { it.name == f[1].trim() } ?: continue
        val duration = f[2].trim().toIntOrNull() ?: continue
        if (name.isEmpty() || duration <= 0) continue
        if (out.any { it.name.equals(name, ignoreCase = true) }) continue
        out.add(AnimationSpec(name, kind, duration))
    }
    return out
}

// ---------- Schermata (passo 162): stato, operazioni dichiarate, store ----------

data class PerceivedLoadUiState(
    val screenId: String?,
    val loadingDeclared: Boolean,
    val placeholders: List<SkeletonPlaceholder>,
    val animations: List<AnimationSpec>,
    val perceived: PerceivedLoadState,
    val renderingConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = perceived.statusText
}

fun buildPerceivedLoadUiState(
    screenId: String?,
    loadingDeclared: Boolean,
    placeholders: List<SkeletonPlaceholder>,
    animations: List<AnimationSpec>,
): PerceivedLoadUiState = PerceivedLoadUiState(
    screenId = screenId?.takeIf { it.isNotBlank() },
    loadingDeclared = loadingDeclared,
    placeholders = placeholders,
    animations = animations,
    perceived = buildPerceivedLoadState(screenId, loadingDeclared, placeholders, animations),
    renderingConnected = false,
)

data class LoadPlaceholdersResult(val placeholders: List<SkeletonPlaceholder>, val reason: String?)
data class LoadAnimationsResult(val animations: List<AnimationSpec>, val reason: String?)

fun addSkeletonPlaceholder(placeholders: List<SkeletonPlaceholder>, p: SkeletonPlaceholder): LoadPlaceholdersResult {
    if (p.sectionId.isBlank()) return LoadPlaceholdersResult(placeholders, "Nome sezione vuoto: rifiutato, mai inventato")
    val dims = listOf(p.widthDp, p.heightDp, p.finalWidthDp, p.finalHeightDp)
    if (dims.any { it <= 0.0 || !it.isFinite() })
        return LoadPlaceholdersResult(placeholders, "Segnaposto «${p.sectionId}»: dimensioni non positive dichiarate: rifiutate, mai corrette")
    if (placeholders.any { it.sectionId == p.sectionId.trim() })
        return LoadPlaceholdersResult(placeholders, "Segnaposto «${p.sectionId}» gia' presente: duplicato rifiutato")
    return LoadPlaceholdersResult(placeholders + p.copy(sectionId = p.sectionId.trim()), null)
}

fun removeSkeletonPlaceholder(placeholders: List<SkeletonPlaceholder>, sectionId: String): LoadPlaceholdersResult {
    if (placeholders.none { it.sectionId == sectionId }) return LoadPlaceholdersResult(placeholders, "Nessun segnaposto «$sectionId» dichiarato: rimozione rifiutata")
    return LoadPlaceholdersResult(placeholders.filterNot { it.sectionId == sectionId }, null)
}

fun addAnimationSpec(animations: List<AnimationSpec>, spec: AnimationSpec): LoadAnimationsResult {
    if (spec.name.isBlank()) return LoadAnimationsResult(animations, "Nome animazione vuoto: rifiutato, mai inventato")
    if (spec.durationMs <= 0)
        return LoadAnimationsResult(animations, "Animazione «${spec.name}»: durata ${spec.durationMs} ms non positiva: rifiutata, mai corretta")
    if (animations.any { it.name.equals(spec.name.trim(), ignoreCase = true) })
        return LoadAnimationsResult(animations, "Animazione «${spec.name}» gia' presente: duplicato rifiutato")
    return LoadAnimationsResult(animations + spec.copy(name = spec.name.trim()), null)
}

fun removeAnimationSpec(animations: List<AnimationSpec>, name: String): LoadAnimationsResult {
    if (animations.none { it.name == name }) return LoadAnimationsResult(animations, "Nessuna animazione «$name» dichiarata: rimozione rifiutata")
    return LoadAnimationsResult(animations.filterNot { it.name == name }, null)
}

fun parseScreenId(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

/** Solo «true» esatto = caricamento dichiarato; altro = non dichiarato, mai presunto. */
fun parseLoadingDeclared(raw: String?): Boolean = raw?.trim() == "true"

interface PerceivedLoadStore {
    fun readScreenRaw(): String?
    fun writeScreenRaw(raw: String)
    fun readLoadingRaw(): String?
    fun writeLoadingRaw(raw: String)
    fun readPlaceholdersRaw(): String?
    fun writePlaceholdersRaw(raw: String)
    fun readAnimationsRaw(): String?
    fun writeAnimationsRaw(raw: String)
}

fun persistPerceivedLoadData(
    store: PerceivedLoadStore,
    screenId: String?,
    loadingDeclared: Boolean,
    placeholders: List<SkeletonPlaceholder>,
    animations: List<AnimationSpec>,
    message: String = "Dati carico percepito salvati su questo dispositivo",
): PerceivedLoadUiState {
    store.writeScreenRaw(screenId ?: "")
    store.writeLoadingRaw(if (loadingDeclared) "true" else "false")
    store.writePlaceholdersRaw(serializePlaceholders(placeholders))
    store.writeAnimationsRaw(serializeAnimations(animations))
    return buildPerceivedLoadUiState(screenId, loadingDeclared, placeholders, animations).copy(savedMessage = message)
}
