import it.evoluzione.evo4.ui.registro.*

/**
 * Verifica host area Registro modifiche (P1-07/P0-47): registrazione
 * append-only idempotente con rifiuti dichiarati, summary redatto,
 * correzione solo con voce di riferimento esistente, anomalie calcolate
 * (duplicati, fuori ordine, correzioni orfane, eliminazioni senza
 * traccia), filtro deterministico, persistenza roundtrip/tollerante.
 */
fun main() {
    val t0 = 1_700_000_000_000L
    val base = ChangeEntry("c1", t0, ChangeEntity.PASTO, "2026-12-19-pranzo", ChangeAction.CREATO,
        field = "kcal", summary = "Pasto creato da utente a@b.com token abcdefghijklmnopqrstuvwxyz012345")

    // Registrazione: summary redatto, campi ripuliti
    val r1 = recordChange(emptyList(), base)
    check(r1.reason == null && r1.entries.size == 1) { "registrazione base: $r1" }
    check(!r1.entries[0].summary.contains("a@b.com") && !r1.entries[0].summary.contains("abcdefghijklmnopqrstuvwxyz012345")) {
        "summary redatto prima della registrazione: ${r1.entries[0].summary}"
    }

    // Replay idempotente e rifiuti dichiarati
    val replay = recordChange(r1.entries, base)
    check(replay.entries.size == 1 && replay.reason!!.contains("nessun duplicato")) { "replay senza duplicati" }
    check(recordChange(r1.entries, base.copy(id = " ")).reason!!.contains("mancante")) { "id vuoto rifiutato" }
    check(recordChange(r1.entries, base.copy(id = "c2", atMs = 0L)).reason!!.contains("Istante")) { "istante invalido rifiutato" }
    check(recordChange(r1.entries, base.copy(id = "c2", entityId = "")).reason!!.contains("identificativo")) { "entita' vuota rifiutata" }

    // Correzione: solo con riferimento esistente, originale intatto
    val corr = ChangeEntry("c2", t0 + 60_000L, ChangeEntity.PASTO, "2026-12-19-pranzo", ChangeAction.MODIFICATO,
        field = "kcal", summary = "Kcal corrette", correctsId = "c1")
    val r2 = recordCorrection(r1.entries, corr)
    check(r2.reason == null && r2.entries.size == 2 && r2.entries[1].action == ChangeAction.CORRETTO) { "correzione registrata: $r2" }
    check(r2.entries[0].action == ChangeAction.CREATO) { "originale mai riscritto (append-only)" }
    val orfana = recordCorrection(r1.entries, corr.copy(id = "c3", correctsId = "inesistente"))
    check(orfana.entries.size == 1 && orfana.reason!!.contains("non trovata")) { "correzione orfana rifiutata" }
    check(recordCorrection(r1.entries, corr.copy(id = "c3", correctsId = null)).reason!!.contains("senza voce")) { "correzione senza riferimento rifiutata" }

    // Anomalie: registro pulito = nessuna; casi costruiti = segnalati
    check(detectAnomalies(r2.entries).isEmpty()) { "registro pulito senza anomalie" }
    val sporco = listOf(
        ChangeEntry("x1", t0 + 10_000L, ChangeEntity.MISURA, "peso", ChangeAction.ELIMINATO),
        ChangeEntry("x1", t0, ChangeEntity.GIORNO, "2026-12-19", ChangeAction.CREATO),
        ChangeEntry("x2", t0 + 20_000L, ChangeEntity.PASTO, "p1", ChangeAction.CORRETTO, correctsId = "assente"),
    )
    val an = detectAnomalies(sporco)
    check(an.any { it.kind == AnomalyKind.ID_DUPLICATO }) { "duplicato segnalato: $an" }
    check(an.any { it.kind == AnomalyKind.ISTANTE_FUORI_ORDINE }) { "fuori ordine segnalato: $an" }
    check(an.any { it.kind == AnomalyKind.CORREZIONE_ORFANA }) { "correzione orfana segnalata: $an" }
    check(an.any { it.kind == AnomalyKind.ELIMINAZIONE_SENZA_TRACCIA }) { "eliminazione senza traccia segnalata: $an" }
    val eliminazioneOk = listOf(
        ChangeEntry("y1", t0, ChangeEntity.MISURA, "peso", ChangeAction.CREATO),
        ChangeEntry("y2", t0 + 1_000L, ChangeEntity.MISURA, "peso", ChangeAction.ELIMINATO),
    )
    check(detectAnomalies(eliminazioneOk).isEmpty()) { "eliminazione con traccia non e' anomalia" }

    // Filtro: per entita' e testo, deterministico
    check(filterEntries(r2.entries).size == 2) { "nessun filtro = tutte" }
    check(filterEntries(r2.entries, ChangeEntity.PASTO).size == 2) { "filtro entita' presente" }
    check(filterEntries(r2.entries, ChangeEntity.SEDUTA).isEmpty()) { "filtro entita' assente" }
    check(filterEntries(r2.entries, query = "CORRETTE").size == 1) { "filtro testo su summary: ${filterEntries(r2.entries, query = "CORRETTE")}" }
    check(filterEntries(r2.entries, query = "kcal").size == 2) { "filtro testo su campo" }

    // Stato: vuoto onesto, conteggi per azione, anomalie dichiarate
    val vuoto = buildRegistroState(emptyList())
    check(vuoto.totalCount == 0 && vuoto.statusText.contains("Nessuna modifica")) { "vuoto onesto" }
    val stato = buildRegistroState(r2.entries)
    check(stato.totalCount == 2 && stato.countsByAction[ChangeAction.CREATO] == 1 && stato.countsByAction[ChangeAction.CORRETTO] == 1) { "conteggi per azione: $stato" }
    check(stato.anomalies.isEmpty() && stato.statusText.contains("nessuna anomalia")) { "stato pulito dichiarato" }
    check(buildRegistroState(sporco).statusText.contains("anomalie da verificare")) { "stato con anomalie dichiarato" }

    // Persistenza: roundtrip esatto; corrotto/duplicato saltato, mai inventato
    val round = parseEntries(serializeEntries(r2.entries))
    check(round == r2.entries) { "roundtrip esatto: $round" }
    check(parseEntries(null).isEmpty() && parseEntries("").isEmpty()) { "assenza = registro vuoto" }
    val tollerante = parseEntries("riga-corrotta\n" + serializeEntries(r2.entries) + "\n" + serializeEntries(r2.entries))
    check(tollerante.size == 2) { "corrotte e duplicate saltate: $tollerante" }
    check(parseEntries("z9|nonnumero|PASTO|p1|CREATO|MANUALE|||").isEmpty()) { "istante non numerico saltato" }
    check(parseEntries("z9|1700000000000|SCONOSCIUTO|p1|CREATO|MANUALE|||").isEmpty()) { "enum ignoto saltato" }

    // Schermata (passo 65): stato con voci/filtro, etichette, salvataggio via store
    val schermata = buildRegistroState(r2.entries, ChangeEntity.PASTO, "corrette")
    check(schermata.entries.size == 2 && schermata.visibleEntries.size == 1 && schermata.filterEntity == ChangeEntity.PASTO && schermata.filterQuery == "corrette") { "stato schermata con filtro: $schermata" }
    check(entityLabel(ChangeEntity.PASTO) == "Pasto" && actionLabel(ChangeAction.CORRETTO) == "Corretto" && sourceLabel(ChangeSource.SYNC) == "Sync" && anomalyLabel(AnomalyKind.CORREZIONE_ORFANA) == "Correzione orfana") { "etichette schermata" }
    val mem = object : RegistroStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val salvato = persistEntries(mem, r2.entries, message = "ok")
    check(salvato.savedMessage == "ok" && parseEntries(mem.raw) == r2.entries) { "salvataggio via store: rilettura = voci salvate" }

    println("RegistroCheck OK: registrazione append-only idempotente con rifiuti dichiarati, " +
        "summary redatto, correzione collegata con originale intatto e orfana rifiutata, " +
        "anomalie duplicati/fuori-ordine/orfane/senza-traccia segnalate, filtro deterministico, " +
        "persistenza roundtrip/tollerante e salvataggio via store")
}
