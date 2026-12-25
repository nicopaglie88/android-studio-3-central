package it.evoluzione.evo4.data.pdf

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * Estrattore di testo EMBEDDED da PDF (lotto 495; esteso ai font con
 * mappa caratteri nel lotto 520) — logica pura (solo java.util.zip),
 * verificabile su host anche sui PDF reali.
 *
 * Via scelta dopo sonda sul campo (2026-12-24): i PDF scheda di Nicola
 * contengono il testo incorporato; estrarlo e' esatto, mentre
 * renderizzare le pagine e passarle in OCR perderebbe caratteri.
 *
 * GUASTO 2026-12-24 23:27 (import rifiutato sui DUE PDF veri di
 * Nicola, riprodotto su host col codice dell'app) — tre cause provate
 * nei file reali, tutte corrette qui:
 * 1. i flussi pagina usano la catena di filtri
 *    [/ASCII85Decode/FlateDecode]: il vecchio estrattore provava solo
 *    l'inflate zlib diretto e ricadeva sui byte ASCII85 grezzi
 *    (testo-spazzatura). Ora i flussi si decodificano secondo i filtri
 *    dichiarati nel dizionario dell'oggetto (ASCII85 poi Flate).
 * 2. le posizioni sono date con l'operatore Tm (matrice testo), non
 *    Td: il vecchio estrattore leggeva solo Td, quindi ogni run
 *    finiva in (0,0) e le righe si fondevano. Ora si tracciano Tm,
 *    Td (relativo, azzerato a ogni BT) e T* con TL.
 * 3. i font incorporati (Inter/DMSans subset) disegnano i caratteri
 *    con CODICI propri (stringhe letterali con escape ottali, es.
 *    \001 = trattino, \002 = I' maiuscola accentata) rimappati dalla
 *    /ToUnicode CMap del font: senza mappa i codici speciali uscivano
 *    come caratteri di controllo e il testo era illeggibile. Ora si
 *    leggono gli oggetti font, la risorsa nome->font, la CMap
 *    (beginbfchar / beginbfrange, anche con array) e il font attivo
 *    (operatore Tf); le stringhe letterali e quelle esadecimali
 *    <...> Tj/TJ si decodificano coi codici del font attivo
 *    (lunghezza codice dalla codespacerange, 1 o 2 byte).
 * Font SENZA ToUnicode: il testo viene letto in Latin-1 (font
 * semplici WinAnsi) e il font e' dichiarato da
 * [pdfFontsWithoutToUnicode] — mai testo inventato.
 *
 * Limiti dichiarati: PDF senza testo embedded (scansioni) danno testo
 * vuoto o quasi -> il chiamante lo dichiara e NON inventa una scheda.
 */
data class PdfRun(val x: Double, val y: Double, val text: String)

// ------------------------------------------------------------------
// Decodifica dei flussi: oggetti, filtri ASCII85 + Flate
// ------------------------------------------------------------------

private fun inflateOrNull(data: ByteArray, from: Int, to: Int): ByteArray? {
    val inflater = Inflater()
    inflater.setInput(data, from, to - from)
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    return try {
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0) break
            out.write(buf, 0, n)
        }
        inflater.end()
        out.toByteArray()
    } catch (e: Exception) {
        inflater.end()
        null
    }
}

/** Decodifica ASCII85 (variante Adobe, con '~>' finale opzionale e 'z'). */
fun ascii85Decode(data: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    val group = IntArray(5)
    var count = 0
    var i = 0
    while (i < data.size) {
        val b = data[i].toInt() and 0xFF
        when {
            b == '~'.code -> break
            b <= 32 -> { i++; continue }
            b == 'z'.code && count == 0 -> { out.write(0); out.write(0); out.write(0); out.write(0); i++ }
            b in '!'.code..'u'.code -> {
                group[count++] = b - '!'.code
                i++
                if (count == 5) {
                    var v = 0L
                    for (g in group) v = v * 85 + g
                    for (shift in 24 downTo 0 step 8) out.write((v shr shift).toInt() and 0xFF)
                    count = 0
                }
            }
            else -> i++
        }
    }
    if (count > 1) {
        for (k in count until 5) group[k] = 84
        var v = 0L
        for (g in group) v = v * 85 + g
        for (j in 0 until count - 1) out.write((v shr (24 - 8 * j)).toInt() and 0xFF)
    }
    return out.toByteArray()
}

private data class PdfObject(val num: Int, val dict: String, val streamRaw: ByteArray?)

private fun parseObjects(pdf: ByteArray): List<PdfObject> {
    val raw = String(pdf, Charsets.ISO_8859_1)
    val header = Regex("""(\d+)\s+0\s+obj""")
    val objects = mutableListOf<PdfObject>()
    // Offset delle parole «stream» gia' lette come flusso di un oggetto
    // numerato: la scansione anonima qui sotto DEVE saltarli per offset
    // esatto. GUASTO 2026-12-25 (lotto 545, provato su host sul file
    // vero nuova.pdf di Nicola): la vecchia copertura euristica
    // (finestra di 512 caratteri prima del flusso, «niente endobj»)
    // falliva sui PDF reportlab — ogni flusso di contenuto veniva
    // raccolto DUE volte (numerato + anonimo) e l'import creava
    // 8 giornate/60 esercizi invece di 4/30.
    val coveredStreamAt = mutableSetOf<Int>()
    for (m in header.findAll(raw)) {
        val num = m.groupValues[1].toInt()
        val bodyStart = m.range.last + 1
        val streamAt = raw.indexOf("stream", bodyStart)
        val endAt = raw.indexOf("endobj", bodyStart)
        val dictEnd = when {
            streamAt >= 0 && (endAt < 0 || streamAt < endAt) -> streamAt
            endAt >= 0 -> endAt
            else -> minOf(raw.length, bodyStart + 4096)
        }
        val dict = raw.substring(bodyStart, dictEnd)
        var stream: ByteArray? = null
        if (streamAt >= 0 && streamAt == dictEnd) {
            var start = streamAt + 6
            if (start < raw.length && raw[start] == '\r') start++
            if (start < raw.length && raw[start] == '\n') start++
            val e = raw.indexOf("endstream", start)
            if (e >= 0) {
                var end = e
                while (end > start && (raw[end - 1] == '\n' || raw[end - 1] == '\r')) end--
                stream = pdf.copyOfRange(start, end)
            }
        }
        if (stream != null) coveredStreamAt += streamAt
        objects += PdfObject(num, dict, stream)
    }
    // Flussi «nudi» senza intestazione oggetto (PDF sintetici/minimi):
    // raccolti come oggetti anonimi, senza dizionario. Un flusso gia'
    // letto come oggetto numerato (offset in coveredStreamAt) non va
    // MAI raccolto una seconda volta.
    var idx = 0
    var anon = 0
    while (true) {
        val s = raw.indexOf("stream", idx)
        if (s < 0) break
        if (s >= 3 && raw.substring(s - 3, s) == "end") { idx = s + 6; continue }
        if (s in coveredStreamAt) { idx = s + 6; continue }
        var start = s + 6
        if (start < raw.length && raw[start] == '\r') start++
        if (start < raw.length && raw[start] == '\n') start++
        val e = raw.indexOf("endstream", start)
        if (e < 0) break
        run {
            var end = e
            while (end > start && (raw[end - 1] == '\n' || raw[end - 1] == '\r')) end--
            anon++
            objects += PdfObject(-anon, "", pdf.copyOfRange(start, end))
        }
        idx = e + 9
    }
    return objects
}

/** Applica ai byte grezzi di un flusso i filtri dichiarati nel suo dizionario. */
private fun decodeStream(obj: PdfObject): String? {
    val rawBytes = obj.streamRaw ?: return null
    var bytes = rawBytes
    if (obj.dict.contains("ASCII85Decode")) {
        bytes = ascii85Decode(bytes)
    }
    if (obj.dict.contains("FlateDecode")) {
        bytes = inflateOrNull(bytes, 0, bytes.size) ?: return null
    } else if (obj.dict.isBlank()) {
        // Flusso senza dizionario (PDF sintetici/minimi): prova Flate.
        bytes = inflateOrNull(bytes, 0, bytes.size) ?: bytes
    }
    return String(bytes, Charsets.ISO_8859_1)
}

/** Tutti i flussi decodificati del PDF, in ordine di oggetto. */
fun pdfContentStreams(pdf: ByteArray): List<String> =
    parseObjects(pdf).mapNotNull { decodeStream(it) }

// ------------------------------------------------------------------
// Font e ToUnicode CMap
// ------------------------------------------------------------------

data class PdfFontInfo(
    val resourceName: String,
    val baseFont: String?,
    /** code -> testo Unicode; null se il font non ha /ToUnicode. */
    val cmap: Map<Int, String>?,
    /** Byte per codice, dalla codespacerange della CMap (1 o 2). */
    val codeBytes: Int,
)

private fun parseCmap(cmapText: String): Pair<Map<Int, String>, Int> {
    val map = mutableMapOf<Int, String>()
    var codeBytes = 1
    for (sec in Regex("""begincodespacerange(.*?)endcodespacerange""", RegexOption.DOT_MATCHES_ALL).findAll(cmapText)) {
        for (h in Regex("""<([0-9A-Fa-f]+)>""").findAll(sec.groupValues[1])) {
            codeBytes = maxOf(codeBytes, h.groupValues[1].length / 2)
        }
    }
    fun dstText(hex: String): String {
        if (hex.length % 4 != 0) {
            return runCatching { hex.toInt(16).toChar().toString() }.getOrDefault("")
        }
        val sb = StringBuilder()
        var i = 0
        while (i + 4 <= hex.length) {
            val cp = hex.substring(i, i + 4).toInt(16)
            if (cp != 0) sb.append(cp.toChar())
            i += 4
        }
        return sb.toString()
    }
    for (sec in Regex("""beginbfchar(.*?)endbfchar""", RegexOption.DOT_MATCHES_ALL).findAll(cmapText)) {
        for (e in Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""").findAll(sec.groupValues[1])) {
            map[e.groupValues[1].toInt(16)] = dstText(e.groupValues[2])
        }
    }
    for (sec in Regex("""beginbfrange(.*?)endbfrange""", RegexOption.DOT_MATCHES_ALL).findAll(cmapText)) {
        val body = sec.groupValues[1]
        for (e in Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*\[([^\]]*)\]""").findAll(body)) {
            val lo = e.groupValues[1].toInt(16)
            val dsts = Regex("""<([0-9A-Fa-f]+)>""").findAll(e.groupValues[3]).toList()
            dsts.forEachIndexed { i, d -> map[lo + i] = dstText(d.groupValues[1]) }
        }
        for (e in Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""").findAll(body)) {
            val lo = e.groupValues[1].toInt(16)
            val hi = e.groupValues[2].toInt(16)
            val base = e.groupValues[3]
            // Destinazione sequenziale: vale per l'ultimo gruppo esadecimale.
            val baseVal = if (base.length >= 4) base.substring(base.length - 4).toInt(16) else base.toInt(16)
            val prefix = if (base.length > 4) base.substring(0, base.length - 4) else ""
            for (code in lo..hi) {
                val v = baseVal + (code - lo)
                map[code] = dstText(prefix + v.toString(16).padStart(4, '0'))
            }
        }
    }
    return map to codeBytes
}

private class PdfDoc(
    val objects: List<PdfObject>,
    val decodedByObj: Map<Int, String>,
    val fontsByResource: Map<String, PdfFontInfo>,
    val fontDictNums: Set<Int>,
)

private fun loadDoc(pdf: ByteArray): PdfDoc {
    val objects = parseObjects(pdf)
    val decoded = objects.mapNotNull { o -> decodeStream(o)?.let { o.num to it } }.toMap()
    // Oggetti font: dizionario con /Subtype font e /Name o /ToUnicode.
    val fontObjs = objects.filter { o ->
        o.dict.contains("/Font") &&
            (o.dict.contains("/ToUnicode") || o.dict.contains("/BaseFont"))
    }
    val byObj = mutableMapOf<Int, PdfFontInfo>()
    for (o in fontObjs) {
        val name = Regex("""/Name/([^\s/<>\[\]()]+)""").find(o.dict)?.groupValues?.get(1)
        val base = Regex("""/BaseFont/([^\s/<>\[\]()]+)""").find(o.dict)?.groupValues?.get(1)
        val tuRef = Regex("""/ToUnicode\s+(\d+)\s+0\s+R""").find(o.dict)?.groupValues?.get(1)?.toIntOrNull()
        val cmapText = tuRef?.let { decoded[it] }
        val (cmap, codeBytes) = if (cmapText != null && cmapText.contains("begincmap")) {
            parseCmap(cmapText)
        } else null to 1
        byObj[o.num] = PdfFontInfo(name ?: "obj${o.num}", base, cmap, codeBytes)
    }
    // Risorse: /NomeRisorsa N 0 R in qualunque dizionario (pagine, form).
    val raw = String(pdf, Charsets.ISO_8859_1)
    val byResource = mutableMapOf<String, PdfFontInfo>()
    for (m in Regex("""/([^\s/<>\[\]()]+)\s+(\d+)\s+0\s+R""").findAll(raw)) {
        val info = byObj[m.groupValues[2].toInt()] ?: continue
        byResource[m.groupValues[1]] = info.copy(resourceName = m.groupValues[1])
    }
    for ((_, info) in byObj) {
        if (info.resourceName !in byResource) byResource[info.resourceName] = info
    }
    return PdfDoc(objects, decoded, byResource, byObj.keys)
}

// ------------------------------------------------------------------
// Lettura dei flussi di contenuto: Tf / Tm / Td e stringhe mostrate
// ------------------------------------------------------------------

private fun unescapePdfBytes(s: String): List<Int> {
    val out = mutableListOf<Int>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\' && i + 1 < s.length) {
            val n = s[i + 1]
            when {
                n in '0'..'7' -> {
                    var j = i + 1
                    var code = 0
                    var digits = 0
                    while (j < s.length && digits < 3 && s[j] in '0'..'7') {
                        code = code * 8 + (s[j] - '0'); j++; digits++
                    }
                    out += code; i = j
                }
                n == 'n' -> { out += '\n'.code; i += 2 }
                n == 'r' -> { out += '\r'.code; i += 2 }
                n == 't' -> { out += '\t'.code; i += 2 }
                n == '\n' -> i += 2
                n == '\r' -> { i += 2; if (i < s.length && s[i] == '\n') i++ }
                else -> { out += n.code; i += 2 }
            }
        } else {
            out += c.code; i++
        }
    }
    return out
}

private fun hexBytes(s: String): List<Int> {
    val clean = s.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    val out = mutableListOf<Int>()
    var i = 0
    while (i + 2 <= clean.length) {
        out += clean.substring(i, i + 2).toInt(16); i += 2
    }
    if (i < clean.length) out += (clean.substring(i).toInt(16) shl 4)
    return out
}

private fun decodeShown(bytes: List<Int>, font: PdfFontInfo?): String {
    if (bytes.isEmpty()) return ""
    val cmap = font?.cmap
    if (cmap == null) {
        // Font semplice senza mappa: byte = carattere Latin-1.
        return bytes.joinToString("") { it.toChar().toString() }
    }
    val step = font.codeBytes.coerceIn(1, 2)
    val sb = StringBuilder()
    var i = 0
    while (i < bytes.size) {
        var code = 0
        var used = 0
        while (used < step && i + used < bytes.size) {
            code = code * 256 + bytes[i + used]; used++
        }
        val mapped = cmap[code]
        when {
            mapped != null -> sb.append(mapped)
            // Codice non in mappa: carattere stampabile tenuto, resto scartato.
            step == 1 && bytes[i] in 32..126 -> sb.append(bytes[i].toChar())
        }
        i += used
    }
    return sb.toString()
}

private val numRe = Regex("""-?\d+(?:\.\d+)?""")

private class PageParse(val runs: List<PdfRun>, val fontsWithoutCmapUsed: Set<String>)

/** Scansione di UN flusso di contenuto: run di testo con posizione. */
private fun parseContentStream(content: String, fonts: Map<String, PdfFontInfo>): PageParse {
    val runs = mutableListOf<PdfRun>()
    val noCmapUsed = mutableSetOf<String>()
    var curX = 0.0
    var curY = 0.0
    var leading = 0.0
    var fontName: String? = null
    var i = 0
    val n = content.length

    fun currentFont(): PdfFontInfo? = fontName?.let { fonts[it] }
    fun emit(bytes: List<Int>) {
        val f = currentFont()
        if (f != null && f.cmap == null) noCmapUsed += (f.baseFont ?: f.resourceName)
        val text = decodeShown(bytes, f)
        if (text.isNotBlank()) runs += PdfRun(curX, curY, text)
    }
    // Dopo una stringa, l'operatore di mostra (Tj/TJ/'/") entro pochi token.
    fun shownAhead(from: Int): Boolean {
        if (from >= n) return false
        val ahead = content.substring(from, minOf(n, from + 12)).trimStart()
        return ahead.startsWith("Tj") || ahead.startsWith("TJ") ||
            ahead.startsWith("'") || ahead.startsWith("\"")
    }

    while (i < n) {
        val c = content[i]
        when {
            c == '(' -> {
                val sb = StringBuilder()
                var depth = 1
                var j = i + 1
                while (j < n && depth > 0) {
                    val ch = content[j]
                    if (ch == '\\' && j + 1 < n) { sb.append(ch); sb.append(content[j + 1]); j += 2; continue }
                    if (ch == '(') depth++
                    if (ch == ')') { depth--; if (depth == 0) { j++; break } }
                    sb.append(ch); j++
                }
                if (shownAhead(j)) emit(unescapePdfBytes(sb.toString()))
                i = j
            }
            c == '<' && i + 1 < n && content[i + 1] != '<' -> {
                val end = content.indexOf('>', i)
                if (end < 0) { i = n } else {
                    if (shownAhead(end + 1)) emit(hexBytes(content.substring(i + 1, end)))
                    i = end + 1
                }
            }
            c == '[' -> {
                // Array TJ: stringhe letterali/esadecimali + numeri di kerning.
                var j = i + 1
                val bytes = mutableListOf<Int>()
                var hasString = false
                while (j < n && content[j] != ']') {
                    when {
                        content[j] == '(' -> {
                            val sb = StringBuilder()
                            var depth = 1
                            var k = j + 1
                            while (k < n && depth > 0) {
                                val ch = content[k]
                                if (ch == '\\' && k + 1 < n) { sb.append(ch); sb.append(content[k + 1]); k += 2; continue }
                                if (ch == '(') depth++
                                if (ch == ')') { depth--; if (depth == 0) { k++; break } }
                                sb.append(ch); k++
                            }
                            bytes += unescapePdfBytes(sb.toString()); hasString = true; j = k
                        }
                        content[j] == '<' && j + 1 < n && content[j + 1] != '<' -> {
                            val end = content.indexOf('>', j)
                            if (end < 0) { j = n } else {
                                bytes += hexBytes(content.substring(j + 1, end)); hasString = true; j = end + 1
                            }
                        }
                        else -> j++
                    }
                }
                if (hasString && shownAhead(j + 1)) emit(bytes)
                i = j + 1
            }
            c == '/' -> {
                val m = Regex("""/([^\s/<>\[\]()]+)\s+(-?[\d.]+)\s+Tf""").find(content, i)
                if (m != null && m.range.first == i) {
                    fontName = m.groupValues[1]; i = m.range.last + 1
                } else i++
            }
            c.isDigit() || c == '-' -> {
                val rest = content.substring(i, minOf(n, i + 96))
                val tm = Regex("""^(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s+Tm""").find(rest)
                val td = Regex("""^(-?[\d.]+)\s+(-?[\d.]+)\s+Td""").find(rest)
                val tl = Regex("""^(-?[\d.]+)\s+TL""").find(rest)
                when {
                    tm != null -> {
                        curX = tm.groupValues[5].toDouble(); curY = tm.groupValues[6].toDouble()
                        i += tm.range.last + 1
                    }
                    td != null -> {
                        curX += td.groupValues[1].toDouble(); curY += td.groupValues[2].toDouble()
                        i += td.range.last + 1
                    }
                    tl != null -> { leading = tl.groupValues[1].toDouble(); i += tl.range.last + 1 }
                    else -> {
                        val nm = numRe.find(rest)
                        i += if (nm != null) nm.range.last + 1 else 1
                    }
                }
            }
            c == 'B' && content.startsWith("BT", i) -> { curX = 0.0; curY = 0.0; i += 2 }
            c == 'T' && content.startsWith("T*", i) -> { curY -= leading; i += 2 }
            else -> i++
        }
    }
    return PageParse(runs, noCmapUsed)
}

private class DocParse(val pages: List<List<PdfRun>>, val fontsWithoutCmapUsed: Set<String>)

private fun parseDoc(pdf: ByteArray): DocParse {
    val doc = loadDoc(pdf)
    val pages = mutableListOf<List<PdfRun>>()
    val noCmap = mutableSetOf<String>()
    // Flussi di contenuto in ordine di file: oggetti pagina e form con
    // operatori di testo; CMap e file font non contengono Tj/Tf utili.
    for (obj in doc.objects) {
        val stream = doc.decodedByObj[obj.num] ?: continue
        if (stream.contains("begincmap")) continue
        if (!stream.contains("Tj") && !stream.contains("TJ")) continue
        val parsed = parseContentStream(stream, doc.fontsByResource)
        noCmap += parsed.fontsWithoutCmapUsed
        if (parsed.runs.isNotEmpty()) pages += parsed.runs
    }
    return DocParse(pages, noCmap)
}

/**
 * Nomi (BaseFont) dei font che hanno MOSTRATO testo senza avere una
 * /ToUnicode CMap: il loro testo e' letto in Latin-1 e va dichiarato
 * nel riepilogo di import (mai testo inventato).
 */
fun pdfFontsWithoutToUnicode(pdf: ByteArray): List<String> =
    parseDoc(pdf).fontsWithoutCmapUsed.sorted()

/** Run di testo con posizione, da tutti i flussi di contenuto. */
fun pdfTextRuns(pdf: ByteArray): List<PdfRun> = pdfTextRunsByPage(pdf).flatten()

/**
 * Run raggruppate per flusso/pagina: le coordinate ripartono a ogni
 * pagina, quindi pagine diverse NON vanno mai fuse.
 */
fun pdfTextRunsByPage(pdf: ByteArray): List<List<PdfRun>> = parseDoc(pdf).pages

/**
 * Testo per righe: run raggruppate per y (tolleranza 2pt), righe
 * dall'alto (y decrescente), run da sinistra (x crescente), unite
 * da uno spazio. Pagine in ordine di flusso.
 */
fun extractPdfText(pdf: ByteArray): String {
    val pages = pdfTextRunsByPage(pdf)
    if (pages.isEmpty()) return ""
    return pages.joinToString("\n") { runs ->
        val lines = mutableListOf<Pair<Double, List<PdfRun>>>()
        for (run in runs.sortedByDescending { it.y }) {
            val existing = lines.indexOfFirst { kotlin.math.abs(it.first - run.y) <= 2.0 }
            if (existing >= 0) lines[existing] = lines[existing].first to (lines[existing].second + run)
            else lines += run.y to listOf(run)
        }
        lines.joinToString("\n") { (_, rs) ->
            // Colonne lontane sulla stessa riga restano distinte con « | ».
            val sorted = rs.sortedBy { it.x }
            val sb = StringBuilder()
            var prevEnd = -1.0
            for (r in sorted) {
                if (sb.isNotEmpty()) sb.append(if (prevEnd >= 0 && r.x - prevEnd > 100.0) " | " else " ")
                sb.append(r.text.trim())
                prevEnd = r.x + r.text.length * 4.0
            }
            sb.toString().trim()
        }
    }.replace(Regex("""[ \t]+"""), " ")
}
