import it.evoluzione.evo4.data.googlehealth.RawReadGateInput
import it.evoluzione.evo4.data.googlehealth.RawReadGatePhase
import it.evoluzione.evo4.data.googlehealth.RawReadRoundTrip
import it.evoluzione.evo4.data.googlehealth.buildRawReadGate

/**
 * Verifica host del cancello del giro di lettura reale grezzi
 * (passo 350, fronte 1): la lettura e' dichiarabile SOLO con chiave
 * cablata + policy applicata-verificata + token utente + giro reale
 * OK con conteggio righe coerente; dichiarazioni incoerenti (giro OK
 * senza anelli precedenti, righe negative/assenti) rifiutate e
 * conteggiate; fallimento dichiarato con dettaglio resta fallimento.
 */
fun main() {
    // Nessun anello: chiave assente.
    val none = buildRawReadGate(RawReadGateInput(false, false, false))
    check(none.phase == RawReadGatePhase.CHIAVE_ASSENTE && !none.declaredReadable && none.rejectedCount == 0) { "vuoto: $none" }

    // Chiave senza policy verificata.
    val noPolicy = buildRawReadGate(RawReadGateInput(true, false, true))
    check(noPolicy.phase == RawReadGatePhase.POLICY_NON_VERIFICATA && !noPolicy.declaredReadable) { "senza policy: $noPolicy" }

    // Stato reale 2026-12-23: chiave+policy ok, utente assente -> giro non eseguibile.
    val noUser = buildRawReadGate(RawReadGateInput(true, true, false))
    check(noUser.phase == RawReadGatePhase.UTENTE_ASSENTE && !noUser.declaredReadable) { "senza utente: $noUser" }
    check(noUser.statusText.contains("nessun utente autenticato")) { "testo senza utente: ${noUser.statusText}" }

    // Tutti gli anelli, giro non ancora eseguito: NON dichiarabile.
    val noTrip = buildRawReadGate(RawReadGateInput(true, true, true))
    check(noTrip.phase == RawReadGatePhase.GIRO_NON_ESEGUITO && !noTrip.declaredReadable) { "senza giro: $noTrip" }

    // Giro fallito con dettaglio: resta fallito, nessun rifiuto.
    val failed = buildRawReadGate(RawReadGateInput(true, true, true, RawReadRoundTrip.FAILED, null, "HTTP 403 RLS"))
    check(failed.phase == RawReadGatePhase.GIRO_FALLITO && !failed.declaredReadable && failed.rejectedCount == 0) { "fallito: $failed" }
    check(failed.statusText.contains("403")) { "fallito dichiara dettaglio: ${failed.statusText}" }

    // Giro fallito senza dettaglio: conteggiato come dichiarazione debole.
    val failedBare = buildRawReadGate(RawReadGateInput(true, true, true, RawReadRoundTrip.FAILED))
    check(failedBare.phase == RawReadGatePhase.GIRO_FALLITO && failedBare.rejectedCount == 1) { "fallito senza dettaglio: $failedBare" }

    // Giro OK coerente: unico caso dichiarabile.
    val ok = buildRawReadGate(RawReadGateInput(true, true, true, RawReadRoundTrip.OK, 128))
    check(ok.phase == RawReadGatePhase.LETTURA_DICHIARABILE && ok.declaredReadable && ok.rejectedCount == 0) { "ok: $ok" }
    check(ok.statusText.contains("128 righe")) { "ok dichiara righe: ${ok.statusText}" }

    // Giro OK dichiarato senza utente: incoerente, rifiutato, fase utente assente.
    val cheat = buildRawReadGate(RawReadGateInput(true, true, false, RawReadRoundTrip.OK, 128))
    check(cheat.phase == RawReadGatePhase.UTENTE_ASSENTE && !cheat.declaredReadable && cheat.rejectedCount == 1) { "giro senza utente: $cheat" }

    // Giro OK con righe negative o assenti: rifiutato, torna giro non eseguito.
    val neg = buildRawReadGate(RawReadGateInput(true, true, true, RawReadRoundTrip.OK, -1))
    check(neg.phase == RawReadGatePhase.GIRO_NON_ESEGUITO && neg.rejectedCount == 1) { "righe negative: $neg" }
    val missing = buildRawReadGate(RawReadGateInput(true, true, true, RawReadRoundTrip.OK, null))
    check(missing.phase == RawReadGatePhase.GIRO_NON_ESEGUITO && missing.rejectedCount == 1) { "righe assenti: $missing" }

    println("GoogleHealthRawReadGateCheck OK")
}
