import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic
import java.io.File

/**
 * Check host lotto 515 (rilievo B verifica remota EVO4-826):
 * ripartenza del monitoraggio dopo AGGIORNAMENTO APP e RIAVVIO
 * TELEFONO, solo se era attivo per scelta esplicita.
 * - era attivo + MY_PACKAGE_REPLACED / BOOT_COMPLETED: riparte;
 * - era fermo: non riparte mai, per nessuna azione;
 * - azioni sconosciute o nulle: non riparte mai;
 * - il manifest reale dichiara permesso boot + receiver + azioni.
 */
fun main() {
    check(SessionServiceLogic.shouldRestartAfterSystemEvent(true, SessionServiceLogic.ACTION_PACKAGE_REPLACED)) {
        "attivo + update app: deve ripartire" }
    check(SessionServiceLogic.shouldRestartAfterSystemEvent(true, SessionServiceLogic.ACTION_BOOT_COMPLETED)) {
        "attivo + boot: deve ripartire" }
    check(!SessionServiceLogic.shouldRestartAfterSystemEvent(false, SessionServiceLogic.ACTION_PACKAGE_REPLACED)) {
        "fermo + update app: non riparte" }
    check(!SessionServiceLogic.shouldRestartAfterSystemEvent(false, SessionServiceLogic.ACTION_BOOT_COMPLETED)) {
        "fermo + boot: non riparte" }
    check(!SessionServiceLogic.shouldRestartAfterSystemEvent(true, "android.intent.action.TIME_SET")) {
        "azione sconosciuta: non riparte" }
    check(!SessionServiceLogic.shouldRestartAfterSystemEvent(true, null)) {
        "azione nulla: non riparte" }
    check(SessionServiceLogic.systemRestartActions().size == 3) { "azioni di ripartenza: attese 3 (lotto 615: +LOCKED_BOOT_COMPLETED)" }

    val manifest = File("app/src/main/AndroidManifest.xml").readText()
    val missing = SessionServiceLogic.missingRestartDeclarations(manifest)
    check(missing.isEmpty()) { "dichiarazioni ripartenza mancanti nel manifest reale: $missing" }
    val bare = "<manifest><application/></manifest>"
    check(SessionServiceLogic.missingRestartDeclarations(bare).size == 5) {
        "manifest vuoto: attese 5 dichiarazioni mancanti (lotto 615)" }

    println("SessionRestart515Check OK")
}
