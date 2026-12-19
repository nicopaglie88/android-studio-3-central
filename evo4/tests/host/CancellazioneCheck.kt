import it.evoluzione.evo4.ui.cancellazione.*

/**
 * Verifica host area Cancellazione guidata (P1-08): anteprima da soli
 * conteggi reali, conferma scritta esatta «ELIMINA», inventario vuoto
 * rifiutato, annullamento entro 30 giorni e rifiuto dichiarato dopo,
 * purge dovuta solo a finestra scaduta, persistenza record
 * roundtrip/tollerante senza contenuti.
 */
fun main() {
    val inv = DataInventory(days = 12, meals = 30, workouts = 8, measures = 5, attachments = 2, plans = 3)
    check(inv.total == 60 && !inv.isEmpty) { "totale da conteggi reali" }
    check(DataInventory().isEmpty && DataInventory(days = -4).isEmpty) { "vuoto e negativi trattati come zero" }

    // Anteprima: solo categorie presenti, totale, perimetro e consiglio backup dichiarati
    val lines = previewLines(inv)
    check(lines.any { it.startsWith("Giorni di dati: 12") } && lines.any { it.startsWith("Pasti: 30") }) { "anteprima con conteggi reali" }
    check(lines.none { it.startsWith("Schede: 0") }) { "categorie a zero non elencate" }
    check(lines.any { it.contains("backend remoto non vengono toccati") }) { "perimetro remoto dichiarato" }
    check(lines.any { it.contains("backup") }) { "consiglio backup dichiarato" }
    check(previewLines(DataInventory()).single().contains("archivio vuoto")) { "anteprima vuota onesta" }

    // Conferma scritta: solo «ELIMINA» esatta (dopo trim)
    check(validateConfirmation(null) != null) { "conferma mancante rifiutata" }
    check(validateConfirmation("") != null) { "conferma vuota rifiutata" }
    check(validateConfirmation("elimina") != null) { "minuscolo rifiutato" }
    check(validateConfirmation("ELIMINA!") != null) { "testo diverso rifiutato" }
    check(validateConfirmation(" ELIMINA ") == null) { "ELIMINA con spazi accettata" }

    // Creazione: rifiuti dichiarati senza record; ok = record con scadenza 30 giorni
    val t0 = 1_700_000_000_000L
    check(createDeletion(inv, "cancella", t0, "del-1").record == null) { "conferma errata: nessun record" }
    check(createDeletion(DataInventory(), CONFIRMATION_WORD, t0, "del-1").record == null) { "inventario vuoto: nessun record" }
    check(createDeletion(inv, CONFIRMATION_WORD, t0, " ").record == null) { "id vuoto: nessun record" }
    check(createDeletion(inv, CONFIRMATION_WORD, 0L, "del-1").record == null) { "istante non valido: nessun record" }
    val created = createDeletion(inv, CONFIRMATION_WORD, t0, "del-1")
    check(created.reason == null && created.record != null) { "record creato" }
    val rec = created.record!!
    check(rec.undoUntilMs == t0 + UNDO_WINDOW_MS && rec.inventory == inv && !rec.restored) { "scadenza undo = +30 giorni" }

    // Undo: entro finestra ok e dichiarato; doppio undo e oltre finestra rifiutati
    check(canUndo(rec, t0 + DAY_MS) && undoDaysRemaining(rec, t0 + DAY_MS) == 29) { "a +1 giorno restano 29 giorni" }
    check(canUndo(rec, rec.undoUntilMs)) { "alla scadenza esatta ancora annullabile" }
    val undone = undoDeletion(rec, t0 + 10 * DAY_MS)
    check(undone.reason == null && undone.record!!.restored) { "undo entro finestra applicato" }
    check(!canUndo(undone.record, t0 + 11 * DAY_MS)) { "gia' ripristinato: niente secondo undo" }
    check(undoDeletion(undone.record, t0 + 11 * DAY_MS).reason!!.contains("gia' annullata")) { "doppio undo rifiutato col motivo" }
    val late = undoDeletion(rec, rec.undoUntilMs + 1)
    check(late.reason!!.contains("scaduta") && !late.record!!.restored) { "oltre finestra: rifiuto dichiarato, mai ripristino finto" }
    check(undoDeletion(null, t0).record == null) { "nessun record: nessun undo" }

    // Purge: dovuta solo dopo la finestra e senza annullamento
    check(!isPurgeDue(rec, rec.undoUntilMs)) { "alla scadenza non ancora dovuta" }
    check(isPurgeDue(rec, rec.undoUntilMs + 1)) { "dopo la finestra purge dovuta" }
    check(!isPurgeDue(undone.record, rec.undoUntilMs + 1)) { "ripristinato: purge mai dovuta" }

    // Stato: mai «cancellato» senza record; vuoto onesto; definitivita' dichiarata
    val stNone = buildCancellazioneState(inv, null, t0)
    check(stNone.statusText.contains("Nessuna cancellazione in corso")) { "senza record nessuno stato di cancellato" }
    check(buildCancellazioneState(DataInventory(), null, t0).statusText.contains("Nessun dato locale")) { "stato vuoto onesto" }
    val stRec = buildCancellazioneState(DataInventory(), rec, t0 + DAY_MS)
    check(stRec.statusText.contains("annullamento possibile ancora per 29 giorni") && !stRec.purgeDue) { "stato con undo residuo" }
    val stLate = buildCancellazioneState(DataInventory(), rec, rec.undoUntilMs + 1)
    check(stLate.statusText.contains("definitiva") && stLate.purgeDue) { "stato definitivo dichiarato" }
    check(buildCancellazioneState(DataInventory(), undone.record, t0 + 11 * DAY_MS).statusText.contains("annullata")) { "stato annullata dichiarato" }

    // Persistenza: roundtrip esatto; corrotta/incompleta = nessun record
    check(parseRecord(serializeRecord(rec)) == rec) { "roundtrip record esatto" }
    check(parseRecord(serializeRecord(undone.record)) == undone.record) { "roundtrip con flag ripristino" }
    check(serializeRecord(null) == "" && parseRecord("") == null && parseRecord(null) == null) { "assenza = nessun record" }
    check(parseRecord("id=x;at=abc;days=1") == null) { "istante corrotto = nessun record" }
    check(parseRecord("at=123;days=1") == null) { "senza id = nessun record" }
    check(parseRecord("id=x;at=123;days=0;meals=0") == null) { "istantanea vuota = nessun record inventato" }
    check(parseRecord("id=x;at=123;days=zz") == null) { "conteggio corrotto = nessun record" }

    // Persistenza via store (passo 57): l'annullamento registrato si rilegge dallo store
    val memStore = object : CancellazioneStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val stUndo = persistCancellazioneRecord(memStore, undone.record, inv, t0 + 11 * DAY_MS, "annullato")
    check(stUndo.savedMessage == "annullato" && stUndo.statusText.contains("annullata")) { "stato annullato via store con messaggio" }
    check(parseRecord(memStore.readRaw()) == undone.record) { "record annullato riletto dallo store" }
    val stClear = persistCancellazioneRecord(memStore, null, inv, t0, "nessun record")
    check(parseRecord(memStore.readRaw()) == null && stClear.record == null) { "record assente persistito come assenza" }

    println("CancellazioneCheck OK: anteprima da conteggi reali con perimetro dichiarato, " +
        "conferma ELIMINA esatta, inventario vuoto rifiutato, undo 30 giorni con rifiuto " +
        "dichiarato a scadenza, purge solo dopo finestra, persistenza roundtrip/tollerante " +
        "e salvataggio annullamento via store")
}
