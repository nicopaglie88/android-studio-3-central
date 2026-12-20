package it.evoluzione.evo4.ui.prove

/**
 * Logica pura della TRACCIABILITA' DELLE PROVE DI CHECKLIST
 * (parte trattabile di INC-12: «checklist, tracciabilita' e
 * backup delle prove»).
 * - nessuna rete/Android API: aggrega SOLI riferimenti-prova
 *   dichiarati dal chiamante (voce, tipo prova, riferimento);
 * - voce attesa senza alcun riferimento dichiarato resta NON
 *   provata, elencata tra le mancanti e MAI presunta collaudata;
 * - tipi prova ammessi fissi: build, dispositivo, artefatto,
 *   dati_reali; tipo sconosciuto rifiutato conteggiato, mai
 *   mappato a indovinare;
 * - voce fuori dall'elenco atteso dichiarato dal chiamante
 *   rifiutata conteggiata, mai aggiunta all'elenco in silenzio;
 * - riferimento vuoto o con separatori (| o a capo) rifiutato
 *   conteggiato, mai riscritto ne' corretto;
 * - duplicato esatto (voce+tipo+riferimento) rifiutato
 *   conteggiato, vale la prima dichiarazione;
 * - BACKUP DELLE PROVE dichiarato NON eseguito
 *   (evidenceBackupExecuted=false): questa logica indicizza
 *   solo riferimenti dichiarati, non copia, non carica e non
 *   verifica il contenuto della prova richiamata;
 * - tracciabilita' dichiarata completa solo se ogni voce
 *   attesa ha almeno un riferimento valido dichiarato, zero
 *   rifiuti; anche allora parla di sole PROVE DICHIARATE,
 *   mai di voci collaudate: il collaudo resta l'atto reale
 *   richiamato dal riferimento.
 */

enum class EvidenceKind(val id: String) {
    BUILD("build"),
    DISPOSITIVO("dispositivo"),
    ARTEFATTO("artefatto"),
    DATI_REALI("dati_reali"),
    ;

    companion object {
        fun fromId(id: String): EvidenceKind? = entries.firstOrNull { it.id == id.trim().lowercase() }
    }
}

/** Riferimento-prova dichiarato: voce, tipo e riferimento testuale (es. tag release, nome artefatto). */
data class DeclaredEvidence(
    val itemId: String,
    val kindId: String,
    val reference: String,
)

data class ChecklistItemEvidenceStatus(
    val itemId: String,
    val evidence: List<DeclaredEvidence>,
    val hasEvidence: Boolean,
    val statusText: String,
)

data class ChecklistEvidenceState(
    val items: List<ChecklistItemEvidenceStatus>,
    val expectedItems: Int,
    val itemsWithEvidence: Int,
    val totalEvidence: Int,
    val missingItems: List<String>,
    val unknownItemRejected: Int,
    val unknownKindRejected: Int,
    val invalidReferenceRejected: Int,
    val duplicateRejected: Int,
    /** Backup delle prove dichiarato NON eseguito: mai presunto da questa logica. */
    val evidenceBackupExecuted: Boolean = false,
    /** Solo riferimenti dichiarati: ogni voce attesa ha almeno una prova dichiarata, zero rifiuti. */
    val traceabilityDeclaredComplete: Boolean,
    val statusText: String,
)

fun buildChecklistEvidenceState(
    expectedItemIds: List<String>,
    declaredEvidence: List<DeclaredEvidence>,
): ChecklistEvidenceState {
    val expected = expectedItemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val expectedSet = expected.toSet()

    var unknownItemRejected = 0
    var unknownKindRejected = 0
    var invalidReferenceRejected = 0
    var duplicateRejected = 0
    val accepted = ArrayList<DeclaredEvidence>()
    val seen = HashSet<Triple<String, String, String>>()
    for (e in declaredEvidence) {
        val itemId = e.itemId.trim()
        if (itemId !in expectedSet) { unknownItemRejected++; continue }
        val kind = EvidenceKind.fromId(e.kindId)
        if (kind == null) { unknownKindRejected++; continue }
        val reference = e.reference.trim()
        if (reference.isEmpty() || reference.contains('|') || reference.contains('\n')) {
            invalidReferenceRejected++; continue
        }
        val key = Triple(itemId, kind.id, reference)
        if (!seen.add(key)) { duplicateRejected++; continue }
        accepted.add(DeclaredEvidence(itemId, kind.id, reference))
    }

    val byItem = accepted.groupBy { it.itemId }
    val items = expected.map { itemId ->
        val ev = byItem[itemId].orEmpty()
        ChecklistItemEvidenceStatus(
            itemId = itemId,
            evidence = ev,
            hasEvidence = ev.isNotEmpty(),
            statusText = if (ev.isNotEmpty())
                "Voce $itemId: ${ev.size} prove DICHIARATE (${ev.joinToString(", ") { "${it.kindId}:${it.reference}" }}), collaudo mai presunto dalla sola dichiarazione"
            else
                "Voce $itemId: NESSUNA prova dichiarata, mai presunta collaudata",
        )
    }
    val missingItems = items.filter { !it.hasEvidence }.map { it.itemId }
    val itemsWithEvidence = items.count { it.hasEvidence }
    val complete = expected.isNotEmpty() && missingItems.isEmpty() &&
        unknownItemRejected == 0 && unknownKindRejected == 0 &&
        invalidReferenceRejected == 0 && duplicateRejected == 0

    val statusText = buildString {
        append("Tracciabilita' prove dai soli riferimenti dichiarati: voci con prova dichiarata $itemsWithEvidence/${expected.size}, riferimenti validi ${accepted.size}")
        if (missingItems.isNotEmpty()) append("; voci senza prova dichiarata mai presunte collaudate: ${missingItems.joinToString(", ")}")
        if (unknownItemRejected > 0) append("; $unknownItemRejected riferimenti con voce fuori elenco rifiutati")
        if (unknownKindRejected > 0) append("; $unknownKindRejected riferimenti con tipo prova sconosciuto rifiutati")
        if (invalidReferenceRejected > 0) append("; $invalidReferenceRejected riferimenti vuoti o con separatore rifiutati")
        if (duplicateRejected > 0) append("; $duplicateRejected riferimenti duplicati rifiutati (vale la prima dichiarazione)")
        append(if (complete) "; tracciabilita' DICHIARATA completa per l'elenco atteso"
        else "; tracciabilita' dichiarata NON completa")
        append("; backup delle prove NON eseguito e mai presunto da questa logica: i riferimenti sono solo dichiarati, il contenuto delle prove non e' verificato ne' copiato")
    }
    return ChecklistEvidenceState(
        items = items, expectedItems = expected.size, itemsWithEvidence = itemsWithEvidence,
        totalEvidence = accepted.size, missingItems = missingItems,
        unknownItemRejected = unknownItemRejected, unknownKindRejected = unknownKindRejected,
        invalidReferenceRejected = invalidReferenceRejected, duplicateRejected = duplicateRejected,
        evidenceBackupExecuted = false, traceabilityDeclaredComplete = complete,
        statusText = statusText,
    )
}

/**
 * Elenco atteso dichiarato per la schermata: le 6 voci INC ancora da
 * collaudare su build/dispositivo (inventario passo 190). Le voci INC
 * legacy non applicabili (INC-02/05/06/07/08/11) sono FUORI elenco:
 * un riferimento per loro e' rifiutato conteggiato, mai aggiunto.
 */
val ChecklistEvidenceExpectedItems: List<String> =
    listOf("INC-01", "INC-03", "INC-04", "INC-09", "INC-10", "INC-12")

// ---------- Persistenza tollerante ----------

/** Una riga per riferimento: voce|tipo|riferimento. L'elenco atteso NON viene serializzato: lo dichiara il chiamante. */
fun serializeEvidence(evidence: List<DeclaredEvidence>): String =
    evidence.joinToString("\n") { "${it.itemId}|${it.kindId}|${it.reference}" }

/**
 * Parse tollerante: righe corrotte, tipi sconosciuti o riferimenti
 * vuoti saltati, mai corretti ne' mappati; voce e duplicati
 * restano e li conta buildChecklistEvidenceState.
 */
fun parseEvidence(raw: String?): List<DeclaredEvidence> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredEvidence>()
    for (line in raw.split("\n")) {
        val f = line.split("|")
        if (f.size != 3) continue
        val kind = EvidenceKind.fromId(f[1]) ?: continue
        val itemId = f[0].trim()
        val reference = f[2].trim()
        if (itemId.isEmpty() || reference.isEmpty()) continue
        out.add(DeclaredEvidence(itemId, kind.id, reference))
    }
    return out
}

// ---------- Stato schermata (passo 192) ----------

data class ChecklistEvidenceUiState(
    val expectedItems: List<String>,
    val evidence: List<DeclaredEvidence>,
    val traceability: ChecklistEvidenceState,
    /** Backup delle prove dichiarato NON eseguito: mai presunto da questa schermata. */
    val evidenceBackupExecuted: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = traceability.statusText
}

fun buildChecklistEvidenceUiState(
    expectedItems: List<String>,
    evidence: List<DeclaredEvidence>,
): ChecklistEvidenceUiState = ChecklistEvidenceUiState(
    expectedItems = expectedItems.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
    evidence = evidence,
    traceability = buildChecklistEvidenceState(expectedItems, evidence),
    evidenceBackupExecuted = false,
)

data class EvidenceOpResult(val evidence: List<DeclaredEvidence>, val reason: String?)

/**
 * Aggiunge un riferimento dichiarato: voce fuori elenco, tipo
 * sconosciuto, riferimento vuoto o con separatori, o duplicato
 * esatto = rifiuto senza modifiche, mai mappato ne' riscritto.
 */
fun addDeclaredEvidence(
    current: List<DeclaredEvidence>,
    expectedItems: List<String>,
    itemId: String,
    kindId: String,
    reference: String,
): EvidenceOpResult {
    val expected = expectedItems.map { it.trim() }.filter { it.isNotEmpty() }.distinct().toSet()
    val item = itemId.trim()
    if (item !in expected)
        return EvidenceOpResult(current, "Voce «$item» fuori dall'elenco atteso dichiarato: rifiutata, mai aggiunta in silenzio")
    val kind = EvidenceKind.fromId(kindId)
        ?: return EvidenceOpResult(current, "Tipo prova «$kindId» sconosciuto: rifiutato, mai mappato a indovinare")
    val ref = reference.trim()
    if (ref.isEmpty() || ref.contains('|') || ref.contains('\n'))
        return EvidenceOpResult(current, "Riferimento vuoto o con separatore | o a capo: rifiutato senza modifiche, mai riscritto")
    val candidate = DeclaredEvidence(item, kind.id, ref)
    if (candidate in current)
        return EvidenceOpResult(current, "Riferimento duplicato esatto: rifiutato, vale la prima dichiarazione")
    return EvidenceOpResult(current + candidate, null)
}

/** Rimuove un riferimento dichiarato: assente = rifiuto senza modifiche. */
fun removeDeclaredEvidence(
    current: List<DeclaredEvidence>,
    itemId: String,
    kindId: String,
    reference: String,
): EvidenceOpResult {
    val kind = EvidenceKind.fromId(kindId)
        ?: return EvidenceOpResult(current, "Tipo prova «$kindId» sconosciuto: rifiutato, mai mappato a indovinare")
    val candidate = DeclaredEvidence(itemId.trim(), kind.id, reference.trim())
    if (candidate !in current)
        return EvidenceOpResult(current, "Riferimento non presente tra i dichiarati: rimozione rifiutata")
    return EvidenceOpResult(current - candidate, null)
}

interface ChecklistEvidenceStore {
    fun readEvidenceRaw(): String?
    fun writeEvidenceRaw(raw: String)
}

fun persistChecklistEvidenceData(
    store: ChecklistEvidenceStore,
    expectedItems: List<String>,
    evidence: List<DeclaredEvidence>,
    message: String = "Riferimenti-prova dichiarati salvati su questo dispositivo",
): ChecklistEvidenceUiState {
    store.writeEvidenceRaw(serializeEvidence(evidence))
    return buildChecklistEvidenceUiState(expectedItems, evidence).copy(savedMessage = message)
}
