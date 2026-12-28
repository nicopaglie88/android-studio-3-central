package it.evoluzione.evo4.ui.ocrlabel

/**
 * Logica pura dell'OCR ETICHETTE PASTI/MISURE (checklist P1-14: OCR
 * screenshot ed etichette di pasti/misure).
 *
 * Regole oneste e deterministiche:
 * - questa logica NON esegue OCR e non usa rete/Android API: riceve
 *   dal chiamante le righe di testo gia' riconosciute on-device da
 *   uno screenshot o da una foto di etichetta e le interpreta;
 * - estrae solo cio' che e' scritto, per 100 g salvo diversa
 *   indicazione scritta: energia in kcal, proteine, carboidrati,
 *   zuccheri, grassi, grassi saturi, fibre, sale e peso porzione;
 *   nutrienti assenti = null dichiarati, mai stimati o ricavati da
 *   database; energia scritta solo in kJ NON viene convertita:
 *   kcal resta null dichiarato;
 * - valori fuori intervallo (kcal 0-900/100 g, nutrienti 0-100 g,
 *   sale 0-100 g, porzione 1-2000 g) rendono la riga non riconosciuta,
 *   con il testo originale conservato; zuccheri oltre i carboidrati
 *   scritti o saturi oltre i grassi scritti = etichetta incoerente,
 *   dichiarata e non importabile finche' non corretta;
 * - il nome alimento e' la prima riga non-nutriente con lettere:
 *   se nessuna riga lo dichiara, nome = null dichiarato;
 * - REVISIONE OBBLIGATORIA: il candidato nasce PROPOSTA e non e'
 *   importabile; la conferma e' rifiutata con motivo dichiarato se
 *   manca il nome (va prima corretto) o l'etichetta e' incoerente;
 *   la correzione dichiara i valori e li valida; SCARTATA non e'
 *   mai importata;
 * - persistenza tollerante: righe corrotte o fuori range saltate,
 *   mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class LabelReviewStatus { PROPOSTA, CONFERMATA, CORRETTA, SCARTATA }

fun labelStatusLabel(status: LabelReviewStatus): String = when (status) {
    LabelReviewStatus.PROPOSTA -> "Da revisionare"
    LabelReviewStatus.CONFERMATA -> "Confermata"
    LabelReviewStatus.CORRETTA -> "Corretta in revisione"
    LabelReviewStatus.SCARTATA -> "Scartata in revisione"
}

/** Valori nutrizionali per 100 g cosi' come scritti in etichetta (null = non scritto). */
data class LabelNutrients(
    val kcalPer100: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val sugarsG: Double?,
    val fatG: Double?,
    val saturatedFatG: Double?,
    val fiberG: Double?,
    val saltG: Double?,
    val portionGrams: Double?,
    /** Colesterolo scritto in etichetta in mg per 100 g (passo 372); null = non scritto, mai stimato. */
    val cholesterolMg: Double? = null,
    /** Potassio scritto in etichetta in mg per 100 g (passo 373); null = non scritto, mai stimato. */
    val potassiumMg: Double? = null,
    /** Calcio scritto in etichetta in mg per 100 g (passo 374); null = non scritto, mai stimato. */
    val calciumMg: Double? = null,
    /** Ferro scritto in etichetta in mg per 100 g (passo 375); null = non scritto, mai stimato. */
    val ironMg: Double? = null,
    /** Magnesio scritto in etichetta in mg per 100 g (passo 376); null = non scritto, mai stimato. */
    val magnesiumMg: Double? = null,
    /** Zinco scritto in etichetta in mg per 100 g (passo 376); null = non scritto, mai stimato. */
    val zincMg: Double? = null,
) {
    val presentCount: Int get() = listOf(
        kcalPer100, proteinG, carbsG, sugarsG, fatG, saturatedFatG, fiberG, saltG, cholesterolMg, potassiumMg, calciumMg, ironMg, magnesiumMg, zincMg,
    ).count { it != null }
}

/** Un alimento candidato estratto da un'etichetta OCR, in attesa di revisione. */
data class LabelCandidate(
    val name: String?,
    val nutrients: LabelNutrients,
    val status: LabelReviewStatus = LabelReviewStatus.PROPOSTA,
    val rawLines: List<String>,
)

/** Rifiuto dichiarato se un valore e' fuori intervallo, altrimenti null. */
fun validateLabelNutrients(n: LabelNutrients): String? {
    fun bad(v: Double?, max: Double) = v != null && (v.isNaN() || v.isInfinite() || v < 0.0 || v > max)
    if (bad(n.kcalPer100, 900.0)) return "Energia fuori intervallo (0-900 kcal per 100 g)"
    if (bad(n.proteinG, 100.0)) return "Proteine fuori intervallo (0-100 g)"
    if (bad(n.carbsG, 100.0)) return "Carboidrati fuori intervallo (0-100 g)"
    if (bad(n.sugarsG, 100.0)) return "Zuccheri fuori intervallo (0-100 g)"
    if (bad(n.fatG, 100.0)) return "Grassi fuori intervallo (0-100 g)"
    if (bad(n.saturatedFatG, 100.0)) return "Grassi saturi fuori intervallo (0-100 g)"
    if (bad(n.fiberG, 100.0)) return "Fibre fuori intervallo (0-100 g)"
    if (bad(n.saltG, 100.0)) return "Sale fuori intervallo (0-100 g)"
    if (n.portionGrams != null && (n.portionGrams.isNaN() || n.portionGrams.isInfinite() ||
            n.portionGrams < 1.0 || n.portionGrams > 2000.0)
    ) return "Porzione fuori intervallo (1-2000 g)"
    if (bad(n.cholesterolMg, 2000.0)) return "Colesterolo fuori intervallo (0-2000 mg)"
    if (bad(n.potassiumMg, 10000.0)) return "Potassio fuori intervallo (0-10000 mg)"
    if (bad(n.calciumMg, 5000.0)) return "Calcio fuori intervallo (0-5000 mg)"
    if (bad(n.ironMg, 200.0)) return "Ferro fuori intervallo (0-200 mg)"
    if (bad(n.magnesiumMg, 2000.0)) return "Magnesio fuori intervallo (0-2000 mg)"
    if (bad(n.zincMg, 100.0)) return "Zinco fuori intervallo (0-100 mg)"
    return null
}

/** Conversione sodio -> sale equivalente (passo 368): fattore UE x 2,5, arrotondata a 0,001 g e dichiarata. */
fun labelSodiumToSalt(sodiumG: Double): Double = kotlin.math.round(sodiumG * 2.5 * 1000.0) / 1000.0

/** Conversione valore per porzione -> per 100 g (passo 370): valore x 100 / grammi porzione, arrotondata a 0,1 e dichiarata. */
fun labelPerPortionToPer100(value: Double, portionGrams: Double): Double =
    kotlin.math.round(value * 100.0 / portionGrams * 10.0) / 10.0

/**
 * Lotto 814 (E73, fuga T6-17 — collaudo chat 6 su 1031, 2026-12-28):
 * coerenza ENERGETICA della lettura OCR. Sul campo ML Kit ha spezzato
 * «11,0» in «1» + «1,0 g» e il parser ha preso il primo token: P 1,0
 * salvato in silenzio (pasto con P 3 g su 250 g invece di ~27,5 g).
 * Controllo oggettivo, mai una riparazione a sensazione: coi fattori
 * Atwater (P 4, C 4, G 9, fibre 2 kcal/g) i macro letti devono
 * riprodurre l'energia dichiarata entro la tolleranza degli
 * arrotondamenti di etichetta (max 10 kcal, 25%). Fuori tolleranza =
 * lettura incerta dichiarata, mai valori proposti in silenzio.
 * Giudizio solo con kcal E proteine E carboidrati E grassi presenti:
 * dati parziali = nessun giudizio inventato.
 */
fun labelEnergyIncoherence(n: LabelNutrients): String? {
    val kcal = n.kcalPer100 ?: return null
    val p = n.proteinG ?: return null
    val c = n.carbsG ?: return null
    val f = n.fatG ?: return null
    val computed = 4.0 * p + 4.0 * c + 9.0 * f + 2.0 * (n.fiberG ?: 0.0)
    val tolerance = maxOf(10.0, 0.25 * kcal)
    if (kotlin.math.abs(computed - kcal) <= tolerance) return null
    return "Energia dichiarata (${formatLabelNumber(kcal)} kcal) incoerente coi macro letti " +
        "(proteine/carboidrati/grassi danno ~${formatLabelNumber(computed)} kcal): lettura OCR incerta, correggi in revisione"
}

/**
 * Lotto 814 (E74, fuga T6-19 — collaudo chat 6 su 1031, 2026-12-28):
 * una riga puo' essere il NOME di un alimento solo se e' plausibile:
 * almeno 2 lettere, lettere almeno quante le cifre, nessun orario
 * HH:MM dentro. Sul campo la riga «22:21 O°» (orario foto + simbolo)
 * e' diventata il nome della voce in Diario e Storici.
 */
fun isPlausibleNameLine(line: String): Boolean {
    val t = line.trim()
    if (t.length < 2) return false
    if (Regex("""\d{1,2}:\d{2}""").containsMatchIn(t)) return false
    val letters = t.count { it.isLetter() }
    val digits = t.count { it.isDigit() }
    return letters >= 2 && letters >= digits
}

/** Incoerenza dichiarata tra valori scritti correlati, altrimenti null. */
fun labelIncoherence(n: LabelNutrients): String? {
    if (n.sugarsG != null && n.carbsG != null && n.sugarsG > n.carbsG) {
        return "Zuccheri scritti (${n.sugarsG} g) oltre i carboidrati scritti (${n.carbsG} g): etichetta incoerente, correggi in revisione"
    }
    if (n.saturatedFatG != null && n.fatG != null && n.saturatedFatG > n.fatG) {
        return "Grassi saturi scritti (${n.saturatedFatG} g) oltre i grassi scritti (${n.fatG} g): etichetta incoerente, correggi in revisione"
    }
    labelEnergyIncoherence(n)?.let { return it }
    return null
}

data class LabelParseResult(
    val candidate: LabelCandidate?,
    val unrecognizedLines: List<String>,
    val note: String,
)

private val NUMBER_REGEX = Regex("""(\d+(?:[.,]\d+)?)""")

private data class NutrientRule(val key: String, val keywords: List<String>)

private val NUTRIENT_RULES = listOf(
    NutrientRule("saturated", listOf("saturi", "saturated", "gesättigte fettsäuren", "gesättigte", "davon gesättigte")),
    NutrientRule("sugars", listOf("zuccheri", "sugars", "of which sugars", "davon zucker", "zucker")),
    NutrientRule("kcal", listOf("energia", "energy", "kcal", "calorie", "brennwert", "energie")),
    NutrientRule("protein", listOf("proteine", "protein", "proteins", "eiweiß", "eiweiss")),
    NutrientRule("carbs", listOf("carboidrati", "carbohydrate", "carbohydrates", "kohlenhydrate")),
    NutrientRule("fat", listOf("grassi", "fat", "total fat", "fett")),
    NutrientRule("fiber", listOf("fibre", "fiber", "fibre alimentari", "ballaststoffe")),
    NutrientRule("sodium", listOf("sodio", "sodium", "natrium")),
    NutrientRule("salt", listOf("sale", "salt", "salz")),
    NutrientRule("portion", listOf("porzione", "portion", "per porzione")),
    NutrientRule("cholesterol", listOf("colesterolo", "cholesterol", "cholesterin")),
    NutrientRule("potassium", listOf("potassio", "potassium", "kalium")),
    NutrientRule("calcium", listOf("calcio", "calcium", "kalzium")),
    NutrientRule("iron", listOf("ferro", "iron", "eisen")),
    NutrientRule("magnesium", listOf("magnesio", "magnesium")),
    NutrientRule("zinc", listOf("zinco", "zinc", "zink")),
)

/**
 * Lotto 612 (E4, collaudo reale 2026-12-26): PRE-RIPARAZIONE delle
 * righe OCR frammentate. Su un vasetto curvo ML Kit spezza nome e
 * valore su righe separate («Fett» / «0,4 g») e spezza l'energia
 * («286 kJ /» / «68 kcal»): il parser storico, che esige nome+numero
 * sulla stessa riga, salvava solo le kcal e la tabella cadeva.
 * Riparazioni deterministiche, mai valori inventati:
 * - una riga di SOLO valore (numero + unita', es. «0,4 g» o
 *   «286 kJ / 68 kcal») si riattacca alla riga precedente se quella
 *   e' una riga nutriente SENZA numero;
 * - una riga che finisce con «/» si ricompone con la successiva;
 * - una riga nutriente senza numero seguita da una riga che INIZIA
 *   con un numero viene unita a quella (nome e valore separati ma
 *   valore con altro testo, es. «Eiweiß» / «12,4 g pro 100 g»).
 */
/**
 * Lotto 617 (E4-bis): riparazione del LAYOUT A COLONNE di ML Kit.
 * Su un vasetto curvo l'OCR puo' restituire prima TUTTI i nomi dei
 * nutrienti (un blocco senza numeri) e poi TUTTI i valori (un blocco
 * di soli numeri+unita'): il parse per righe non accoppia nulla e la
 * tabella cadeva in «non letta» pur essendo completa. Se un blocco
 * di >=3 righe-nome nutriente e' seguito da un blocco di soli
 * valori CON LO STESSO CONTEGGIO, le righe si riaccoppiano per
 * posizione («Fett» + «0,4 g» -> «Fett 0,4 g»). Conteggio diverso o
 * blocchi troppo corti: nessuna riparazione inventata, le righe
 * restano com'erano e l'esito onesto resta LABEL_UNREADABLE.
 */
fun pairColumnBlocks(lines: List<String>): List<String> {
    fun isNameOnly(line: String): Boolean =
        !line.any { it.isDigit() } &&
            NUTRIENT_RULES.any { r -> r.keywords.any { line.lowercase().contains(it) } }
    fun isValueOnly(line: String): Boolean {
        if (!line.any { it.isDigit() }) return false
        // Una riga-valore INIZIA con un numero («286 kJ / 68 kcal»,
        // «0,4 g»): la parola «kcal» qui e' un'unita', non un nome.
        if (!line.first().isDigit()) return false
        val rest = line.lowercase()
            .replace(Regex("""\d+(?:[.,]\d+)?"""), " ")
            .replace(Regex("""\b(kj|kcal|mg|g|kg|ml|%)\b"""), " ")
            .replace(Regex("""[/·.,\s-]"""), "")
        return rest.isEmpty()
    }
    val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
    var i = 0
    while (i < clean.size) {
        if (!isNameOnly(clean[i])) { i++; continue }
        var j = i
        while (j < clean.size && isNameOnly(clean[j])) j++
        val nameCount = j - i
        var k = j
        while (k < clean.size && isValueOnly(clean[k])) k++
        val valueCount = k - j
        if (nameCount >= 3 && valueCount == nameCount) {
            val out = mutableListOf<String>()
            out += clean.subList(0, i)
            for (n in 0 until nameCount) out += "${clean[i + n]} ${clean[j + n]}"
            out += clean.subList(k, clean.size)
            return out
        }
        i = j
    }
    return clean
}

fun repairLabelLines(lines: List<String>): List<String> {
    @Suppress("NAME_SHADOWING")
    val lines = pairColumnBlocks(lines)
    fun isValueOnly(line: String): Boolean {
        val rest = line.lowercase()
            .replace(Regex("""\d+(?:[.,]\d+)?"""), " ")
            .replace(Regex("""\b(kj|kcal|mg|g|kg|ml|%)\b"""), " ")
            .replace(Regex("""[/·.,\s-]"""), "")
        return rest.isEmpty() && line.any { it.isDigit() }
    }
    fun nutrientRuleOf(line: String) =
        NUTRIENT_RULES.firstOrNull { r -> r.keywords.any { line.lowercase().contains(it) } }
    fun hasNumber(line: String) = line.any { it.isDigit() }
    val out = mutableListOf<String>()
    for (raw in lines) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        val prev = out.lastOrNull()
        when {
            prev != null && prev.trimEnd().endsWith("/") -> {
                out[out.lastIndex] = (prev.trimEnd().trimEnd('/') + " / " + line).replace(Regex("""\s+"""), " ").trim()
            }
            prev != null && isValueOnly(line) && nutrientRuleOf(prev) != null && !hasNumber(prev) -> {
                out[out.lastIndex] = "$prev $line"
            }
            prev != null && nutrientRuleOf(prev) != null && !hasNumber(prev) &&
                hasNumber(line) && line.first().isDigit() -> {
                out[out.lastIndex] = "$prev $line"
            }
            else -> out += line
        }
    }
    return out
}

/**
 * Interpreta le righe OCR di UNA etichetta in un candidato da
 * revisionare. Riga vuota = ignorata; riga con nutriente fuori
 * intervallo = non riconosciuta, testo conservato; nessun nutriente
 * letto = nessun candidato, mai un alimento inventato.
 */
fun parseLabelLines(inputLines: List<String>): LabelParseResult {
    val lines = repairLabelLines(inputLines)
    val unrecognized = mutableListOf<String>()
    var name: String? = null
    val values = mutableMapOf<String, Double>()
    // Passo 370: valori dichiarati «per porzione» tenuti a parte (chiave -> valore e riga):
    // diventano per-100g solo se la porzione in grammi e' scritta in etichetta.
    val portionValues = mutableMapOf<String, Pair<Double, String>>()
    var outOfRangeLine = false
    lines.forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@forEach
        val lower = line.lowercase()
        val rule = NUTRIENT_RULES.firstOrNull { r -> r.keywords.any { lower.contains(it) } }
        if (rule == null) {
            // Lotto 814: l'intestazione della tabella non e' un nome
            // (filtro prima solo in ChatLabelLogic.classifyPhotoBlocks:
            // fratello metodo K, qui vale per ogni percorso OCR).
            val isTableHeader = lower.contains("valori nutrizionali") || lower.contains("nutrition") ||
                lower.contains("dichiarazione")
            if (name == null && !isTableHeader && isPlausibleNameLine(line)) {
                name = line.replace(Regex("""\s+"""), " ").trim(' ', '-', ':', ';')
            } else {
                unrecognized += line
            }
            return@forEach
        }
        // Energia solo in kJ: nessuna conversione inventata, riga non riconosciuta come kcal.
        if (rule.key == "kcal" && !lower.contains("kcal") && lower.contains("kj")) {
            unrecognized += line
            return@forEach
        }
        // Con «850 kJ / 203 kcal» scritti insieme vale il numero accanto a kcal, non il primo.
        val number = if (rule.key == "kcal" && lower.contains("kcal")) {
            Regex("""(\d+(?:[.,]\d+)?)\s*kcal""").find(lower)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        } else {
            NUMBER_REGEX.find(line)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        }
        if (number == null) {
            unrecognized += line
            return@forEach
        }
        // Sale scritto in mg: dichiarato in g solo se l'unita' scritta e' mg (conversione di unita', non stima).
        // Sodio (passo 368): convertito in sale equivalente col fattore UE sodio x 2,5 (conversione
        // dichiarata, non stima); se l'etichetta scrive anche il sale, vale il sale scritto.
        // Colesterolo (passo 372): conservato in mg come scritto; se l'unita' scritta e' g,
        // conversione di unita' dichiarata (g x 1000); senza unita' scritta la riga resta
        // non riconosciuta, mai un'unita' inventata.
        if ((rule.key == "cholesterol" || rule.key == "potassium" || rule.key == "calcium" || rule.key == "iron" || rule.key == "magnesium" || rule.key == "zinc") && !lower.contains("mg") && !lower.contains(" g")) {
            unrecognized += line
            return@forEach
        }
        val v = when {
            (rule.key == "cholesterol" || rule.key == "potassium" || rule.key == "calcium" || rule.key == "iron" || rule.key == "magnesium" || rule.key == "zinc") && lower.contains(" g") && !lower.contains("mg") -> number * 1000.0
            rule.key == "sodium" -> {
                val grams = if (lower.contains("mg") && !lower.contains(" g")) number / 1000.0 else number
                labelSodiumToSalt(grams)
            }
            rule.key == "salt" && lower.contains("mg") && !lower.contains(" g") -> number / 1000.0
            else -> number
        }
        if (rule.key != "portion" && lower.contains("per porzione")) {
            portionValues.putIfAbsent(rule.key, v to line)
        } else {
            values.putIfAbsent(rule.key, v)
        }
    }
    // Passo 370: conversione dei valori per porzione, solo con porzione scritta;
    // un valore scritto per-100g vince sempre; senza porzione le righe per porzione
    // restano non riconosciute, mai convertite a fantasia.
    val portionGrams = values["portion"]
    if (portionValues.isNotEmpty()) {
        if (portionGrams != null && portionGrams > 0.0) {
            for ((key, valueAndLine) in portionValues) {
                values.putIfAbsent(key, labelPerPortionToPer100(valueAndLine.first, portionGrams))
            }
        } else {
            portionValues.values.forEach { unrecognized += it.second }
        }
    }
    val nutrients = LabelNutrients(
        kcalPer100 = values["kcal"],
        proteinG = values["protein"],
        carbsG = values["carbs"],
        sugarsG = values["sugars"],
        fatG = values["fat"],
        saturatedFatG = values["saturated"],
        fiberG = values["fiber"],
        saltG = values["salt"] ?: values["sodium"],
        portionGrams = values["portion"],
        cholesterolMg = values["cholesterol"],
        potassiumMg = values["potassium"],
        calciumMg = values["calcium"],
        ironMg = values["iron"],
        magnesiumMg = values["magnesium"],
        zincMg = values["zinc"],
    )
    val invalid = validateLabelNutrients(nutrients)
    if (nutrients.presentCount == 0) {
        return LabelParseResult(
            candidate = null,
            unrecognizedLines = unrecognized,
            note = "Nessun valore nutrizionale letto nelle ${lines.count { it.isNotBlank() }} righe: nessun alimento proposto, nulla di inventato",
        )
    }
    if (invalid != null) outOfRangeLine = true
    val keptLines = lines.map { it.trim() }.filter { it.isNotEmpty() }
    return LabelParseResult(
        candidate = LabelCandidate(name, nutrients, LabelReviewStatus.PROPOSTA, keptLines),
        unrecognizedLines = unrecognized,
        note = buildString {
            append("${nutrients.presentCount} valori nutrizionali proposti da revisionare")
            if (name == null) append(", nome alimento non letto (va dichiarato in revisione)")
            if (invalid != null) append(", $invalid")
            labelIncoherence(nutrients)?.let { append(", $it") }
            append(": nulla viene importato nel diario senza revisione dell'utente")
            if (outOfRangeLine) append("; valori fuori intervallo presenti e dichiarati")
        },
    )
}

/** Alimento pronto per il diario dopo revisione (nome e valori validi e coerenti). */
data class LabelImportedFood(
    val name: String,
    val nutrients: LabelNutrients,
)

data class LabelActionResult(val candidate: LabelCandidate?, val reason: String?)

/** Conferma il candidato: rifiutata se assente, gia' deciso, senza nome, invalido o incoerente. */
fun confirmLabelCandidate(candidate: LabelCandidate?): LabelActionResult {
    if (candidate == null) return LabelActionResult(null, "Nessuna etichetta letta: nessuna conferma")
    if (candidate.status != LabelReviewStatus.PROPOSTA) return LabelActionResult(candidate, "Etichetta gia' decisa in revisione: nessuna modifica")
    validateLabelNutrients(candidate.nutrients)?.let { return LabelActionResult(candidate, it) }
    labelIncoherence(candidate.nutrients)?.let { return LabelActionResult(candidate, it) }
    if (candidate.name.isNullOrBlank()) {
        return LabelActionResult(candidate, "Nome alimento non letto dall'OCR: correggi prima di confermare, nessun nome inventato")
    }
    return LabelActionResult(candidate.copy(status = LabelReviewStatus.CONFERMATA), null)
}

/** Corregge il candidato con nome e valori dichiarati dall'utente: validazione dichiarata, stato CORRETTA. */
fun correctLabelCandidate(candidate: LabelCandidate?, name: String, nutrients: LabelNutrients): LabelActionResult {
    if (candidate == null) return LabelActionResult(null, "Nessuna etichetta letta: nessuna correzione")
    if (candidate.status == LabelReviewStatus.SCARTATA) return LabelActionResult(candidate, "Etichetta scartata: nessuna correzione")
    val trimmed = name.trim()
    if (trimmed.isEmpty() || trimmed.length > 80) return LabelActionResult(candidate, "Nome alimento mancante o troppo lungo")
    validateLabelNutrients(nutrients)?.let { return LabelActionResult(candidate, it) }
    labelIncoherence(nutrients)?.let { return LabelActionResult(candidate, it) }
    if (nutrients.presentCount == 0) return LabelActionResult(candidate, "Almeno un valore nutrizionale va dichiarato nella correzione: nessun valore inventato")
    return LabelActionResult(candidate.copy(name = trimmed, nutrients = nutrients, status = LabelReviewStatus.CORRETTA), null)
}

/** Scarta il candidato in revisione: resta dichiarato, mai importato. */
fun discardLabelCandidate(candidate: LabelCandidate?): LabelActionResult {
    if (candidate == null) return LabelActionResult(null, "Nessuna etichetta letta: nessuno scarto")
    return LabelActionResult(candidate.copy(status = LabelReviewStatus.SCARTATA), null)
}

/** Solo confermata/corretta valida e coerente con nome: e' l'unico alimento importabile. */
fun importableLabelFood(candidate: LabelCandidate?): LabelImportedFood? {
    if (candidate == null) return null
    if (candidate.status != LabelReviewStatus.CONFERMATA && candidate.status != LabelReviewStatus.CORRETTA) return null
    if (candidate.name.isNullOrBlank()) return null
    if (validateLabelNutrients(candidate.nutrients) != null) return null
    if (labelIncoherence(candidate.nutrients) != null) return null
    return LabelImportedFood(candidate.name.trim(), candidate.nutrients)
}

data class LabelReviewState(
    val candidate: LabelCandidate?,
    val unrecognizedLines: List<String>,
    val importable: Boolean,
    val statusText: String,
    val note: String,
)

/** Stato revisione onesto: vuoto dichiarato, importabile solo dopo revisione. */
fun buildLabelReviewState(candidate: LabelCandidate?, unrecognizedLines: List<String>): LabelReviewState {
    val food = importableLabelFood(candidate)
    return LabelReviewState(
        candidate = candidate,
        unrecognizedLines = unrecognizedLines,
        importable = food != null,
        statusText = when {
            candidate == null && unrecognizedLines.isEmpty() ->
                "Nessuna etichetta letta: nessun alimento proposto, nulla di inventato"
            candidate == null ->
                "Nessun valore nutrizionale riconosciuto nelle ${unrecognizedLines.size} righe lette: righe conservate come testo, nulla di inventato"
            food != null ->
                "«${food.name}» pronto per il diario dopo revisione: ${candidate.nutrients.presentCount} valori scritti in etichetta"
            candidate.status == LabelReviewStatus.SCARTATA ->
                "Etichetta scartata in revisione: mai importata; ${unrecognizedLines.size} righe non riconosciute conservate"
            else ->
                "Etichetta da revisionare: ${candidate.nutrients.presentCount} valori letti, nome " +
                    (if (candidate.name.isNullOrBlank()) "non letto" else "«${candidate.name}»") +
                    "; ${unrecognizedLines.size} righe non riconosciute"
        },
        note = "L'OCR propone, l'utente dispone: senza conferma o correzione in revisione nessun alimento " +
            "entra nel diario; i nutrienti non scritti restano vuoti, mai stimati ne' presi da database.",
    )
}

// --- Stato schermata e persistenza (passo 96) ---

/** Numero per la schermata: virgola italiana, senza zeri inutili («22,5», «0,4», «203»). */
fun formatLabelNumber(value: Double): String {
    val raw = if (value == value.toLong().toDouble()) value.toLong().toString()
        else value.toString().trimEnd('0').trimEnd('.')
    return raw.replace('.', ',')
}

data class OcrLabelUiState(
    val review: LabelReviewState,
    val savedMessage: String? = null,
) {
    val candidate: LabelCandidate? get() = review.candidate
    val unrecognizedLines: List<String> get() = review.unrecognizedLines
    /** Alimento pronto per il diario dopo revisione: l'unico importabile, mai senza conferma/correzione. */
    val importable: LabelImportedFood? get() = importableLabelFood(review.candidate)
}

/** Stato schermata onesto: revisione dal solo candidato/righe dati, vuoti dichiarati. */
fun buildOcrLabelUiState(candidate: LabelCandidate?, unrecognizedLines: List<String>): OcrLabelUiState =
    OcrLabelUiState(review = buildLabelReviewState(candidate, unrecognizedLines))

/** Archivio grezzo del candidato etichetta (in app: SharedPreferences; host: in memoria). */
interface OcrLabelStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Archivio grezzo delle righe non riconosciute, una per riga (in app: SharedPreferences; host: in memoria). */
interface OcrLabelLinesStore {
    fun readLinesRaw(): String?
    fun writeLinesRaw(raw: String)
}

/** Righe non riconosciute -> testo grezzo (una per riga, testo originale conservato). */
fun serializeLabelUnrecognized(lines: List<String>): String =
    lines.joinToString("\n") { it.replace("\n", " ").trim() }

/** Parse tollerante delle righe non riconosciute: righe vuote saltate, mai righe inventate. */
fun parseLabelUnrecognized(raw: String?): List<String> =
    raw?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

/** Salvataggio revisione: persiste candidato e righe non riconosciute, ritorna lo stato col messaggio. */
fun persistLabelReview(
    store: OcrLabelStore,
    linesStore: OcrLabelLinesStore,
    candidate: LabelCandidate?,
    unrecognizedLines: List<String>,
    message: String = "Revisione etichetta salvata su questo dispositivo",
): OcrLabelUiState {
    store.writeRaw(serializeLabelCandidate(candidate))
    linesStore.writeLinesRaw(serializeLabelUnrecognized(unrecognizedLines))
    return buildOcrLabelUiState(candidate, unrecognizedLines).copy(savedMessage = message)
}

// --- Persistenza locale (serializzazione tollerante) ---

private fun num(v: Double?): String = v?.toString() ?: ""

/**
 * Serializzazione deterministica del candidato, una riga:
 * nome|kcal|proteine|carboidrati|zuccheri|grassi|saturi|fibre|sale|porzione|stato|colesteroloMg|potassioMg|calcioMg|ferroMg|magnesioMg|zincoMg
 * (vuoto = non scritto in etichetta; nome vuoto = non letto; i campi
 * colesterolo, potassio, calcio e ferro sono in coda dai passi
 * 372/373/374/375, magnesio e zinco dal passo 376; i formati legacy
 * a 11-15 campi restano leggibili).
 */
fun serializeLabelCandidate(candidate: LabelCandidate?): String {
    if (candidate == null) return ""
    val n = candidate.nutrients
    return listOf(
        (candidate.name ?: "").replace("|", " ").replace("\n", " ").trim(),
        num(n.kcalPer100), num(n.proteinG), num(n.carbsG), num(n.sugarsG), num(n.fatG),
        num(n.saturatedFatG), num(n.fiberG), num(n.saltG), num(n.portionGrams),
        candidate.status.name, num(n.cholesterolMg), num(n.potassiumMg), num(n.calciumMg), num(n.ironMg), num(n.magnesiumMg), num(n.zincMg),
    ).joinToString("|")
}

/**
 * Parse tollerante: formato corrotto, stato ignoto, numeri non validi
 * o valori fuori intervallo = nessun candidato; mai voci inventate.
 * Le righe originali non sono persistite: il candidato ricaricato ha
 * rawLines vuoto dichiarato.
 */
fun parseLabelCandidate(raw: String?): LabelCandidate? {
    if (raw.isNullOrBlank()) return null
    val p = raw.split("|")
    if (p.size !in 11..17) return null
    fun optDouble(i: Int): Double? = if (p[i].trim().isEmpty()) null else p[i].trim().toDoubleOrNull()
    for (i in 1..9) if (p[i].trim().isNotEmpty() && optDouble(i) == null) return null
    if (p.size >= 12 && p[11].trim().isNotEmpty() && optDouble(11) == null) return null
    if (p.size >= 13 && p[12].trim().isNotEmpty() && optDouble(12) == null) return null
    if (p.size >= 14 && p[13].trim().isNotEmpty() && optDouble(13) == null) return null
    if (p.size >= 15 && p[14].trim().isNotEmpty() && optDouble(14) == null) return null
    if (p.size >= 16 && p[15].trim().isNotEmpty() && optDouble(15) == null) return null
    if (p.size >= 17 && p[16].trim().isNotEmpty() && optDouble(16) == null) return null
    val status = runCatching { LabelReviewStatus.valueOf(p[10].trim()) }.getOrNull() ?: return null
    val nutrients = LabelNutrients(
        optDouble(1), optDouble(2), optDouble(3), optDouble(4), optDouble(5),
        optDouble(6), optDouble(7), optDouble(8), optDouble(9),
        if (p.size >= 12) optDouble(11) else null,
        if (p.size >= 13) optDouble(12) else null,
        if (p.size >= 14) optDouble(13) else null,
        if (p.size >= 15) optDouble(14) else null,
        if (p.size >= 16) optDouble(15) else null,
        if (p.size >= 17) optDouble(16) else null,
    )
    if (validateLabelNutrients(nutrients) != null) return null
    if (nutrients.presentCount == 0) return null
    val name = p[0].trim().ifEmpty { null }
    return LabelCandidate(name, nutrients, status, emptyList())
}
