import it.evoluzione.evo4.ui.home.HomeRefreshBarLogic
import it.evoluzione.evo4.ui.evoluzione.RefreshWaitLogic
import java.io.File

fun ck601(cond: Boolean, msg: String) { if (!cond) throw AssertionError("RefreshRow601Check: $msg") }

/** Lotto 601 (residuo AGG-598 provato sul campo sulla build 880, 2026-12-25
 * 20:51-21:13): al tap su «Aggiorna» la richiesta partiva ma la riga in
 * Home/Dashboard non mostrava NESSUNO stato di lavoro durante l'attesa.
 * La riga ora mostra indicatore + testo breve finche' l'attesa e' in corso;
 * a esito chiuso torna ai due canali (dettaglio in Evoluzione). */
fun main() {
    ck601(HomeRefreshBarLogic.rowStatusText(true, null) == HomeRefreshBarLogic.WAITING_TEXT, "in esecuzione = in corso")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Aggiornamento in corso: controllo l'arrivo dei dati nuovi…") == HomeRefreshBarLogic.WAITING_TEXT, "attesa attiva = in corso")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Aggiornamento in corso da 3 min: controllo l'arrivo dei dati nuovi…") == HomeRefreshBarLogic.WAITING_TEXT, "attesa attiva con minuti = in corso")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Richiesta di aggiornamento n. 22 registrata: i fetcher la raccolgono entro pochi minuti. Non ancora aggiornato.") == HomeRefreshBarLogic.WAITING_TEXT, "richiesta registrata = in corso")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Aggiornamento ancora in arrivo: i fetcher non hanno completato entro 15 minuti.") == HomeRefreshBarLogic.ARRIVING_TEXT, "tetto scaduto = in arrivo, mai aggiornato")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Richiesta n. 22 completata dai fetcher: i dati nuovi si dichiarano arrivati quando vengono letti in app.") == null, "completata = riga torna ai canali")
    ck601(HomeRefreshBarLogic.rowStatusText(false, "Richiesta n. 22 NON riuscita lato server: aggiornamento non avvenuto.") == null, "fallita = riga torna ai canali")
    ck601(HomeRefreshBarLogic.rowStatusText(false, null) == null, "mai premuto = canali")
    // Tetto e rilettura intermedia (stesso lotto correttivo).
    ck601(RefreshWaitLogic.MAX_WAIT_MS >= 25 * 60_000L, "tetto attesa >= 25 min")
    ck601(!RefreshWaitLogic.shouldInterimReload(1) && RefreshWaitLogic.shouldInterimReload(4) && RefreshWaitLogic.shouldInterimReload(8), "rilettura intermedia ogni 4 controlli")
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").readText()
    ck601(vm.contains("shouldInterimReload(pollCount)"), "rilettura intermedia cablata nell'attesa")
    val home = File("app/src/main/java/it/evoluzione/evo4/ui/home/HomeScreen.kt").readText()
    ck601(home.contains("CircularProgressIndicator") && home.contains("statusText != null"), "indicatore di attesa reso nella riga")
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    ck601(main.contains("HomeRefreshBarLogic.rowStatusText"), "stato Evoluzione collegato alla riga in MainActivity")
    ck601(main.split("HomeRefreshBarLogic.rowStatusText").size - 1 >= 2, "collegato sia in Home sia in Dashboard")
    println("RefreshRow601Check OK")
}
