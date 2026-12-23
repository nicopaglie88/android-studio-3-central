import it.evoluzione.evo4.ui.evoluzione.ChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.ChecklistReadiness
import it.evoluzione.evo4.ui.evoluzione.buildDeviceChecklist
import it.evoluzione.evo4.ui.evoluzione.deviceChecklistText

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Nessuna evidenza: tutto in attesa, INC-12 parziale, zero «superate».
    val none = buildDeviceChecklist(ChecklistEvidence())
    check(none.readyCount == 0 && none.waitingCount == 5 && none.partialCount == 1, "conteggi vuoto: $none")
    check(none.items.size == 6, "sei voci trattabili")
    check(none.items.none { it.code.startsWith("INC-02") || it.code.startsWith("INC-05") }, "legacy non applicabili mai incluse")
    check(none.summaryText.contains("nessuna voce dichiarata superata"), "riepilogo onesto")

    // Evidenze complete: tutti i prerequisiti ok.
    val full = buildDeviceChecklist(ChecklistEvidence(true, true, true, true, true, true))
    check(full.readyCount == 5 && full.waitingCount == 0 && full.partialCount == 1, "conteggi pieno: $full")
    check(full.items.first { it.code == "INC-09" }.readiness == ChecklistReadiness.PREREQUISITO_OK, "INC-09 ok con HC+grezzi")
    check(full.items.first { it.code == "INC-01" }.subject.contains("OTA"), "INC-01 soggetto reale OTA")
    check(full.items.first { it.code == "INC-10" }.subject.contains("Allegati"), "INC-10 soggetto reale Allegati")

    // Solo grezzi: INC-09 in attesa e nomina il pezzo mancante (HC).
    val rawOnly = buildDeviceChecklist(ChecklistEvidence(rawReadOk = true))
    val inc09 = rawOnly.items.first { it.code == "INC-09" }
    check(inc09.readiness == ChecklistReadiness.IN_ATTESA && inc09.detail.contains("HC=manca"), "INC-09 nomina il mancante: ${inc09.detail}")
    check(rawOnly.items.first { it.code == "INC-01" }.readiness == ChecklistReadiness.IN_ATTESA, "INC-01 in attesa senza build successiva")

    // Testo vista: contiene codici e il dettaglio parziale INC-12.
    val text = deviceChecklistText(ChecklistEvidence())
    check(text.contains("INC-12 (parte)") && text.contains("resta fuori da questa preparazione"), "testo con parte INC-12 dichiarata")
    println("DeviceChecklist383Check OK")
}
