package it.evoluzione.evo4.ui.prove

/**
 * Logica pura della PRONTEZZA DICHIARATA AL COLLAUDO SU DISPOSITIVO
 * (passo 344, fronte 4, seconda sotto-area).
 * - aggrega SOLI prerequisiti dichiarati soddisfatti dal chiamante
 *   (voce + id prerequisito del piano): una voce e' «pronta» solo se
 *   TUTTI i suoi prerequisiti del piano risultano dichiarati;
 * - prerequisito fuori dal piano della voce rifiutato conteggiato,
 *   mai mappato a un prerequisito simile; voce fuori piano rifiutata
 *   conteggiata; duplicato esatto rifiutato conteggiato;
 * - la prontezza DICHIARATA non e' un collaudo: nessuna voce risulta
 *   mai superata da questa logica (testedCount resta 0 per
 *   costruzione) e lo stato lo dichiara in ogni riga;
 * - la sessione e' dichiarata pronta solo se ogni voce del piano e'
 *   pronta e non c'e' stato alcun rifiuto; anche allora restano da
 *   eseguire i passi reali sul dispositivo concordato.
 */

data class DeclaredPrerequisite(
    val itemId: String,
    val prerequisiteId: String,
)

data class DeviceTestItemReadiness(
    val itemId: String,
    val declaredPrerequisites: List<String>,
    val missingPrerequisites: List<String>,
    val ready: Boolean,
    val statusText: String,
)

data class DeviceTestReadinessState(
    val items: List<DeviceTestItemReadiness>,
    val planItems: Int,
    val readyItems: Int,
    val unknownItemRejected: Int,
    val unknownPrerequisiteRejected: Int,
    val duplicateRejected: Int,
    /** Per costruzione: la prontezza dichiarata non collauda nessuna voce. */
    val testedCount: Int = 0,
    val sessionDeclaredReady: Boolean,
    val statusText: String,
)

fun buildDeviceTestReadinessState(
    declared: List<DeclaredPrerequisite>,
): DeviceTestReadinessState {
    val planByItem = DeviceTestPlan.associateBy { it.itemId }
    var unknownItemRejected = 0
    var unknownPrerequisiteRejected = 0
    var duplicateRejected = 0
    val accepted = ArrayList<DeclaredPrerequisite>()
    val seen = HashSet<Pair<String, String>>()
    for (d in declared) {
        val itemId = d.itemId.trim()
        val plan = planByItem[itemId]
        if (plan == null) { unknownItemRejected++; continue }
        val prereqId = d.prerequisiteId.trim()
        if (prereqId !in plan.prerequisiteIds) { unknownPrerequisiteRejected++; continue }
        if (!seen.add(itemId to prereqId)) { duplicateRejected++; continue }
        accepted.add(DeclaredPrerequisite(itemId, prereqId))
    }

    val byItem = accepted.groupBy { it.itemId }
    val items = DeviceTestPlan.map { plan ->
        val declaredIds = byItem[plan.itemId].orEmpty().map { it.prerequisiteId }
        val missing = plan.prerequisiteIds.filter { it !in declaredIds }
        DeviceTestItemReadiness(
            itemId = plan.itemId,
            declaredPrerequisites = declaredIds,
            missingPrerequisites = missing,
            ready = missing.isEmpty(),
            statusText = if (missing.isEmpty())
                "Voce ${plan.itemId}: prerequisiti TUTTI dichiarati (${declaredIds.size}/${plan.prerequisiteIds.size}), pronta da eseguire sul dispositivo concordato, NON ancora collaudata"
            else
                "Voce ${plan.itemId}: prerequisiti dichiarati ${declaredIds.size}/${plan.prerequisiteIds.size}, mancanti dichiarati: ${missing.joinToString(", ")}, NON pronta e mai presunta collaudata",
        )
    }
    val readyItems = items.count { it.ready }
    val sessionReady = items.isNotEmpty() && readyItems == items.size &&
        unknownItemRejected == 0 && unknownPrerequisiteRejected == 0 && duplicateRejected == 0

    val statusText = buildString {
        append("Prontezza al collaudo su dispositivo dai soli prerequisiti dichiarati: voci pronte $readyItems/${items.size}, voci collaudate 0 (la prontezza non e' un collaudo)")
        val notReady = items.filter { !it.ready }.map { it.itemId }
        if (notReady.isNotEmpty()) append("; voci non pronte: ${notReady.joinToString(", ")}")
        if (unknownItemRejected > 0) append("; $unknownItemRejected prerequisiti con voce fuori piano rifiutati")
        if (unknownPrerequisiteRejected > 0) append("; $unknownPrerequisiteRejected prerequisiti fuori dal piano della voce rifiutati")
        if (duplicateRejected > 0) append("; $duplicateRejected prerequisiti duplicati rifiutati (vale la prima dichiarazione)")
        append(if (sessionReady) "; sessione DICHIARATA pronta: restano da eseguire i passi reali sul dispositivo concordato"
        else "; sessione dichiarata NON pronta")
        append("; nessuna voce e' eseguibile nei run automatici (Samsung personale solo per collaudi concordati)")
    }
    return DeviceTestReadinessState(
        items = items, planItems = items.size, readyItems = readyItems,
        unknownItemRejected = unknownItemRejected,
        unknownPrerequisiteRejected = unknownPrerequisiteRejected,
        duplicateRejected = duplicateRejected,
        testedCount = 0, sessionDeclaredReady = sessionReady,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante ----------

/** Una riga per prerequisito dichiarato soddisfatto: voce|prerequisito. Il piano NON viene serializzato: lo dichiara il codice. */
fun serializeDeclaredPrerequisites(declared: List<DeclaredPrerequisite>): String =
    declared.joinToString("\n") { "${it.itemId}|${it.prerequisiteId}" }

/**
 * Parse tollerante: righe corrotte o con id vuoti saltate, mai
 * corrette ne' mappate; voce/prerequisito fuori piano e duplicati
 * restano e li conta buildDeviceTestReadinessState.
 */
fun parseDeclaredPrerequisites(raw: String?): List<DeclaredPrerequisite> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredPrerequisite>()
    for (line in raw.split("\n")) {
        val f = line.split("|")
        if (f.size != 2) continue
        val itemId = f[0].trim()
        val prereqId = f[1].trim()
        if (itemId.isEmpty() || prereqId.isEmpty()) continue
        out.add(DeclaredPrerequisite(itemId, prereqId))
    }
    return out
}
