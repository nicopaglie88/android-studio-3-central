package it.evoluzione.evo4.data.ble

/**
 * Sequenza di collegamento BLE — lotto 595 (guasto provato sul campo
 * 2026-12-25 19:18: «Ricerca del Fitbit Air in corso…» infinita).
 * Il porting precedente implementava SOLO la scansione, che e' la
 * RISERVA nella disciplina provata dalla sonda «Analisi Fitbit»
 * 2.17: l'Air annuncia il servizio battito solo quando la
 * condivisione Google Health e' «sveglia», quindi la via affidabile
 * e' la connessione DIRETTA al dispositivo associato. Ordine:
 * 1) indirizzo salvato al primo collegamento riuscito (diretto);
 * 2) dispositivo associato (bonded) il cui nome contiene «Fitbit Air»;
 * 3) dispositivo gia' connesso a livello di sistema (GATT);
 * 4) scansione SOLO come riserva, CON timeout dichiarato.
 * Ogni passo ha una finestra limitata: allo scadere si passa al
 * passo successivo; esauriti i passi, lo stato e' «non trovato»
 * dichiarato — mai piu' una ricerca infinita. Logica pura: il
 * client Android esegue, qui si decide l'ordine e i testi.
 */
enum class BleConnectStep { SAVED_DIRECT, BONDED_DIRECT, SYSTEM_CONNECTED, SCAN_FALLBACK }

object BleConnectSequenceLogic {
    /** Finestra del tentativo diretto (s), come nella sonda. */
    const val DIRECT_TIMEOUT_SEC: Long = 45

    /** Finestra della scansione di riserva (s): poi «non trovato». */
    const val SCAN_TIMEOUT_SEC: Long = 45

    /** Nome atteso del dispositivo di Nicola. */
    const val TARGET_NAME_HINT: String = "Fitbit Air"

    fun isTargetName(name: String?): Boolean =
        name?.contains(TARGET_NAME_HINT, ignoreCase = true) == true

    /** Primo passo: diretto all'indirizzo salvato se esiste, altrimenti al bonded. */
    fun firstStep(hasSavedAddress: Boolean): BleConnectStep =
        if (hasSavedAddress) BleConnectStep.SAVED_DIRECT else BleConnectStep.BONDED_DIRECT

    /** Passo successivo dopo un fallimento; null = passi esauriti («non trovato»). */
    fun nextStepAfterFailure(step: BleConnectStep): BleConnectStep? = when (step) {
        BleConnectStep.SAVED_DIRECT -> BleConnectStep.BONDED_DIRECT
        BleConnectStep.BONDED_DIRECT -> BleConnectStep.SYSTEM_CONNECTED
        BleConnectStep.SYSTEM_CONNECTED -> BleConnectStep.SCAN_FALLBACK
        BleConnectStep.SCAN_FALLBACK -> null
    }

    /** Finestra (s) concessa al passo. */
    fun timeoutSec(step: BleConnectStep): Long = when (step) {
        BleConnectStep.SCAN_FALLBACK -> SCAN_TIMEOUT_SEC
        else -> DIRECT_TIMEOUT_SEC
    }

    /** Testo breve del passo in corso (mai «in corso» senza fine dichiarata). */
    fun stepText(step: BleConnectStep): String = when (step) {
        BleConnectStep.SAVED_DIRECT -> "Connessione diretta al Fitbit Air…"
        BleConnectStep.BONDED_DIRECT -> "Connessione diretta al Fitbit Air associato…"
        BleConnectStep.SYSTEM_CONNECTED -> "Aggancio al Fitbit Air già connesso…"
        BleConnectStep.SCAN_FALLBACK -> "Ricerca del Fitbit Air (ultimo tentativo)…"
    }

    /**
     * Stato onesto a passi esauriti: dichiara il non trovato e la
     * causa probabile provata dalla sonda (finestra di condivisione
     * Google Health chiusa), con l'azione per Nicola.
     */
    fun notFoundText(): String =
        "Fitbit Air non trovato: se la condivisione del battito è chiusa, apri Google Health per riattivarla, poi riprova."
}
