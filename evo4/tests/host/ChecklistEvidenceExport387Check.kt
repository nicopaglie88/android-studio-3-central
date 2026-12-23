import it.evoluzione.evo4.ui.evoluzione.*
import it.evoluzione.evo4.data.googlehealth.*

fun main() {
    // Artefatto: costruito da indice reale, deterministico, checksum riverificabile
    val state = buildDeviceChecklist(ChecklistEvidence(hcImportOk = true, rawReadOk = true, freshnessRealOk = true, localDataPresent = true))
    val exp = buildChecklistEvidenceExport(state)
    check(exp.itemCount == 6 && exp.text.contains("INC-09") && exp.text.contains("Nessuna voce dichiarata superata"), "artefatto con 6 voci e avvertenza")
    check(verifyChecklistEvidenceExport(exp), "checksum riverificato")
    check(buildChecklistEvidenceExport(state).sha256Hex == exp.sha256Hex, "artefatto deterministico")
    val tampered = exp.copy(text = exp.text + "x")
    check(!verifyChecklistEvidenceExport(tampered), "artefatto alterato rifiutato")
    check(!verifyChecklistEvidenceExport(exp.copy(itemCount = 0)), "zero voci mai valido")
    // Derivazione INC-12: artefatto ok -> tracciabilita dichiarata, voce resta parziale nell'indice
    val dOk = deriveTraceabilityArtifactDetail(true, true, 6, 4)
    check(dOk.contains("artefatto delle prove costruito") && dOk.contains("resta parziale"), "artefatto ok dichiarato, parziale onesto")
    val dBad = deriveTraceabilityArtifactDetail(true, false, 6, 4)
    check(dBad.contains("NON riverificato") && dBad.contains("non dichiarata"), "checksum non riverificato nominato")
    val dNone = deriveTraceabilityArtifactDetail(false, false, 0, 2)
    check(dNone.contains("2 evidenze reali") && dNone.contains("non costruito"), "senza artefatto vale 386 col pezzo nominato")
    val st = buildDeviceChecklist(ChecklistEvidence(traceabilityDetail = dOk))
    check(st.items.first { it.code.startsWith("INC-12") }.readiness == ChecklistReadiness.PARZIALE, "INC-12 mai promossa dall'artefatto")
    // Cancello grezzi (passo 350) alimentato dai fatti: fasi oneste
    val g0 = buildRawReadGate(RawReadGateInput(keyWired = false, policyAppliedVerified = true, userTokenPresent = false))
    check(g0.phase == RawReadGatePhase.CHIAVE_ASSENTE && !g0.declaredReadable, "chiave assente")
    val g1 = buildRawReadGate(RawReadGateInput(keyWired = true, policyAppliedVerified = true, userTokenPresent = false))
    check(g1.phase == RawReadGatePhase.UTENTE_ASSENTE, "utente assente")
    val g2 = buildRawReadGate(RawReadGateInput(keyWired = true, policyAppliedVerified = true, userTokenPresent = true))
    check(g2.phase == RawReadGatePhase.GIRO_NON_ESEGUITO && !g2.declaredReadable, "giro non eseguito non dichiara")
    val g3 = buildRawReadGate(RawReadGateInput(keyWired = true, policyAppliedVerified = true, userTokenPresent = true, roundTrip = RawReadRoundTrip.OK, roundTripRows = 120))
    check(g3.phase == RawReadGatePhase.LETTURA_DICHIARABILE && g3.declaredReadable && g3.statusText.contains("120 righe"), "giro OK dichiara con righe")
    val g4 = buildRawReadGate(RawReadGateInput(keyWired = true, policyAppliedVerified = true, userTokenPresent = true, roundTrip = RawReadRoundTrip.FAILED, roundTripDetail = "RLS 401"))
    check(g4.phase == RawReadGatePhase.GIRO_FALLITO && g4.statusText.contains("RLS 401"), "giro fallito col dettaglio")
    val g5 = buildRawReadGate(RawReadGateInput(keyWired = true, policyAppliedVerified = true, userTokenPresent = false, roundTrip = RawReadRoundTrip.OK, roundTripRows = 5))
    check(g5.phase == RawReadGatePhase.UTENTE_ASSENTE && g5.rejectedCount == 1, "giro incoerente rifiutato e conteggiato")
    println("ChecklistEvidenceExport387Check OK")
}
