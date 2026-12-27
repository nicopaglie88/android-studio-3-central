import it.evoluzione.evo4.ui.diagnostica.*

/**
 * E66 (lotto 801, T6-13): i fatti Diagnostica sync/fonti nascono dai dati
 * locali reali — watermark applicato e fonti distinte presenti negli
 * snapshot — mai piu' «mai eseguita»/«nessuna fonte» con dati vivi.
 * Onesta': una fonte e' dichiarata «dati presenti su questo dispositivo»,
 * mai «collegata» oltre il dato.
 */
fun main() {
    // Watermark zero = sync mai applicata su questo dispositivo: null onesto.
    check(diagnosticSyncStatusText(0L, "") == null) { "watermark 0 = null" }
    check(diagnosticSyncStatusText(-1L, "2026-12-27") == null) { "watermark negativo = null" }
    // Watermark reale: testo con data del watermark, senza valori di salute.
    val t = diagnosticSyncStatusText(533L, "2026-12-27T06:45:00Z")
    check(t != null && t.contains("2026-12-27")) { "sync: data watermark presente: $t" }
    check(t != null && !t.contains("533")) { "sync: id change_log non esposto: $t" }
    // Data assente ma id presente: sync dichiarata senza data inventata.
    val t2 = diagnosticSyncStatusText(10L, "")
    check(t2 != null && t2.contains("eseguita")) { "sync senza data dichiarata onesta: $t2" }

    // Fonti: distinte, ordinate, etichette umane, mai «collegata».
    val srcs = diagnosticSourceStatusTexts(listOf("google_health", "health_connect", "google_health", "zepp"))
    check(srcs.size == 3) { "fonti distinte: $srcs" }
    check(srcs.any { it.startsWith("Google Health") }) { "etichetta Google Health: $srcs" }
    check(srcs.any { it.startsWith("Health Connect") }) { "etichetta Health Connect: $srcs" }
    check(srcs.any { it.startsWith("Bilancia Zepp") }) { "etichetta Zepp: $srcs" }
    check(srcs.all { it.contains("dati presenti") && !it.contains("collegat") }) { "onesta' presenza: $srcs" }
    // Fonte ignota: dichiarata col suo nome grezzo, mai nascosta.
    val unk = diagnosticSourceStatusTexts(listOf("fitbit"))
    check(unk.size == 1 && unk[0].contains("Fitbit")) { "fonte fitbit etichettata: $unk" }
    check(diagnosticSourceStatusTexts(emptyList()).isEmpty()) { "nessuna fonte = lista vuota onesta" }

    // Anteprima con i fatti cablati: righe reali, non i vuoti falsi.
    val lines = previewLines(
        DiagnosticFacts("1.0", 1025L, "15", 35, syncStatusText = t, sourceStatusTexts = srcs),
        crashEnabled = false, crashEventCount = 0)
    check(lines.any { it.startsWith("Sync: ") && !it.contains("mai eseguita") }) { "anteprima sync reale: $lines" }
    check(lines.count { it.startsWith("Fonte:") } == 3) { "anteprima fonti reali: $lines" }
    println("DiagnosticaFontiE66Check OK")
}
