package it.evoluzione.evo4.ui.ocr

/**
 * Logica pura dell'OCR SCHEDE ALLENAMENTO (checklist P1-13: OCR
 * schede allenamento on-device con revisione).
 *
 * Regole oneste e deterministiche:
 * - questa logica NON esegue OCR e non usa rete/Android API: riceve
 *   dal chiamante le righe di testo gia' riconosciute on-device e le
 *   interpreta; cio' che non interpreta resta dichiarato come riga
 *   non riconosciuta, mai trasformato in un esercizio inventato;
 * - da ogni riga estrae solo cio' che e' scritto: nome esercizio,
 *   serie x ripetizioni (pattern «3x10», «3×10», «4 x 12») e peso
 *   («60 kg», «60kg», «60,5 kg»); campi assenti = null dichiarati,
 *   mai stimati o completati a fantasia;
 * - pattern serie/ripetizioni fuori intervallo (serie 1-20,
 *   ripetizioni 1-100) o peso fuori intervallo (0-500 kg) rendono la
 *   riga non riconosciuta, con il testo originale conservato;
 * - REVISIONE OBBLIGATORIA: ogni candidato nasce PROPOSTA e non e'
 *   importabile; diventa importabile solo se l'utente lo CONFERMA
 *   (solo con serie e ripetizioni presenti: senza, la conferma e'
 *   rifiutata con motivo dichiarato, va prima corretto) o lo
 *   CORREGGE con valori validati; SCARTATA non e' mai importata;
 * - l'elenco importabile contiene solo confermate/corrette valide,
 *   nell'ordine delle righe: nessuna voce aggiunta, nessuna persa
 *   in silenzio (le scartate e le non riconosciute sono conteggiate
 *   nello stato);
 * - persistenza tollerante: righe corrotte o fuori range saltate,
 *   mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class OcrReviewStatus { PROPOSTA, CONFERMATA, CORRETTA, SCARTATA }

fun ocrStatusLabel(status: OcrReviewStatus): String = when (status) {
    OcrReviewStatus.PROPOSTA -> "Da revisionare"
    OcrReviewStatus.CONFERMATA -> "Confermata"
    OcrReviewStatus.CORRETTA -> "Corretta in revisione"
    OcrReviewStatus.SCARTATA -> "Scartata in revisione"
}

/** Un esercizio candidato estratto da una riga OCR, in attesa di revisione. */
data class OcrCandidate(
    val name: String,
    val sets: Int?,
    val reps: Int?,
    val weightKg: Double?,
    val status: OcrReviewStatus = OcrReviewStatus.PROPOSTA,
    val rawLine: String,
    /** Giornata dichiarata da un'intestazione «Giornata/Giorno/Day/Seduta …» (passo 363); null = nessuna intestazione letta. */
    val dayLabel: String? = null,
    /** Recupero scritto in riga («recupero 90», «pausa 1 min», passo 364); null = non scritto, mai stimato. */
    val restSeconds: Int? = null,
    /** Estremo superiore delle ripetizioni a intervallo («3x8-12», passo 366); null = ripetizioni singole. */
    val repsMax: Int? = null,
    /** Durata a tempo («3x30s», «4x1min», passo 367) in secondi; null = esercizio a ripetizioni. Mai insieme a reps. */
    val durationSeconds: Int? = null,
    /** Sforzo percepito scritto in riga («RPE 8», «RPE 8,5», passo 368), scala 1-10; null = non scritto, mai stimato. */
    val rpe: Double? = null,
    /** Serie a massimo numero di ripetizioni («3xAMRAP», passo 369); mai insieme a reps/durationSeconds. */
    val amrap: Boolean = false,
    /** Ultima serie «a cedimento» scritta in riga (passo 369); false = non scritto, mai stimato. */
    val toFailure: Boolean = false,
    /** Ripetizioni in riserva scritte in riga («RIR 2», passo 370), scala 0-10; null = non scritto, mai stimato. */
    val rir: Int? = null,
    /** Tempo di esecuzione scritto in riga («tempo 3-1-3», passo 371), normalizzato «3-1-3»; null = non scritto, mai stimato. */
    val tempo: String? = null,
    /** Esercizio a corpo libero scritto in riga («corpo libero»/«BW», passo 371); false = non scritto, mai stimato. */
    val bodyweight: Boolean = false,
    /** Esercizio «in superserie»/«superset» scritto in riga (passo 372); false = non scritto, mai stimato. */
    val superset: Boolean = false,
    /** Ultima serie «drop set»/«serie discendente» scritta in riga (passo 373); false = non scritto, mai stimato. */
    val dropSet: Boolean = false,
    /** Serie «rest-pause»/«rest pause» scritta in riga (passo 374); false = non scritto, mai stimato. */
    val restPause: Boolean = false,
    /** Serie «piramidale»/«pyramid» scritta in riga (passo 375); false = non scritto, mai stimato. */
    val pyramid: Boolean = false,
)

/** Rifiuto dichiarato se un candidato non e' valido, altrimenti null. */
fun validateOcrCandidate(candidate: OcrCandidate): String? {
    val name = candidate.name.trim()
    if (name.isEmpty() || name.length > 60) return "Nome esercizio mancante o troppo lungo"
    if (candidate.sets != null && candidate.sets !in 1..20) return "Serie fuori intervallo (1-20) per $name"
    if (candidate.reps != null && candidate.reps !in 1..100) return "Ripetizioni fuori intervallo (1-100) per $name"
    if (candidate.weightKg != null && (candidate.weightKg.isNaN() || candidate.weightKg.isInfinite() ||
            candidate.weightKg < 0.0 || candidate.weightKg > 500.0)
    ) return "Peso fuori intervallo (0-500 kg) per $name"
    if (candidate.restSeconds != null && candidate.restSeconds !in 10..900) {
        return "Recupero fuori intervallo (10-900 s) per $name"
    }
    if (candidate.repsMax != null && (candidate.reps == null || candidate.repsMax !in 1..100 ||
            candidate.repsMax < candidate.reps)
    ) {
        return "Intervallo ripetizioni non valido (estremo superiore >= ripetizioni, 1-100) per $name"
    }
    if (candidate.durationSeconds != null && candidate.durationSeconds !in 5..3600) {
        return "Durata fuori intervallo (5-3600 s) per $name"
    }
    if (candidate.durationSeconds != null && candidate.reps != null) {
        return "Ripetizioni e durata insieme per $name: va dichiarato uno solo dei due"
    }
    if (candidate.rpe != null && (candidate.rpe.isNaN() || candidate.rpe.isInfinite() ||
            candidate.rpe < 1.0 || candidate.rpe > 10.0)
    ) return "RPE fuori intervallo (1-10) per $name"
    if (candidate.amrap && (candidate.reps != null || candidate.durationSeconds != null)) {
        return "AMRAP insieme a ripetizioni/durata per $name: va dichiarato uno solo dei modi"
    }
    if (candidate.rir != null && candidate.rir !in 0..10) return "RIR fuori intervallo (0-10) per $name"
    if (candidate.tempo != null && !isValidOcrTempo(candidate.tempo)) {
        return "Tempo non valido (3-4 fasi, ognuna 0-10) per $name"
    }
    if (candidate.bodyweight && candidate.weightKg != null) {
        return "Corpo libero e peso insieme per $name: va dichiarato uno solo dei due"
    }
    return null
}

/** Tempo valido (passo 371): 3-4 fasi separate da trattino, ognuna 0-10 («3-1-3», «3-0-3-0»). */
fun isValidOcrTempo(tempo: String): Boolean {
    val parts = tempo.trim().split("-")
    if (parts.size !in 3..4) return false
    return parts.all { it.trim().toIntOrNull()?.let { v -> v in 0..10 } == true }
}

/** Testo tempo per scheda/schermata: «tempo 3-1-3» (passo 371). */
fun ocrTempoText(tempo: String): String = "tempo ${tempo.trim()}"

/** Testo corpo libero per scheda/schermata (passo 371). */
fun ocrBodyweightText(): String = "corpo libero"

/** Testo superserie per scheda/schermata (passo 372). */
fun ocrSupersetText(): String = "in superserie"

/** Testo drop set per scheda/schermata (passo 373). */
fun ocrDropSetText(): String = "drop set"

/** Testo rest-pause per scheda/schermata (passo 374). */
fun ocrRestPauseText(): String = "rest-pause"

/** Testo piramidale per scheda/schermata (passo 375). */
fun ocrPyramidText(): String = "piramidale"

/** Testo RIR per scheda/schermata: «RIR 2» (passo 370). */
fun ocrRirText(rir: Int): String = "RIR $rir"

/** Testo RPE per scheda/schermata: «RPE 8», «RPE 8,5» (virgola italiana, passo 368). */
fun ocrRpeText(rpe: Double): String = "RPE ${formatOcrWeight(rpe)}"

/** Testo target ripetizioni per la scheda: «8» oppure «8-12» se l'intervallo e' stato letto (passo 366). */
fun ocrRepsTargetText(reps: Int, repsMax: Int?): String =
    if (repsMax != null && repsMax > reps) "$reps-$repsMax" else reps.toString()

/** Testo target per un esercizio a tempo: durata normalizzata in secondi («30s», «90s», passo 367). */
fun ocrDurationTargetText(durationSeconds: Int): String = "${durationSeconds}s"

data class OcrParseResult(
    val candidates: List<OcrCandidate>,
    val unrecognizedLines: List<String>,
    val note: String,
)

private val SETS_REPS_REGEX = Regex("""(\d{1,2})\s*[xX×]\s*(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?""")
private val SETS_DURATION_REGEX = Regex("""(\d{1,2})\s*[xX×]\s*(\d{1,3})\s*(min|s|sec)\b""", RegexOption.IGNORE_CASE)
private val WEIGHT_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|lbs?|libbre)\b""", RegexOption.IGNORE_CASE)
private val RPE_REGEX = Regex("""\brpe\s*:?\s*(\d{1,2}(?:[.,]\d)?)""", RegexOption.IGNORE_CASE)
private val RIR_REGEX = Regex("""\brir\s*:?\s*(\d{1,2})\b""", RegexOption.IGNORE_CASE)
private val SETS_AMRAP_REGEX = Regex("""(\d{1,2})\s*[xX×]\s*amrap\b""", RegexOption.IGNORE_CASE)
private val FAILURE_REGEX = Regex("""\b(?:a|al)\s+cedimento\b""", RegexOption.IGNORE_CASE)
private val TEMPO_REGEX = Regex("""\btempo\s*:?\s*(\d{1,2}(?:\s*-\s*\d{1,2}){2,3})\b""", RegexOption.IGNORE_CASE)
private val BODYWEIGHT_REGEX = Regex("""\b(?:corpo\s+libero|body\s*weight)\b""", RegexOption.IGNORE_CASE)
private val BODYWEIGHT_BW_REGEX = Regex("""\bBW\b""")
private val SUPERSET_REGEX = Regex("""\b(?:in\s+superset|in\s+superserie|superset|superserie)\b""", RegexOption.IGNORE_CASE)
private val DROPSET_REGEX = Regex("""\b(?:drop\s*set|serie\s+discendente|discendente)\b""", RegexOption.IGNORE_CASE)
private val RESTPAUSE_REGEX = Regex("""\b(?:rest[-\s]?pause|restpause)\b""", RegexOption.IGNORE_CASE)
private val PYRAMID_REGEX = Regex("""\b(?:piramidale|pyramid)\b""", RegexOption.IGNORE_CASE)

/** Testo target AMRAP per la scheda (passo 369). */
fun ocrAmrapTargetText(): String = "AMRAP"

/** Testo nota «a cedimento» per scheda/schermata (passo 369). */
fun ocrFailureText(): String = "a cedimento"

/** Conversione libbre -> kg (passo 367): fattore esatto 0,45359237, arrotondata a 0,1 kg e dichiarata. */
fun ocrLbToKg(lb: Double): Double = kotlin.math.round(lb * 0.45359237 * 10.0) / 10.0

/**
 * Recupero scritto in riga (passo 364): «recupero 90», «pausa 90 s»,
 * «rest 1 min» (minuti convertiti in secondi: conversione di unita',
 * non stima) oppure «90"» accanto a recupero/pausa. Solo cio' che e'
 * scritto: assente = null dichiarato. Intervallo valido 10-900 s.
 */
private val REST_KEYWORD_REGEX = Regex("""(?:recupero|pausa|rest)\s*:?\s*(\d{1,3})\s*(min|s|sec)?\b""", RegexOption.IGNORE_CASE)
private val REST_QUOTE_REGEX = Regex("""(\d{1,3})\s*"\s*(?:di\s*)?(?:recupero|pausa)?""", RegexOption.IGNORE_CASE)

fun parseOcrRestSeconds(line: String): Pair<Int, IntRange>? {
    val kw = REST_KEYWORD_REGEX.find(line)
    if (kw != null) {
        val n = kw.groupValues[1].toIntOrNull() ?: return null
        val seconds = if (kw.groupValues[2].equals("min", ignoreCase = true)) n * 60 else n
        return seconds to kw.range
    }
    val q = REST_QUOTE_REGEX.find(line) ?: return null
    val n = q.groupValues[1].toIntOrNull() ?: return null
    return n to q.range
}

/**
 * Intestazione di giornata (passo 363): una riga che e' SOLO
 * «Giornata/Giorno/Day/Seduta <etichetta>» apre una giornata nuova;
 * gli esercizi seguenti le appartengono finche' non arriva un'altra
 * intestazione. Non e' un esercizio e non e' una riga non riconosciuta.
 */
private val DAY_HEADER_REGEX = Regex("""^(giornata|giorno|day|seduta)\s+(.{1,38})$""", RegexOption.IGNORE_CASE)

fun ocrDayHeaderLabel(line: String): String? {
    val m = DAY_HEADER_REGEX.matchEntire(line.trim()) ?: return null
    val label = line.trim().replace(Regex("""\s+"""), " ")
    return if (label.any { it.isLetterOrDigit() }) label else null
}

/**
 * Interpreta le righe OCR in candidati da revisionare. Riga vuota =
 * ignorata (non e' contenuto); riga senza nome leggibile o con
 * valori fuori intervallo = non riconosciuta, testo conservato.
 * Nessun candidato nasce importabile: tutti PROPOSTA.
 */
fun parseOcrLines(lines: List<String>): OcrParseResult {
    val candidates = mutableListOf<OcrCandidate>()
    val unrecognized = mutableListOf<String>()
    var currentDay: String? = null
    lines.forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@forEach
        val header = ocrDayHeaderLabel(line)
        if (header != null) { currentDay = header; return@forEach }
        var rest = line
        var sets: Int? = null
        var reps: Int? = null
        var repsMax: Int? = null
        var durationSeconds: Int? = null
        var weight: Double? = null
        var outOfRange = false
        val sd = SETS_DURATION_REGEX.find(rest)
        if (sd != null) {
            val sNum = sd.groupValues[1].toIntOrNull()
            val dNum = sd.groupValues[2].toIntOrNull()
            val secs = if (dNum == null) null else if (sd.groupValues[3].equals("min", ignoreCase = true)) dNum * 60 else dNum
            if (sNum == null || secs == null || sNum !in 1..20 || secs !in 5..3600) outOfRange = true
            else { sets = sNum; durationSeconds = secs }
            rest = rest.removeRange(sd.range)
        }
        var amrap = false
        val sa = if (!outOfRange) SETS_AMRAP_REGEX.find(rest) else null
        if (sa != null) {
            val sNum = sa.groupValues[1].toIntOrNull()
            if (sNum == null || sNum !in 1..20 || durationSeconds != null) outOfRange = true
            else { sets = sNum; amrap = true }
            rest = rest.removeRange(sa.range)
        }
        var toFailure = false
        val failMatch = FAILURE_REGEX.find(rest)
        if (failMatch != null) { toFailure = true; rest = rest.removeRange(failMatch.range) }
        val sr = if (durationSeconds == null && !amrap && !outOfRange) SETS_REPS_REGEX.find(rest) else null
        if (sr != null) {
            val s = sr.groupValues[1].toIntOrNull()
            val r = sr.groupValues[2].toIntOrNull()
            val rMax = sr.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
            if (s == null || r == null || s !in 1..20 || r !in 1..100 ||
                (sr.groupValues[3].isNotEmpty() && (rMax == null || rMax !in 1..100 || rMax < r))
            ) outOfRange = true
            else { sets = s; reps = r; repsMax = rMax }
            rest = rest.removeRange(sr.range)
        }
        val w = WEIGHT_REGEX.find(rest)
        if (w != null) {
            val rawWeight = w.groupValues[1].replace(',', '.').toDoubleOrNull()
            val parsed = if (rawWeight == null) null
                else if (w.groupValues[2].equals("kg", ignoreCase = true)) rawWeight else ocrLbToKg(rawWeight)
            if (parsed == null || parsed < 0.0 || parsed > 500.0) outOfRange = true
            else weight = parsed
            rest = rest.removeRange(w.range)
        }
        var restSeconds: Int? = null
        val restMatch = parseOcrRestSeconds(rest)
        if (restMatch != null) {
            if (restMatch.first !in 10..900) outOfRange = true else restSeconds = restMatch.first
            rest = rest.removeRange(restMatch.second)
        }
        var rpe: Double? = null
        val rpeMatch = RPE_REGEX.find(rest)
        if (rpeMatch != null) {
            val parsedRpe = rpeMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (parsedRpe == null || parsedRpe < 1.0 || parsedRpe > 10.0) outOfRange = true else rpe = parsedRpe
            rest = rest.removeRange(rpeMatch.range)
        }
        var tempo: String? = null
        val tempoMatch = TEMPO_REGEX.find(rest)
        if (tempoMatch != null) {
            val normalized = tempoMatch.groupValues[1].replace(Regex("""\s+"""), "")
            if (!isValidOcrTempo(normalized)) outOfRange = true else tempo = normalized
            rest = rest.removeRange(tempoMatch.range)
        }
        var bodyweight = false
        val bwMatch = BODYWEIGHT_REGEX.find(rest) ?: BODYWEIGHT_BW_REGEX.find(rest)
        if (bwMatch != null) { bodyweight = true; rest = rest.removeRange(bwMatch.range) }
        var superset = false
        val ssMatch = SUPERSET_REGEX.find(rest)
        if (ssMatch != null) { superset = true; rest = rest.removeRange(ssMatch.range) }
        var dropSet = false
        val dsMatch = DROPSET_REGEX.find(rest)
        if (dsMatch != null) { dropSet = true; rest = rest.removeRange(dsMatch.range) }
        var restPause = false
        val rpMatch = RESTPAUSE_REGEX.find(rest)
        if (rpMatch != null) { restPause = true; rest = rest.removeRange(rpMatch.range) }
        var pyramid = false
        val pyMatch = PYRAMID_REGEX.find(rest)
        if (pyMatch != null) { pyramid = true; rest = rest.removeRange(pyMatch.range) }
        var rir: Int? = null
        val rirMatch = RIR_REGEX.find(rest)
        if (rirMatch != null) {
            val parsedRir = rirMatch.groupValues[1].toIntOrNull()
            if (parsedRir == null || parsedRir !in 0..10) outOfRange = true else rir = parsedRir
            rest = rest.removeRange(rirMatch.range)
        }
        val name = rest.replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '–', ':', ';', ',', '.')
        if (outOfRange || name.length < 2 || name.none { it.isLetter() }) {
            unrecognized += line
            return@forEach
        }
        val candidate = OcrCandidate(name, sets, reps, weight, OcrReviewStatus.PROPOSTA, line, currentDay, restSeconds, repsMax, durationSeconds, rpe, amrap, toFailure, rir, tempo, bodyweight, superset, dropSet, restPause, pyramid)
        if (validateOcrCandidate(candidate) != null) unrecognized += line else candidates += candidate
    }
    return OcrParseResult(
        candidates = candidates,
        unrecognizedLines = unrecognized,
        note = when {
            candidates.isEmpty() && unrecognized.isEmpty() ->
                "Nessun testo OCR da interpretare: nessun esercizio proposto, nulla di inventato"
            else ->
                "${candidates.size} esercizi proposti da revisionare, ${unrecognized.size} righe non riconosciute " +
                    "conservate come testo: nulla viene importato senza revisione dell'utente"
        },
    )
}

/** Esercizio pronto per l'importazione dopo revisione (serie e ripetizioni presenti e validi). */
data class OcrImportedExercise(
    val name: String,
    val sets: Int,
    /** Ripetizioni; null per gli esercizi a tempo (passo 367), che portano durationSeconds. */
    val reps: Int?,
    val weightKg: Double?,
    /** Giornata dall'intestazione OCR, se letta (passo 363). */
    val dayLabel: String? = null,
    /** Recupero scritto in riga, se letto (passo 364). */
    val restSeconds: Int? = null,
    /** Estremo superiore delle ripetizioni a intervallo, se letto (passo 366). */
    val repsMax: Int? = null,
    /** Durata in secondi per gli esercizi a tempo (passo 367); null = a ripetizioni. */
    val durationSeconds: Int? = null,
    /** RPE scritto in riga (passo 368); all'import finisce nelle note dell'esercizio in scheda. */
    val rpe: Double? = null,
    /** Serie AMRAP (passo 369); il testo target in scheda e' «AMRAP». */
    val amrap: Boolean = false,
    /** «A cedimento» scritto in riga (passo 369); all'import finisce nelle note dell'esercizio in scheda. */
    val toFailure: Boolean = false,
    /** RIR scritto in riga (passo 370); all'import finisce nelle note dell'esercizio in scheda. */
    val rir: Int? = null,
    /** Tempo scritto in riga (passo 371); all'import finisce nelle note dell'esercizio in scheda. */
    val tempo: String? = null,
    /** Corpo libero scritto in riga (passo 371); all'import finisce nelle note dell'esercizio in scheda. */
    val bodyweight: Boolean = false,
    /** Superserie scritta in riga (passo 372); all'import finisce nelle note dell'esercizio in scheda. */
    val superset: Boolean = false,
    /** Drop set scritto in riga (passo 373); all'import finisce nelle note dell'esercizio in scheda. */
    val dropSet: Boolean = false,
    /** Rest-pause scritto in riga (passo 374); all'import finisce nelle note dell'esercizio in scheda. */
    val restPause: Boolean = false,
    /** Piramidale scritto in riga (passo 375); all'import finisce nelle note dell'esercizio in scheda. */
    val pyramid: Boolean = false,
)

/** Testo target completo di un esercizio importabile: ripetizioni (con intervallo) o durata a tempo. */
fun ocrImportedTargetText(ex: OcrImportedExercise): String =
    if (ex.amrap) ocrAmrapTargetText()
    else if (ex.durationSeconds != null) ocrDurationTargetText(ex.durationSeconds)
    else ocrRepsTargetText(ex.reps ?: 0, ex.repsMax)

/** Note import scheda dai marcatori scritti: RPE, RIR e/o «a cedimento», uniti e mai inventati (passi 368-370). */
fun ocrImportedNotesText(ex: OcrImportedExercise): String? {
    val parts = listOfNotNull(ex.rpe?.let { ocrRpeText(it) }, ex.rir?.let { ocrRirText(it) },
        ex.tempo?.let { ocrTempoText(it) },
        if (ex.toFailure) ocrFailureText() else null,
        if (ex.bodyweight) ocrBodyweightText() else null,
        if (ex.superset) ocrSupersetText() else null,
        if (ex.dropSet) ocrDropSetText() else null,
        if (ex.restPause) ocrRestPauseText() else null,
        if (ex.pyramid) ocrPyramidText() else null)
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

data class OcrActionResult(val candidates: List<OcrCandidate>, val reason: String?)

/** Conferma un candidato: rifiutata se posizione invalida, gia' deciso, o serie/ripetizioni assenti. */
fun confirmOcrCandidate(candidates: List<OcrCandidate>, position: Int): OcrActionResult {
    if (position !in candidates.indices) return OcrActionResult(candidates, "Esercizio non trovato: nessuna conferma")
    val c = candidates[position]
    if (c.status != OcrReviewStatus.PROPOSTA) return OcrActionResult(candidates, "Esercizio gia' deciso in revisione: nessuna modifica")
    validateOcrCandidate(c)?.let { return OcrActionResult(candidates, it) }
    if (c.sets == null || (c.reps == null && c.durationSeconds == null && !c.amrap)) {
        return OcrActionResult(candidates, "Serie o ripetizioni/durata/AMRAP non lette dall'OCR per ${c.name.trim()}: correggi prima di confermare, nessun valore inventato")
    }
    return OcrActionResult(candidates.mapIndexed { i, it -> if (i == position) it.copy(status = OcrReviewStatus.CONFERMATA) else it }, null)
}

/** Corregge un candidato con valori dichiarati dall'utente: validazione dichiarata, stato CORRETTA. */
fun correctOcrCandidate(
    candidates: List<OcrCandidate>,
    position: Int,
    name: String,
    sets: Int?,
    reps: Int?,
    weightKg: Double?,
): OcrActionResult {
    if (position !in candidates.indices) return OcrActionResult(candidates, "Esercizio non trovato: nessuna correzione")
    val current = candidates[position]
    if (current.status == OcrReviewStatus.SCARTATA) return OcrActionResult(candidates, "Esercizio scartato: nessuna correzione")
    // Passo 366: l'intervallo ripetizioni letto resta solo se le ripetizioni non cambiano;
    // se l'utente corregge le ripetizioni, l'estremo superiore letto non vale piu' (dichiarato, mai adattato).
    // Passo 367: se la correzione dichiara ripetizioni, la durata letta cade (mai entrambe);
    // se non le dichiara, la durata letta resta e rende l'esercizio a tempo importabile.
    // Passo 368: l'RPE letto non e' nel form di correzione e resta com'e' (copy non lo tocca).
    val corrected = current.copy(name = name.trim(), sets = sets, reps = reps, weightKg = weightKg,
        repsMax = if (reps == current.reps) current.repsMax else null,
        durationSeconds = if (reps != null) null else current.durationSeconds,
        amrap = if (reps != null) false else current.amrap)
    validateOcrCandidate(corrected)?.let { return OcrActionResult(candidates, it) }
    if (sets == null || (reps == null && corrected.durationSeconds == null && !corrected.amrap)) {
        return OcrActionResult(candidates, "Serie e ripetizioni (o la durata/AMRAP letti) vanno dichiarate nella correzione: nessun valore inventato")
    }
    return OcrActionResult(
        candidates.mapIndexed { i, it -> if (i == position) corrected.copy(status = OcrReviewStatus.CORRETTA) else it },
        null,
    )
}

/** Scarta un candidato in revisione: resta conteggiato, mai importato. */
fun discardOcrCandidate(candidates: List<OcrCandidate>, position: Int): OcrActionResult {
    if (position !in candidates.indices) return OcrActionResult(candidates, "Esercizio non trovato: nessuno scarto")
    return OcrActionResult(candidates.mapIndexed { i, it -> if (i == position) it.copy(status = OcrReviewStatus.SCARTATA) else it }, null)
}

/** Solo confermate/corrette valide, in ordine: e' l'unico elenco importabile. */
fun importableExercises(candidates: List<OcrCandidate>): List<OcrImportedExercise> =
    candidates.filter {
        (it.status == OcrReviewStatus.CONFERMATA || it.status == OcrReviewStatus.CORRETTA) &&
            validateOcrCandidate(it) == null && it.sets != null && (it.reps != null || it.durationSeconds != null || it.amrap)
    }.map { OcrImportedExercise(it.name.trim(), it.sets!!, it.reps, it.weightKg, it.dayLabel, it.restSeconds, it.repsMax, it.durationSeconds, it.rpe, it.amrap, it.toFailure, it.rir, it.tempo, it.bodyweight, it.superset, it.dropSet, it.restPause, it.pyramid) }

data class OcrReviewState(
    val candidates: List<OcrCandidate>,
    val unrecognizedLines: List<String>,
    val proposedCount: Int,
    val importableCount: Int,
    val discardedCount: Int,
    val statusText: String,
    val note: String,
)

/** Stato revisione onesto: conteggi per esito e importabili solo dopo revisione. */
fun buildOcrReviewState(candidates: List<OcrCandidate>, unrecognizedLines: List<String>): OcrReviewState {
    val proposed = candidates.count { it.status == OcrReviewStatus.PROPOSTA }
    val discarded = candidates.count { it.status == OcrReviewStatus.SCARTATA }
    val importable = importableExercises(candidates).size
    return OcrReviewState(
        candidates = candidates,
        unrecognizedLines = unrecognizedLines,
        proposedCount = proposed,
        importableCount = importable,
        discardedCount = discarded,
        statusText = when {
            candidates.isEmpty() && unrecognizedLines.isEmpty() ->
                "Nessuna scheda letta: nessun esercizio proposto, nulla di inventato"
            candidates.isEmpty() ->
                "Nessun esercizio riconosciuto nelle ${unrecognizedLines.size} righe lette: righe conservate come testo, nulla di inventato"
            else ->
                "${candidates.size} esercizi proposti: $importable pronti dopo revisione, $proposed ancora da revisionare, " +
                    "$discarded scartati; ${unrecognizedLines.size} righe non riconosciute"
        },
        note = "L'OCR propone, l'utente dispone: senza conferma o correzione in revisione nessun esercizio " +
            "viene importato nella scheda; i campi non letti restano vuoti, mai stimati.",
    )
}

// --- Stato schermata e persistenza (passo 92) ---

/** Peso per la schermata: virgola italiana, senza zeri inutili («60», «120,5»). */
fun formatOcrWeight(value: Double): String {
    val raw = if (value == value.toLong().toDouble()) value.toLong().toString()
        else value.toString().trimEnd('0').trimEnd('.')
    return raw.replace('.', ',')
}

data class OcrUiState(
    val review: OcrReviewState,
    val savedMessage: String? = null,
) {
    val candidates: List<OcrCandidate> get() = review.candidates
    val unrecognizedLines: List<String> get() = review.unrecognizedLines
    /** Esercizi pronti dopo revisione: gli unici importabili, mai senza conferma/correzione. */
    val importable: List<OcrImportedExercise> get() = importableExercises(review.candidates)
}

/** Stato schermata onesto: revisione dai soli candidati/righe dati, vuoti dichiarati. */
fun buildOcrUiState(candidates: List<OcrCandidate>, unrecognizedLines: List<String>): OcrUiState =
    OcrUiState(review = buildOcrReviewState(candidates, unrecognizedLines))

/** Archivio grezzo dei candidati OCR (in app: SharedPreferences; host: in memoria). */
interface OcrStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Archivio grezzo delle righe non riconosciute, una per riga (in app: SharedPreferences; host: in memoria). */
interface OcrLinesStore {
    fun readLinesRaw(): String?
    fun writeLinesRaw(raw: String)
}

/** Righe non riconosciute -> testo grezzo (una per riga, testo originale conservato). */
fun serializeOcrUnrecognized(lines: List<String>): String =
    lines.joinToString("\n") { it.replace("\n", " ").trim() }

/** Parse tollerante delle righe non riconosciute: righe vuote saltate, mai righe inventate. */
fun parseOcrUnrecognized(raw: String?): List<String> =
    raw?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

/** Salvataggio revisione: persiste candidati e righe non riconosciute, ritorna lo stato col messaggio. */
fun persistOcrReview(
    store: OcrStore,
    linesStore: OcrLinesStore,
    candidates: List<OcrCandidate>,
    unrecognizedLines: List<String>,
    message: String = "Revisione OCR salvata su questo dispositivo",
): OcrUiState {
    store.writeRaw(serializeOcrCandidates(candidates))
    linesStore.writeLinesRaw(serializeOcrUnrecognized(unrecognizedLines))
    return buildOcrUiState(candidates, unrecognizedLines).copy(savedMessage = message)
}

// --- Persistenza locale (serializzazione tollerante) ---

/**
 * Serializzazione deterministica dei candidati, uno per riga:
 * nome|serie|ripetizioni|pesoKg|stato|rigaOriginale (vuoto = non
 * letto dall'OCR).
 */
fun serializeOcrCandidates(candidates: List<OcrCandidate>): String =
    candidates.joinToString("\n") { c ->
        listOf(
            c.name.replace("|", " ").replace("\n", " ").trim(),
            c.sets?.toString() ?: "",
            c.reps?.toString() ?: "",
            c.weightKg?.toString() ?: "",
            c.status.name,
            c.rawLine.replace("|", " ").replace("\n", " ").trim(),
            c.dayLabel?.replace("|", " ")?.replace("\n", " ")?.trim() ?: "",
            c.restSeconds?.toString() ?: "",
            c.repsMax?.toString() ?: "",
            c.durationSeconds?.toString() ?: "",
            c.rpe?.toString() ?: "",
            if (c.amrap) "1" else "",
            if (c.toFailure) "1" else "",
            c.rir?.toString() ?: "",
            c.tempo ?: "",
            if (c.bodyweight) "1" else "",
            if (c.superset) "1" else "",
            if (c.dropSet) "1" else "",
            if (c.restPause) "1" else "",
            if (c.pyramid) "1" else "",
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, stato ignoto, numeri non validi o
 * candidati che non superano validateOcrCandidate saltati; mai voci
 * inventate.
 */
fun parseOcrCandidates(raw: String?): List<OcrCandidate> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<OcrCandidate>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size !in 6..20) return@forEach
        fun optInt(i: Int): Int? = if (p[i].trim().isEmpty()) null else p[i].trim().toIntOrNull()
        fun optDouble(i: Int): Double? = if (p[i].trim().isEmpty()) null else p[i].trim().toDoubleOrNull()
        if (p[1].trim().isNotEmpty() && optInt(1) == null) return@forEach
        if (p[2].trim().isNotEmpty() && optInt(2) == null) return@forEach
        if (p.size >= 8 && p[7].trim().isNotEmpty() && optInt(7) == null) return@forEach
        if (p.size >= 9 && p[8].trim().isNotEmpty() && optInt(8) == null) return@forEach
        if (p.size >= 10 && p[9].trim().isNotEmpty() && optInt(9) == null) return@forEach
        if (p.size >= 11 && p[10].trim().isNotEmpty() && optDouble(10) == null) return@forEach
        if (p.size >= 12 && p[11].trim().isNotEmpty() && p[11].trim() != "1") return@forEach
        if (p.size == 13 && p[12].trim().isNotEmpty() && p[12].trim() != "1") return@forEach
        if (p.size == 14 && p[13].trim().isNotEmpty() && optInt(13) == null) return@forEach
        if (p.size >= 16 && p[15].trim().isNotEmpty() && p[15].trim() != "1") return@forEach
        if (p.size >= 17 && p[16].trim().isNotEmpty() && p[16].trim() != "1") return@forEach
        if (p.size >= 18 && p[17].trim().isNotEmpty() && p[17].trim() != "1") return@forEach
        if (p.size >= 19 && p[18].trim().isNotEmpty() && p[18].trim() != "1") return@forEach
        if (p.size >= 20 && p[19].trim().isNotEmpty() && p[19].trim() != "1") return@forEach
        val weight = if (p[3].trim().isEmpty()) null else p[3].trim().toDoubleOrNull()
        if (p[3].trim().isNotEmpty() && weight == null) return@forEach
        val status = runCatching { OcrReviewStatus.valueOf(p[4].trim()) }.getOrNull() ?: return@forEach
        val candidate = OcrCandidate(p[0].trim(), optInt(1), optInt(2), weight, status, p[5].trim(),
            if (p.size >= 7) p[6].trim().takeIf { it.isNotEmpty() } else null,
            if (p.size >= 8) optInt(7) else null,
            if (p.size >= 9) optInt(8) else null,
            if (p.size >= 10) optInt(9) else null,
            if (p.size >= 11) optDouble(10) else null,
            if (p.size >= 12) p[11].trim() == "1" else false,
            if (p.size >= 13) p[12].trim() == "1" else false,
            if (p.size >= 14) optInt(13) else null,
            if (p.size >= 15) p[14].trim().takeIf { it.isNotEmpty() } else null,
            if (p.size >= 16) p[15].trim() == "1" else false,
            if (p.size >= 17) p[16].trim() == "1" else false,
            if (p.size >= 18) p[17].trim() == "1" else false,
            if (p.size >= 19) p[18].trim() == "1" else false,
            if (p.size >= 20) p[19].trim() == "1" else false)
        if (validateOcrCandidate(candidate) != null) return@forEach
        out += candidate
    }
    return out
}
