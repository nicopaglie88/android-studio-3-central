package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.authUserTokenPresent
import java.time.LocalDate

/**
 * Ponte sessione di accesso -> lettura grezzi (passo 353, obiettivo
 * serale 2026-12-23: accesso -> dati in Home).
 *
 * Finora il lettore grezzi in Evoluzione era cablato in MainActivity
 * con la SOLA chiave per-progetto (configFromBuildKey): la sessione
 * Auth salvata dall'accesso in Account non arrivava mai al lettore,
 * quindi la policy RLS «evo_raw_read_authenticated» (applicata e
 * verificata il 2026-12-23) non poteva concedere nulla e il cancello
 * del passo 350 restava in fase UTENTE_ASSENTE anche dopo un accesso
 * riuscito. Questo ponte chiude l'anello con logica pura:
 *
 * - sessione valida (margine 30 s, stessa regola di
 *   [authUserTokenPresent]) -> config con accessToken = JWT di
 *   sessione: il trasporto lo mette nell'header Authorization, mai
 *   in URL/log/stati;
 * - sessione assente/scaduta/corrosa -> config con la sola chiave:
 *   il giro, se tentato, dichiara l'esito reale (rifiuto RLS), mai
 *   una lettura presunta;
 * - il cancello [buildRawReadGate] viene alimentato dagli stessi
 *   fatti, cosi' fase e config non possono divergere.
 *
 * Giro di sincronizzazione dello storico: la finestra copre TUTTA la
 * finestra reale dei dati di Nicola (archivio grezzi dal 2026-10-07,
 * prima lettura fetcher verificata) fino a oggi, con tetto dichiarato
 * di 400 giorni; le righe lette vengono persistite dal ViewModel via
 * EvoRepository.applyGoogleHealth (idempotente) e la Home le mostra
 * al ritorno da Evoluzione (MainActivity ricarica la Home a ogni
 * onBack da Evoluzione).
 */
object GoogleHealthRawAuthBridge {

    /** Primo giorno dell'archivio grezzi reale (prima lettura fetcher verificata 2026-12-22: dati dal 2026-10-07). */
    const val ARCHIVE_START_ISO: String = "2026-10-07"

    /** Tetto dichiarato della finestra storica: oltre, la sincronizzazione dichiara il troncamento. */
    const val MAX_HISTORY_DAYS: Int = 400

    /** Config di lettura per la sessione data: token solo se la sessione e' valida a [nowEpochMs]. */
    fun configForSession(
        rawKey: String?,
        session: SupabaseAuthSession?,
        nowEpochMs: Long,
    ): GoogleHealthRawReadConfig {
        val token = if (authUserTokenPresent(session, nowEpochMs)) session?.accessToken else null
        return GoogleHealthRawWiring.configFromBuildKeyAndToken(rawKey, token)
    }

    /** Cancello del giro reale alimentato dagli stessi fatti della config. */
    fun gateForSession(
        rawKey: String?,
        session: SupabaseAuthSession?,
        nowEpochMs: Long,
        roundTrip: RawReadRoundTrip = RawReadRoundTrip.NONE,
        roundTripRows: Int? = null,
        roundTripDetail: String? = null,
    ): RawReadGateState = buildRawReadGate(
        RawReadGateInput(
            keyWired = !rawKey.isNullOrBlank(),
            policyAppliedVerified = GoogleHealthRawReadPolicy.POLICY_APPLIED_VERIFIED,
            userTokenPresent = authUserTokenPresent(session, nowEpochMs),
            roundTrip = roundTrip,
            roundTripRows = roundTripRows,
            roundTripDetail = roundTripDetail,
        )
    )

    /**
     * Date ISO della finestra storica completa: da [ARCHIVE_START_ISO]
     * a [todayIso] inclusi, in ordine. Input non valido o oggi prima
     * dell'inizio archivio -> lista vuota dichiarata (nessuna data
     * inventata). Oltre [MAX_HISTORY_DAYS] la finestra parte dal
     * giorno piu' recente che rientra nel tetto.
     */
    fun historyWindowDates(todayIso: String): List<String> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrNull() ?: return emptyList()
        val start = LocalDate.parse(ARCHIVE_START_ISO)
        if (today.isBefore(start)) return emptyList()
        var first = start
        val totalDays = today.toEpochDay() - start.toEpochDay() + 1
        if (totalDays > MAX_HISTORY_DAYS) first = today.minusDays((MAX_HISTORY_DAYS - 1).toLong())
        val dates = ArrayList<String>()
        var d = first
        while (!d.isAfter(today)) {
            dates += d.toString()
            d = d.plusDays(1)
        }
        return dates
    }

    /** Testo onesto della sincronizzazione storica per la finestra data. */
    fun historyWindowText(dates: List<String>): String = when {
        dates.isEmpty() ->
            "Sincronizzazione storico grezzi: finestra vuota (oggi prima dell'inizio archivio $ARCHIVE_START_ISO), nessuna lettura tentata"
        else ->
            "Sincronizzazione storico grezzi: ${dates.size} giorni dal ${dates.first()} al ${dates.last()} (finestra reale dei dati, archivio dal $ARCHIVE_START_ISO)"
    }
}
