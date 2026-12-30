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
