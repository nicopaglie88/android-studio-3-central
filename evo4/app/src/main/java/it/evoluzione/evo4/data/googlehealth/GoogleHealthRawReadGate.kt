package it.evoluzione.evo4.data.googlehealth

/**
 * Cancello onesto del GIRO DI LETTURA REALE dei grezzi dall'app
 * (passo 350, fronte 1 dei collegamenti veri).
 *
 * Stato reale aggiornato allo SBLOCCO del 2026-12-23 (ok di Nicola,
 * chat principale): la policy RLS di sola lettura
 * [GoogleHealthRawReadPolicy.POLICY_NAME] e' stata APPLICATA sul
 * backend evoluzione-database e VERIFICATA in pg_policies; la chiave
 * anon per-progetto e' CABLATA nella build. Restano due anelli prima
 * di poter dichiarare la lettura:
 * - un TOKEN DI SESSIONE UTENTE in app (login Supabase): senza, la
 *   policy per il ruolo authenticated non concede nulla;
 * - il GIRO REALE riuscito dall'app autenticata: solo il suo esito
 *   dichiarato (righe lette) puo' accendere la lettura.
 *
 * Questo cancello combina SOLI fatti dichiarati e rifiuta le
 * dichiarazioni incoerenti (giro riuscito dichiarato mentre un
 * anello precedente manca, conteggio righe negativo): vengono
 * conteggiate e non accendono mai nulla. Nessuna lettura viene
 * dichiarata da stati presunti.
 */
enum class RawReadRoundTrip { NONE, OK, FAILED }

enum class RawReadGatePhase {
    CHIAVE_ASSENTE,
    POLICY_NON_VERIFICATA,
    UTENTE_ASSENTE,
    GIRO_NON_ESEGUITO,
    GIRO_FALLITO,
    LETTURA_DICHIARABILE,
}

data class RawReadGateInput(
    val keyWired: Boolean,
    val policyAppliedVerified: Boolean,
    val userTokenPresent: Boolean,
    val roundTrip: RawReadRoundTrip = RawReadRoundTrip.NONE,
    val roundTripRows: Int? = null,
    val roundTripDetail: String? = null,
)

data class RawReadGateState(
    val phase: RawReadGatePhase,
    /** True solo con tutti gli anelli presenti E giro reale OK dichiarato coerente. */
    val declaredReadable: Boolean,
    /** Dichiarazioni incoerenti rifiutate e conteggiate: non accendono nulla. */
    val rejectedCount: Int,
    val statusText: String,
)

fun buildRawReadGate(input: RawReadGateInput): RawReadGateState {
    var rejected = 0
    // Un giro dichiarato senza gli anelli precedenti e' incoerente:
    // rifiutato e conteggiato, la fase resta quella dell'anello mancante.
    val prerequisitesMet = input.keyWired && input.policyAppliedVerified && input.userTokenPresent
    var roundTrip = input.roundTrip
    if (roundTrip != RawReadRoundTrip.NONE && !prerequisitesMet) {
        rejected++
        roundTrip = RawReadRoundTrip.NONE
    }
    if (roundTrip == RawReadRoundTrip.OK && (input.roundTripRows == null || input.roundTripRows < 0)) {
        rejected++
        roundTrip = RawReadRoundTrip.NONE
    }
    if (roundTrip == RawReadRoundTrip.FAILED && input.roundTripDetail.isNullOrBlank()) {
        // Un fallimento senza dettaglio non e' una prova: resta dichiarato ma conteggiato.
        rejected++
    }
    val phase = when {
        !input.keyWired -> RawReadGatePhase.CHIAVE_ASSENTE
        !input.policyAppliedVerified -> RawReadGatePhase.POLICY_NON_VERIFICATA
        !input.userTokenPresent -> RawReadGatePhase.UTENTE_ASSENTE
        roundTrip == RawReadRoundTrip.NONE -> RawReadGatePhase.GIRO_NON_ESEGUITO
        roundTrip == RawReadRoundTrip.FAILED -> RawReadGatePhase.GIRO_FALLITO
        else -> RawReadGatePhase.LETTURA_DICHIARABILE
    }
    val statusText = when (phase) {
        RawReadGatePhase.CHIAVE_ASSENTE ->
            "Grezzi Google Health: chiave per-progetto assente, lettura non collegata"
        RawReadGatePhase.POLICY_NON_VERIFICATA ->
            "Grezzi Google Health: policy di sola lettura non verificata sul backend, lettura non dichiarata"
        RawReadGatePhase.UTENTE_ASSENTE ->
            "Grezzi Google Health: policy applicata e verificata, ma nessun utente autenticato in app: lettura non dichiarata"
        RawReadGatePhase.GIRO_NON_ESEGUITO ->
            "Grezzi Google Health: anelli pronti (chiave, policy verificata, utente); manca il giro di lettura reale dall'app: lettura non dichiarata"
        RawReadGatePhase.GIRO_FALLITO ->
            "Grezzi Google Health: giro di lettura reale fallito (${input.roundTripDetail ?: "dettaglio assente"}): lettura non dichiarata"
        RawReadGatePhase.LETTURA_DICHIARABILE ->
            "Grezzi Google Health: giro reale riuscito con ${input.roundTripRows} righe lette dall'app autenticata: lettura dichiarabile solo da questo giro"
    }
    return RawReadGateState(
        phase = phase,
        declaredReadable = phase == RawReadGatePhase.LETTURA_DICHIARABILE,
        rejectedCount = rejected,
        statusText = statusText,
    )
}
