import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic
import java.io.File

/**
 * Check host lotto 615 (fronte E5, requisito di Nicola 2026-12-26
 * 09:25: il monitoraggio attivato deve restare acceso da solo):
 * - LOCKED_BOOT_COMPLETED (primo segnale di riavvio, prima dello
 *   sblocco) fa ripartire il monitoraggio SOLO se era attivo;
 * - onTaskRemoved (app chiusa dai Recenti): riparte SOLO se attivo;
 * - il manifest reale dichiara la nuova azione nel receiver.
 */
fun main() {
    check(SessionServiceLogic.shouldRestartAfterSystemEvent(true, SessionServiceLogic.ACTION_LOCKED_BOOT_COMPLETED)) {
        "attivo + locked boot: deve ripartire" }
    check(!SessionServiceLogic.shouldRestartAfterSystemEvent(false, SessionServiceLogic.ACTION_LOCKED_BOOT_COMPLETED)) {
        "fermo + locked boot: non riparte" }
    check(SessionServiceLogic.shouldRestartAfterTaskRemoved(true)) { "attivo + task removed: riparte" }
    check(!SessionServiceLogic.shouldRestartAfterTaskRemoved(false)) { "fermo + task removed: non riparte" }
    check(SessionServiceLogic.restartEventLabel(SessionServiceLogic.ACTION_LOCKED_BOOT_COMPLETED) == "riavvio del telefono") {
        "etichetta locked boot onesta" }
    val manifest = File("app/src/main/AndroidManifest.xml").readText()
    check(SessionServiceLogic.missingRestartDeclarations(manifest).isEmpty()) {
        "manifest reale: dichiarazioni ripartenza complete (615)" }
    println("SessionPersist615Check OK")
}
