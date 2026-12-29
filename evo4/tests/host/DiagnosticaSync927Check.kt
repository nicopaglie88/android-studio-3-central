import it.evoluzione.evo4.ui.diagnostica.diagnosticSyncStatusText
import it.evoluzione.evo4.ui.diagnostica.parseLastSyncAppliedAt
import it.evoluzione.evo4.ui.diagnostica.serializeLastSyncAppliedAt

/**
 * Lotto 927 (A8/T6-42, dossier unico): regressione PRIMA della correzione.
 * Caso reale (chat 6, collaudo 1118): Diagnostica dichiara «ultimo
 * aggiornamento 2026-12-21» (data dell'ultima riga change_log) mentre i
 * giri di aggiornamento sul dispositivo sono quotidiani e riusciti.
 * La marca vera e' l'istante dell'ultimo giro completato su questo
 * dispositivo, persistito in locale.
 */
fun main() {
    // 2026-12-29 17:05 Europe/Rome = 16:05 UTC
    val appliedMillis = java.time.ZonedDateTime.of(
        2026, 12, 29, 17, 5, 0, 0, java.time.ZoneId.of("Europe/Rome"),
    ).toInstant().toEpochMilli()

    // 1) Marca presente: vince lei, con data e ora locali; la data del
    //    watermark (2026-12-21) NON deve comparire come aggiornamento.
    val withMark = diagnosticSyncStatusText(appliedMillis, 533L, "2026-12-21T08:00:00Z")
    check(withMark != null && withMark.contains("29/12/2026") && withMark.contains("17:05")) {
        "marca applicata: atteso 29/12/2026 17:05, ottenuto: $withMark"
    }
    check(!withMark.contains("2026-12-21")) { "la data watermark non deve passare per aggiornamento: $withMark" }

    // 2) Marca assente ma sync applicata in passato (watermark > 0):
    //    ripiego onesto che dichiara COSA e' quella data.
    val fallback = diagnosticSyncStatusText(0L, 533L, "2026-12-21T08:00:00Z")
    check(fallback != null && fallback.contains("2026-12-21") && fallback.contains("modifica")) {
        "ripiego: la data watermark va dichiarata come ultima modifica ricevuta, ottenuto: $fallback"
    }

    // 3) Nessuna marca e nessun watermark: nessuna sync, null onesto.
    check(diagnosticSyncStatusText(0L, 0L, null) == null) { "senza sync deve tornare null" }
    check(diagnosticSyncStatusText(-5L, 0L, "2026-12-21") == null) { "marca non valida = assente" }

    // 4) Serializzazione della marca: roundtrip e parse tollerante.
    check(parseLastSyncAppliedAt(serializeLastSyncAppliedAt(appliedMillis)) == appliedMillis) {
        "roundtrip marca fallito"
    }
    check(serializeLastSyncAppliedAt(0L).isEmpty()) { "marca zero = nessuna serializzazione" }
    check(parseLastSyncAppliedAt(null) == 0L && parseLastSyncAppliedAt("guasto") == 0L) {
        "parse tollerante: contenuto ignoto = marca assente"
    }

    println("DiagnosticaSync927Check OK")
}
