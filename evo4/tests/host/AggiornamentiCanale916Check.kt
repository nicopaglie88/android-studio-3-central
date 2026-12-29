import it.evoluzione.evo4.data.remote.UpdateChannelCall
import it.evoluzione.evo4.data.remote.UpdateChannelCallOutcome
import it.evoluzione.evo4.data.remote.UpdateChannelLogic
import java.io.File

/**
 * Lotto 916 (E98, scheda n. 20): canale «Aggiornamenti» via Worker.
 * - parse della risposta: solo dati validi (release coerente col nome
 *   file, URL https) diventano una build dichiarata;
 * - la risposta di STATO GENERICO del Worker (forma vera rilevata alla
 *   sonda del 2026-12-29: nessun campo build) NON e' un esito: canale
 *   non ancora attivo, MAI «sei aggiornato» inventato;
 * - confronto con la release installata: piu' nuova / nessuna novita'
 *   solo da risposte valide; sessione e rete dichiarate a parte;
 * - richiesta GET con JWT solo in header; guardia sorgente sul
 *   cablaggio (ViewModel/Screen/MainActivity).
 */
fun main() {
    val logic = UpdateChannelLogic

    // Etichette release installata
    check(logic.parseReleaseLabel("EVO4-1104") == 1104) { "label 1104" }
    check(logic.parseReleaseLabel(" EVO4-915 ") == 915) { "label con spazi" }
    check(logic.parseReleaseLabel(null) == null) { "label null" }
    check(logic.parseReleaseLabel("1.0.0") == null) { "label senza EVO4" }
    check(logic.expectedFileName(1105) == "EVO4-1105.apk") { "nome file atteso" }

    // Richiesta: GET, endpoint giusto, JWT solo in header
    val req = logic.buildRequest(" jwt-vero ")!!
    check(req.method == "GET") { "metodo GET" }
    check(req.url == UpdateChannelLogic.LATEST_BUILD_ENDPOINT) { "endpoint" }
    check(req.headers["Authorization"] == "Bearer jwt-vero") { "JWT in header" }
    check(!req.url.contains("jwt")) { "JWT mai in URL" }
    check(logic.buildRequest("  ") == null) { "senza JWT nessuna richiesta" }

    // Risposta valida completa (release numerica)
    val full = logic.parseLatestBuild(200,
        """{"release":1105,"fileName":"EVO4-1105.apk","url":"https://drive.google.com/file/d/xyz/view"}""")
    check(full != null && full.release == 1105 && full.fileName == "EVO4-1105.apk" &&
        full.url == "https://drive.google.com/file/d/xyz/view") { "risposta completa: $full" }

    // Release come stringa + nome in «nome», senza URL
    val strRel = logic.parseLatestBuild(200, """{"release":"1106","nome":"EVO4-1106.apk"}""")
    check(strRel != null && strRel.release == 1106 && strRel.url == null) { "release stringa: $strRel" }

    // Nome assente: ricostruito dalla release (forma dichiarata)
    val noName = logic.parseLatestBuild(200, """{"release":1107}""")
    check(noName != null && noName.fileName == "EVO4-1107.apk") { "nome da release: $noName" }

    // Nome incoerente con la release = risposta non valida
    check(logic.parseLatestBuild(200,
        """{"release":1105,"fileName":"EVO4-9999.apk","url":"https://x"}""") == null) { "nome incoerente rifiutato" }

    // URL non https = risposta non valida
    check(logic.parseLatestBuild(200,
        """{"release":1105,"fileName":"EVO4-1105.apk","url":"http://x"}""") == null) { "url http rifiutato" }

    // FORMA VERA OGGI: JSON di stato generico del Worker (sonda
    // 2026-12-29) — nessun campo build → nessuna build dichiarata.
    val workerStatus = """{"ok":true,"configured":true,"channel":"evo-canale (Cloudflare Worker)","dataTypes":["steps","sleep"]}"""
    check(logic.parseLatestBuild(200, workerStatus) == null) { "stato generico Worker != esito controllo" }

    // Errori HTTP e corpi vuoti
    check(logic.parseLatestBuild(401, """{"error":"unauthorized"}""") == null) { "401 nessuna build" }
    check(logic.parseLatestBuild(404, null) == null) { "404 nessuna build" }
    check(logic.parseLatestBuild(null, """{"release":1105}""") == null) { "rete assente nessuna build" }
    check(logic.parseLatestBuild(200, " ") == null) { "corpo vuoto nessuna build" }
    check(logic.parseLatestBuild(200, """{"release":0}""") == null) { "release 0 non valida" }

    // Stati dal confronto con l'installata
    val avail = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.OK, full, 200), installedRelease = 1104)
    check(avail.status == UpdateChannelLogic.ChannelStatus.UPDATE_AVAILABLE) { "disponibile: ${avail.status}" }
    check(avail.downloadUrl == "https://drive.google.com/file/d/xyz/view") { "URL scaricamento apribile" }
    check(avail.statusText.contains("EVO4-1105.apk")) { "testo disponibile: ${avail.statusText}" }

    val availNoUrl = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.OK, strRel, 200), installedRelease = 1104)
    check(availNoUrl.status == UpdateChannelLogic.ChannelStatus.UPDATE_AVAILABLE &&
        availNoUrl.downloadUrl == null) { "disponibile senza URL: nessun tasto inventato" }

    val upToDate = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.OK, full, 200), installedRelease = 1105)
    check(upToDate.status == UpdateChannelLogic.ChannelStatus.UP_TO_DATE) { "nessuna novita' da risposta valida" }
    check(upToDate.downloadUrl == null) { "nessuna novita': nessun download" }

    val notActive = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.OK, null, 200), installedRelease = 1104)
    check(notActive.status == UpdateChannelLogic.ChannelStatus.CHANNEL_NOT_ACTIVE) { "canale non attivo dichiarato" }
    check(!notActive.statusText.contains("Nessun aggiornamento")) { "mai 'nessun aggiornamento' senza dati: ${notActive.statusText}" }

    val noSession = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.NO_SESSION), installedRelease = 1104)
    check(noSession.status == UpdateChannelLogic.ChannelStatus.NO_SESSION) { "sessione dichiarata" }

    val netErr = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.NETWORK_ERROR), installedRelease = 1104)
    check(netErr.status == UpdateChannelLogic.ChannelStatus.NETWORK_ERROR) { "rete dichiarata" }

    val unreadable = logic.stateFromCall(
        UpdateChannelCall(UpdateChannelCallOutcome.OK, full, 200), installedRelease = null)
    check(unreadable.status == UpdateChannelLogic.ChannelStatus.CHANNEL_NOT_ACTIVE &&
        unreadable.latest == full) { "installata illeggibile: confronto dichiarato impossibile" }

    // Guardie sorgente: cablaggio vero in ViewModel, Screen, MainActivity
    val root = File(System.getProperty("user.dir"))
    fun src(rel: String) = File(root, rel).readText()
    val vm = src("app/src/main/java/it/evoluzione/evo4/ui/aggiornamenti/AggiornamentiViewModel.kt")
    check(vm.contains("channelChecker") && vm.contains("checkChannel()") &&
        vm.contains("stateFromCall")) { "ViewModel: checker + checkChannel cablati" }
    val screen = src("app/src/main/java/it/evoluzione/evo4/ui/aggiornamenti/AggiornamentiScreen.kt")
    check(screen.contains("Controlla aggiornamenti") && screen.contains("APK Yoghi") &&
        screen.contains("downloadUrl") && screen.contains("EvoTokens.Primary")) {
        "Screen: card canale, tasto controllo e tasto verde presenti" }
    val main = src("app/src/main/java/it/evoluzione/evo4/MainActivity.kt")
    check(main.contains("UpdateChannelHttpClient") && main.contains("channelChecker") &&
        main.contains("onOpenDownload") && main.contains("onCheckChannel")) {
        "MainActivity: checker iniettato e callback cablati" }

    println("AggiornamentiCanale916Check OK: parse rigoroso (stato generico Worker != esito), confronto onesto, JWT solo in header, cablaggio VM/Screen/MainActivity presente")
}
