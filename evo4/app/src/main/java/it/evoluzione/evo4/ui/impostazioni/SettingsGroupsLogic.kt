package it.evoluzione.evo4.ui.impostazioni

/**
 * Logica pura degli OTTO GRUPPI IMPOSTAZIONI (checklist P1-35:
 * «Otto gruppi Impostazioni con ricerca e stato per voce»; i singoli
 * gruppi sono le voci P1-36..P1-43 della mappa R230).
 * - nessuna rete/Android API: i gruppi e le loro voci sono la
 *   STRUTTURA DICHIARATA di specifica (fissa, in codice); lo STATO
 *   di ogni voce e' dichiarato dal chiamante, mai letto dal sistema
 *   ne' presunto da questa logica;
 * - voce senza stato dichiarato = elencata come NON dichiarata,
 *   mai presunta impostata o predefinita;
 * - stati dichiarati per id voce sconosciuti alla struttura =
 *   rifiutati e conteggiati, mai mappati a indovinare su un'altra
 *   voce; duplicati rifiutati conteggiati (vale la prima
 *   dichiarazione);
 * - RICERCA: testo normalizzato (minuscole, spazi ripuliti) su
 *   titolo del gruppo e nome della voce; se il titolo del gruppo
 *   corrisponde, il gruppo entra intero; altrimenti entrano solo
 *   le voci corrispondenti; ricerca vuota = struttura intera;
 *   nessun risultato = risultato vuoto dichiarato, mai voci
 *   inventate per riempirlo;
 * - completezza solo con tutte le voci della struttura dichiarate
 *   e zero id sconosciuti/duplicati;
 * - questa logica NON applica nulla: gli stati descrivono cio' che
 *   il chiamante dichiara, le schermate reali delle singole voci
 *   restano quelle esistenti (collegamento dichiarato a parte).
 */

/**
 * Lotto 627 (audit ottimizzazioni 2026-12-26 13:51): i gruppi
 * «Impostazioni quotidiane» sono impalcatura da checklist, non
 * impostazioni d'uso quotidiano: in Impostazioni vivono dietro questa
 * unica intestazione di AREA TECNICA, chiusa di default; nulla e'
 * eliminato e gli stati dichiarati restano salvati come prima.
 */
const val SETTINGS_GROUPS_TECH_LABEL = "Area tecnica — Impostazioni quotidiane"

enum class SettingsEntryState(val label: String) {
    CONFIGURED("Impostata"),
    DEFAULT("Predefinita dichiarata"),
    NOT_CONFIGURED("Non impostata"),
}

data class SettingsEntrySpec(
    val id: String,
    val label: String,
)

data class SettingsGroupSpec(
    val id: String,
    val title: String,
    val checklistId: String,
    val entries: List<SettingsEntrySpec>,
)

/** Struttura dichiarata: gli 8 gruppi di P1-35 con le voci di P1-36..P1-43. */
val SettingsGroupsSpec: List<SettingsGroupSpec> = listOf(
    SettingsGroupSpec("account_sicurezza", "Account e sicurezza", "P1-36", listOf(
        SettingsEntrySpec("accesso", "Accesso e sessione"),
        SettingsEntrySpec("blocco_app", "Blocco app distinto dal logout"),
        SettingsEntrySpec("recupero", "Codici di recupero e reset password"),
        SettingsEntrySpec("sessioni", "Sessioni e dispositivi"),
    )),
    SettingsGroupSpec("fonti_autorizzazioni", "Fonti e autorizzazioni", "P1-37", listOf(
        SettingsEntrySpec("health_connect", "Health Connect e permessi per tipo"),
        SettingsEntrySpec("google_health", "Google Health lato server (API + fetcher)"),
        SettingsEntrySpec("zepp", "Bilancia Zepp via Health Connect"),
        SettingsEntrySpec("allegati_fonti", "Accesso a foto e allegati"),
    )),
    SettingsGroupSpec("dati_storici", "Dati e storici", "P1-38", listOf(
        SettingsEntrySpec("storici", "Storici misure, pasti e allenamenti"),
        SettingsEntrySpec("registro", "Registro modifiche e anomalie"),
        SettingsEntrySpec("cancellazione", "Cancellazione guidata con annullamento"),
    )),
    SettingsGroupSpec("backup_export_offline", "Backup, export, offline", "P1-39", listOf(
        SettingsEntrySpec("backup", "Backup completo"),
        SettingsEntrySpec("export", "Export Excel e JSON"),
        SettingsEntrySpec("import", "Import con preflight e conferma"),
        SettingsEntrySpec("offline", "Offline e sincronizzazione"),
    )),
    SettingsGroupSpec("app_aggiornamenti", "App e aggiornamenti", "P1-40", listOf(
        SettingsEntrySpec("aggiornamenti", "Aggiornamenti e canale OTA"),
        SettingsEntrySpec("versione", "Versione e build installate"),
        SettingsEntrySpec("diagnostica", "Diagnostica e segnalazioni"),
    )),
    SettingsGroupSpec("aspetto_accessibilita", "Aspetto e accessibilita'", "P1-41", listOf(
        SettingsEntrySpec("tema", "Tema chiaro e scuro"),
        SettingsEntrySpec("densita", "Densita' e haptics"),
        SettingsEntrySpec("accessibilita", "Contrasto, font e target"),
    )),
    SettingsGroupSpec("notifiche", "Notifiche", "P1-42", listOf(
        SettingsEntrySpec("categorie", "Categorie opt-in"),
        SettingsEntrySpec("silenziosi", "Orari silenziosi"),
        SettingsEntrySpec("anteprima", "Anteprima e privacy notifiche"),
    )),
    SettingsGroupSpec("obiettivi_calcoli", "Obiettivi e calcoli", "P1-43", listOf(
        SettingsEntrySpec("obiettivi", "Obiettivi passi, allenamenti e peso"),
        SettingsEntrySpec("formule", "Formule e coefficienti"),
        SettingsEntrySpec("delta", "Anteprima effetto delta"),
    )),
)

data class SettingsEntryResult(
    val groupId: String,
    val entry: SettingsEntrySpec,
    /** Stato dichiarato; null = voce NON dichiarata, mai presunta. */
    val state: SettingsEntryState?,
    val statusText: String,
)

data class SettingsGroupResult(
    val group: SettingsGroupSpec,
    val entries: List<SettingsEntryResult>,
    val declaredCount: Int,
    val statusText: String,
)

data class SettingsGroupsState(
    val groups: List<SettingsGroupResult>,
    val totalEntries: Int,
    val declaredEntries: Int,
    val undeclaredEntries: List<String>,
    val unknownEntryIds: Int,
    val duplicateEntryIds: Int,
    val complete: Boolean,
    val statusText: String,
)

private fun entryResult(group: SettingsGroupSpec, entry: SettingsEntrySpec, state: SettingsEntryState?): SettingsEntryResult =
    SettingsEntryResult(group.id, entry, state, when (state) {
        null -> "${entry.label}: stato non impostato"
        else -> "${entry.label}: ${state.label.lowercase()} (dichiarato)"
    })

/**
 * Stato per voce dai soli stati dichiarati dal chiamante.
 * @param declared coppie (id voce, stato); id sconosciuti e duplicati
 * rifiutati e conteggiati, vale la prima dichiarazione.
 */
fun buildSettingsGroupsState(declared: List<Pair<String, SettingsEntryState>>): SettingsGroupsState {
    val knownIds = SettingsGroupsSpec.flatMap { g -> g.entries.map { "${g.id}/${it.id}" } }.toHashSet()
    val byKey = LinkedHashMap<String, SettingsEntryState>()
    var unknown = 0
    var duplicates = 0
    for ((key, state) in declared) {
        val k = key.trim()
        if (k !in knownIds) { unknown++; continue }
        if (byKey.containsKey(k)) { duplicates++; continue }
        byKey[k] = state
    }
    val undeclared = ArrayList<String>()
    var total = 0
    val groups = SettingsGroupsSpec.map { g ->
        val results = g.entries.map { e ->
            total++
            val st = byKey["${g.id}/${e.id}"]
            if (st == null) undeclared.add("${g.title} / ${e.label}")
            entryResult(g, e, st)
        }
        SettingsGroupResult(g, results, results.count { it.state != null },
            "${g.title}: ${results.count { it.state != null }} voci con stato su ${results.size}")
    }
    val declaredCount = total - undeclared.size
    val complete = undeclared.isEmpty() && unknown == 0 && duplicates == 0
    val statusText = buildString {
        // Lotto 568 (audit A11): testi da utente, niente codici
        // checklist (P1-xx) ne' formule interne nei testi visibili.
        append("Impostazioni in ${SettingsGroupsSpec.size} gruppi: ")
        append("stato impostato per $declaredCount voci su $total")
        if (undeclared.isNotEmpty()) append("; ${undeclared.size} voci senza stato: ${undeclared.joinToString("; ")}")
        if (unknown > 0) append("; $unknown voci sconosciute ignorate")
        if (duplicates > 0) append("; $duplicates stati duplicati ignorati")
        append(if (complete) "; tutte le voci hanno uno stato" else "; restano voci senza stato")
        append("; questa vista mostra gli stati, non applica modifiche")
    }
    return SettingsGroupsState(groups, total, declaredCount, undeclared, unknown, duplicates, complete, statusText)
}

data class SettingsSearchResult(
    val query: String,
    val groups: List<SettingsGroupResult>,
    val matchedEntries: Int,
    val statusText: String,
)

private fun normalizeQuery(text: String): String = text.trim().lowercase().replace(Regex("\\s+"), " ")

/**
 * Ricerca dichiarata sulla struttura: query vuota = struttura intera
 * con gli stati dichiarati; titolo di gruppo corrispondente = gruppo
 * intero; altrimenti solo le voci il cui nome corrisponde. Nessuna
 * corrispondenza = risultato vuoto dichiarato, mai voci inventate.
 */
fun searchSettingsGroups(query: String, declared: List<Pair<String, SettingsEntryState>>): SettingsSearchResult {
    val full = buildSettingsGroupsState(declared)
    val q = normalizeQuery(query)
    if (q.isEmpty()) {
        return SettingsSearchResult("", full.groups, full.totalEntries,
            "Ricerca vuota: mostrati tutti gli ${SettingsGroupsSpec.size} gruppi con le ${full.totalEntries} voci e i soli stati dichiarati")
    }
    val out = ArrayList<SettingsGroupResult>()
    var matched = 0
    for (gr in full.groups) {
        if (normalizeQuery(gr.group.title).contains(q)) {
            out.add(gr); matched += gr.entries.size; continue
        }
        val hits = gr.entries.filter { normalizeQuery(it.entry.label).contains(q) }
        if (hits.isNotEmpty()) {
            out.add(SettingsGroupResult(gr.group, hits, hits.count { it.state != null },
                "${gr.group.title}: ${hits.size} voci corrispondenti a «$q»"))
            matched += hits.size
        }
    }
    val statusText = if (matched == 0)
        "Nessuna voce corrisponde a «$q»: risultato vuoto dichiarato, nessuna voce inventata"
    else
        "Ricerca «$q»: $matched voci in ${out.size} gruppi, con i soli stati dichiarati"
    return SettingsSearchResult(q, out, matched, statusText)
}

// ---------- Stato schermata Gruppi Impostazioni ----------

data class SettingsGroupsUiState(
    val query: String,
    val declared: List<Pair<String, SettingsEntryState>>,
    val groups: SettingsGroupsState,
    val search: SettingsSearchResult,
    /** Le impostazioni reali delle singole voci NON sono applicate da questa vista. */
    val realSettingsConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = groups.statusText
}

fun buildSettingsGroupsUiState(
    query: String,
    declared: List<Pair<String, SettingsEntryState>>,
): SettingsGroupsUiState = SettingsGroupsUiState(
    query = query,
    declared = declared,
    groups = buildSettingsGroupsState(declared),
    search = searchSettingsGroups(query, declared),
    realSettingsConnected = false,
)

data class EntryStatesResult(val declared: List<Pair<String, SettingsEntryState>>, val reason: String?)

/**
 * Dichiara o sostituisce in loco lo stato di una voce: chiave
 * sconosciuta alla struttura = rifiuto senza modifiche, mai mappata
 * a indovinare; una voce gia' dichiarata viene sostituita, mai
 * duplicata.
 */
fun setEntryState(
    declared: List<Pair<String, SettingsEntryState>>,
    key: String,
    state: SettingsEntryState,
): EntryStatesResult {
    val k = key.trim()
    val known = SettingsGroupsSpec.any { g -> g.entries.any { "${g.id}/${it.id}" == k } }
    if (!known) return EntryStatesResult(declared, "Voce «$k» sconosciuta alla struttura: rifiutata, mai mappata a indovinare")
    val idx = declared.indexOfFirst { it.first == k }
    return if (idx >= 0) EntryStatesResult(declared.toMutableList().also { it[idx] = k to state }, null)
    else EntryStatesResult(declared + (k to state), null)
}

/** Rimozione di una voce non dichiarata = rifiuto senza modifiche. */
fun removeEntryState(
    declared: List<Pair<String, SettingsEntryState>>,
    key: String,
): EntryStatesResult {
    val k = key.trim()
    if (declared.none { it.first == k }) return EntryStatesResult(declared, "Voce «$k» non dichiarata: rimozione rifiutata")
    return EntryStatesResult(declared.filterNot { it.first == k }, null)
}

interface SettingsGroupsStore {
    fun readStatesRaw(): String?
    fun writeStatesRaw(raw: String)
    fun readQueryRaw(): String?
    fun writeQueryRaw(raw: String)
}

fun persistSettingsGroupsData(
    store: SettingsGroupsStore,
    query: String,
    declared: List<Pair<String, SettingsEntryState>>,
    message: String = "Stati gruppi Impostazioni salvati su questo dispositivo",
): SettingsGroupsUiState {
    store.writeStatesRaw(serializeEntryStates(declared))
    store.writeQueryRaw(query)
    return buildSettingsGroupsUiState(query, declared).copy(savedMessage = message)
}

/** Query salvata: esatta (la ricerca la normalizza), assente = vuota, mai inventata. */
fun parseSavedQuery(raw: String?): String = raw ?: ""

// ---------- Persistenza tollerante ----------

/** Una riga per stato dichiarato: gruppo/voce|STATO. */
fun serializeEntryStates(declared: List<Pair<String, SettingsEntryState>>): String =
    declared.joinToString("\n") { "${it.first}|${it.second.name}" }

/** Parse tollerante: righe corrotte, stati sconosciuti, id sconosciuti o duplicati saltati, mai corretti. */
fun parseEntryStates(raw: String?): List<Pair<String, SettingsEntryState>> {
    if (raw.isNullOrBlank()) return emptyList()
    val knownIds = SettingsGroupsSpec.flatMap { g -> g.entries.map { "${g.id}/${it.id}" } }.toHashSet()
    val out = ArrayList<Pair<String, SettingsEntryState>>()
    val seen = HashSet<String>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        val key = if (f[0].trim() == "fonti_autorizzazioni/fitbit") "fonti_autorizzazioni/google_health" else f[0].trim()
        val state = SettingsEntryState.entries.firstOrNull { it.name == f[1].trim() } ?: continue
        if (key !in knownIds || !seen.add(key)) continue
        out.add(key to state)
    }
    return out
}
