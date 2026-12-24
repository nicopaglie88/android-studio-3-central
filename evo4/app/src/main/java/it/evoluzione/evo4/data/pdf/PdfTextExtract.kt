package it.evoluzione.evo4.data.pdf

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * Estrattore di testo EMBEDDED da PDF (lotto 495) — logica pura
 * (solo java.util.zip), verificabile su host anche sul PDF reale.
 *
 * Via scelta dopo sonda sul campo (2026-12-24): i PDF scheda di Nicola
 * (generati con flussi FlateDecode e operatori Tj) contengono il testo
 * incorporato; estrarlo e' esatto, mentre renderizzare le pagine e
 * passarcele in OCR perderebbe caratteri come le pause (150'').
 *
 * Come funziona: trova i blocchi stream/endstream, prova la
 * decompressione zlib, raccoglie le run di testo «x y Td ... (testo) Tj»
 * (e i Tj senza Td come continuazione), raggruppa le run per riga
 * (stessa y entro 2pt), ordina le righe dall'alto e le run da sinistra.
 * Decodifica: escape PDF \( \) \\ e ottali \ddd, byte in Latin-1
 * (WinAnsi dei generatori comuni).
 *
 * Limiti dichiarati: PDF senza testo embedded (scansioni) danno testo
 * vuoto o quasi -> il chiamante lo dichiara e NON inventa una scheda;
 * operatori TJ con kerning numerico sono gestiti solo come testo
 * concatenato della stessa run.
 */
data class PdfRun(val x: Double, val y: Double, val text: String)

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

/** Tutti i flussi decompressi (o leggibili in chiaro) del PDF, in ordine. */
fun pdfContentStreams(pdf: ByteArray): List<String> {
    val raw = String(pdf, Charsets.ISO_8859_1)
    val streams = mutableListOf<String>()
    var idx = 0
    while (true) {
        val s = raw.indexOf("stream", idx)
        if (s < 0) break
        var start = s + 6
        if (start < raw.length && raw[start] == '\r') start++
        if (start < raw.length && raw[start] == '\n') start++
        val e = raw.indexOf("endstream", start)
        if (e < 0) break
        val inflated = inflateOrNull(pdf, start, e)
        streams += String(inflated ?: pdf.copyOfRange(start, e), Charsets.ISO_8859_1)
        idx = e + 9
    }
    return streams
}

private fun unescapePdfString(s: String): String {
    val out = StringBuilder()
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
                    out.append(code.toChar())
                    i = j
                }
                n == 'n' -> { out.append('\n'); i += 2 }
                n == 'r' -> { out.append('\r'); i += 2 }
                n == 't' -> { out.append('\t'); i += 2 }
                else -> { out.append(n); i += 2 }
            }
        } else {
            out.append(c); i++
        }
    }
    return out.toString()
}

/** Estrae le stringhe letterali «(...)» gestendo parentesi escaped e annidate semplici. */
private fun literalStrings(content: String): List<Pair<Int, String>> {
    val result = mutableListOf<Pair<Int, String>>()
    var i = 0
    while (i < content.length) {
        if (content[i] == '(') {
            val sb = StringBuilder()
            var depth = 1
            var j = i + 1
            while (j < content.length && depth > 0) {
                val c = content[j]
                if (c == '\\' && j + 1 < content.length) { sb.append(c); sb.append(content[j + 1]); j += 2; continue }
                if (c == '(') depth++
                if (c == ')') { depth--; if (depth == 0) { j++; break } }
                sb.append(c); j++
            }
            result += i to unescapePdfString(sb.toString())
            i = j
        } else i++
    }
    return result
}

private val tdRegex = Regex("""(-?\d+(?:\.\d+)?)\s+(-?\d+(?:\.\d+)?)\s+Td""")

/** Run di testo con posizione, da UN flusso di contenuto (= una pagina). */
fun pdfTextRuns(pdf: ByteArray): List<PdfRun> = pdfTextRunsByPage(pdf).flatten()

/**
 * Run raggruppate per flusso/pagina: le coordinate Td ripartono a ogni
 * pagina, quindi pagine diverse NON vanno mai fuse (sul PDF reale a 2
 * pagine le righe con la stessa y si fondevano in righe doppie).
 */
fun pdfTextRunsByPage(pdf: ByteArray): List<List<PdfRun>> {
    val pages = mutableListOf<List<PdfRun>>()
    for (stream in pdfContentStreams(pdf)) {
        val runs = mutableListOf<PdfRun>()
        val literals = literalStrings(stream)
        if (literals.isEmpty()) continue
        val tds = tdRegex.findAll(stream).toList()
        var curX = 0.0
        var curY = 0.0
        var tdIdx = 0
        for ((pos, text) in literals) {
            while (tdIdx < tds.size && tds[tdIdx].range.first < pos) {
                curX = tds[tdIdx].groupValues[1].toDouble()
                curY = tds[tdIdx].groupValues[2].toDouble()
                tdIdx++
            }
            // Solo le letterali seguite da Tj/TJ sono testo mostrato.
            val after = stream.substring(pos, minOf(stream.length, pos + 4000))
            val shownAt = after.indexOf("Tj").let { tj ->
                val tjArr = after.indexOf("TJ")
                when {
                    tj < 0 -> tjArr
                    tjArr < 0 -> tj
                    else -> minOf(tj, tjArr)
                }
            }
            // La letterale e' «mostrata» se un Tj/TJ compare prima della prossima letterale.
            val nextLit = after.indexOf('(', 1)
            if (shownAt >= 0 && (nextLit < 0 || shownAt < nextLit + 200)) {
                if (text.isNotBlank()) runs += PdfRun(curX, curY, text)
            }
        }
        if (runs.isNotEmpty()) pages += runs
    }
    return pages
}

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
            // Colonne lontane sulla stessa riga (es. nota a destra
            // dell'intestazione giornata) restano distinte con « | ».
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
