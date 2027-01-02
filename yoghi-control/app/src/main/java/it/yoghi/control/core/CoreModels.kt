package it.yoghi.control.core

// L1 · Core — modelli dati del manifesto aggiornamenti, dei presidi e degli esiti.
// Fonte forme: SPECIFICHE-v1.md §2–§4 (manifesto GET /aggiornamenti, GET /presidi,
// POST /installazioni/esito). Nessuna data/stato hardcoded: tutto arriva dagli endpoint.

/** Una build pubblicata nel manifesto. Record immutabili lato Worker. */
data class BuildInfo(
    val versionCode: Long,
    val versionName: String,
    val url: String,
    val sha256: String,
    /** candidate | official — solo official con stato published viene offerta. */
    val state: String,
    val publishedAtEpochMs: Long?,
)

/** Voce del registro app estendibile (nuova app = nuova voce scritta dalla sua CI). */
data class AppEntry(
    val packageName: String,
    val displayName: String,
    val signerCertSha256: String,
    val latest: BuildInfo?,
)

/** Manifesto completo restituito da GET /aggiornamenti. */
data class Manifesto(
    val generatedAtEpochMs: Long,
    val apps: List<AppEntry>,
)

/** Fascia di un presidio. GRIGIO = non leggibile, distinto da ROSSO (SPECIFICHE §3). */
enum class Fascia { VERDE, AMBRA, ROSSO, GRIGIO }

/**
 * L-FASCE · Conteggio ufficiale delle fasce esposto dal canale in
 * `sintesi_fasce` di GET /presidi (deploy evo-canale 54cd90fb): calcolato
 * sulle fasce FINALI del payload, coi tipi e i meccanismi veri di ogni
 * riga. La sintesi in app lo usa quando presente e NON ricalcola mai le
 * fasce da scadenza_at_epoch_ms (divergenza verde/ambra su oauth_b_giorno8,
 * allineamento chat 2 del 2026-12-30 21:36).
 */
data class SintesiFasce(
    val verdi: Int,
    val ambra: Int,
    val rossi: Int,
    val senzaFascia: Int,
)

/** Voce di presidio come esposta da GET /presidi (valore+fonte+orario di lettura). */
data class Presidio(
    val chiave: String,
    val titolo: String,
    val dettaglio: String,
    val fascia: Fascia,
    /** Scadenza in epoch ms, se la voce ne ha una; null per voci di stato vivo. */
    val scadenzaAtEpochMs: Long?,
    /** Età della fonte in secondi, per le voci a soglia temporale (Worker/Zepp/Guardia). */
    val etaFonteSecondi: Long?,
    /** Quarto stato Guardia Remote: fonte non raggiungibile ≠ telefono muto. */
    val fonteNonRaggiungibile: Boolean = false,
    val lettoAtEpochMs: Long,
    // L-ATTESO-REALE (R6/R7 lato canale, chiavi verificate sul payload vivo
    // dalla chat 2 il 2026-12-31): atteso contro reale per presidio. Tutti
    // opzionali: le righe vive (Guardia) e i payload piu vecchi non li
    // portano, e l'assenza non si inventa.
    /** Chi risponde del presidio (es. «chat2»). */
    val proprietario: String? = null,
    /** «scadenza_fissa» | «rinnovo_scorrevole» | «senza_scadenza». */
    val meccanismo: String? = null,
    /** Prossimo fatto atteso, testo libero del canale. */
    val prossimoFattoAtteso: String? = null,
    /** Istante del fatto atteso (epoch ms), chiave scadenza_fatto_at_epoch_ms. */
    val scadenzaFattoAtEpochMs: Long? = null,
    /** Prossima verifica, TESTO libero del canale (non una data). */
    val prossimaVerifica: String? = null,
    /** Dettaglio del meccanismo, testo libero del canale. */
    val dettaglioMeccanismo: String? = null,
)

/**
 * L7 · Riga di stato sede come esposta dalla sezione `sedi` di GET /presidi
 * (SPECIFICHE §10): evidenze GREZZE dall'editore — soglie e colori li calcola
 * l'app (SediLogic), mai il canale. kind: job | guardia | editore | chat.
 */
data class SedeStato(
    val sede: String,
    val kind: String,
    /** Interruttore della sede; null = non applicabile/non leggibile (chat). */
    val enabled: Boolean?,
    /** Cadenza dichiarata dall'editore ("8m", "60s"); null = nessuna cadenza. */
    val cadence: String?,
    val lastEvidenceAtEpochMs: Long?,
    val lastEvidenceSource: String,
    val lastOutcome: String,
    /** Payload grezzo come stringa JSON: serve alla vista sviluppatore (L5). */
    val payloadGrezzo: String,
    val updatedAtEpochMs: Long?,
    // L-S3-RESA (campi canale vivi dal deploy ae28469d, chat 2 2026-12-31):
    // cadenza in secondi, giudizio di doppia cadenza CALCOLATO DAL CANALE
    // (l'app lo rende, mai lo ricalcola) e segnale S9 di rifiuto.
    /** Cadenza dichiarata in secondi (cadence_seconds); null = non dichiarata. */
    val cadenceSeconds: Long? = null,
    /** true = oltre due cadenze senza evidenza, giudizio del canale. */
    val oltreDoppiaCadenza: Boolean? = null,
    /** «timestamp_futuro_rifiutato» = evidenza rifiutata dal canale (S9). */
    val segnale: String? = null,
)

/** Esito di installazione registrato da Remote (specchio POST /installazioni/esito). */
data class EsitoInstallazione(
    val requestId: String,
    val packageName: String,
    /** SUCCESS | PENDING_USER_ACTION | FAILED */
    val esito: String,
    val motivo: String?,
    val atEpochMs: Long,
)

/**
 * L-AIEXT · Riga della sezione `ai_esterne` di GET /presidi (contratto
 * dall'analisi AI esterne: tabella evoluzione.stato_ai pubblicata
 * dall'editore zero-token, sezione del canale a cura chat 2). Tutti i
 * campi di stato sono nullable per disegno: ciò che la fonte non
 * dichiara resta assente, mai inventato (S2/S9).
 */
data class AiEsterna(
    val motore: String,
    val nome: String,
    /** ordinario | pesante */
    val classe: String,
    /** Stato del canale così com'è: libero | debole | caduto;
     *  null = non pubblicato (contratto «debole», 2026-12-31). */
    val stato: String? = null,
    val modello: String?,
    /** Esito dell'ultima sonda; null = stato non ancora pubblicato. */
    val attivo: Boolean?,
    val ultimoControlloAtEpochMs: Long?,
    val ultimoEsitoSonda: String?,
    /** Run veri (sonde escluse) riusciti nelle ultime 24 h. */
    val richieste24hOk: Int,
    val richieste24hFail: Int,
    val ultimoRunAtEpochMs: Long?,
    val ultimoRunEsito: String?,
    val cadenzaSondaS: Long?,
    /** Token gestiti nelle 24 h (somma dei conteggi riportati dai
     *  run veri; richiesta di Nicola 2027-01-02 12:58). null = ND. */
    val token24h: Long? = null,
)

/**
 * L-ESTERNO · Stato del generatore di pacchetti (sede 95) dalla sezione
 * `generatore` di GET /presidi (tabella evoluzione.stato_generatore,
 * contratto 2027-01-01). risparmioMisurato null = ND dichiarato:
 * la pilota non ha ancora numeri veri.
 */
data class GeneratoreStato(
    /** attivo | fermo | non_attivo (grezzo dalla fonte). */
    val stato: String,
    val attivo: Boolean,
    val pacchettiEmessi: Int,
    val ritorniAccettati: Int,
    val ritorniRespinti: Int,
    val risparmioMisurato: String?,
    val dettaglio: String?,
    val aggiornatoAtEpochMs: Long?,
)

/**
 * L-SALUTE · Contatori della dashboard di salute (sede 95, SPECIFICA-
 * ALIMENTAZIONE 2027-01-02; tabella evoluzione.stato_contatori via
 * sezione `contatori` di /presidi). null = ND alla fonte, reso
 * «non ancora misurato», mai uno zero o una stima (S2).
 */
data class ContatoriSalute(
    /** Token interni della giornata chiusa (fuso Roma). */
    val tokenInterniGiorno: Long?,
    val tokenInterniGiornoData: String?,
    val esterniRun: Int?,
    val esterniRunOk: Int?,
    /** Minimo dichiarato: i run senza conteggio non sono nella somma. */
    val esterniToken: Long?,
    val esterniSenzaConteggio: Int?,
    val esterniPrecToken: Long?,
    val spostatiEsterno24h: Int?,
    val svolti24h: Int?,
    val svoltiFinestra: String?,
    val svoltiFonte: String?,
    /** Tasso giornaliero delle sole misure adottate e misurate. */
    val risparmiatiGiorno: Long?,
    /** (id misura, tasso token/giorno) dal registro misure della 95. */
    val misureAdottate: List<Pair<String, Long>> = emptyList(),
    /** ND finche la finestra 02-08/01 non e congelata. */
    val baselineGiorno: Long?,
    val baselineNota: String?,
    val aggiornatoAtEpochMs: Long?,
    // Taglio notturno 00:00-06:00 (specifica sede 95, addendum 2027-01-02 08:47).
    val notteFinestra: String? = null,
    val interniNotte: Long? = null,
    val interniNotteChiamate: Int? = null,
    val esterniNotteRun: Int? = null,
    val esterniNotteRunOk: Int? = null,
    val esterniNotteToken: Long? = null,
    val esterniNotteSenza: Int? = null,
    val spostatiNotte: Int? = null,
    val svoltiNotte: Int? = null,
    val risparmiatiNotte: Long? = null,
    val risparmiatiNotteMetodo: String? = null,
    // Blocco «pagato» (richiesta di Nicola 2027-01-02 10:47): forma
    // della fonte sede 95, oggetto annidato nella sezione contatori.
    val pagato: PagatoSalute? = null,
    // Taglio ORARIO (richiesta di Nicola 2027-01-02 12:41, mockup 86):
    // ora in corso, parziale e timbrata alla fonte (sede 95).
    val oraFinestra: String? = null,
    val interniOra: Long? = null,
    val interniOraChiamate: Int? = null,
    val interniOraCompilatoAtEpochMs: Long? = null,
    val esterniOraRun: Int? = null,
    val esterniOraRunOk: Int? = null,
    val esterniOraToken: Long? = null,
    val esterniOraSenza: Int? = null,
    val spostatiOra: Int? = null,
    val svoltiOra: Int? = null,
    val risparmiatiOra: Long? = null,
    val risparmiatiOraMetodo: String? = null,
    /** ND alla fonte (null): nessuna misura oraria del pagato esiste. */
    val pagatiOra: Long? = null,
    val risparmiatiPagatiOra: Long? = null,
)

/**
 * Lato pagato della Salute (studio quota sede 95): quota consumata
 * della settimana in corso dai campioni, banda di conversione in
 * contati equivalenti, risparmio sul lato pagato. I valori in
 * contati equivalenti sono CONVERSIONI con banda dichiarata, non
 * misure dirette; null = ND (finestra senza campioni).
 */
data class PagatoSalute(
    val quotaPct: Int?,
    val puntiSettimana: Int?,
    val equivMin: Long?,
    val equivMax: Long?,
    val addRimanentiMld: Double?,
    val finestraCoperta: String?,
    val conversione: String?,
    val metodo: String?,
    val notteNota: String?,
    val risparmiatiNota: String?,
    val risparmiatiPuntiMin: Double?,
    val risparmiatiPuntiMax: Double?,
    val risparmiatiNottePuntiMin: Double?,
    val risparmiatiNottePuntiMax: Double?,
    val pagatiGiorno: Long?,
    val risparmiatiPagatiGiorno: Long?,
    val pagatiNotte: Long?,
    val risparmiatiPagatiNotte: Long?,
    // Serie fornitore (correzione D37 della 95, foto Impostazioni di
    // Nicola 2027-01-02 10:54): il piano ha anche i token fornitore.
    val fornitorePerPuntoMin: Long? = null,
    val fornitorePerPuntoMax: Long? = null,
    val fornitoreQuotaTotaleMin: Long? = null,
    val fornitoreQuotaTotaleMax: Long? = null,
    val fornitoreUsatiMin: Long? = null,
    val fornitoreUsatiMax: Long? = null,
    val fornitoreFonte: String? = null,
    val rapportoContatiFornitore: String? = null,
)

/**
 * L-LINEE (S12) · Riga di stato linea da GET /stato-linee (tabella
 * evoluzione.stato_linee, seconda passata dell'editore sedi): evidenze
 * grezze — lo stato (in corso / in attesa / scaduta / dichiarata) lo
 * DERIVA l'app in LineeLogic; l'editore e il canale non interpretano.
 */
data class Approvazione(
    val id: String,
    val titoloCosa: String,
    val perche: String?,
    val richiedente: String?,
    val creataAtEpochMs: Long?,
    val stato: String,
    val decisaAtEpochMs: Long?,
    val notaCosto: String?,
)

data class Linea(
    val linea: String,
    val nome: String,
    val proprietario: String?,
    val ultimoFatto: String?,
    val ultimoFattoAtEpochMs: Long?,
    val ultimoFattoFonte: String?,
    val prossimoAtteso: String?,
    val prossimoAttesoAtEpochMs: Long?,
    val statoDichiarato: String?,
    val ultimoVerdetto: String?,
    val ultimoVerdettoAtEpochMs: Long?,
    /** updated_at della riga (eta dell'alimentazione, vista sviluppatore). */
    val aggiornatoAtEpochMs: Long? = null,
)
