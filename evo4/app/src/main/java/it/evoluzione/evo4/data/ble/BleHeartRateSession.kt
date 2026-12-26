package it.evoluzione.evo4.data.ble

/**
 * Stato della sessione battito live BLE nella schermata allenamento
 * (passo 237, logica pura): prerequisiti, freschezza dei campioni e
 * statistiche di seduta. Il trasporto BLE Android (scan, GATT,
 * notifiche 0x2A37, permessi runtime BLUETOOTH_SCAN/CONNECT) vive
 * nello strato Android del lotto di cablaggio; qui vive SOLO la
 * decisione di stato/testo, verificabile su host.
 *
 * Onesta':
 * - «live» SOLO con un campione valido ricevuto da poco: connessione
 *   dichiarata senza campioni, o ultimo campione vecchio, NON e' live;
 * - prerequisiti distinti e dichiarati in ordine: permesso Bluetooth,
 *   Bluetooth acceso, condivisione «Share heart rate» attiva in
 *   Google Health (senza, il Fitbit Air non espone il profilo HR),
 *   dispositivo collegato;
 * - campioni con HR fuori range plausibile (30..220 bpm) o con
 *   contatto sensore supportato-ma-non-rilevato sono SCARTATI e
 *   conteggiati, mai mostrati come battito;
 * - statistiche (media/min/max) solo sui campioni accettati; a zero
 *   campioni accettati restano null, mai zero inventati.
 */
data class BleHrStats(
    val accepted: Int,
    val rejected: Int,
    val lastBpm: Int?,
    val minBpm: Int?,
    val maxBpm: Int?,
    val avgBpm: Double?,
    val lastSampleAtMs: Long?,
)

object BleHeartRateSession {
    const val MIN_PLAUSIBLE_BPM: Int = 30
    const val MAX_PLAUSIBLE_BPM: Int = 220
    /** Oltre questa eta' l'ultimo campione non e' piu' «live». */
    const val STALE_AFTER_MS: Long = 10_000L

    fun emptyStats(): BleHrStats = BleHrStats(0, 0, null, null, null, null, null)

    /** Un campione e' accettabile solo in range e con contatto non dichiarato assente. */
    fun isAcceptable(sample: HeartRateSample): Boolean =
        sample.heartRateBpm in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM &&
            sample.sensorContactDetected != false

    fun accept(stats: BleHrStats, sample: HeartRateSample, atMs: Long): BleHrStats {
        if (!isAcceptable(sample)) return stats.copy(rejected = stats.rejected + 1)
        val n = stats.accepted + 1
        val prevSum = (stats.avgBpm ?: 0.0) * stats.accepted
        return stats.copy(
            accepted = n,
            lastBpm = sample.heartRateBpm,
            minBpm = minOf(stats.minBpm ?: sample.heartRateBpm, sample.heartRateBpm),
            maxBpm = maxOf(stats.maxBpm ?: sample.heartRateBpm, sample.heartRateBpm),
            avgBpm = (prevSum + sample.heartRateBpm) / n,
            lastSampleAtMs = atMs,
        )
    }

    /** Live solo con almeno un campione accettato e fresco. */
    fun isLive(stats: BleHrStats, nowMs: Long): Boolean {
        val last = stats.lastSampleAtMs ?: return false
        return stats.accepted > 0 && nowMs - last in 0..STALE_AFTER_MS
    }

    /** Testo quando la sequenza si e' chiusa senza MAI connettere (lotto 611). */
    const val NOT_FOUND_TEXT: String =
        "Fitbit Air non trovato: controlla che sia carico e vicino al telefono"

    /** Testo quando il dispositivo si e' connesso ma il servizio HR non e' arrivato (lotto 611). */
    const val SHARE_HR_TEXT: String =
        "Condivisione battito non attiva: in Google Health attiva «Share heart rate» per il Fitbit Air"

    /**
     * Testo di stato onesto: il primo prerequisito mancante decide il
     * testo; con tutti i prerequisiti, distingue collegato-senza-
     * campioni, live e segnale perso (campioni vecchi).
     *
     * Lotto 611 (guasto campo 2026-12-26 mattina, Air scarico al 3% e
     * disconnesso): «condivisione non attiva» si dichiara SOLO se il
     * dispositivo si e' connesso almeno una volta in questa sequenza
     * ([everConnected]) ma il servizio/notifiche HR non sono arrivati —
     * prima il testo incolpava la condivisione anche a sequenza chiusa
     * senza mai connettere, inducendo Nicola a cercare il guasto nel
     * posto sbagliato. Mai connesso = «non trovato, controlla carica».
     */
    fun statusText(
        permissionGranted: Boolean,
        bluetoothOn: Boolean,
        shareHeartRateEnabled: Boolean,
        deviceConnected: Boolean,
        stats: BleHrStats,
        nowMs: Long,
        everConnected: Boolean = false,
    ): String = when {
        !permissionGranted -> "Permesso Bluetooth non concesso: battito live non disponibile"
        !bluetoothOn -> "Bluetooth spento: battito live non disponibile"
        !shareHeartRateEnabled && everConnected -> SHARE_HR_TEXT
        !shareHeartRateEnabled -> NOT_FOUND_TEXT
        !deviceConnected -> "Fitbit Air non collegato: battito live in attesa di connessione"
        stats.accepted == 0 -> "Collegato: nessun campione di battito ancora ricevuto"
        isLive(stats, nowMs) -> "Battito live: ${stats.lastBpm} bpm"
        else -> "Segnale battito perso: ultimo valore ${stats.lastBpm} bpm, non piu' aggiornato"
    }
}
