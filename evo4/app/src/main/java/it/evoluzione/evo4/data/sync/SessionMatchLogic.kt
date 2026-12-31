package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.verdictText
import java.util.Locale

/**
 * Lettura degli esiti di abbinamento EVO↔Fitbit dalla tabella server
 * `evoluzione.session_matches` — lotto 981 (E121, scheda n. 37 lato app;
 * disposizione della principale 2026-12-30 11:02).
 *
 * La sede autorevole dell'abbinamento e' la riconciliazione del Worker
 * (`reconcileDay`, deploy 2e6ee447, provata sul caso 2026-12-30 da
 * chat 2): il confronto locale in app (mergeManualWithAuto) vede solo
 * le automatiche note al monitoraggio e il 2026-12-30 ha prodotto un
 * «non rilevata dall'automatico» sbagliato per una sessione che il
 * server aveva abbinato. Da questo lotto le superfici del registro
 * mostrano l'esito server quando la sua riga esiste; senza riga il
 * verdetto locale resta, dichiarato provvisorio per costruzione.
 *
 * Contratto verificato alla fonte (information_schema + righe reali,
 * 2026-12-30): colonne id, session_date, evo_session_id,
 * fitbit_session_key, classe, esito, regola, kcal_vigente, kcal_metodo,
 * minuti_vigenti, annotazioni, computed_at. Esiti: «evo_vigente»,
 * «fitbit_autonoma» (evo_session_id null: non riguarda le sessioni
 * EVO), «assorbita». kcal_metodo puo' dichiarare la non-calcolabilita'
 * («non_calcolabile_…»): il testo la riporta come tale, mai un numero.
 *
 * Onesta': risposta illeggibile = null; righe con evo_session_id ma
 * campi essenziali illeggibili = saltate e CONTEGGIATE; nessun esito
 * viene inventato in app — i valori vigenti sono quelli del Worker.
 */
data class SessionMatch(
    val sessionDate: String,
    val evoSessionId: String?,
    val fitbitSessionKey: String?,
    val classe: String,
    val esito: String,
    val regola: String?,
    val kcalVigente: Double?,
    val kcalMetodo: String?,
    val minutiVigenti: Double?,
    val annotazioni: String?,
)

object SessionMatchLogic {

    const val TABLE: String = "session_matches"

    /**
     * Richiesta GET sulla tabella session_matches (stesso schema di
     * WorkoutPullLogic.buildFetchRequest, che ammette solo le tabelle
     * workout: qui il builder e' proprio e non tocca TABLES_IN_ORDER).
     * Null senza token o senza base: nessuna richiesta parte.
     */
    fun buildFetchRequest(config: NeonRestConfig): NeonHttpRequest? {
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = "$base/$TABLE?select=*",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
            ),
            body = null,
        )
    }

    /**
     * Righe session_matches da una risposta PostgREST. Null se il corpo
     * non e' un array leggibile. Le righe senza evo_session_id
     * (fitbit_autonoma) sono valide e restano nella lista: il chiamante
     * le usa solo tramite forSession, che abbina per id EVO.
     */
    fun parseMatches(json: String?): SessionMatchesParse? {
        val rows = WorkoutPullLogic.parseTable(json) ?: return null
        val matches = ArrayList<SessionMatch>()
        var skipped = 0
        for (row in rows) {
            val decoded = runCatching { decodeRow(row) }.getOrNull()
            if (decoded == null) skipped++ else matches += decoded
        }
        return SessionMatchesParse(matches, skipped)
    }

    private fun decodeRow(row: Map<String, Any?>): SessionMatch? {
        val date = row["session_date"] as? String ?: return null
        val classe = row["classe"] as? String ?: return null
        val esito = row["esito"] as? String ?: return null
        return SessionMatch(
            sessionDate = date,
            evoSessionId = row["evo_session_id"] as? String,
            fitbitSessionKey = row["fitbit_session_key"] as? String,
            classe = classe,
            esito = esito,
            regola = row["regola"] as? String,
            kcalVigente = (row["kcal_vigente"] as? Number)?.toDouble(),
            kcalMetodo = row["kcal_metodo"] as? String,
            minutiVigenti = (row["minuti_vigenti"] as? Number)?.toDouble(),
            annotazioni = row["annotazioni"] as? String,
        )
    }

    /** Riga server della sessione manuale: abbinamento per id deterministico E107. */
    fun forSession(matches: List<SessionMatch>, session: MergedSession): SessionMatch? {
        val id = ManualSessionSyncLogic.serverId(session)
        return matches.firstOrNull { it.evoSessionId == id }
    }

    /**
     * Testo onesto dell'esito server per la vista del registro: esito,
     * regola dichiarata dal Worker, minuti vigenti e kcal vigenti col
     * metodo — o la non-calcolabilita' dichiarata dal server, mai un
     * numero inventato. Esito sconosciuto: riportato verbatim con la
     * regola, senza interpretazioni aggiunte.
     */
    fun serverVerdictText(match: SessionMatch): String {
        val head = when (match.esito) {
            "evo_vigente" -> "riconciliazione server: sessione EVO vigente (automatico assorbito)"
            "assorbita" -> "riconciliazione server: automatico assorbito nella sessione EVO"
            else -> "riconciliazione server: esito «${match.esito}»"
        }
        val parts = mutableListOf(head)
        match.regola?.takeIf { it.isNotBlank() }?.let { parts += it }
        match.minutiVigenti?.let { parts += "minuti vigenti ${formatNum(it)}" }
        val kcal = match.kcalVigente
        val metodo = match.kcalMetodo
        when {
            kcal != null -> parts += "kcal vigenti ${formatNum(kcal)} (${metodo ?: "metodo non dichiarato"})"
            metodo != null && metodo.startsWith("non_calcolabile") ->
                parts += "kcal non calcolabili (dichiarato dal server: $metodo)"
            metodo != null -> parts += "kcal vigenti n.d. (metodo $metodo)"
            else -> parts += "kcal vigenti n.d."
        }
        match.annotazioni?.takeIf { it.isNotBlank() }?.let { parts += it }
        return parts.joinToString(" · ")
    }

    /**
     * Testo del verdetto per le superfici del REGISTRO: se la
     * riconciliazione server ha gia' prodotto la riga di questa
     * sessione, vince l'esito server (sede autorevole — il verdetto
     * locale «non rilevata» e' stato smentito sul campo il
     * 2026-12-30); senza riga server resta il verdetto locale, che
     * alla chiusura e' l'unico possibile (la riga nasce alle
     * elaborazioni successive del Worker) e non viene mai presentato
     * come esito server.
     */
    fun verdictTextFor(session: MergedSession, matches: List<SessionMatch>): String =
        forSession(matches, session)?.let { serverVerdictText(it) } ?: verdictText(session)

    /**
     * Righe-verdetto per la superficie SEMPRE raggiungibile (lotto 985,
     * E123): una riga per sessione del registro che ha la sua riga
     * server, formato «TIPO: testo server». Le righe `fitbit_autonoma`
     * (evo_session_id null) non abbinano nessuna sessione EVO in
     * [forSession] e restano fuori per costruzione. Senza righe server
     * la lista e' vuota: nessun verdetto inventato.
     */
    fun verdictRowsForSessions(matches: List<SessionMatch>, sessions: List<MergedSession>): List<String> =
        sessions.mapNotNull { s -> forSession(matches, s)?.let { "${s.type}: ${serverVerdictText(it)}" } }

    /**
     * Vista «Sessioni riconciliate» (lotto 988, Serie 2 Coppia A A1,
     * R11): una riga per OGNI riga session_matches — comprese le
     * `fitbit_autonoma` (evo_session_id null), che [verdictRowsForSessions]
     * esclude per costruzione perche' non sono verdetti di sessioni
     * EVO ma che sono sessioni riconciliate a pieno titolo (fonte
     * vigente, metodo e frammenti assorbiti dichiarati dal server).
     * Formato «DATA · CLASSE: <testo server>»; ordine deterministico
     * per data, classe e chiave Fitbit. Nessun valore inventato: il
     * testo e' quello del Worker via [serverVerdictText].
     */
    fun reconciledRows(matches: List<SessionMatch>): List<String> =
        matches
            .sortedWith(compareBy({ it.sessionDate }, { it.classe }, { it.fitbitSessionKey ?: "" }))
            .map { "${it.sessionDate} · ${it.classe}: ${serverVerdictText(it)}" }

    /**
     * Stato vuoto DICHIARATO della vista «Sessioni riconciliate»
     * (scheda C/P A1, combinazione 2): senza righe server la vista lo
     * dice esplicitamente — nessun valore di ripiego, nessuna riga
     * inventata. Null quando le righe ci sono.
     */
    fun reconciledEmptyText(matches: List<SessionMatch>): String? =
        if (matches.isEmpty())
            "nessuna sessione riconciliata dal server: la vista si popola alle elaborazioni del Worker"
        else null

    private fun formatNum(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString()
        else String.format(Locale.ITALY, "%.1f", v)
}

/** Righe session_matches lette dal server + righe illeggibili contate. */
data class SessionMatchesParse(
    val matches: List<SessionMatch>,
    val skippedRows: Int,
)

enum class SessionMatchPullOutcome { NO_SESSION, FAILED, FETCHED }

data class SessionMatchPullResult(
    val outcome: SessionMatchPullOutcome,
    val matches: List<SessionMatch> = emptyList(),
    val skippedRows: Int = 0,
    val httpStatus: Int? = null,
)
