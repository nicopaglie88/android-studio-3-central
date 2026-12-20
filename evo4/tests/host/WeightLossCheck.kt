import it.evoluzione.evo4.ui.dimagrimento.ProgressPhoto
import it.evoluzione.evo4.ui.dimagrimento.WeightLossExtrasStore
import it.evoluzione.evo4.ui.dimagrimento.WeightLossStore
import it.evoluzione.evo4.ui.dimagrimento.WeightPoint
import it.evoluzione.evo4.ui.dimagrimento.addProgressPhoto
import it.evoluzione.evo4.ui.dimagrimento.addWeightPoint
import it.evoluzione.evo4.ui.dimagrimento.buildWeightLossState
import it.evoluzione.evo4.ui.dimagrimento.buildWeightLossUiState
import it.evoluzione.evo4.ui.dimagrimento.parseProgressPhotos
import it.evoluzione.evo4.ui.dimagrimento.parseTargetWeight
import it.evoluzione.evo4.ui.dimagrimento.parseWeightPoints
import it.evoluzione.evo4.ui.dimagrimento.persistWeightLossData
import it.evoluzione.evo4.ui.dimagrimento.removeProgressPhoto
import it.evoluzione.evo4.ui.dimagrimento.removeWeightPoint
import it.evoluzione.evo4.ui.dimagrimento.serializeProgressPhotos
import it.evoluzione.evo4.ui.dimagrimento.serializeTargetWeight
import it.evoluzione.evo4.ui.dimagrimento.serializeWeightPoints

/**
 * Verifica host Dimagrimento (P1-18 da mappa checklist R230):
 * ritmo solo da almeno 2 pesi in date distinte, delta medio dai
 * soli giorni dichiarati con mancanti conteggiati, traguardo
 * senza obiettivo di default e data stimata solo se il ritmo va
 * nella direzione voluta, foto progressi sempre private e solo
 * da riferimenti validi, persistenza roundtrip/tollerante.
 */
fun main() {
    val points = listOf(
        WeightPoint("2026-12-06", 84.0, "bilancia Zepp"),
        WeightPoint("2026-11-22", 85.4, "bilancia Zepp"),
        WeightPoint("2026-11-08", 86.8, null),
    )
    val deltas = listOf(-500.0, -300.0, null, -400.0)
    val photos = listOf(
        ProgressPhoto("f2", "2026-12-06", "file:///private/f2.jpg", null),
        ProgressPhoto("f1", "2026-11-08", "file:///private/f1.jpg", "inizio"),
    )
    val s = buildWeightLossState(points, deltas, 80.0, photos)
    check(s.points.size == 3 && s.currentWeightKg == 84.0 && s.currentDate == "2026-12-06") { "punti ordinati/attuale: $s" }
    // ritmo: (84.0-86.8)/28gg*7 = -0,7 kg/settimana
    check(s.rateKgPerWeek != null && kotlin.math.abs(s.rateKgPerWeek + 0.7) < 0.001) { "ritmo: ${s.rateKgPerWeek}" }
    check(s.rateLine.contains("in calo")) { "ritmo dichiarato in calo: ${s.rateLine}" }
    check(s.avgDeltaKcal == -400.0 && s.deltaDaysUsed == 3 && s.deltaDaysMissing == 1) { "delta medio/mancanti: ${s.avgDeltaKcal} ${s.deltaDaysUsed}/${s.deltaDaysMissing}" }
    check(s.deltaLine.contains("deficit medio") && s.deltaLine.contains("mai contati come zero")) { "delta dichiarato: ${s.deltaLine}" }
    check(s.targetWeightKg == 80.0 && s.remainingKg == 4.0 && !s.targetReached) { "residuo traguardo: ${s.remainingKg}" }
    // ETA: 4,0 / 0,7 = 5,71 settimane -> 40 giorni dal 2026-12-06 = 2027-01-15
    check(s.etaDate == "2027-01-15") { "data stimata: ${s.etaDate}" }
    check(s.targetLine.contains("stima dal ritmo misurato, non una promessa")) { "stima dichiarata come stima: ${s.targetLine}" }
    check(s.photos.size == 2 && s.photos.first().id == "f1" && s.photos.all { it.visibility.startsWith("PRIVATA") }) { "foto ordinate e private: ${s.photos}" }
    check(s.photosLine.contains("solo su questo dispositivo")) { "privacy foto dichiarata: ${s.photosLine}" }

    // Singolo peso: ritmo non calcolabile, mai presunto
    val single = buildWeightLossState(listOf(WeightPoint("2026-12-06", 84.0, null)), emptyList(), 80.0, emptyList())
    check(single.rateKgPerWeek == null && single.rateReason!!.contains("secondo peso")) { "singolo peso: ${single.rateReason}" }
    check(single.avgDeltaKcal == null && single.deltaLine.contains("non calcolabile")) { "delta assente dichiarato: ${single.deltaLine}" }
    check(single.etaDate == null && single.targetReason!!.contains("ritmo non calcolabile")) { "niente ETA senza ritmo: ${single.targetLine}" }
    check(single.photosLine.contains("nessuna foto") && single.photosLine.contains("sempre private")) { "foto assenti oneste: ${single.photosLine}" }

    // Obiettivo assente/invalido: nessun default inventato
    val noTarget = buildWeightLossState(points, deltas, null, emptyList())
    check(noTarget.targetWeightKg == null && noTarget.targetReason!!.contains("nessun valore di default inventato")) { "obiettivo assente: ${noTarget.targetReason}" }
    val badTarget = buildWeightLossState(points, deltas, 10.0, emptyList())
    check(badTarget.targetWeightKg == null && badTarget.targetReason!!.contains("fuori intervallo")) { "obiettivo invalido: ${badTarget.targetReason}" }

    // Ritmo contrario: nessuna data stimata, dichiarato
    val gaining = listOf(WeightPoint("2026-11-08", 82.0, null), WeightPoint("2026-12-06", 84.0, null))
    val contrary = buildWeightLossState(gaining, emptyList(), 80.0, emptyList())
    check(contrary.rateKgPerWeek != null && contrary.rateKgPerWeek > 0 && contrary.etaDate == null) { "ritmo contrario senza ETA: ${contrary.targetLine}" }
    check(contrary.targetReason!!.contains("direzione opposta")) { "contrario dichiarato: ${contrary.targetReason}" }

    // Obiettivo raggiunto esattamente
    val reached = buildWeightLossState(points, deltas, 84.0, emptyList())
    check(reached.targetReached && reached.remainingKg == 0.0 && reached.targetLine.contains("raggiunto")) { "raggiunto: ${reached.targetLine}" }

    // Invalidi rifiutati e conteggiati; stessa data: vince l'ultima fornita
    val messy = buildWeightLossState(
        listOf(
            WeightPoint("2026-02-30", 84.0, null),
            WeightPoint("2026-12-06", 999.0, null),
            WeightPoint("2026-12-06", Double.NaN, null),
            WeightPoint("2026-12-06", 85.0, null),
            WeightPoint("2026-12-06", 84.5, null),
            WeightPoint("2026-11-22", 86.0, null),
        ),
        listOf(Double.NaN, 100.0),
        80.0,
        listOf(
            ProgressPhoto("", "2026-12-06", "file:///x.jpg", null),
            ProgressPhoto("fx", "2026-13-01", "file:///x.jpg", null),
            ProgressPhoto("fy", "2026-12-06", "", null),
            ProgressPhoto("fz", "2026-12-06", "file:///z.jpg", null),
        ),
    )
    check(messy.rejectedPoints == 3 && messy.replacedSameDay == 1 && messy.currentWeightKg == 84.5) { "rifiuti/sostituzione stessa data: ${messy.rejectedPoints}/${messy.replacedSameDay}/${messy.currentWeightKg}" }
    check(messy.avgDeltaKcal == 100.0 && messy.deltaDaysMissing == 1) { "delta non finito conteggiato mancante: ${messy.avgDeltaKcal}" }
    check(messy.rejectedPhotos == 3 && messy.photos.size == 1 && messy.photos.first().id == "fz") { "foto invalide rifiutate: ${messy.rejectedPhotos}/${messy.photos}" }

    // Persistenza roundtrip e tollerante
    val rtPoints = parseWeightPoints(serializeWeightPoints(points))
    check(rtPoints == points) { "roundtrip punti: $rtPoints" }
    val rtPhotos = parseProgressPhotos(serializeProgressPhotos(photos))
    check(rtPhotos == photos) { "roundtrip foto: $rtPhotos" }
    val tolerant = parseWeightPoints("riga-corrotta\n2026-12-06|84.0|bilancia\n2026-12-07|abc|\n2026-12-08|999|")
    check(tolerant.size == 1 && tolerant.first().weightKg == 84.0) { "parse tollerante punti: $tolerant" }
    check(parseWeightPoints(null).isEmpty() && parseProgressPhotos("").isEmpty()) { "parse vuoti onesti" }

    println("WeightLossCheck OK: ritmo solo da pesi reali in date distinte, delta medio dai soli giorni dichiarati con mancanti conteggiati, traguardo senza default inventato e data stimata solo con ritmo nella direzione voluta, foto progressi sempre private e solo da riferimenti validi, persistenza roundtrip/tollerante")

    // Stato schermata (passo 116): operazioni dichiarate e salvataggio via store
    val a1 = addWeightPoint(emptyList(), WeightPoint("2026-11-08", 86.8, null))
    check(a1.reason == null && !a1.replacedSameDay && a1.points.size == 1) { "aggiunta peso: $a1" }
    val a2 = addWeightPoint(a1.points, WeightPoint("2026-11-08", 86.5, "bilancia Zepp"))
    check(a2.reason == null && a2.replacedSameDay && a2.points.size == 1 && a2.points.first().weightKg == 86.5) { "stessa data sostituisce dichiarato: $a2" }
    check(addWeightPoint(a1.points, WeightPoint("2026-02-30", 80.0, null)).reason!!.contains("non valida")) { "data irreale rifiutata" }
    check(addWeightPoint(a1.points, WeightPoint("2026-12-06", 999.0, null)).reason!!.contains("fuori intervallo")) { "peso fuori intervallo rifiutato" }
    val r1 = removeWeightPoint(a2.points, "2026-11-08")
    check(r1.reason == null && r1.points.isEmpty()) { "rimozione peso: $r1" }
    check(removeWeightPoint(a2.points, "2026-01-01").reason!!.contains("Nessun peso")) { "rimozione assente rifiutata" }
    val p1 = addProgressPhoto(emptyList(), ProgressPhoto("f1", "2026-11-08", "file:///private/f1.jpg", null))
    check(p1.reason == null && p1.photos.size == 1) { "aggiunta foto: $p1" }
    check(addProgressPhoto(p1.photos, ProgressPhoto("f1", "2026-12-06", "file:///private/f2.jpg", null)).reason!!.contains("gia' presente")) { "foto duplicata rifiutata" }
    check(addProgressPhoto(emptyList(), ProgressPhoto("fx", "2026-12-06", " ", null)).reason!!.contains("riferimento locale")) { "foto senza riferimento rifiutata" }
    check(removeProgressPhoto(p1.photos, "f1").photos.isEmpty() && removeProgressPhoto(p1.photos, "zz").reason != null) { "rimozione foto e rifiuto assente" }
    check(parseTargetWeight("80,5") == 80.5 && parseTargetWeight("10") == null && parseTargetWeight(null) == null && parseTargetWeight("abc") == null) { "obiettivo parse dichiarato" }
    check(serializeTargetWeight(80.0) == "80.0" && serializeTargetWeight(null) == "" && parseTargetWeight(serializeTargetWeight(80.0)) == 80.0) { "obiettivo roundtrip" }

    class MemStore : WeightLossStore {
        var raw: String? = null
        override fun readPointsRaw(): String? = raw
        override fun writePointsRaw(raw: String) { this.raw = raw }
    }
    class MemExtras : WeightLossExtrasStore {
        var target: String? = null
        var photosRaw: String? = null
        override fun readTargetRaw(): String? = target
        override fun writeTargetRaw(raw: String) { target = raw }
        override fun readPhotosRaw(): String? = photosRaw
        override fun writePhotosRaw(raw: String) { photosRaw = raw }
    }
    val store = MemStore()
    val extras = MemExtras()
    val ui = persistWeightLossData(store, extras, points, 80.0, photos, "salvato")
    check(ui.savedMessage == "salvato" && ui.statusText == s.statusText && !ui.deltasConnected) { "stato schermata derivato: $ui" }
    check(ui.loss.avgDeltaKcal == null && ui.loss.deltaLine.contains("non calcolabile")) { "delta non collegato dichiarato in schermata: ${ui.loss.deltaLine}" }
    check(parseWeightPoints(store.raw) == points && parseTargetWeight(extras.target) == 80.0 && parseProgressPhotos(extras.photosRaw) == photos) { "rilettura esatta da store" }
    val emptyUi = buildWeightLossUiState(emptyList(), null, emptyList())
    check(emptyUi.loss.points.isEmpty() && emptyUi.statusText.contains("nessun peso valido")) { "stato schermata vuoto onesto" }

    println("WeightLossCheck OK: stato schermata con pesi/obiettivo/foto derivati e vuoti dichiarati, aggiunta con sostituzione stessa data dichiarata e rifiuti, delta non collegato dichiarato, salvataggio via store con rilettura esatta di punti, obiettivo e foto")
}
