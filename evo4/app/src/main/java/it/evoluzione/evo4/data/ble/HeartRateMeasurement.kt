package it.evoluzione.evo4.data.ble

/**
 * Parsing puro del pacchetto Bluetooth «Heart Rate Measurement»
 * (caratteristica standard 0x2A37, servizio 0x180D) — passo 237,
 * logica pura verificabile su host, nessuna dipendenza Android.
 *
 * E' il canale del battito live del Google Fitbit Air durante gli
 * allenamenti: il Fitbit Air espone il profilo Heart Rate standard
 * solo se in Google Health e' attiva la condivisione «Share heart
 * rate» (con «Always visible»); EVO legge SOLO questo pacchetto,
 * nessun altro dato passa da BLE (architettura dati 2026-12-21).
 *
 * Formato (Bluetooth SIG, GATT Specification Supplement):
 * - byte 0 = flags:
 *   bit 0: formato HR (0 = uint8, 1 = uint16 little-endian);
 *   bit 1-2: contatto sensore (0/1 = non supportato, 2 = supportato
 *     ma contatto NON rilevato, 3 = supportato e contatto rilevato);
 *   bit 3: campo Energy Expended presente (uint16 LE, kJ);
 *   bit 4: intervalli RR presenti (uint16 LE ciascuno, unita' 1/1024 s);
 *   bit 5-7: riservati, ignorati.
 * - poi HR (1 o 2 byte), poi Energy Expended se presente, poi RR.
 *
 * Onesta': pacchetto vuoto/troncato/malformato = eccezione dichiarata
 * (mai un battito inventato); HR fuori range fisiologico plausibile
 * resta nel parsing grezzo e viene scartato dalla sessione, non qui.
 */
data class HeartRateSample(
    val heartRateBpm: Int,
    /** null = contatto non supportato dal dispositivo; false = supportato ma non rilevato. */
    val sensorContactDetected: Boolean?,
    val energyExpendedKj: Int?,
    /** Intervalli RR in millisecondi (convertiti da 1/1024 s), vuoti se assenti. */
    val rrIntervalsMs: List<Double>,
)

object HeartRateMeasurement {
    /** UUID standard: servizio Heart Rate e caratteristica Measurement. */
    const val SERVICE_UUID: String = "0000180d-0000-1000-8000-00805f9b34fb"
    const val MEASUREMENT_UUID: String = "00002a37-0000-1000-8000-00805f9b34fb"

    fun parse(bytes: ByteArray): HeartRateSample {
        require(bytes.isNotEmpty()) { "pacchetto HR vuoto" }
        val flags = bytes[0].toInt() and 0xFF
        var offset = 1
        val hr16 = flags and 0x01 != 0
        val hrBytes = if (hr16) 2 else 1
        require(bytes.size >= offset + hrBytes) { "pacchetto HR troncato sul valore HR" }
        val bpm = if (hr16) u16le(bytes, offset) else bytes[offset].toInt() and 0xFF
        offset += hrBytes
        val contact = when ((flags shr 1) and 0x03) {
            3 -> true
            2 -> false
            else -> null
        }
        var energy: Int? = null
        if (flags and 0x08 != 0) {
            require(bytes.size >= offset + 2) { "pacchetto HR troncato su Energy Expended" }
            energy = u16le(bytes, offset)
            offset += 2
        }
        val rr = mutableListOf<Double>()
        if (flags and 0x10 != 0) {
            require((bytes.size - offset) % 2 == 0) { "pacchetto HR con RR dispari" }
            while (offset + 2 <= bytes.size) {
                rr += u16le(bytes, offset) * 1000.0 / 1024.0
                offset += 2
            }
        }
        return HeartRateSample(bpm, contact, energy, rr)
    }

    private fun u16le(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
}
