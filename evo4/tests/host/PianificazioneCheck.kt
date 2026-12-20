import it.evoluzione.evo4.ui.pianificazione.*

/**
 * Verifica host pianificazione settimanale (P1-10): ciclo e deload
 * dichiarati, progressione solo da esiti dichiarati con precedenza
 * deload > completato > stallo > mantieni, corpo libero senza pesi
 * inventati, 1RM Epley dichiarata stima con rifiuti, persistenza
 * roundtrip/tollerante.
 */
fun main() {
    // Ciclo e deload
    check(isValidCycle(4) && !isValidCycle(1) && !isValidCycle(9)) { "ciclo valido solo 2..8" }
    check(!isDeloadWeek(3, 4) && isDeloadWeek(4, 4) && isDeloadWeek(8, 4) && !isDeloadWeek(0, 4) && !isDeloadWeek(4, 9)) { "deload = ultima settimana del ciclo" }
    check(weekInCycle(1, 4) == 1 && weekInCycle(4, 4) == 4 && weekInCycle(5, 4) == 1 && weekInCycle(0, 4) == null) { "posizione nel ciclo" }

    // Validazione dichiarata
    check(validateExerciseLoad(ExerciseLoad("Panca", 60.0, 4, 8, true, 0)) == null) { "carico valido" }
    check(validateExerciseLoad(ExerciseLoad(" ", 60.0, 4, 8, true, 0))!!.contains("Nome")) { "nome vuoto rifiutato" }
    check(validateExerciseLoad(ExerciseLoad("Panca", -1.0, 4, 8, true, 0))!!.contains("Peso")) { "peso negativo rifiutato" }
    check(validateExerciseLoad(ExerciseLoad("Panca", 60.0, 21, 8, true, 0))!!.contains("Serie")) { "serie fuori range rifiutate" }
    check(validateExerciseLoad(ExerciseLoad("Panca", 60.0, 4, 0, true, 0))!!.contains("Ripetizioni")) { "ripetizioni fuori range rifiutate" }

    // Completato: +2,5 kg sopra i 40, +1,25 sotto, arrotondati al mezzo kg
    val up = suggestNextLoad(ExerciseLoad("Panca", 60.0, 4, 8, true, 0), deloadWeek = false)!!
    check(up.suggestedWeightKg == 62.5 && up.reason.contains("completato")) { "progressione +2,5: $up" }
    val upSmall = suggestNextLoad(ExerciseLoad("Curl", 12.5, 3, 10, true, 0), deloadWeek = false)!!
    check(upSmall.suggestedWeightKg == 14.0) { "progressione +1,25 arrotondata al mezzo kg (13,75 -> 14,0): $upSmall" }

    // Corpo libero completato: +1 ripetizione, peso resta 0 mai inventato
    val bw = suggestNextLoad(ExerciseLoad("Trazioni", 0.0, 3, 6, true, 0), deloadWeek = false)!!
    check(bw.suggestedWeightKg == 0.0 && bw.suggestedReps == 7 && bw.reason.contains("corpo libero")) { "corpo libero: $bw" }

    // Non completato senza stallo: invariato, motivo dichiarato
    val keep = suggestNextLoad(ExerciseLoad("Squat", 80.0, 4, 6, false, 1), deloadWeek = false)!!
    check(keep.suggestedWeightKg == 80.0 && keep.reason.contains("invariato")) { "mantieni senza esito: $keep" }

    // Stallo da 3 settimane: reset -5% per difetto al mezzo kg
    val reset = suggestNextLoad(ExerciseLoad("Stacco", 100.0, 3, 5, false, 3), deloadWeek = false)!!
    check(reset.suggestedWeightKg == 95.0 && reset.reason.contains("Stallo")) { "reset da stallo: $reset" }

    // Deload ha precedenza anche sul completato: -10% per difetto, una serie in meno (min 1)
    val deload = suggestNextLoad(ExerciseLoad("Panca", 62.5, 4, 8, true, 0), deloadWeek = true)!!
    check(deload.suggestedWeightKg == 56.0 && deload.suggestedSets == 3 && deload.reason.contains("scarico")) { "deload 62,5 -> 56,0 (56,25 per difetto): $deload" }
    val deloadMin = suggestNextLoad(ExerciseLoad("Singolo", 20.0, 1, 5, false, 0), deloadWeek = true)!!
    check(deloadMin.suggestedSets == 1) { "deload mai sotto 1 serie: $deloadMin" }

    // Carico non valido: nessun suggerimento
    check(suggestNextLoad(ExerciseLoad(" ", 10.0, 3, 8, true, 0), deloadWeek = false) == null) { "nessun suggerimento su dati rifiutati" }

    // Volume e 1RM (stima Epley dichiarata)
    check(volumeLoadKg(ExerciseLoad("Panca", 60.0, 4, 8, true, 0)) == 1920.0) { "tonnellaggio 60x4x8" }
    check(volumeLoadKg(ExerciseLoad("Trazioni", 0.0, 3, 6, true, 0)) == 0.0) { "corpo libero = volume 0 dichiarato" }
    check(estimateOneRepMaxKg(100.0, 1) == 100.0) { "1RM con 1 ripetizione = peso" }
    check(estimateOneRepMaxKg(60.0, 10) == 80.0) { "Epley 60x10 = 80: ${estimateOneRepMaxKg(60.0, 10)}" }
    check(estimateOneRepMaxKg(60.0, 31) == null && estimateOneRepMaxKg(0.0, 5) == null && estimateOneRepMaxKg(60.0, 0) == null) { "1RM rifiutata fuori attendibilita'" }

    // Settimana
    val week = buildWeekSchedule(listOf("Giorno A", " ", "Giorno B"), 4, 4)
    check(week.isDeload && week.dayLabels == listOf("Giorno A", "Giorno B") && week.statusText.contains("scarico")) { "settimana di scarico con giornate reali: $week" }
    check(buildWeekSchedule(emptyList(), 1, 4).statusText.contains("Nessuna giornata")) { "settimana vuota onesta" }
    check(buildWeekSchedule(listOf("A"), 0, 4).statusText.contains("non validi")) { "settimana non valida dichiarata" }

    // Stato: vuoto onesto, conteggi e volume dai soli validi
    check(buildPianificazioneState(emptyList(), 1).statusText.contains("Nessun esercizio")) { "stato vuoto onesto" }
    val loads = listOf(
        ExerciseLoad("Panca", 60.0, 4, 8, true, 0),
        ExerciseLoad("Squat", 80.0, 4, 6, false, 0),
        ExerciseLoad(" ", -1.0, 0, 0, false, -1),
    )
    val stato = buildPianificazioneState(loads, 1)
    check(stato.exerciseCount == 2 && stato.suggestions.size == 2 && stato.totalVolumeKg == 3840.0 && stato.note.contains("Epley")) { "stato dai soli validi: $stato" }
    check(buildPianificazioneState(loads, 4).statusText.contains("scarico")) { "stato deload dichiarato" }

    // Persistenza: roundtrip esatto; corrotte/fuori range saltate
    val valid = loads.take(2)
    check(parseExerciseLoads(serializeExerciseLoads(valid)) == valid) { "roundtrip esatto" }
    check(parseExerciseLoads(null).isEmpty() && parseExerciseLoads("").isEmpty()) { "assenza = nessuna voce" }
    val tollerante = parseExerciseLoads("riga-corrotta\n" + serializeExerciseLoads(valid) +
        "\nRotto|abc|3|8|1|0\nFuori|10.0|99|8|1|0\nNeg|-5.0|3|8|1|0")
    check(tollerante == valid) { "corrotte e fuori range saltate: $tollerante" }

    check(formatKg(62.5) == "62,5" && formatKg(60.0) == "60") { "formattazione kg italiana" }

    // Stato schermata (passo 77): vuoto onesto, schedule senza giornate dichiarate, deload in UI
    val uiEmpty = buildPianificazioneUiState(emptyList(), 1, 4)
    check(uiEmpty.base.statusText.contains("Nessun esercizio") && uiEmpty.schedule.statusText.contains("Nessuna giornata")) { "stato schermata vuoto onesto: $uiEmpty" }
    val uiDeload = buildPianificazioneUiState(valid, 4, 4)
    check(uiDeload.schedule.isDeload && uiDeload.base.suggestions.all { it.reason.contains("scarico") }) { "stato schermata deload: $uiDeload" }
    check(buildPianificazioneUiState(valid, 0, 9).schedule.statusText.contains("non validi")) { "stato schermata settimana/ciclo non validi dichiarati" }

    // Aggiunta/rimozione con rifiuti dichiarati
    val added = addExerciseLoad(valid, ExerciseLoad("  Rematore ", 50.0, 4, 10, false, 0))
    check(added.reason == null && added.loads.size == 3 && added.loads.last().exerciseName == "Rematore") { "aggiunta con nome ripulito: $added" }
    val rejected = addExerciseLoad(valid, ExerciseLoad("Rotto", Double.NaN, 3, 8, false, 0))
    check(rejected.loads == valid && rejected.reason!!.contains("Peso")) { "aggiunta non valida rifiutata senza salvataggio: $rejected" }
    val removed = removeExerciseLoad(valid, 0)
    check(removed.reason == null && removed.loads == valid.drop(1)) { "rimozione per posizione: $removed" }
    check(removeExerciseLoad(valid, 5).loads == valid) { "rimozione fuori posizione rifiutata dichiarata" }

    // Salvataggio via store: rilettura = carichi salvati
    var memRaw: String? = null
    val memStore = object : PianificazioneStore {
        override fun readRaw(): String? = memRaw
        override fun writeRaw(raw: String) { memRaw = raw }
    }
    val saved = persistExerciseLoads(memStore, valid, 1, 4)
    check(saved.savedMessage != null && parseExerciseLoads(memStore.readRaw()) == valid) { "salvataggio via store con rilettura esatta" }

    // Collegamento giornate <-> schede (passo 79): ordine dichiarato, scarti/duplicati conteggiati
    val linked = buildLinkedWeek(
        listOf(
            PlannedDay("Forza A", "Giorno A", 5),
            PlannedDay("Forza A", "Giorno B", 4),
            PlannedDay(" forza a ", "GIORNO A", 5),
            PlannedDay(" ", "Orfana", 3),
            PlannedDay("Forza A", "Rotta", -1),
        ), 1, 4)
    check(linked.days.size == 2 && linked.duplicateCount == 1 && linked.skippedCount == 2 && linked.totalExercises == 9) { "collegamento con scarti/duplicati dichiarati: $linked" }
    check(linked.schedule.dayLabels == listOf("Giorno A", "Giorno B") && linked.schedule.statusText.contains("2 giornate")) { "una sola scheda: etichette semplici: ${linked.schedule}" }
    check(linked.note.contains("scartate")) { "nota collegamento onesta: ${linked.note}" }
    val linkedMulti = buildLinkedWeek(listOf(PlannedDay("Forza", "Push", 4), PlannedDay("Ipertrofia", "Gambe", 6)), 4, 4)
    check(linkedMulti.schedule.dayLabels == listOf("Forza · Push", "Ipertrofia · Gambe") && linkedMulti.schedule.isDeload) { "piu' schede: origine leggibile e deload: ${linkedMulti.schedule}" }
    val linkedEmpty = buildLinkedWeek(emptyList(), 1, 4)
    check(linkedEmpty.days.isEmpty() && linkedEmpty.schedule.statusText.contains("Nessuna giornata") && linkedEmpty.note.contains("nessuna giornata simulata")) { "collegamento vuoto onesto: $linkedEmpty" }

    // Stato schermata con giornate collegate (passo 80): schedule e nota dalle schede, persistenza preserva il collegamento
    val uiLinked = buildPianificazioneUiState(valid, 1, 4,
        listOf(PlannedDay("Forza A", "Giorno A", 5), PlannedDay("Forza A", "Giorno B", 4), PlannedDay("Forza A", "giorno a", 5)))
    check(uiLinked.linked.days.size == 2 && uiLinked.linked.duplicateCount == 1 && uiLinked.linked.totalExercises == 9 &&
        uiLinked.schedule.dayLabels == listOf("Giorno A", "Giorno B") && uiLinked.schedule.statusText.contains("2 giornate")) { "stato schermata collegato: $uiLinked" }
    check(uiEmpty.linked.days.isEmpty() && uiEmpty.linked.note.contains("nessuna giornata simulata")) { "stato schermata senza schede onesto: $uiEmpty" }
    val savedLinked = persistExerciseLoads(memStore, valid, 1, 4, "ok", listOf(PlannedDay("Forza A", "Giorno A", 5)))
    check(savedLinked.linked.days.size == 1 && savedLinked.schedule.dayLabels == listOf("Giorno A")) { "salvataggio preserva giornate collegate: $savedLinked" }

    println("PianificazioneCheck OK: ciclo/deload dichiarati, progressione solo da esiti con precedenza " +
        "deload > completato > stallo > mantieni, corpo libero senza pesi inventati, 1RM Epley con rifiuti, " +
        "persistenza roundtrip/tollerante, stato schermata con schedule onesto e salvataggio via store, " +
        "collegamento giornate-schede con scarti/duplicati dichiarati e vuoto onesto, " +
        "stato schermata collegato alle schede con persistenza che lo preserva")
}
