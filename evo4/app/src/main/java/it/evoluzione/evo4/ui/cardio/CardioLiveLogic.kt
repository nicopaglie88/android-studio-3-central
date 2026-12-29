package it.evoluzione.evo4.ui.cardio

import it.evoluzione.evo4.data.ble.BleHeartRateSession
import it.evoluzione.evo4.data.ble.BleHrStats
import kotlin.math.roundToInt

/**
 * Lotto 896 (scheda n. 12, E86): riga di battito per la vista Cardio
 * IN SESSIONE (sessione manuale Cardio attiva in Allenamento).
 *
 * Forma decisa dalla principale (2026-12-29 08:27, sulla
 * disponibilita' alla fonte rilevata dalla chat 3):
 * - BPM live dal BLE (unico dato in tempo reale dimostrato) con la
 *   ZONA calcolata dalla FCmax di riferimento gia' in app
 *   (CardioLogic: misurata, o stimata Tanaka e DICHIARATA stimata);
 * - passi e velocita' NON esistono in tempo reale alla fonte
 *   (Health Connect/API arrivano in ritardo; sensore telefono/GPS
 *   sul tapis darebbe dati falsi): in sessione si DICHIARA che
 *   arrivano a fine sessione, mai numeri live inventati.
 *
 * Onesta': «live» solo con campione accettato e fresco
 * (BleHeartRateSession.isLive); campione vecchio = ultimo valore
 * dichiarato non aggiornato, senza zona; zero campioni = null e la
 * vista mostra il testo di stato BLE esistente; senza FCmax la
 * zona e' dichiarata non calcolabile, mai inventata.
 */
object CardioLiveLogic {

    /** Dichiarazione in sessione per i dati che la fonte da' solo a fine sessione. */
    const val END_OF_SESSION_TEXT: String =
        "Passi e velocità: a fine sessione, dai dati della fonte dopo la sincronizzazione — " +
            "in sessione non sono disponibili in tempo reale"

    fun liveLine(stats: BleHrStats, maxHr: MaxHrReference?, nowMs: Long): String? {
        val bpm = stats.lastBpm ?: return null
        if (stats.accepted == 0) return null
        if (!BleHeartRateSession.isLive(stats, nowMs)) {
            return "Battito: ultimo valore $bpm bpm, segnale non più aggiornato — zona non aggiornata"
        }
        if (maxHr == null) {
            return "Battito live: $bpm bpm · zona non calcolabile (FCmax di riferimento non dichiarata)"
        }
        val percent = bpm * 100.0 / maxHr.bpm
        val zone = hrZoneForPercent(percent)
            ?: return "Battito live: $bpm bpm · zona non calcolabile (valore fuori scala sulla FCmax dichiarata)"
        val estimatedNote = if (maxHr.estimatedFromAge) " · FCmax stimata dall'età" else ""
        return "Battito live: $bpm bpm · ${hrZoneLabel(zone)} · ${percent.roundToInt()}% della FCmax$estimatedNote"
    }
}
