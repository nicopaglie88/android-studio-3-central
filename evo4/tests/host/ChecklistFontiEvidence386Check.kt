import it.evoluzione.evo4.ui.evoluzione.*

fun main() {
    // INC-09: tutti e tre i giri reali -> ok, nessun dettaglio mancante
    val full = deriveFontiChecklistEvidence(true, true, true)
    check(full.ok && full.missingDetail == null, "tre giri reali = INC-09 ok")
    // INC-09: freschezza mancante nominata anche con HC+grezzi ok (il ripiego 383 avrebbe detto ok)
    val noFresh = deriveFontiChecklistEvidence(true, true, false)
    check(!noFresh.ok && noFresh.missingDetail!!.contains("freschezza"), "freschezza mancante nominata")
    check(noFresh.missingDetail!!.contains("dichiarate a mano"), "freschezza dichiarata mai conta")
    // INC-09: tutto mancante -> tre pezzi nominati
    val none = deriveFontiChecklistEvidence(false, false, false)
    check(!none.ok && none.missingDetail!!.contains("Health Connect") && none.missingDetail!!.contains("grezzi") && none.missingDetail!!.contains("freschezza"), "tre mancanti nominati")
    // INC-12: zero evidenze = guscio vuoto dichiarato; mai promossa
    check(deriveTraceabilityChecklistDetail(0).contains("nessuna evidenza reale"), "zero evidenze dichiarato")
    check(deriveTraceabilityChecklistDetail(1).contains("1 evidenza reale"), "una evidenza contata")
    check(deriveTraceabilityChecklistDetail(5).contains("5 evidenze reali"), "cinque evidenze contate")
    check(deriveTraceabilityChecklistDetail(-2).contains("nessuna evidenza reale"), "negativo = zero dichiarato")
    // Integrazione indice: derivazione negativa VINCE sul ripiego 383 (HC+grezzi true)
    val st = buildDeviceChecklist(ChecklistEvidence(
        hcImportOk = true, rawReadOk = true, freshnessRealOk = false,
        inc09Ok = noFresh.ok, inc09MissingDetail = noFresh.missingDetail,
        traceabilityDetail = deriveTraceabilityChecklistDetail(2),
    ))
    val inc09 = st.items.first { it.code == "INC-09" }
    check(inc09.readiness == ChecklistReadiness.IN_ATTESA && inc09.detail.contains("freschezza"), "INC-09 negativa vince sul ripiego")
    val inc12 = st.items.first { it.code.startsWith("INC-12") }
    check(inc12.readiness == ChecklistReadiness.PARZIALE && inc12.detail.contains("2 evidenze reali"), "INC-12 resta parziale col conteggio reale")
    // Integrazione: derivazione piena -> INC-09 ok col nuovo testo
    val st2 = buildDeviceChecklist(ChecklistEvidence(
        hcImportOk = true, rawReadOk = true, freshnessRealOk = true,
        inc09Ok = full.ok, inc09MissingDetail = full.missingDetail,
    ))
    check(st2.items.first { it.code == "INC-09" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-09 ok con tre giri")
    // Ripiego 383 invariato senza derivazione
    val st3 = buildDeviceChecklist(ChecklistEvidence(hcImportOk = true, rawReadOk = true))
    check(st3.items.first { it.code == "INC-09" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "ripiego 383 invariato")
    check(st3.items.first { it.code.startsWith("INC-12") }.detail.contains("resta fuori da questa preparazione"), "testo INC-12 383 invariato senza derivazione")
    println("ChecklistFontiEvidence386Check OK")
}
