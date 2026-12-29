package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.diario.addItem
import it.evoluzione.evo4.ui.diario.createMeal
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import it.evoluzione.evo4.ui.foodsearch.normalizeFoodText
import it.evoluzione.evo4.ui.foodsearch.searchFoods
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Logica pura della CHAT ALIMENTI nel Diario (obiettivo serale 2026-12-23,
 * punto 3). Nicola scrive (o detta, via tastiera) i cibi in testo libero;
 * l'app li cerca PRIMA nel database alimenti integrato:
 *  1. alimenti storici del backend (voci dei pasti gia' in locale, ridotte
 *     a valori PER 100 g dalle quantita' reali dichiarate);
 *  2. catalogo locale (barcode + alimenti nuovi salvati dalla chat).
 * Correzione passo 361 (collaudo reale 2026-12-23): il catalogo nasce dallo
 * STORICO COMPLETO scaricato dal backend dopo l'accesso (non dai soli pasti
 * locali recenti: restava 0 pur con 75 voci storiche presenti). Un cibo
 * assente e' dichiarato NON TROVATO: puo' essere cercato in rete su Open
 * Food Facts (riserva, solo su richiesta) e i valori proposti valgono SOLO
 * dopo la conferma esplicita di Nicola; in alternativa inserimento a mano
 * con valori per 100 g. Confermato (rete o mano), il cibo entra nel
 * database alimenti locale e la volta dopo si trova senza rete.
 *
 * Regole:
 * - catalogo per-100g: solo voci con quantita' in g/ml > 0 e almeno la kcal
 *   nota producono valori per 100 g (scalati); dedup per nome normalizzato,
 *   vince la voce con piu' macro note, a parita' la prima;
 * - parsing del testo: segmenti separati da virgola, " e ", "+" o a capo;
 *   quantita' all'inizio o alla fine del segmento («200 g riso», «riso 200g»,
 *   «riso 200»); kg convertiti in g; senza quantita' si propone 100 g
 *   dichiarato come proposta, mai come dato; piu' cibi separati dal solo
 *   spazio si segmentano sui blocchi quantita'+nome (correzione 362:
 *   «200g pollo 100g riso», «riso 200g pollo 150g»);
 * - proposta trovata: valori scalati quantita'/100 dai valori per 100 g del
 *   catalogo; proposta non trovata: valori null (N/D) finche' Nicola non
 *   inserisce i valori a mano — nessun valore inventato;
 * - pasto da chat: creato con le regole del Diario (createMeal) e source
 *   «chat» (fonte reale dei pasti storici da chat del backend); le voci
 *   entrano solo se complete (nome + quantita' + kcal note): una proposta
 *   senza valori NON entra nel pasto, resta dichiarata fuori;
 * - alimenti nuovi da salvare: solo proposte non trovate a cui Nicola ha
 *   dato valori per 100 g validi (kcal obbligatoria >= 0, macro >= 0).
 * Nessuna rete, nessun Android API in questo file.
 */

/** Parole che non sono mai un alimento (lotto 612, E4). */
/** Preposizioni/articoli che possono precedere un riferimento, mai un alimento da soli. */
/**
 * Lotto 618 (E4-ter, terza prova reale fallita sulla 891 il 2026-12-26
 * 11:35): una FRASE di soli riferimenti («di questo», «della foto 1»,
 * «di questa etichetta») non e' MAI un alimento. Il filtro del lotto
 * 612 copriva solo la parola singola: «200g di questo» produceva la
 * riga «di questo — NON trovato nel database» e partiva persino la
 * ricerca in rete per un cibo inesistente. True se ogni parola e'
 * un mai-nome, una preposizione/articolo o un numero (numero foto).
 */
private fun per100(value: Double?, quantity: Double): Double? =
    value?.let { it * 100.0 / quantity }

private fun macroScore(item: FoodItemRecord): Int =
    listOf(item.proteinG, item.carbohydrateG, item.fatG, item.fiberG).count { it != null }

/** Riduce una voce storica a valori per 100 g; null se non riducibile onestamente. */
fun toPer100(item: FoodItemRecord): FoodItemRecord? {
    val q = item.quantity ?: return null
    if (q <= 0.0 || q.isNaN()) return null
    val unit = item.quantityUnit?.trim()?.lowercase()
    if (unit != null && unit.isNotEmpty() && unit != "g" && unit != "ml" && unit != "grammi") return null
    if (item.caloriesKcal == null) return null
    return FoodItemRecord(
        foodName = item.foodName.trim(),
        quantity = 100.0, quantityUnit = "g",
        caloriesKcal = per100(item.caloriesKcal, q),
        proteinG = per100(item.proteinG, q),
        carbohydrateG = per100(item.carbohydrateG, q),
        fatG = per100(item.fatG, q),
        fiberG = per100(item.fiberG, q),
        brand = item.brand,
        origin = item.origin,
    )
}

/** Origini del catalogo proposte (lotto 802, E67). */
const val CATALOG_ORIGIN_DATABASE: String = "database"
const val CATALOG_ORIGIN_LOCAL: String = "locale"
const val CATALOG_ORIGIN_HISTORY: String = "storico"

private fun originRank(origin: String?): Int = when (origin) {
    CATALOG_ORIGIN_DATABASE -> 0
    CATALOG_ORIGIN_LOCAL -> 1
    CATALOG_ORIGIN_HISTORY -> 2
    else -> 3
}


/**
 * Catalogo per-100g integrato (lotto 802, E67 — correzione della
 * provenienza disonesta rilevata dalla chat 5, Q2): le voci dello
 * STORICO pasti sono valori di pasti passati, spesso STIME (es.
 * yogurt greco 59 kcal da stima ChatGPT 2026-12-05), e NON devono
 * vincere sul database verificato ne' dichiararsi «database».
 * Priorita' per nome normalizzato: database verificato
 * ([verifiedDb]) > catalogo locale (barcode/salvati) > storico;
 * la priorita' di provenienza batte la completezza dei macro;
 * dentro la stessa provenienza vince la voce con piu' macro note.
 * Ogni voce porta [FoodItemRecord.origin] dichiarata.
 */
fun buildIntegratedCatalog(
    historyMeals: List<FoodMealRecord>,
    localCatalog: List<FoodItemRecord>,
    verifiedDb: List<FoodItemRecord> = emptyList(),
): List<FoodItemRecord> {
    val byKey = linkedMapOf<String, FoodItemRecord>()
    fun offer(raw: FoodItemRecord, origin: String) {
        val per = toPer100(raw.copy(origin = origin)) ?: return
        if (per.foodName.isEmpty()) return
        val key = normalizeFoodText(per.foodName)
        if (key.isEmpty()) return
        val existing = byKey[key]
        val wins = when {
            existing == null -> true
            originRank(per.origin) != originRank(existing.origin) ->
                originRank(per.origin) < originRank(existing.origin)
            else -> macroScore(per) > macroScore(existing)
        }
        if (wins) byKey[key] = per
    }
    for (meal in historyMeals) for (item in meal.items) offer(item, CATALOG_ORIGIN_HISTORY)
    for (item in localCatalog) offer(item, CATALOG_ORIGIN_LOCAL)
    for (item in verifiedDb) offer(item, CATALOG_ORIGIN_DATABASE)
    return byKey.values.toList()
}

/** Una riga della proposta chat: cibo riconosciuto o dichiarato non trovato. */
data class FoodChatLine(
    val requestedName: String,
    val quantityG: Double,
    val quantityWasProposed: Boolean,
    /** Voce di catalogo per-100g abbinata; null = non trovato, dichiarato. */
    val matched: FoodItemRecord?,
    /** Valori per 100 g inseriti a mano per un cibo non trovato; null finche' assenti. */
    val manualPer100: FoodItemRecord? = null,
    /**
     * Proposta dalla rete (Open Food Facts) IN ATTESA di conferma: non
     * rende MAI la riga pronta e non entra in nessun totale finche' Nicola
     * non conferma (passo 361).
     */
    val webProposal: FoodItemRecord? = null,
    /** Valori per 100 g dalla rete CONFERMATI da Nicola: valgono come inseriti a mano. */
    val webPer100: FoodItemRecord? = null,
    /**
     * Valori per 100 g da ETICHETTA NUTRIZIONALE fotografata (lotto 585):
     * la riga e' pronta coi valori della tabella; il nome puo' essere
     * provvisorio («Da etichetta») e in quel caso la voce entra nel
     * Diario ma NON nel database privato.
     */
    val labelPer100: FoodItemRecord? = null,
    /** True se la riga da etichetta ha un nome reale (letto o scritto da Nicola). */
    val labelHasRealName: Boolean = false,
    /**
     * Spunta «inserisci nel database» sulla scheda del prodotto
     * riconosciuto e NON in catalogo. Lotto 748 (E48-b): default OFF.
     * SUPERATO da Nicola il 2026-12-28 06:25 (E71): la spunta e'
     * PRE-ATTIVA — Nicola la toglie solo se NON vuole salvare
     * l'alimento; i valori nel database sono sempre per 100 g.
     */
    val saveToDb: Boolean = true,
    /**
     * Lotto 796 (E64): valori per 100 g STIMATI da Gemini per una
     * voce non trovata nel database, PROPOSTA dichiarata «stima».
     * Lotto 810 (E71, direttiva di Nicola 2026-12-28 06:24 «non
     * chiedere mille conferme»): la spunta obbligatoria di conferma
     * e' RIMOSSA — la riga e' pronta coi valori stimati dichiarati;
     * l'azione di Nicola e' il TAP di inserimento (o «Salva»).
     */
    val geminiPer100: FoodItemRecord? = null,
    /** Residuo del modello E64 (lotto 796): non e' piu' un cancello; resta per compatibilita' dei test storici. */
    val geminiConfirmed: Boolean = false,
) {
    val found: Boolean get() = matched != null
    val per100: FoodItemRecord? get() = matched ?: labelPer100 ?: webPer100 ?: manualPer100
        ?: geminiPer100
    val ready: Boolean get() = per100 != null
    private fun scaled(v: Double?): Double? = per100?.let { p -> v?.let { it * quantityG / 100.0 } }
    val caloriesKcal: Double? get() = scaled(per100?.caloriesKcal)
    val proteinG: Double? get() = scaled(per100?.proteinG)
    val carbohydrateG: Double? get() = scaled(per100?.carbohydrateG)
    val fatG: Double? get() = scaled(per100?.fatG)
    val statusText: String get() = when {
        labelPer100 != null -> "da etichetta nutrizionale · ${fmtDecIT(quantityG)} g" +
            (if (quantityWasProposed) " (quantita' proposta: scrivi la quantita' per legarla)" else "") +
            (if (!labelHasRealName) " · nome non indicato: entra nel diario, non nel database" else "")
        matched != null -> when (matched.origin) {
            CATALOG_ORIGIN_HISTORY -> "dallo storico pasti (valori di un pasto passato, possibile stima) · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
            CATALOG_ORIGIN_DATABASE -> "trovato nel database verificato · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
            else -> "trovato nel database · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
        }
        webPer100 != null -> "valori da Open Food Facts confermati da te · ${fmtDecIT(quantityG)} g"
        manualPer100 != null -> "inserito a mano · ${fmtDecIT(quantityG)} g"
        geminiPer100 != null -> "stima Gemini · valori per 100 g in scheda · ${fmtDecIT(quantityG)} g"
        webProposal != null -> "trovato in rete (Open Food Facts): valori PROPOSTI, confermali o rifiutali — senza conferma non entrano nel pasto"
        else -> "NON trovato nel database: cerca in rete (Open Food Facts) o inserisci i valori a mano"
    }
}

/**
 * Correzione 362 (Nicola, collaudo reale 2026-12-23 15:11): piu' cibi di
 * seguito separati SOLO da uno spazio, segmentati sui blocchi
 * quantita'+nome. «200g pollo 100g riso» = [200g pollo][100g riso];
 * «riso 200g pollo 150g» = [riso 200g][pollo 150g] (quantita' in coda
 * chiude il blocco); «200 g riso 150 g pollo» = unita' staccata gestita.
 * Un blocco senza quantita' resta un blocco solo (proposta 100 g).
 */

/**
 * Lotto 686 (E27, rilievo di Nicola sulla 938): i DESCRITTORI
 * NUTRIZIONALI non sono alimenti. Nella frase vera «Skyr lidl
 * 25g proteine 200g post workout» la segmentazione a blocchi
 * produceva due righe sbagliate («skyr lidl» 25 g e «proteine»
 * 200 g): la quantita' del descrittore chiudeva il blocco del
 * prodotto e i 200 g veri finivano sulla riga «proteine».
 * Qui le coppie quantita'+nutriente («25g proteine», «25 g di
 * proteine») e nutriente+quantita' («proteine 25g») si tolgono
 * PRIMA della segmentazione: resta il prodotto con la sua
 * quantita' propria. Solo i nutrienti elencati, mai nomi di
 * alimenti; «proteine in polvere 25g» (prodotto vero) non viene
 * toccato perche' dopo il nutriente non c'e' subito un numero.
 */
fun withWebProposal(line: FoodChatLine, proposal: FoodItemRecord?): FoodChatLine {
    if (proposal == null || line.found || line.webPer100 != null) return line
    val per = toPer100(proposal) ?: return line
    return line.copy(webProposal = per.copy(foodName = proposal.foodName.trim().ifEmpty { line.requestedName.trim() }))
}

/** Conferma esplicita della proposta web: solo da qui i valori valgono e il cibo entra nel database locale. */
fun confirmWebProposal(line: FoodChatLine): FoodChatLine {
    val proposal = line.webProposal ?: return line
    return line.copy(webProposal = null, webPer100 = proposal)
}



private fun numField(v: Double?): String = v?.let { fmtDecIT(it).replace(',', '.') } ?: ""

fun serializeChatFoods(foods: List<FoodItemRecord>): String {
    val seen = mutableSetOf<String>()
    return foods.mapNotNull { f ->
        val per = toPer100(f) ?: return@mapNotNull null
        val key = normalizeFoodText(per.foodName)
        if (key.isEmpty() || !seen.add(key)) return@mapNotNull null
        val brand = per.brand?.trim()?.replace('|', ' ')?.takeIf { it.isNotEmpty() }
        "C|${per.foodName.trim()}|${numField(per.caloriesKcal)}|${numField(per.proteinG)}|${numField(per.carbohydrateG)}|${numField(per.fatG)}" +
            (brand?.let { "|$it" } ?: "")
    }.joinToString("\n")
}

fun parseChatFoods(raw: String?): List<FoodItemRecord> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = mutableListOf<FoodItemRecord>()
    for (line in raw.lines()) {
        val parts = line.split("|")
        if ((parts.size != 6 && parts.size != 7) || parts[0] != "C") continue
        val name = parts[1].trim()
        val kcal = parts[2].trim().toDoubleOrNull()
        if (name.isEmpty() || kcal == null || kcal < 0.0) continue
        if (result.any { normalizeFoodText(it.foodName) == normalizeFoodText(name) }) continue
        result += FoodItemRecord(name, 100.0, "g", kcal,
            parts[3].trim().toDoubleOrNull(), parts[4].trim().toDoubleOrNull(),
            parts[5].trim().toDoubleOrNull(), null,
            parts.getOrNull(6)?.trim()?.takeIf { it.isNotEmpty() })
    }
    return result
}

/** Unione catalogo esistente + nuovi alimenti confermati (dedup per nome, i nuovi aggiornano). */
fun mergeChatFoods(existing: List<FoodItemRecord>, newFoods: List<FoodItemRecord>): List<FoodItemRecord> {
    val byKey = linkedMapOf<String, FoodItemRecord>()
    for (f in existing) byKey[normalizeFoodText(f.foodName)] = f
    for (f in newFoods) {
        val per = toPer100(f) ?: continue
        byKey[normalizeFoodText(per.foodName)] = per
    }
    return byKey.values.toList()
}

// ---- Lotto 816 (E74, T6-21): gestione del catalogo personale ----
// Il catalogo personale (chatFoods) si alimenta dalle conferme ma
// deve essere GESTIBILE dall'app: rimozione e correzione delle voci
// dal pannello «Database e fonti». Nome confrontato normalizzato
// (maiuscole/spazi irrilevanti); voce assente = lista invariata,
// mai un errore inventato.




// ---- Passo 484: riconoscimento del PASTO dal testo della chat + pannello fonti ----

/** Parole chiave pasto (forma normalizzata) -> codice pasto, dalla piu' lunga alla piu' corta. */
val MEAL_KEYWORDS: List<Pair<String, String>> = listOf(
    "post workout" to "postworkout",
    "postworkout" to "postworkout",
    "pre nanna" to "prenanna",
    "prenanna" to "prenanna",
    "colazione" to "breakfast",
    "spuntino" to "snack",
    "pranzo" to "lunch",
    "cena" to "dinner",
)

data class MealDetection(val mealType: String?, val cleanedText: String)

/**
 * Riconosce il nome del pasto scritto nel messaggio (es. «postworkout
 * 50g farina avena» -> pasto Postworkout, testo «50g farina avena»).
 * La parola chiave viene rimossa dal testo da analizzare; se non c'e'
 * nessuna parola chiave, mealType = null e il pasto va CHIESTO, mai
 * indovinato in silenzio.
 */
fun detectMealInText(text: String): MealDetection {
    val normalized = text.lowercase().replace('-', ' ').replace(Regex("""\s+"""), " ").trim()
    for ((keyword, code) in MEAL_KEYWORDS) {
        val idx = normalized.indexOf(keyword)
        if (idx < 0) continue
        val before = normalized.substring(0, idx)
        val after = normalized.substring(idx + keyword.length)
        // parola intera: i caratteri ai lati non devono essere lettere
        val okBefore = before.isEmpty() || !before.last().isLetter()
        val okAfter = after.isEmpty() || !after.first().isLetter()
        if (!okBefore || !okAfter) continue
        val cleaned = (before + " " + after).replace(Regex("""\s+"""), " ")
            .trim().trim(',', ';', ':').trim()
        return MealDetection(code, cleaned)
    }
    return MealDetection(null, text.trim())
}

