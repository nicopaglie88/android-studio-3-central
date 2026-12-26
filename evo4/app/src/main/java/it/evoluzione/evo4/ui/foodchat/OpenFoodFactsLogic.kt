package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodsearch.normalizeFoodText
import java.net.URLEncoder

/**
 * Logica pura della RICERCA IN RETE DI RISERVA su Open Food Facts
 * (correzione chat alimenti, passo 361 — chiesta da Nicola il 2026-12-23
 * dal collaudo reale: database prima, rete se manca, come nel disegno
 * originale del 2026-12-21).
 *
 * Servizio gratuito, senza chiave: ricerca testuale sull'API di ricerca
 * corrente di Open Food Facts (search.openfoodfacts.org, «Search-a-licious»,
 * verificata dal vivo il 2026-12-23: il vecchio search.pl e l'api/v2/search
 * rispondono con una pagina HTML di solo-account, NON JSON — prova reale
 * in questo lotto). La risposta ha forma {"hits":[...]}; il parser accetta
 * anche la forma storica {"products":[...]}. Regole oneste:
 * - valori SOLO per 100 g dai `nutriments` del prodotto: kcal da
 *   `energy-kcal_100g`; se manca, da `energy_100g` in kJ con conversione
 *   dichiarata /4,184; proteine/carboidrati/grassi da
 *   `proteins_100g`/`carbohydrates_100g`/`fat_100g` (assenti = null, mai
 *   inventati);
 * - prodotto senza nome o senza kcal per 100 g = scartato e contato;
 * - dedup per nome normalizzato, al massimo [OFF_MAX_RESULTS] proposte;
 * - il risultato e' una PROPOSTA: entra nei pasti e nel database locale
 *   solo dopo la conferma esplicita di Nicola (vedi FoodChatLogic
 *   withWebProposal/confirmWebProposal). Nessun salvataggio automatico.
 * Nessuna rete e nessuna API Android in questo file: l'HTTP e' iniettato
 * dal ViewModel via [OpenFoodFactsFetcher].
 */

/** Scarica il JSON grezzo di una ricerca Open Food Facts; null = rete non raggiungibile. */
fun interface OpenFoodFactsFetcher {
    suspend fun searchJson(query: String): String?
}

const val OFF_MAX_RESULTS: Int = 10
const val KJ_PER_KCAL: Double = 4.184

/** Esito onesto di una ricerca OFF (passo 473): mai confondere i casi. */
enum class OffSearchStatus { OK, EMPTY, NETWORK_ERROR, UNREADABLE }

/**
 * Punteggio di ordinamento (passo 473): prima i prodotti con valori
 * nutrizionali COMPLETI e PERTINENTI alla parola cercata.
 * Pertinenza: il nome normalizzato contiene la query (o un suo token).
 * Completezza: +10 per ogni macro presente (proteine/carboidrati/
 * grassi/fibre); marca presente +1 (prodotto identificabile).
 */
fun offRelevanceScore(proposal: FoodItemRecord, query: String): Int {
    val name = normalizeFoodText(proposal.foodName)
    val q = normalizeFoodText(query)
    var score = 0
    if (q.isNotEmpty() && name.contains(q)) score += 100
    else if (q.isNotEmpty() && q.split(' ').any { it.length >= 3 && name.contains(it) }) score += 40
    if (proposal.proteinG != null) score += 10
    if (proposal.carbohydrateG != null) score += 10
    if (proposal.fatG != null) score += 10
    if (proposal.fiberG != null) score += 10
    if (!proposal.brand.isNullOrBlank()) score += 1
    return score
}

/** Ordina le proposte: completezza+pertinenza decrescenti, stabile a parita'. */
fun sortOffProposals(proposals: List<FoodItemRecord>, query: String): List<FoodItemRecord> =
    proposals.withIndex()
        .sortedWith(compareByDescending<IndexedValue<FoodItemRecord>> { offRelevanceScore(it.value, query) }
            .thenBy { it.index })
        .map { it.value }

/** URL di ricerca Open Food Facts (API search.openfoodfacts.org, JSON). */
fun openFoodFactsSearchUrl(query: String): String {
    val q = URLEncoder.encode(query.trim(), "UTF-8")
    return "https://search.openfoodfacts.org/search?q=$q&page_size=20" +
        "&fields=product_name,product_name_it,generic_name,brands,nutriments"
}

data class OffParseResult(
    val proposals: List<FoodItemRecord>,
    /** Prodotti scartati perche' senza nome o senza kcal per 100 g. */
    val discarded: Int,
    val statusText: String,
    /** Stato distinto (passo 473): EMPTY != NETWORK_ERROR, mai confusi in UI. */
    val status: OffSearchStatus = if (proposals.isEmpty()) OffSearchStatus.EMPTY else OffSearchStatus.OK,
)

/** Parsa la risposta JSON di Open Food Facts in proposte per-100g oneste. */
fun parseOpenFoodFacts(json: String?, query: String): OffParseResult {
    if (json == null) {
        return OffParseResult(emptyList(), 0,
            "Ricerca in rete non riuscita per «${query.trim()}»: Open Food Facts non ha risposto (connessione) — NON e' un «non trovato», riprova o inserisci a mano",
            OffSearchStatus.NETWORK_ERROR)
    }
    val root = try { OffJson.parse(json) as? Map<*, *> } catch (e: Exception) { null }
        ?: return OffParseResult(emptyList(), 0,
            "Risposta Open Food Facts non leggibile per «${query.trim()}»: resta l'inserimento a mano",
            OffSearchStatus.UNREADABLE)
    val products = (root["hits"] as? List<*>) ?: (root["products"] as? List<*>) ?: emptyList<Any?>()
    val proposals = mutableListOf<FoodItemRecord>()
    val seen = mutableSetOf<String>()
    var discarded = 0
    for (raw in products) {
        val product = raw as? Map<*, *> ?: run { discarded++; continue }
        val record = offProductRecord(product) ?: run { discarded++; continue }
        val key = normalizeFoodText(record.foodName)
        if (key.isEmpty() || !seen.add(key)) continue
        proposals += record
    }
    // Passo 473: ordinamento per completezza+pertinenza PRIMA del taglio.
    val sorted = sortOffProposals(proposals, query).take(OFF_MAX_RESULTS)
    proposals.clear()
    proposals.addAll(sorted)
    val status = when {
        proposals.isEmpty() ->
            "Open Food Facts: nessun prodotto con valori per 100 g per «${query.trim()}»" +
                if (discarded > 0) " ($discarded senza valori utilizzabili)" else ""
        else -> "Open Food Facts: ${proposals.size} proposte per «${query.trim()}» — valori da confermare prima dell'uso"
    }
    return OffParseResult(proposals, discarded, status)
}

/**
 * Lotto 655: UN prodotto OFF (mappa JSON) -> voce per-100g onesta,
 * condivisa dalla ricerca testuale e dalla rotta codice a barre
 * (API product per EAN). Nome vuoto, kcal assenti/negative/NaN =
 * null (il chiamante conta lo scarto o dichiara NO_VALUES).
 */
internal fun offProductRecord(product: Map<*, *>): FoodItemRecord? {
    val name = (product.str("product_name_it") ?: product.str("product_name")
        ?: product.str("generic_name"))?.trim().orEmpty()
    val nutriments = product["nutriments"] as? Map<*, *> ?: emptyMap<Any, Any>()
    val kcal = nutriments.num("energy-kcal_100g")
        ?: nutriments.num("energy_100g")?.let { it / KJ_PER_KCAL }
    if (name.isEmpty() || kcal == null || kcal < 0.0 || kcal.isNaN()) return null
    return FoodItemRecord(
        foodName = name, quantity = 100.0, quantityUnit = "g",
        caloriesKcal = kcal,
        proteinG = nutriments.num("proteins_100g"),
        carbohydrateG = nutriments.num("carbohydrates_100g"),
        fatG = nutriments.num("fat_100g"),
        fiberG = nutriments.num("fiber_100g"),
        brand = offBrand(product),
    )
}

/**
 * Marca nelle due forme reali del servizio: stringa «A, B» (API storica)
 * o lista con prefisso lingua «xx:nome» (Search-a-licious, verificata dal
 * vivo il 2026-12-23). Prefisso lingua rimosso, prima marca soltanto.
 */
private fun offBrand(product: Map<*, *>): String? {
    val raw = product["brands"]
    val first = when (raw) {
        is String -> raw.substringBefore(',')
        is List<*> -> raw.firstOrNull() as? String
        else -> null
    } ?: return null
    return first.trim().replace(Regex("^[a-z]{2}:"), "").trim().ifEmpty { null }
}

internal fun Map<*, *>.str(key: String): String? = (this[key] as? String)?.takeIf { it.isNotBlank() }
internal fun Map<*, *>.num(key: String): Double? = (this[key] as? Number)?.toDouble()

// --- Mini parser JSON (stesso pattern di SupabaseRestTransport, nessuna dipendenza) ---

internal object OffJson {
    fun parse(text: String): Any? {
        val p = Parser(text)
        val v = p.parseValue()
        p.skipWs()
        if (!p.atEnd()) throw IllegalArgumentException("JSON: contenuto extra")
        return v
    }

    private class Parser(private val text: String) {
        private var pos = 0
        fun atEnd(): Boolean = pos >= text.length
        fun skipWs() { while (pos < text.length && text[pos].isWhitespace()) pos++ }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= text.length) throw IllegalArgumentException("JSON: fine inattesa")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> parseNumber()
            }
        }

        private fun expect(lit: String) {
            if (!text.startsWith(lit, pos)) throw IllegalArgumentException("JSON: atteso $lit")
            pos += lit.length
        }

        private fun parseObject(): Map<String, Any?> {
            pos++
            val out = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < text.length && text[pos] == '}') { pos++; return out }
            while (true) {
                skipWs()
                if (pos >= text.length || text[pos] != '"') throw IllegalArgumentException("JSON: attesa chiave")
                val key = parseString()
                skipWs()
                if (pos >= text.length || text[pos] != ':') throw IllegalArgumentException("JSON: atteso ':'")
                pos++
                out[key] = parseValue()
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("JSON: oggetto non chiuso")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return out }
                    else -> throw IllegalArgumentException("JSON: atteso ',' o '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++
            val out = ArrayList<Any?>()
            skipWs()
            if (pos < text.length && text[pos] == ']') { pos++; return out }
            while (true) {
                out.add(parseValue())
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("JSON: array non chiuso")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return out }
                    else -> throw IllegalArgumentException("JSON: atteso ',' o '}'")
                }
            }
        }

        private fun parseString(): String {
            pos++ // "
            val sb = StringBuilder()
            while (pos < text.length) {
                val c = text[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalArgumentException("JSON: escape incompleto")
                        when (val e = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) throw IllegalArgumentException("JSON: escape \\u incompleto")
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("JSON: escape non valido \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("JSON: stringa non chiusa")
        }

        private fun parseNumber(): Double {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            while (pos < text.length && (text[pos].isDigit() || text[pos] in ".eE+-")) pos++
            if (start == pos) throw IllegalArgumentException("JSON: numero atteso")
            return text.substring(start, pos).toDouble()
        }
    }
}
