import it.evoluzione.evo4.data.ble.BleHeartRateSession
import it.evoluzione.evo4.data.ble.BleHrStats
import it.evoluzione.evo4.data.ble.HeartRateSample
import it.evoluzione.evo4.ui.cardio.CardioLiveLogic
import it.evoluzione.evo4.ui.cardio.measuredMaxHr
import it.evoluzione.evo4.ui.cardio.MaxHrReference

/**
 * Lotto 896 (scheda n. 12, E86): vista Cardio in sessione — battito live
 * BLE + zona dalla FCmax dichiarata; passi/velocita' dichiarati «a fine
 * sessione», mai numeri live inventati (decisione principale 2026-12-29
 * 08:27 sulla disponibilita' chat 3).
 */
fun main() {
    val t0 = 1_000_000L
    fun statsWith(bpm: Int, atMs: Long): BleHrStats =
        BleHeartRateSession.accept(BleHeartRateSession.emptyStats(), HeartRateSample(bpm, null, null, emptyList()), atMs)

    // Live con FCmax misurata 180: 140 bpm = 77,7% -> Z3 Fondo medio.
    val live = CardioLiveLogic.liveLine(statsWith(140, t0), measuredMaxHr(180), t0 + 2_000)
    check(live != null && live.contains("140 bpm")) { "live deve mostrare i bpm: $live" }
    check(live!!.contains("Z3")) { "140/180 deve essere Z3: $live" }
    check(live.contains("78%")) { "percentuale arrotondata 78%: $live" }
    check(!live.contains("stimata")) { "FCmax misurata non va detta stimata: $live" }

    // Live con FCmax stimata: la stima e' dichiarata nella riga.
    val est = CardioLiveLogic.liveLine(statsWith(140, t0), MaxHrReference(182, estimatedFromAge = true), t0 + 1_000)
    check(est != null && est.contains("stimata")) { "FCmax stimata va dichiarata: $est" }
    check(est!!.contains("Z3")) { "140/182 deve essere Z3: $est" }

    // Live senza FCmax: bpm mostrati, zona dichiarata non calcolabile.
    val noMax = CardioLiveLogic.liveLine(statsWith(120, t0), null, t0 + 1_000)
    check(noMax != null && noMax.contains("120 bpm") && noMax.contains("non calcolabile")) {
        "senza FCmax la zona va dichiarata non calcolabile: $noMax"
    }

    // Campione stantio (>10 s): ultimo valore dichiarato, nessuna zona live.
    val stale = CardioLiveLogic.liveLine(statsWith(140, t0), measuredMaxHr(180), t0 + 60_000)
    check(stale != null && stale.contains("non") && stale.contains("aggiornat")) { "stantio dichiarato: $stale" }
    check(stale!!.contains("140 bpm")) { "stantio mostra l'ultimo valore dichiarato: $stale" }
    check(!stale.contains("Z3")) { "stantio non deve mostrare una zona live: $stale" }

    // Zero campioni accettati: null (la vista usa il testo di stato BLE).
    check(CardioLiveLogic.liveLine(BleHeartRateSession.emptyStats(), measuredMaxHr(180), t0) == null) {
        "zero campioni deve dare null"
    }

    // Testo fine sessione: dichiara passi/velocita' a fine sessione, nessun numero.
    val pending = CardioLiveLogic.END_OF_SESSION_TEXT
    check(pending.contains("a fine sessione")) { "testo deve dire a fine sessione: $pending" }
    check(pending.contains("Passi") && pending.contains("velocit")) { "testo deve nominare passi e velocita': $pending" }
    check(pending.none { it.isDigit() }) { "testo fine sessione senza numeri inventati: $pending" }

    println("CARDIO LIVE 896 OK")
}
