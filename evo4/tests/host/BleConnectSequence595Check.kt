import it.evoluzione.evo4.data.ble.BleConnectSequenceLogic
import it.evoluzione.evo4.data.ble.BleConnectStep

fun ck595(cond: Boolean, msg: String) { if (!cond) throw AssertionError("BleConnectSequence595Check: $msg") }

fun main() {
    // Ordine provato dalla sonda: diretto salvato -> bonded -> sistema -> scansione riserva.
    ck595(BleConnectSequenceLogic.firstStep(true) == BleConnectStep.SAVED_DIRECT, "primo passo: diretto salvato")
    ck595(BleConnectSequenceLogic.firstStep(false) == BleConnectStep.BONDED_DIRECT, "senza salvato: bonded")
    ck595(BleConnectSequenceLogic.nextStepAfterFailure(BleConnectStep.SAVED_DIRECT) == BleConnectStep.BONDED_DIRECT, "salvato -> bonded")
    ck595(BleConnectSequenceLogic.nextStepAfterFailure(BleConnectStep.BONDED_DIRECT) == BleConnectStep.SYSTEM_CONNECTED, "bonded -> sistema")
    ck595(BleConnectSequenceLogic.nextStepAfterFailure(BleConnectStep.SYSTEM_CONNECTED) == BleConnectStep.SCAN_FALLBACK, "sistema -> scansione")
    ck595(BleConnectSequenceLogic.nextStepAfterFailure(BleConnectStep.SCAN_FALLBACK) == null, "scansione esaurita = non trovato")
    // Finestre limitate: mai attese infinite.
    ck595(BleConnectSequenceLogic.timeoutSec(BleConnectStep.SCAN_FALLBACK) == 45L, "timeout scansione 45s")
    ck595(BleConnectSequenceLogic.timeoutSec(BleConnectStep.SAVED_DIRECT) == 45L, "timeout diretto 45s")
    // Nome del dispositivo di Nicola.
    ck595(BleConnectSequenceLogic.isTargetName("Google Fitbit Air"), "nome Fitbit Air riconosciuto")
    ck595(!BleConnectSequenceLogic.isTargetName("Galaxy Watch"), "altro nome escluso")
    ck595(!BleConnectSequenceLogic.isTargetName(null), "nome null escluso")
    // Testi onesti: il non trovato dichiara la causa probabile e l'azione.
    val nf = BleConnectSequenceLogic.notFoundText()
    ck595(nf.contains("non trovato") && nf.contains("Google Health"), "testo non trovato onesto")
    ck595(BleConnectSequenceLogic.stepText(BleConnectStep.SCAN_FALLBACK).contains("ultimo tentativo"), "scansione dichiarata riserva")
    println("BleConnectSequence595Check OK")
}
