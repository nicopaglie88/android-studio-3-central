package it.evoluzione.evo4.data.googlehealth

/**
 * Percorso di lettura dedicato dei grezzi google_health_raw (passo
 * 341, fronte 1 dei collegamenti veri): descrive la policy RLS di
 * SOLA LETTURA preparata per il ruolo authenticated e lo stato
 * onesto della sua applicazione.
 *
 * Stato reale dichiarato (aggiornato al passo 350):
 * - la migrazione con la policy e' PREPARATA nel repo
 *   (supabase/migrations/20261223_google_health_raw_read_policy_PREPARED.sql)
 *   ed e' stata APPLICATA sul backend il 2026-12-23 con l'ok di
 *   Nicola (sblocco della chat principale) e VERIFICATA in
 *   pg_policies: [POLICY_APPLIED_VERIFIED] = true;
 * - applicata non vuol dire letta: finche' un giro di lettura reale
 *   da app autenticata non riesce (cancello in
 *   GoogleHealthRawReadGate), [GoogleHealthRawTransport.declaredReadable]
 *   resta false e nessun livello dichiara la fonte collegata;
 * - la policy e' SELECT-only per authenticated: nessuna scrittura
 *   da app sui grezzi (li scrive solo il fetcher con service role,
 *   che bypassa RLS); la tabella non ha una colonna utente, quindi
 *   la policy copre l'intero archivio per gli utenti autenticati del
 *   progetto — progetto personale a utente singolo (Nicola), limite
 *   dichiarato qui e nella migrazione, non nascosto.
 */
object GoogleHealthRawReadPolicy {

    /** Nome della policy nella migrazione preparata. */
    const val POLICY_NAME: String = "evo_raw_read_authenticated"

    /** Ruolo destinatario della policy: mai anon, mai public. */
    const val POLICY_ROLE: String = "authenticated"

    /** File di migrazione preparata (nel repo, non applicata). */
    const val MIGRATION_FILE: String =
        "supabase/migrations/20261223_google_health_raw_read_policy_PREPARED.sql"

    /**
     * SQL esatto della migrazione preparata, tenuto in un unico punto
     * cosi' il test host verifica che file e costante non divergano
     * nelle parti essenziali (nome, ruolo, sola lettura).
     */
    const val POLICY_SQL: String =
        "create policy \"evo_raw_read_authenticated\" on public.google_health_raw " +
            "for select to authenticated using (true);"

    const val GRANT_SQL: String =
        "grant select on public.google_health_raw to authenticated;"

    /**
     * La policy e' stata applicata sul backend e verificata in
     * pg_policies il 2026-12-23 (sblocco, ok di Nicola). Questo dice
     * che la policy ESISTE, non che l'app ha gia' letto: la lettura
     * si dichiara solo dal giro reale (GoogleHealthRawReadGate).
     */
    const val POLICY_APPLIED_VERIFIED: Boolean = true

    /** La policy risulta applicata solo se un giro reale lo ha provato: qui mai presunto. */
    fun isAppliedProven(policyAppliedAndProven: Boolean): Boolean = policyAppliedAndProven

    /**
     * Testo onesto per Evoluzione: distingue chiave assente, utente
     * assente, policy non applicata e policy applicata-ma-non-provata.
     * Anche nell'ultimo caso la lettura NON viene dichiarata collegata
     * da qui: serve il giro reale OK della sessione.
     */
    fun statusText(
        config: GoogleHealthRawReadConfig,
        policyAppliedAndProven: Boolean,
    ): String = when {
        !config.isConfigured ->
            "Grezzi Google Health: chiave per-progetto assente, lettura non collegata"
        !config.isAuthenticated ->
            "Grezzi Google Health: serve l'accesso con l'utente di Nicola " +
                "(la policy di lettura preparata e' per il ruolo authenticated)"
        !policyAppliedAndProven ->
            "Grezzi Google Health: policy di sola lettura applicata e verificata sul " +
                "backend ($POLICY_NAME, ruolo $POLICY_ROLE, 2026-12-23); manca il giro " +
                "di lettura reale dall'app autenticata: lettura non dichiarata collegata"
        else ->
            "Grezzi Google Health: policy di sola lettura applicata; la lettura " +
                "si dichiara solo dal giro reale, mai da questo stato"
    }
}
