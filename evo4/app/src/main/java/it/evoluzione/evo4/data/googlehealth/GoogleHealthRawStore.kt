package it.evoluzione.evo4.data.googlehealth

/**
 * Lettore grezzi Google Health archiviati su Supabase (passo 246, lato
 * dati puro: nessuna rete, nessun token qui).
 *
 * Il fetcher server (passi 241-242) archivia OGNI punto scaricato tale
 * e quale nella tabella public.google_health_raw, una riga per punto:
 * { data_type, point_key, payload (il DataPoint integrale),
 * fetched_at } con chiave naturale UNIQUE (data_type, point_key) e
 * upsert merge-duplicates. Questo oggetto e' l'elaborazione EVO lato
 * app di quell'archivio: legge le righe come le restituisce PostgREST
 * (array JSON di oggetti riga), le deduplica per chiave naturale e le
 * riorganizza nelle «pagine» che [GoogleHealthPayloadParsing] sa gia'
 * assemblare — i grezzi restano la fonte, l'elaborazione resta
 * separata e ricalcolabile, mai dipendente dai totali di Google.
 *
 * Regole oneste:
 * - deduplica per (data_type, point_key): vince la riga con
 *   fetched_at piu' recente (confronto ISO testuale, stesso formato
 *   timestamptz); a parita' vince la prima. I duplicati scartati sono
 *   CONTEGGIATI e dichiarati, mai nascosti: un punto ri-archiviato a
 *   un giro successivo non deve contare due volte (per floors il
 *   parsing rifiuterebbe il conflitto, per gli altri tipi la somma
 *   raddoppierebbe);
 * - riga malformata (non oggetto, data_type/point_key assenti o
 *   payload non oggetto) = scartata e dichiarata in rejectedRows,
 *   mai riparata a intuito;
 * - tipi FUORI dal piano app ([GoogleHealthApiPlan.DATA_TYPES], es.
 *   total-calories: rollup-only lato Google, archiviato dal fetcher
 *   ma NON mappato per decisione dichiarata in [GoogleHealthMapping])
 *   non entrano nelle pagine: sono elencati in archiveOnlyTypes,
 *   archivio dichiarato, nessuna elaborazione inventata;
 * - i tipi rollup-only del piano (floors) vengono riorganizzati come
 *   pagine dailyRollUp ({rollupDataPoints}), gli altri come pagine
 *   list ({dataPoints}): la distinzione e' quella del piano, passo 243;
 * - payload ri-serializzato dai valori parsati: i numeri interi
 *   tornano interi (mai «2026.0»), le stringhe int64 restano stringhe.
 */
data class GoogleHealthRawRow(
    val dataType: String,
    val pointKey: String,
    /** Payload DataPoint ri-serializzato in JSON (oggetto). */
    val payloadJson: String,
    val fetchedAtIso: String?,
)

data class GoogleHealthRawParse(
    val rows: List<GoogleHealthRawRow>,
    /** Motivi di scarto per riga, in ordine di lettura: dichiarati, mai nascosti. */
    val rejectedRows: List<String>,
)

data class GoogleHealthRawDedup(
    val rows: List<GoogleHealthRawRow>,
    val duplicatesDropped: Int,
)

object GoogleHealthRawStore {

    /** Tipi presenti nelle righe ma fuori dal piano app: solo archivio, in ordine di piano esteso (primo incontro). */
    fun archiveOnlyTypes(rows: List<GoogleHealthRawRow>): List<String> =
        rows.map { it.dataType }.distinct().filter { it !in GoogleHealthApiPlan.DATA_TYPES }

    /** Conteggi righe per tipo dato, in ordine di primo incontro. */
    fun countsByType(rows: List<GoogleHealthRawRow>): Map<String, Int> =
        rows.groupingBy { it.dataType }.eachCount()

    /**
     * Righe PostgREST (array JSON) -> righe tipizzate. JSON non array o
     * non oggetto radice = eccezione dichiarata (risposta inattesa,
     * mai «zero righe» finto); le singole righe malformate finiscono
     * in rejectedRows e il resto continua.
     */
    fun parseRows(rowsJson: String): GoogleHealthRawParse {
        val root = RawStoreMiniJson.parse(rowsJson) as? List<*>
            ?: throw IllegalArgumentException("Risposta google_health_raw non e' un array di righe")
        val rows = mutableListOf<GoogleHealthRawRow>()
        val rejected = mutableListOf<String>()
        for ((index, raw) in root.withIndex()) {
            val row = raw as? Map<*, *>
            if (row == null) { rejected += "riga $index: non e' un oggetto"; continue }
            val dataType = row["data_type"] as? String
            val pointKey = row["point_key"] as? String
            val payload = row["payload"] as? Map<*, *>
            when {
                dataType.isNullOrEmpty() -> rejected += "riga $index: data_type assente"
                pointKey.isNullOrEmpty() -> rejected += "riga $index ($dataType): point_key assente"
                payload == null -> rejected += "riga $index ($dataType): payload non oggetto"
                else -> rows += GoogleHealthRawRow(
                    dataType = dataType,
                    pointKey = pointKey,
                    payloadJson = RawStoreMiniJson.write(payload),
                    fetchedAtIso = row["fetched_at"] as? String,
                )
            }
        }
        return GoogleHealthRawParse(rows, rejected)
    }

    /**
     * Deduplica per chiave naturale (data_type, point_key): vince il
     * fetched_at piu' recente; fetched_at assente perde contro uno
     * presente; a parita' resta la prima riga incontrata. L'ordine di
     * uscita segue il primo incontro della chiave.
     */
    fun dedupe(rows: List<GoogleHealthRawRow>): GoogleHealthRawDedup {
        val best = LinkedHashMap<Pair<String, String>, GoogleHealthRawRow>()
        var dropped = 0
        for (row in rows) {
            val key = row.dataType to row.pointKey
            val current = best[key]
            if (current == null) { best[key] = row; continue }
            dropped++
            val newAt = row.fetchedAtIso
            val curAt = current.fetchedAtIso
            if (newAt != null && (curAt == null || newAt > curAt)) best[key] = row
        }
        return GoogleHealthRawDedup(best.values.toList(), dropped)
    }

    /**
     * Righe (gia' deduplicate) -> pagine per tipo nel formato atteso da
     * [GoogleHealthPayloadParsing.assemble]: UNA pagina sintetica per
     * tipo con tutti i payload archiviati. Solo tipi del piano app;
     * i tipi rollup-only vanno sotto «rollupDataPoints», gli altri
     * sotto «dataPoints». Tipo senza righe = assente dalla mappa
     * (assemble lo dichiarera' mancante, campi null mai zero).
     */
    fun pagesByDataType(rows: List<GoogleHealthRawRow>): Map<String, List<String>> {
        val out = LinkedHashMap<String, List<String>>()
        for (dataType in GoogleHealthApiPlan.DATA_TYPES) {
            val payloads = rows.filter { it.dataType == dataType }.map { it.payloadJson }
            if (payloads.isEmpty()) continue
            val key = if (dataType in GoogleHealthApiPlan.ROLLUP_ONLY_TYPES) "rollupDataPoints" else "dataPoints"
            out[dataType] = listOf("{\"$key\":[${payloads.joinToString(",")}]}")
        }
        return out
    }
}

// --- Mini JSON proprio (stesso pattern degli altri parser del progetto, nessuna dipendenza) ---

private object RawStoreMiniJson {
    fun parse(text: String): Any? {
        val p = Parser(text)
        val v = p.parseValue()
        p.skipWs()
        if (!p.atEnd()) throw IllegalArgumentException("JSON: contenuto extra")
        return v
    }

    /** Serializza un valore parsato: interi senza parte decimale, stringhe con escape JSON. */
    fun write(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"" + escape(value) + "\""
        is Boolean -> value.toString()
        is Double -> if (value.isFinite() && value == Math.floor(value) && Math.abs(value) < 1e15) {
            value.toLong().toString()
        } else value.toString()
        is Map<*, *> -> value.entries.joinToString(",", "{", "}") { (k, v) -> write(k.toString()) + ":" + write(v) }
        is List<*> -> value.joinToString(",", "[", "]") { write(it) }
        else -> write(value.toString())
    }

    private fun escape(s: String): String = buildString {
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '\b' -> append("\\b")
            '' -> append("\\f")
            else -> if (c.code < 0x20) append("\\u%04x".format(c.code)) else append(c)
        }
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
            pos++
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
