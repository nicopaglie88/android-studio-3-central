import it.evoluzione.evo4.data.remote.UpdateChannelCall
import it.evoluzione.evo4.data.remote.UpdateChannelCallOutcome
import it.evoluzione.evo4.data.remote.UpdateChannelLogic
import java.io.File

/**
 * Lotto 997 (E127): allineamento al SISTEMA AGGIORNAMENTI UNICO.
 * - il canale legge il MANIFESTO unico GET /aggiornamenti (non piu'
 *   la rotta ultima-build mai attivata): solo la voce del pacchetto
 *   EVO, solo il suo «latest» official (candidate ignorato);
 * - offerta valida solo con version_code>0, url https e sha256
 *   64-hex (il manifesto pubblica solo righe con sha);
 * - parita' di versione = NESSUN INTERVENTO (testo dichiarato);
 * - build piu' nuova = offerta nel manifesto, installazione
 *   SILENZIOSA via ponte YOGHI/Remote dichiarata nel testo; nessun
 *   download dall'app (downloadUrl assente dal sorgente).
 */
fun main() {
    val logic = UpdateChannelLogic
    val sha = "b2e45386e2fddf285748f4b34502500ea5f15fe2d81cbc7ce80b547f483e71a5"
    val urlRelease = "https://github.com/nicopaglie88/android-studio-3-central/releases/download/evo4-1196/app-debug.apk"

    // Endpoint = manifesto unico; JWT solo in header
    check(UpdateChannelLogic.MANIFEST_ENDPOINT.endsWith("/aggiornamenti")) { "endpoint manifesto" }
    val req = logic.buildRequest(" jwt-vero ")!!
    check(req.url == UpdateChannelLogic.MANIFEST_ENDPOINT) { "richiesta sul manifesto" }
    check(req.headers["Authorization"] == "Bearer jwt-vero" && !req.url.contains("jwt")) { "JWT solo in header" }
    check(logic.buildRequest(" ") == null) { "senza JWT nessuna richiesta" }

    // Manifesto valido: voce EVO con latest official + candidate (ignorato)
    val manifest = """{"generated_at_epoch_ms":1767225600000,"apps":[{"package":"it.yoghi.control","latest":{"version_code":11,"version_name":"0.11","url":"https://x/y.apk","sha256":"$sha","state":"published","published_at":"2026-12-31T00:00:00Z"}},{"package":"it.evoluzione.evo4","latest":{"version_code":1196,"version_name":"0.1.0+1196","url":"$urlRelease","sha256":"$sha","state":"published","published_at":"2026-12-31T16:46:19Z"},"latest_candidate":{"version_code":1182,"version_name":"0.1.0+1182","url":"https://x/c.apk","sha256":"$sha","state":"published","published_at":"2026-12-30T00:00:00Z"}}]}"""
    val latest = logic.parseManifestLatest(200, manifest)
    check(latest != null && latest.release == 1196 && latest.versionName == "0.1.0+1196" &&
        latest.sha256 == sha && latest.url == urlRelease && latest.fileName == "EVO4-1196.apk") {
        "offerta EVO dal manifesto (official, candidate ignorato): $latest" }

    // Pacchetto EVO assente -> nessuna offerta
    check(logic.parseManifestLatest(200,
        """{"apps":[{"package":"it.yoghi.control","latest":{"version_code":11,"version_name":"0.11","url":"https://x/y.apk","sha256":"$sha","state":"published"}}]}""") == null) {
        "altra app non e' un'offerta EVO" }

    // Sha mancante o non hex -> offerta non valida (mai senza sha)
    check(logic.parseManifestLatest(200,
        """{"apps":[{"package":"it.evoluzione.evo4","latest":{"version_code":1196,"version_name":"0.1.0+1196","url":"$urlRelease","state":"published"}}]}""") == null) { "senza sha nessuna offerta" }
    check(logic.parseManifestLatest(200,
        """{"apps":[{"package":"it.evoluzione.evo4","latest":{"version_code":1196,"version_name":"0.1.0+1196","url":"$urlRelease","sha256":"abc","state":"published"}}]}""") == null) { "sha corto nessuna offerta" }

    // URL non https -> non valida
    check(logic.parseManifestLatest(200,
        """{"apps":[{"package":"it.evoluzione.evo4","latest":{"version_code":1196,"version_name":"0.1.0+1196","url":"http://x/a.apk","sha256":"$sha","state":"published"}}]}""") == null) { "url http rifiutato" }

    // Stato generico Worker / errori / vuoto -> nessuna offerta
    check(logic.parseManifestLatest(200, """{"ok":true,"configured":true}""") == null) { "stato generico != offerta" }
    check(logic.parseManifestLatest(401, manifest) == null) { "401 nessuna offerta" }
    check(logic.parseManifestLatest(200, " ") == null) { "corpo vuoto nessuna offerta" }
    check(logic.parseManifestLatest(null, manifest) == null) { "rete assente nessuna offerta" }

    // PARITA': nessun intervento, dichiarato nel testo
    val parity = logic.stateFromCall(UpdateChannelCall(UpdateChannelCallOutcome.OK, latest, 200), installedRelease = 1196)
    check(parity.status == UpdateChannelLogic.ChannelStatus.UP_TO_DATE) { "parita' = aggiornato" }
    check(parity.statusText.contains("Nessun intervento") && parity.statusText.contains("parità")) {
        "testo parita' = nessun intervento: ${parity.statusText}" }

    // PIU' NUOVA: offerta nel manifesto, ponte silenzioso dichiarato
    val avail = logic.stateFromCall(UpdateChannelCall(UpdateChannelCallOutcome.OK, latest, 200), installedRelease = 1186)
    check(avail.status == UpdateChannelLogic.ChannelStatus.UPDATE_AVAILABLE) { "piu' nuova = disponibile" }
    check(avail.statusText.contains("silenziosa") && avail.statusText.contains("manifesto")) {
        "testo disponibile dichiara ponte silenzioso: ${avail.statusText}" }
    check(!avail.statusText.contains("Scaricalo")) { "nessun invito a scaricare dall'app" }

    // PIU' VECCHIA del manifesto: mai downgrade proposto
    val older = logic.stateFromCall(UpdateChannelCall(UpdateChannelCallOutcome.OK, latest, 200), installedRelease = 1200)
    check(older.status == UpdateChannelLogic.ChannelStatus.UP_TO_DATE) { "mai downgrade" }

    // Nessuna offerta dichiarata: canale onesto, mai «sei aggiornato»
    val none = logic.stateFromCall(UpdateChannelCall(UpdateChannelCallOutcome.OK, null, 200), installedRelease = 1186)
    check(none.status == UpdateChannelLogic.ChannelStatus.CHANNEL_NOT_ACTIVE &&
        !none.statusText.contains("Nessun intervento")) { "senza offerta nessun esito presunto" }

    // Guardia sorgente: nessun download dall'app nel nuovo contratto
    val root = File(System.getProperty("user.dir"))
    fun src(rel: String) = File(root, rel).readText()
    val logicSrc = src("app/src/main/java/it/evoluzione/evo4/data/remote/UpdateChannelLogic.kt")
    check(!logicSrc.contains("downloadUrl") && !logicSrc.contains("ultima-build")) {
        "logica: nessun downloadUrl, nessuna rotta ultima-build" }
    val screen = src("app/src/main/java/it/evoluzione/evo4/ui/aggiornamenti/AggiornamentiScreen.kt")
    check(!screen.contains("Scarica") && !screen.contains("onOpenDownload") &&
        screen.contains("Controlla aggiornamenti")) { "screen: niente tasto Scarica, controllo resta" }
    val main = src("app/src/main/java/it/evoluzione/evo4/MainActivity.kt")
    check(!main.contains("onOpenDownload") && main.contains("UpdateChannelHttpClient")) {
        "MainActivity: callback download rimossa, checker resta" }

    println("AggiornamentiUnico997Check OK: manifesto unico (solo latest official EVO, sha obbligatorio), parita'=nessun intervento, ponte silenzioso dichiarato, nessun download in app")
}
