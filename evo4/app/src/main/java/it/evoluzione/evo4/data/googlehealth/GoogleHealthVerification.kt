package it.evoluzione.evo4.data.googlehealth

/**
 * Materiale di verifica Restricted-scope Google Health (passo 244,
 * lato dati puro: nessuna rete, nessun invio, nessuna sottomissione).
 *
 * Gli scope in [GoogleHealthApiPlan.SCOPES] sono Restricted: per uscire
 * dalla modalita' test (consenso che scade in fretta, utenti di test
 * limitati) Google richiede la verifica privacy/sicurezza del progetto
 * OAuth. Questo file e' la fonte UNICA e verificabile da test host del
 * materiale da presentare: per ogni tipo dato del piano, lo scope che
 * lo copre e la giustificazione d'uso; le dichiarazioni sull'uso dei
 * dati; la checklist di sottomissione con stato DICHIARATO.
 *
 * Stati onesti: PREPARATO = materiale pronto in repo; MANCA_NICOLA =
 * serve una decisione/azione di Nicola (intervento specifico, mai
 * aggirato); MANCA_GOOGLE = dipende da Google dopo la sottomissione;
 * NON_INIZIATO = non ancora fatto. Nessuna voce e' «approvata» finche'
 * Google non lo comunica: qui non esiste uno stato approvato.
 *
 * Uso dei dati (dichiarazioni coerenti con l'architettura approvata da
 * Nicola il 2026-12-21): app personale a utente singolo (Nicola), dati
 * letti in sola lettura, archiviati GREZZI su Supabase
 * (google_health_raw, RLS attiva senza policy: solo service role del
 * fetcher), elaborazioni EVO separate e ricalcolabili, nessuna vendita,
 * nessuna pubblicita', nessun aggregatore di terze parti, nessuna
 * condivisione con terzi, cancellazione su richiesta con revoca del
 * consenso Google e rimozione dei grezzi archiviati.
 */
object GoogleHealthVerification {

    enum class ItemStatus { PREPARATO, MANCA_NICOLA, MANCA_GOOGLE, NON_INIZIATO }

    /** Giustificazione di uno scope: tipi coperti e perche' serve. */
    data class ScopeJustification(
        val scope: String,
        val dataTypes: List<String>,
        val justification: String,
    )

    /** Una voce della checklist di sottomissione, con stato dichiarato. */
    data class ChecklistItem(
        val id: String,
        val title: String,
        val status: ItemStatus,
    )

    /**
     * Uno scope per riga, tutti e soli gli scope del piano, ognuno con
     * i tipi che copre (coerente con la mappatura in GoogleHealthApiPlan)
     * e la giustificazione: lettura storica+intraday per il diario
     * atleta personale dell'utente stesso.
     */
    val SCOPE_JUSTIFICATIONS: List<ScopeJustification> = listOf(
        ScopeJustification(
            scope = "https://www.googleapis.com/auth/googlehealth.activity_and_fitness.readonly",
            dataTypes = listOf("steps", "distance", "floors"),
            justification = "Passi, distanza e piani dell'utente per il diario atleta personale: " +
                "EVO separa passi da allenamento/cardio dai passi quotidiani e calcola i delta " +
                "giorno/settimana; i punti grezzi sono necessari perche' EVO ricalcola le proprie " +
                "elaborazioni senza dipendere dai totali aggregati di Google (floors solo via " +
                "dailyRollUp, unica forma esposta da Google).",
        ),
        ScopeJustification(
            scope = "https://www.googleapis.com/auth/googlehealth.sleep.readonly",
            dataTypes = listOf("sleep"),
            justification = "Sessioni di sonno dell'utente (durata e fasi) per il quadro di recupero " +
                "nella Home e nei trend: EVO usa la sessione principale, esclude i sonnellini e " +
                "ricalcola i totali dalle fasi grezze archiviate.",
        ),
        ScopeJustification(
            scope = "https://www.googleapis.com/auth/googlehealth.health_metrics_and_measurements.readonly",
            dataTypes = listOf(
                "daily-resting-heart-rate", "weight",
                "daily-oxygen-saturation", "daily-heart-rate-variability",
            ),
            justification = "Frequenza cardiaca a riposo, peso, SpO2 e HRV giornalieri dell'utente " +
                "per corpo/recupero e trend storici: sono i parametri atleta gia' presenti nel " +
                "backend EVO; il peso distingue la fonte (bilancia Zepp via Health Connect resta " +
                "un canale separato e dichiarato).",
        ),
    )

    /** Dichiarazioni d'uso dati da riportare identiche in informativa e modulo Google. */
    val DATA_USE_DECLARATIONS: List<String> = listOf(
        "uso_personale_singolo_utente: i dati sono solo dell'utente che concede il consenso (Nicola), per il suo diario atleta personale",
        "sola_lettura: tutti gli scope sono .readonly, EVO non scrive mai dati su Google Health",
        "archiviazione_grezzi_supabase: i punti sono archiviati grezzi su Supabase (tabella google_health_raw, RLS attiva, nessuna policy pubblica, accesso solo service role del fetcher)",
        "elaborazioni_separate_ricalcolabili: le elaborazioni EVO sono separate dai grezzi e ricalcolabili in ogni momento dai dati archiviati",
        "nessuna_vendita: i dati non sono venduti ne' ceduti a terzi, in nessuna forma",
        "nessuna_pubblicita: i dati non sono usati per pubblicita', profilazione commerciale o annunci personalizzati",
        "nessun_aggregatore: nessun intermediario o aggregatore di terze parti sui dati sanitari (decisione Nicola 2026-12-21)",
        "nessun_uso_ai_generico: i dati non alimentano modelli AI generici ne' vengono condivisi con servizi AI di terze parti",
        "revoca_e_cancellazione: l'utente puo' revocare il consenso dalla pagina Google e chiedere la cancellazione dei grezzi archiviati, che vengono rimossi da Supabase",
        "sicurezza_trasporto_e_segreti: accesso solo via HTTPS/OAuth 2.0; client secret e refresh token sono segreti della Edge Function, mai in codice, chat o repo",
    )

    /** Sezioni che l'informativa privacy pubblica deve contenere (titoli dichiarati). */
    val PRIVACY_POLICY_SECTIONS: List<String> = listOf(
        "dati_raccolti_e_fonti",
        "finalita_del_trattamento",
        "base_giuridica_e_consenso_google",
        "archiviazione_e_sicurezza_supabase",
        "conservazione_e_cancellazione",
        "nessuna_condivisione_con_terzi",
        "diritti_dell_utente_e_revoca",
        "contatti_del_titolare",
    )

    /**
     * Checklist di sottomissione Restricted-scope. Lo stato riflette la
     * realta' al passo 244: materiale tecnico preparato, mancano le
     * decisioni/azioni di Nicola (sito/informativa pubblica e
     * sottomissione dal suo account Google Cloud) e poi la valutazione
     * di Google. NON ancora sottomessa.
     */
    val CHECKLIST: List<ChecklistItem> = listOf(
        ChecklistItem("giustificazione_scope", "Giustificazione per-scope e per-tipo (questo file)", ItemStatus.PREPARATO),
        ChecklistItem("dichiarazioni_uso_dati", "Dichiarazioni d'uso dati (questo file)", ItemStatus.PREPARATO),
        ChecklistItem("documento_verifica", "Documento di verifica in repo (docs/google-health-verification)", ItemStatus.PREPARATO),
        ChecklistItem("informativa_pubblica", "Informativa privacy pubblicata a un URL pubblico stabile", ItemStatus.MANCA_NICOLA),
        ChecklistItem("homepage_app", "Homepage pubblica dell'app/progetto richiesta da Google per il brand OAuth", ItemStatus.MANCA_NICOLA),
        ChecklistItem("video_dimostrativo", "Video che mostra l'uso degli scope nell'app (richiesto da Google per i Restricted)", ItemStatus.NON_INIZIATO),
        ChecklistItem("sottomissione_console", "Sottomissione dalla Google Cloud Console del progetto (account di Nicola)", ItemStatus.MANCA_NICOLA),
        ChecklistItem("valutazione_google", "Valutazione privacy/sicurezza di Google dopo la sottomissione", ItemStatus.MANCA_GOOGLE),
    )

    /** Tipi del piano senza giustificazione = lista vuota se la copertura e' completa. */
    fun uncoveredDataTypes(): List<String> =
        GoogleHealthApiPlan.DATA_TYPES.filter { type ->
            SCOPE_JUSTIFICATIONS.none { type in it.dataTypes }
        }

    /** Scope giustificati ma non presenti nel piano (o viceversa) = dichiarati, mai silenziosi. */
    fun scopeMismatch(): List<String> {
        val justified = SCOPE_JUSTIFICATIONS.map { it.scope }.toSet()
        val planned = GoogleHealthApiPlan.SCOPES.toSet()
        return (justified symmetric planned).sorted()
    }

    private infix fun <T> Set<T>.symmetric(other: Set<T>): Set<T> =
        (this - other) + (other - this)

    /** La verifica e' sottomettibile solo se non manca nulla lato Nicola e il materiale e' pronto. */
    fun isReadyToSubmit(): Boolean =
        uncoveredDataTypes().isEmpty() && scopeMismatch().isEmpty() &&
            CHECKLIST.none { it.status == ItemStatus.MANCA_NICOLA || it.status == ItemStatus.NON_INIZIATO }
}
