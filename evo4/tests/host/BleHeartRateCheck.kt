import it.evoluzione.evo4.data.ble.BleHeartRateSession
import it.evoluzione.evo4.data.ble.HeartRateMeasurement

/**
 * Verifica host BLE battito live (passo 237): parsing pacchetto
 * Heart Rate Measurement standard (uint8/uint16, contatto, Energy
 * Expended, RR), malformati rifiutati, sessione con prerequisiti
 * onesti, scarti conteggiati, statistiche solo su accettati, live
 * solo con campione fresco.
 */
fun main() {
    // uint8 semplice: flags 0, HR 72.
    val s1 = HeartRateMeasurement.parse(byteArrayOf(0x00, 72))
    check(s1.heartRateBpm == 72 && s1.sensorContactDetected == null && s1.energyExpendedKj == null && s1.rrIntervalsMs.isEmpty()) { "uint8: $s1" }

    // uint16 LE: flags bit0, HR 300 = 0x012C (plausibilita' decisa dalla sessione, non dal parser).
    val s2 = HeartRateMeasurement.parse(byteArrayOf(0x01, 0x2C, 0x01))
    check(s2.heartRateBpm == 300) { "uint16: $s2" }

    // Contatto rilevato (flags 0b110) + Energy Expended 500 kJ (flags bit3): 0b1110, HR 80, EE 0x01F4.
    val s3 = HeartRateMeasurement.parse(byteArrayOf(0x0E, 80, 0xF4.toByte(), 0x01))
    check(s3.sensorContactDetected == true && s3.energyExpendedKj == 500 && s3.heartRateBpm == 80) { "contatto+EE: $s3" }

    // Contatto supportato ma NON rilevato: flags 0b100.
    val s4 = HeartRateMeasurement.parse(byteArrayOf(0x04, 65))
    check(s4.sensorContactDetected == false) { "contatto assente: $s4" }

    // RR: flags bit4, HR 60, RR 1024 (=1000 ms) e 512 (=500 ms).
    val s5 = HeartRateMeasurement.parse(byteArrayOf(0x10, 60, 0x00, 0x04, 0x00, 0x02))
    check(s5.rrIntervalsMs == listOf(1000.0, 500.0)) { "RR: $s5" }

    // Malformati: eccezione, mai battito inventato.
    check(runCatching { HeartRateMeasurement.parse(byteArrayOf()) }.isFailure) { "vuoto rifiutato" }
    check(runCatching { HeartRateMeasurement.parse(byteArrayOf(0x01, 0x2C)) }.isFailure) { "uint16 troncato rifiutato" }
    check(runCatching { HeartRateMeasurement.parse(byteArrayOf(0x08, 70, 0x01)) }.isFailure) { "EE troncato rifiutato" }
    check(runCatching { HeartRateMeasurement.parse(byteArrayOf(0x10, 60, 0x00)) }.isFailure) { "RR dispari rifiutato" }

    // Sessione: scarti (fuori range, contatto assente) conteggiati, statistiche solo su accettati.
    var stats = BleHeartRateSession.emptyStats()
    stats = BleHeartRateSession.accept(stats, s1, 1_000L) // 72 ok
    stats = BleHeartRateSession.accept(stats, s2, 2_000L) // 300 fuori range
    stats = BleHeartRateSession.accept(stats, s4, 3_000L) // contatto assente
    stats = BleHeartRateSession.accept(stats, HeartRateMeasurement.parse(byteArrayOf(0x00, 90)), 4_000L) // 90 ok
    check(stats.accepted == 2 && stats.rejected == 2) { "conteggi: $stats" }
    check(stats.lastBpm == 90 && stats.minBpm == 72 && stats.maxBpm == 90 && stats.avgBpm == 81.0) { "statistiche: $stats" }
    check(BleHeartRateSession.emptyStats().avgBpm == null) { "vuoto onesto: media null mai zero" }

    // Live solo con campione fresco.
    check(BleHeartRateSession.isLive(stats, 14_000L)) { "live a 10s esatti" }
    check(!BleHeartRateSession.isLive(stats, 14_001L)) { "stale oltre 10s" }
    check(!BleHeartRateSession.isLive(BleHeartRateSession.emptyStats(), 0L)) { "mai live senza campioni" }

    // Testi di stato: primo prerequisito mancante, poi collegato/live/perso.
    check(BleHeartRateSession.statusText(false, false, false, false, stats, 5_000L).contains("Permesso Bluetooth")) { "testo permesso" }
    check(BleHeartRateSession.statusText(true, false, false, false, stats, 5_000L).contains("Bluetooth spento")) { "testo bt spento" }
    check(BleHeartRateSession.statusText(true, true, false, false, stats, 5_000L, everConnected = true).contains("Share heart rate")) { "testo condivisione" }
    check(BleHeartRateSession.statusText(true, true, true, false, stats, 5_000L).contains("non collegato")) { "testo non collegato" }
    check(BleHeartRateSession.statusText(true, true, true, true, BleHeartRateSession.emptyStats(), 5_000L).contains("nessun campione")) { "testo collegato senza campioni" }
    check(BleHeartRateSession.statusText(true, true, true, true, stats, 5_000L) == "Battito live: 90 bpm") { "testo live" }
    check(BleHeartRateSession.statusText(true, true, true, true, stats, 99_000L).contains("Segnale battito perso")) { "testo segnale perso" }

    println("BleHeartRateCheck OK: parsing HR standard uint8/uint16/contatto/EE/RR, malformati rifiutati, sessione con scarti conteggiati e statistiche solo su accettati, live solo con campione fresco, testi prerequisiti onesti")
}
