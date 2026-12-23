import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import java.util.concurrent.CancellationException

/** Simulazione host dell'eccezione del guasto reale (nome e natura: RuntimeException). */
class NetworkOnMainThreadException(message: String) : RuntimeException(message)

fun check406(cond: Boolean, msg: String) {
    if (!cond) throw AssertionError("RawCrashGuard406Check FAILED: $msg")
}

fun main() {
    // (1) L'eccezione del guasto (rete sul thread principale) diventa
    // un esito fallito DICHIARATO: mai build, mai persistenza, tipo e
    // messaggio nel dettaglio, «nessuna uscita silenziosa» dichiarato.
    val boom = NetworkOnMainThreadException("app attempted to access network on main thread")
    val result = GoogleHealthRawCrashGuard.guardedFailureResult(boom)
    check406(result.state == GoogleHealthRawReadState.NETWORK_ERROR, "stato NETWORK_ERROR")
    check406(result.build == null, "build nulla: nessuna persistenza da un giro guasto")
    check406(result.summary.contains("NetworkOnMainThreadException"), "tipo nel riepilogo")
    check406(result.summary.contains("nessuna uscita silenziosa"), "dichiarazione onesta")
    check406(result.failure?.detail == result.summary, "dettaglio coerente col riepilogo")
    check406(!result.sourceConnectedDeclared, "fonte mai dichiarata collegata da un guasto")

    // (2) La cancellazione NON e' un guasto: va rilanciata, mai ridotta a esito.
    check406(GoogleHealthRawCrashGuard.isCancellation(CancellationException("stop")), "cancellazione riconosciuta")
    check406(!GoogleHealthRawCrashGuard.isCancellation(boom), "runtime non e' cancellazione")

    // (3) Messaggio ripulito: una riga, troncato al tetto dichiarato.
    val long = RuntimeException("errore\ncon a-capo " + "x".repeat(500))
    val msg = GoogleHealthRawCrashGuard.exceptionMessage(long)
    check406(!msg.contains("\n"), "messaggio su una riga")
    check406(msg.length <= GoogleHealthRawCrashGuard.MAX_MESSAGE_CHARS + 1, "messaggio troncato al tetto")
    check406(GoogleHealthRawCrashGuard.exceptionMessage(RuntimeException())
        .contains("nessun messaggio"), "messaggio assente dichiarato")

    // (4) Registro crash: round-trip con caratteri speciali, parse tollerante.
    val record = GoogleHealthRawCrashGuard.crashRecord(boom, "main", 1_766_000_000_000L)
    check406(record.type == "NetworkOnMainThreadException", "tipo nel record")
    val ser = GoogleHealthRawCrashGuard.serializeCrashRecord(record)
    check406(GoogleHealthRawCrashGuard.parseCrashRecord(ser) == record, "round-trip record")
    val tricky = record.copy(message = "a|b%c\nd")
    check406(
        GoogleHealthRawCrashGuard.parseCrashRecord(
            GoogleHealthRawCrashGuard.serializeCrashRecord(tricky)) == tricky,
        "round-trip con | % e a-capo")
    check406(GoogleHealthRawCrashGuard.parseCrashRecord(null) == null, "null = nessun record")
    check406(GoogleHealthRawCrashGuard.parseCrashRecord("guasto") == null, "formato guasto = nessun record")
    check406(GoogleHealthRawCrashGuard.parseCrashRecord("0|main|X|m") == null, "istante 0 = nessun record")
    check406(GoogleHealthRawCrashGuard.crashRecordText(null) == null, "testo null senza record")
    val text = GoogleHealthRawCrashGuard.crashRecordText(record)
    check406(text != null && text.contains("Crash registrato") && text.contains("NetworkOnMainThreadException"),
        "testo Diagnostica col tipo reale")
    println("RawCrashGuard406Check OK")
}
