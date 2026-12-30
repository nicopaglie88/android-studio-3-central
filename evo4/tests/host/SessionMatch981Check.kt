import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.data.sync.SessionMatchLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.buildSessionsView
import it.evoluzione.evo4.ui.sessioni.verdictText

// Lotto 981 (E121, scheda n. 37 lato app): l'esito di abbinamento
// EVO↔Fitbit si legge dalla tabella server session_matches
// (riconciliazione Worker) e, quando la riga esiste, il testo del
// registro mostra l'esito server invece del verdetto locale — il caso
// guida e' il «non rilevata dall'automatico» locale del 2026-12-30
// smentito dalla riconciliazione. Righe di forma reale: valori della
// prova di accettazione chat 2 sul caso 2026-12-30 (Cardio Keytel
// 499,69 kcal su finestra EVO; Pesi kcal NULL dichiarate).
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0)
    // Sessione Cardio manuale con verdetto locale NON_RILEVATA (il caso
    // smentito): l'id server e' quello deterministico E107.
    val cardio = MergedSession(
        type = ManualSessionType.CARDIO, startSec = 1767085200L, endSec = 1767088140L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = "non rilevata dall'automatico sulla stessa finestra",
        effort = effort,
    )
    val cardioId = ManualSessionSyncLogic.serverId(cardio)
    val pesi = MergedSession(
        type = ManualSessionType.PESI, startSec = 1767078000L, endSec = 1767081340L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = null, effort = effort,
    )
    val pesiId = ManualSessionSyncLogic.serverId(pesi)

    val json = """
    [
      {"id":"a1","session_date":"2026-12-30","evo_session_id":"$cardioId","fitbit_session_key":"2026-12-30|exercise|1","classe":"Cardio","esito":"evo_vigente","regola":"1 attivita' Fitbit assorbite; finestra/durata/classe EVO vigenti","kcal_vigente":499.69,"kcal_metodo":"Keytel","minuti_vigenti":49.1,"annotazioni":"fc_sforzo_pre_inizio","computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a2","session_date":"2026-12-30","evo_session_id":"$pesiId","fitbit_session_key":"2026-12-30|exercise|2","classe":"Pesi","esito":"evo_vigente","regola":"2 attivita' Fitbit assorbite; finestra/durata/classe EVO vigenti","kcal_vigente":null,"kcal_metodo":"non_calcolabile_attesa_sync_scheda8","minuti_vigenti":55.7,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a3","session_date":"2026-12-30","evo_session_id":null,"fitbit_session_key":"2026-12-30|exercise|3","classe":"Cardio","esito":"fitbit_autonoma","regola":"nessuna sessione EVO abbinata: vige Fitbit","kcal_vigente":201,"kcal_metodo":"Fitbit","minuti_vigenti":28.5,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a4","session_date":"2026-12-30","evo_session_id":"rotta","classe":"Cardio"}
    ]
    """.trimIndent()

    // 1) Parsing: 3 righe valide (inclusa la fitbit_autonoma senza id
    // EVO), 1 corrotta contata (manca l'esito), nessuna eccezione.
    val parsed = SessionMatchLogic.parseMatches(json)
    ck(parsed != null, "parse: risposta leggibile")
    ck(parsed!!.matches.size == 3, "parse: 3 righe valide, trovate ${parsed.matches.size}")
    ck(parsed.skippedRows == 1, "parse: 1 riga corrotta contata, trovate ${parsed.skippedRows}")
    ck(SessionMatchLogic.parseMatches("non-json") == null, "parse: corpo illeggibile = null onesto")
    ck(SessionMatchLogic.parseMatches(null) == null, "parse: corpo assente = null onesto")

    // 2) Abbinamento per id deterministico E107; la riga autonoma non
    // abbina nessuna sessione EVO.
    val mCardio = SessionMatchLogic.forSession(parsed.matches, cardio)
    ck(mCardio != null && mCardio.esito == "evo_vigente", "match Cardio per id server")
    ck(SessionMatchLogic.forSession(parsed.matches, pesi)?.kcalVigente == null, "match Pesi: kcal null dichiarate")

    // 3) Testo server: esito + regola + minuti + kcal vigenti col
    // metodo; MAI il verdetto locale smentito.
    val tCardio = SessionMatchLogic.verdictTextFor(cardio, parsed.matches)
    ck(tCardio.contains("riconciliazione server"), "testo Cardio: sede server dichiarata: $tCardio")
    ck(tCardio.contains("499,7") && tCardio.contains("Keytel"), "testo Cardio: kcal vigenti col metodo: $tCardio")
    ck(!tCardio.contains("non rilevata"), "testo Cardio: il verdetto locale smentito non compare")
    val tPesi = SessionMatchLogic.verdictTextFor(pesi, parsed.matches)
    ck(tPesi.contains("non calcolabili") && tPesi.contains("non_calcolabile_attesa_sync_scheda8"),
        "testo Pesi: non-calcolabilita' dichiarata dal server, nessun numero inventato: $tPesi")

    // 4) Senza riga server: verdetto locale invariato (provvisorio alla
    // chiusura, mai presentato come esito server).
    ck(SessionMatchLogic.verdictTextFor(cardio, emptyList()) == verdictText(cardio),
        "senza righe: testo locale invariato")
    val altra = cardio.copy(startSec = cardio.startSec + 86400, endSec = cardio.endSec + 86400)
    ck(SessionMatchLogic.verdictTextFor(altra, parsed.matches) == verdictText(altra),
        "sessione senza riga: testo locale invariato")

    // 5) Vista Rilevamenti: la riga manuale usa l'esito server quando
    // le righe sono state lette; senza, il testo storico.
    val viewServer = buildSessionsView(null, listOf(cardio), monitoringConnected = false, serverMatches = parsed.matches)
    ck(viewServer.manualRows.single().contains("riconciliazione server"), "vista: riga con esito server")
    val viewLocal = buildSessionsView(null, listOf(cardio), monitoringConnected = false)
    ck(viewLocal.manualRows.single().contains("non rilevata dall'automatico"), "vista: senza righe resta il locale")

    // 6) Richiesta: senza JWT nessuna richiesta; con JWT punta alla
    // tabella session_matches con profilo evoluzione.
    val noJwt = NeonRestConfig(baseUrl = "https://neon.example/rest/v1", schema = "evoluzione", bearerToken = "")
    ck(SessionMatchLogic.buildFetchRequest(noJwt) == null, "richiesta: senza JWT null")
    val req = SessionMatchLogic.buildFetchRequest(
        NeonRestConfig(baseUrl = "https://neon.example/rest/v1", schema = "evoluzione", bearerToken = "jwt-di-prova"))
    ck(req != null && req.url == "https://neon.example/rest/v1/session_matches?select=*", "richiesta: URL tabella: ${req?.url}")
    ck(req!!.headers["Accept-Profile"] == "evoluzione", "richiesta: profilo evoluzione")

    println("SessionMatch981Check OK")
}
