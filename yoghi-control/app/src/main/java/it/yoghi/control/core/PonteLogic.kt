package it.yoghi.control.core

import org.json.JSONObject
import java.util.UUID

// L3 · Client ponte locale YOGHI -> Remote — logica PURA (niente Android):
// costruzione della richiesta INSTALL e lettura onesta degli esiti, secondo
// SPECIFICHE §2/§4 e il contratto aggiornato Remote 3.36 (ritorno chat Remote
// 2026-12-30 21:53, via (A)): install(url, sha256, expectPackage,
// expectVersionCode, requestId) -> STARTED | BUSY | INVALID.
// L'app NON scarica e NON installa: passa solo i valori attesi del manifesto;
// download e verifica sha256/pacchetto/versionCode li fa Remote, unico
// proprietario degli aggiornamenti. Mai «Aggiornato» prima dell'esito
// registrato in installStatus correlato dal requestId.

object PonteLogic {

    /** Richiesta INSTALL pronta per il binder, costruita solo da offerta valida. */
    data class RichiestaInstall(
        val url: String,
        val sha256: String,
        val packageName: String,
        val versionCodeAtteso: Long,
        val requestId: String,
    )

    /** Esito di installStatus correlato alla richiesta (contratto 3.36). */
    data class StatoInstall(
        val requestId: String?,
        /** last_result grezzo di Remote: SUCCESS | PENDING_USER_ACTION | FAILED | SHA_MISMATCH... */
        val esito: String?,
        val busy: Boolean,
        val pendingUserAction: Boolean,
        val sha256Atteso: String?,
        val sha256Trovato: String?,
        val messaggio: String?,
    )

    /** Risposta sincrona di install(). Ignota/vuota = non affermare nulla. */
    enum class PresaInCarico { STARTED, BUSY, INVALID, IGNOTA }

    fun presaInCarico(risposta: String?): PresaInCarico = when (risposta?.trim()) {
        "STARTED" -> PresaInCarico.STARTED
        "BUSY" -> PresaInCarico.BUSY
        "INVALID" -> PresaInCarico.INVALID
        else -> PresaInCarico.IGNOTA
    }

    /**
     * Richiesta da una riga: solo se l'offerta e valida (mostraAggiorna) e i
     * valori attesi sono completi — sha256 vuoto = nessuna richiesta (sul
     * ponte sarebbe INVALID; non si chiama nemmeno). requestId generato a
     * ogni tap e salvato dal chiamante per la correlazione (caso YOGHI
     * auto-riferito: marcatore locale ricostruibile, SPECIFICHE §0-bis/§2).
     */
    fun richiesta(riga: AggiornamentiLogic.RigaAggiornamento): RichiestaInstall? {
        if (!riga.mostraAggiorna) return null
        val url = riga.urlOfferta?.takeIf { it.startsWith("https://") } ?: return null
        val sha = riga.sha256Offerta?.takeIf { it.isNotBlank() } ?: return null
        val vc = riga.versionCodeAtteso ?: return null
        return RichiestaInstall(
            url = url,
            sha256 = sha,
            packageName = riga.packageName,
            versionCodeAtteso = vc,
            requestId = UUID.randomUUID().toString(),
        )
    }

    /** Parsing difensivo di installStatus() JSON (campi vigenti + 3.36). */
    fun statoInstall(json: String?): StatoInstall? {
        if (json.isNullOrBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return StatoInstall(
            requestId = root.optString("request_id").takeIf { it.isNotBlank() },
            esito = root.optString("last_result").takeIf { it.isNotBlank() },
            busy = root.optBoolean("busy", false),
            pendingUserAction = root.optBoolean("pending_user_action", false),
            sha256Atteso = root.optString("sha256_expected").takeIf { it.isNotBlank() },
            sha256Trovato = root.optString("sha256_actual").takeIf { it.isNotBlank() },
            messaggio = root.optString("message").takeIf { it.isNotBlank() }
                ?: root.optString("motivo").takeIf { it.isNotBlank() },
        )
    }

    /** L'esito appartiene a QUESTA richiesta? Senza correlazione non si chiude. */
    fun esitoCorrelato(stato: StatoInstall?, richiesta: RichiestaInstall): Boolean =
        stato?.requestId != null && stato.requestId == richiesta.requestId

    /**
     * Testo onesto per la riga a esito correlato. SHA_MISMATCH e distinto:
     * la build dichiarata non corrisponde al file, mai installata (SPECIFICHE §2).
     * Esito assente/altro requestId -> null: la riga resta «Installo…» fino al
     * timeout dichiarato di 120 s (gestito dal chiamante).
     */
    fun testoEsito(stato: StatoInstall?, richiesta: RichiestaInstall): String? {
        if (!esitoCorrelato(stato, richiesta)) return null
        val s = stato ?: return null
        return when {
            s.esito == "SUCCESS" -> "Aggiornato ✓"
            s.esito == "PENDING_USER_ACTION" || s.pendingUserAction ->
                "Serve la tua conferma sul telefono per completare"
            s.esito?.startsWith("SHA_MISMATCH") == true ->
                "Build dichiarata non corrispondente al file — non installata"
            s.esito == "FAILED" ->
                "Non riuscito — ${s.messaggio ?: "motivo non riportato da Remote"}"
            else -> null
        }
    }
}
