import it.evoluzione.evo4.data.ble.BleDisconnectKind
import it.evoluzione.evo4.data.ble.BleRobustnessLogic

fun ckb(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Codici GATT della tabella provata (sonda v2.17)
    ckb(BleRobustnessLogic.disconnectInfo(0).kind == BleDisconnectKind.REGULAR, "0 regolare")
    ckb(BleRobustnessLogic.disconnectInfo(133).kind == BleDisconnectKind.STACK_ERROR, "133 stack")
    ckb(BleRobustnessLogic.disconnectInfo(8).kind == BleDisconnectKind.CONNECT_TIMEOUT, "8 timeout")
    ckb(BleRobustnessLogic.disconnectInfo(19).kind == BleDisconnectKind.DEVICE_CLOSED, "19 dispositivo")
    ckb(BleRobustnessLogic.disconnectInfo(22).kind == BleDisconnectKind.PHONE_CLOSED, "22 telefono")
    val unknown = BleRobustnessLogic.disconnectInfo(999)
    ckb(unknown.kind == BleDisconnectKind.UNKNOWN && unknown.note.contains("999"), "ignoto dichiarato")

    // Tentativi: primo diretto 45 s, successivi autoConnect 300 s
    ckb(!BleRobustnessLogic.useAutoConnect(1) && BleRobustnessLogic.attemptWindowSec(1) == 45L, "primo diretto")
    ckb(BleRobustnessLogic.useAutoConnect(2) && BleRobustnessLogic.attemptWindowSec(3) == 300L, "successivi autoConnect")

    // Attesa crescente con tetto ~4 min + jitter deterministico
    val b1 = BleRobustnessLogic.backoffSec(1)
    val b2 = BleRobustnessLogic.backoffSec(2)
    val b3 = BleRobustnessLogic.backoffSec(3)
    val bBig = BleRobustnessLogic.backoffSec(12)
    ckb(b1 in 15..18 && b2 > b1 && b3 > b2, "backoff crescente: $b1 $b2 $b3")
    ckb(bBig in 240..300, "backoff con tetto: $bBig")
    ckb(BleRobustnessLogic.backoffSec(2) == b2, "jitter deterministico")

    // Watchdog: flusso morto solo con notifiche attive e silenzio > 20 s
    ckb(!BleRobustnessLogic.flowDead(nowSec = 100, notifyingSinceSec = null, lastSampleSec = null), "mai notificato")
    ckb(!BleRobustnessLogic.flowDead(nowSec = 110, notifyingSinceSec = 100, lastSampleSec = 105), "finestra iniziale")
    ckb(!BleRobustnessLogic.flowDead(nowSec = 130, notifyingSinceSec = 100, lastSampleSec = 115), "campione recente")
    ckb(BleRobustnessLogic.flowDead(nowSec = 141, notifyingSinceSec = 100, lastSampleSec = 115), "silenzio 26 s = morto")
    ckb(BleRobustnessLogic.flowDead(nowSec = 200, notifyingSinceSec = 100, lastSampleSec = null), "mai un campione = morto")

    // Igiene GATT: callback di generazioni vecchie ignorate
    ckb(BleRobustnessLogic.isCurrentGeneration(3, 3), "generazione corrente")
    ckb(!BleRobustnessLogic.isCurrentGeneration(2, 3), "generazione vecchia ignorata")

    println("BleRobustnessCheck OK")
}
