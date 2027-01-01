package it.yoghi.remote

import android.content.Context
import org.json.JSONObject

/** Configurazione locale dell'app: URL del relay e segreto condiviso. */
object Prefs {
    private const val FILE = "yoghi_remote_prefs"
    private const val KEY_URL = "relay_url"
    private const val KEY_SECRET = "relay_secret"
    private const val KEY_STATUS = "status"
    // Remote 3.0: flag «remoto abilitato» (lo stop manuale lo azzera e il
    // watchdog NON deve annullarlo), politica carica e ultimo comando.
    private const val KEY_ENABLED = "remote_enabled"
    private const val KEY_AUTO_STOPPED = "auto_stopped_inactivity"
    private const val KEY_BATTERY_TIMEOUT_MIN = "battery_timeout_min"
    private const val KEY_LAST_COMMAND_AT = "last_command_at"
    private const val KEY_EVENTS = "event_log"
    // Remote 3.4: interruttori home — Notturno (garanzia anti-sonno) e
    // Salvaguardia batteria (lo stop automatico a batteria), piu' il
    // segnale di vita del servizio per i LED veritieri in home.
    private const val KEY_NIGHT_MODE = "night_mode"
    private const val KEY_BATTERY_SAVER = "battery_saver"
    private const val KEY_HEARTBEAT_AT = "heartbeat_at"
    // Remote 3.6: ultimo evento tasto hardware visto dal servizio di
    // accessibilita' (diagnostica Volume Su: "keycode/azione/epoch").
    private const val KEY_LAST_KEY_EVENT = "last_key_event"
    // Remote 3.7: interruttore BLOCCO TAP in home (come Notturno e
    // Salvaguardia): se spento, il blocco tap non puo' essere attivato.
    private const val KEY_TAP_BLOCK_ENABLED = "tap_block_enabled"
    private const val KEY_DARK_SCREEN_ENABLED = "dark_screen_enabled"
    const val DEFAULT_BATTERY_TIMEOUT_MIN = 30
    private const val KEY_EXECUTED_IDS = "executed_ids" // ordine di esecuzione, uno per riga
    private const val KEY_EXECUTED_RESULTS = "executed_results" // JSON: id -> [ok, message]
    private const val MAX_EXECUTED = 300

    const val DEFAULT_URL = "https://yoghi-remote-relay.nicopaglie.workers.dev"

    fun relayUrl(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

    fun secret(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_SECRET, "") ?: ""

    fun save(ctx: Context, url: String, secret: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, url.trim().trimEnd('/'))
            .putString(KEY_SECRET, secret.trim())
            .apply()
    }

    // --- Remote 3.0: abilitazione, politica carica, attivita' ---

    /**
     * Flag persistente «remoto abilitato da Nicola». Default: true se un
     * codice di collegamento esiste gia' (migrazione da Remote 2.0, dove
     * l'avvio era implicito), altrimenti false.
     */
    fun isEnabled(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_ENABLED)) return secret(ctx).isNotEmpty()
        return prefs.getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** True se il servizio si e' fermato da solo per inattivita' a batteria. */
    fun isAutoStopped(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_STOPPED, false)

    fun setAutoStopped(ctx: Context, stopped: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_STOPPED, stopped).apply()
    }

    /** Minuti senza comandi dopo cui, a batteria, il servizio si ferma. */
    fun batteryTimeoutMin(ctx: Context): Int =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_BATTERY_TIMEOUT_MIN, DEFAULT_BATTERY_TIMEOUT_MIN)

    fun setBatteryTimeoutMin(ctx: Context, minutes: Int) {
        val allowed = if (minutes in listOf(15, 30, 60)) minutes else DEFAULT_BATTERY_TIMEOUT_MIN
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt(KEY_BATTERY_TIMEOUT_MIN, allowed).apply()
    }

    fun lastCommandAt(ctx: Context): Long =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_COMMAND_AT, 0L)

    fun markCommandReceived(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_COMMAND_AT, System.currentTimeMillis()).apply()
    }

    // --- Remote 3.4: Notturno, salvaguardia batteria, segnale di vita ---

    /**
     * Notturno: se attivo, il servizio NON si ferma mai da solo per
     * inattivita' a batteria e il watchdog lo risveglia se il sistema lo
     * uccide — Yoghi puo' svegliare e sbloccare il telefono di notte per
     * le prove mentre Nicola dorme (richiesta di Nicola, 2026-12-29).
     */
    fun isNightMode(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_NIGHT_MODE, false)

    fun setNightMode(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_NIGHT_MODE, on).apply()
    }

    /**
     * Salvaguardia batteria: se attiva (default), a batteria il servizio
     * si ferma dopo il timeout senza comandi — salvo Notturno attivo.
     * Se spenta, il servizio resta attivo anche a batteria.
     */
    fun isBatterySaver(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_BATTERY_SAVER, true)

    fun setBatterySaver(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_BATTERY_SAVER, on).apply()
    }

    /** Segnale di vita: aggiornato dal PollService a ogni giro di ascolto. */
    fun markHeartbeat(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong(KEY_HEARTBEAT_AT, System.currentTimeMillis()).apply()
    }

    fun heartbeatAt(ctx: Context): Long =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getLong(KEY_HEARTBEAT_AT, 0L)

    /**
     * Stato VERO del servizio per home e LED: abilitato da Nicola E
     * segnale di vita recente (il long-poll dura ~20 s: sotto i 90 s il
     * servizio e' da considerarsi in ascolto).
     */
    fun isServiceAlive(ctx: Context): Boolean {
        if (!isEnabled(ctx)) return false
        val hb = heartbeatAt(ctx)
        return hb > 0 && System.currentTimeMillis() - hb < 90_000L
    }

    /** Blocco tap abilitato da Nicola (default: si'). */
    fun isTapBlockEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_TAP_BLOCK_ENABLED, true)

    fun setTapBlockEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_TAP_BLOCK_ENABLED, on).apply()
    }

    /**
     * Display spento di sessione (Remote 3.21, Nicola 2026-12-30
     * 09:51/10:02): durante una sessione, nelle pause dell'operatore
     * la maschera diventa nera con la sola pillola accesa. Impostazione
     * di Nicola, default ACCESO («di default sempre attivo»).
     */
    fun isDarkScreenEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_DARK_SCREEN_ENABLED, true)

    fun setDarkScreenEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_DARK_SCREEN_ENABLED, on).apply()
    }

    // --- Remote 3.27: stato «azione richiesta» e nome operatore ---
    // Requisito di Nicola (2026-12-30 14:19-14:22): quando un
    // consenso richiede il suo gesto, la pillola della maschera deve
    // DIRE cosa fare (testo breve), con schermo acceso e tocchi
    // liberi; e dalla pillola deve capirsi CHI sta usando Remote.
    // Il testo d'azione vive qui (con la sua sorgente: «install»,
    // «auto-window», «operator»): il servizio di accessibilita' lo
    // legge a ogni tick e lo mostra sulla pillola.

    private const val KEY_ACTION_TEXT = "action_text"
    private const val KEY_ACTION_SOURCE = "action_source"
    private const val KEY_OPERATOR_LABEL = "operator_label"
    private const val KEY_ACTIVITY_TEXT = "activity_text"

    fun actionText(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_ACTION_TEXT, "") ?: ""

    fun actionSource(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_ACTION_SOURCE, "") ?: ""

    fun setAction(ctx: Context, text: String, source: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTION_TEXT, text.trim().take(60))
            .putString(KEY_ACTION_SOURCE, source)
            .apply()
    }

    fun clearAction(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_ACTION_TEXT).remove(KEY_ACTION_SOURCE).apply()
    }

    /** Nome di chi sta operando (es. «Chat 6»): mostrato sulla pillola. */
    fun operatorLabel(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_OPERATOR_LABEL, "") ?: ""

    fun setOperatorLabel(ctx: Context, label: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_OPERATOR_LABEL, label.trim().take(40)).apply()
    }

    /** Remote 3.32: la targhetta operatore e' di sessione (vedi PollService.closeSession). */
    fun clearOperatorLabel(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_OPERATOR_LABEL).apply()
    }

    /**
     * Cosa si sta facendo (Remote 3.29, Nicola 2026-12-30: es.
     * «Installazione EVO», «Collaudo YOGHI»): scorre sulla pillola
     * accanto a LED e durata, che restano fissi. Stato di sessione:
     * si azzera alla chiusura e alla presa di controllo di Nicola.
     */
    fun activityText(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVITY_TEXT, "") ?: ""

    fun setActivityText(ctx: Context, text: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTIVITY_TEXT, text.trim().take(80)).apply()
    }

    fun clearActivity(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_ACTIVITY_TEXT).apply()
    }

    // --- Remote 3.35 (punto B): auto-installazione di Remote stessa ---
    // Quando Remote si auto-aggiorna via install_apk, il processo
    // muore alla sostituzione e l'esito nella scatola volatile di
    // InstallBridge si perde (last_install_result restava vuoto).
    // Prima del commit si lascia qui, in memoria persistente,
    // pacchetto e versionCode attesi: al primo avvio utile dopo il
    // riavvio (MY_PACKAGE_REPLACED o avvio del servizio) l'app
    // confronta la versione davvero installata e chiude da sola
    // l'esito in InstallBridge (vedi settlePendingSelfInstall).

    private const val KEY_SELF_INSTALL_PKG = "self_install_pkg"
    private const val KEY_SELF_INSTALL_VC = "self_install_vc"

    fun setSelfInstallPending(ctx: Context, pkg: String, vc: Long) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_SELF_INSTALL_PKG, pkg)
            .putLong(KEY_SELF_INSTALL_VC, vc)
            .apply()
    }

    /** (pacchetto, versionCode atteso) dell'auto-installazione aperta, o null. */
    fun selfInstallPending(ctx: Context): Pair<String, Long>? {
        val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val pkg = p.getString(KEY_SELF_INSTALL_PKG, "") ?: ""
        if (pkg.isEmpty()) return null
        return Pair(pkg, p.getLong(KEY_SELF_INSTALL_VC, 0L))
    }

    fun clearSelfInstallPending(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_SELF_INSTALL_PKG).remove(KEY_SELF_INSTALL_VC).apply()
    }

    // --- Remote 3.43 (SPEC-343-SHA-EFFETTIVO): contesto persistente
    // dell'ultimo tentativo di installazione — sha EFFETTIVO
    // calcolato sul file scaricato, sha atteso dichiarato e id
    // della richiesta. Le volatili di InstallBridge muoiono col
    // processo e a match lo sha non restava registrato da nessuna
    // parte (finestra EVO 1196, 2026-12-31: tentativo fermo prima
    // della fase sha, nessun evento, installStatus fermo
    // all'esito precedente). Qui il contesto sopravvive: lo legge
    // installStatus come ripiego quando le volatili sono vuote e
    // status2 espone lo sha effettivo.

    private const val KEY_LAST_INSTALL_SHA_ACTUAL = "last_install_sha_actual"
    private const val KEY_LAST_INSTALL_SHA_EXPECTED = "last_install_sha_expected"
    private const val KEY_LAST_INSTALL_REQUEST_ID = "last_install_request_id"

    /** Contesto dichiarato della richiesta (id + sha atteso), scritto a ogni runInstall. */
    fun setLastInstallContext(ctx: Context, requestId: String, expectedSha: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_INSTALL_REQUEST_ID, requestId)
            .putString(KEY_LAST_INSTALL_SHA_EXPECTED, expectedSha)
            .apply()
    }

    /** Sha effettivo del file scaricato, scritto appena calcolato (match o mismatch). */
    fun setLastInstallShaActual(ctx: Context, actualSha: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_INSTALL_SHA_ACTUAL, actualSha)
            .apply()
    }

    fun lastInstallShaActual(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_LAST_INSTALL_SHA_ACTUAL, "") ?: ""

    fun lastInstallShaExpected(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_LAST_INSTALL_SHA_EXPECTED, "") ?: ""

    fun lastInstallRequestId(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_LAST_INSTALL_REQUEST_ID, "") ?: ""

    // --- Remote 3.42: ancora persistente dell'apertura sessione ---
    // session_age_s in status2 ripartiva da zero a ogni
    // ricreazione dello stato nel processo (rilievo chat 6 del
    // 2026-12-31): l'istante di apertura vive qui, scritto
    // all'apertura e pulito alla chiusura, e l'eta' si calcola
    // da questa ancora quando presente.

    private const val KEY_SESSION_OPENED_AT = "session_opened_at"

    fun setSessionOpenedAt(ctx: Context, epochMs: Long) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong(KEY_SESSION_OPENED_AT, epochMs).apply()
    }

    /** Istante di apertura della sessione corrente, 0 se nessuna. */
    fun sessionOpenedAt(ctx: Context): Long =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getLong(KEY_SESSION_OPENED_AT, 0L)

    fun clearSessionOpenedAt(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_SESSION_OPENED_AT).apply()
    }

    // --- Remote 3.44 (SPEC-344): ultimo contatto col relay ---
    // Istante dell'ultimo contatto RIUSCITO col relay (frame WS
    // ricevuto o poll HTTP riuscito), tracciato da PollService e
    // letto dalla guardia sul telefono. Sopravvive ai riavvii del
    // processo. NON e' un evento: si scrive con apply(), mai col
    // commit() sincrono riservato alla scatola nera.

    private const val KEY_LAST_RELAY_CONTACT_MS = "last_relay_contact_ms"

    fun setLastRelayContactMs(ctx: Context, epochMs: Long) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_RELAY_CONTACT_MS, epochMs).apply()
    }

    /** Ultimo contatto riuscito col relay, 0 se mai avvenuto. */
    fun lastRelayContactMs(ctx: Context): Long =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_RELAY_CONTACT_MS, 0L)

    // --- Remote 3.47: sblocco sviluppatore via ponte ---
    // DISEGNO-SBLOCCO-SVILUPPATORE-PONTE: la sezione sviluppatore
    // di YOGHI si sblocca con impronta OPPURE tramite Yoghi. La
    // concessione ha due genitori: la RICHIESTA dell'app (metodo
    // ponte requestDevUnlock, chiamante verificato per
    // certificato in LocalBridgeService) e la DECISIONE
    // dell'agente, che arriva SOLO dal canale operatore (comando
    // relay dev_unlock_grant in PollService). Il ponte non espone
    // nessun metodo di concessione/revoca: l'app non puo'
    // concedersi lo sblocco da sola.
    //
    // Stato persistito qui (sopravvive al riavvio del processo):
    // richiesta pendente (id + istante) e concessione (id +
    // istante di emissione). La richiesta e' concedibile per
    // 30 min; la concessione vale 10 min ed e' UNA-TANTUM: la
    // lettura devUnlockStatus che la consegna (GRANTED) la
    // consuma in modo atomico. Pulizia pigra alle letture.
    //
    // Lo stato e' toccato da due fili — binder dell'app
    // (LocalBridgeService) e dispatcher operatore (PollService):
    // TUTTE le operazioni passano sotto devUnlockLock, cosi' il
    // consumo atomico regge a letture concorrenti.

    private const val KEY_DEV_REQ_ID = "dev_unlock_req_id"
    private const val KEY_DEV_REQ_AT = "dev_unlock_req_at"
    private const val KEY_DEV_GRANT_ID = "dev_unlock_grant_id"
    private const val KEY_DEV_GRANT_AT = "dev_unlock_grant_at"
    private const val KEY_DEV_GRANT_EXPIRY_NOTED = "dev_unlock_grant_expiry_noted"

    const val DEV_REQUEST_TTL_MS = 1_800_000L // 30 min: oltre, la richiesta non e' piu' concedibile
    const val DEV_GRANT_TTL_MS = 600_000L // 10 min: oltre, la concessione non consumata e' scaduta

    private val devUnlockLock = Any()

    /**
     * Pulizia pigra sotto lock: se esiste una concessione scaduta
     * e non consumata e la sua scadenza non e' ancora stata
     * registrata, emette l'evento UNA TANTUM «concessione scaduta
     * senza uso» e lo marca — nessuna lettura successiva (stato
     * ponte o status2) lo ripete. Non cancella nulla: lo stato
     * EXPIRED resta leggibile per quel requestId finche' una
     * nuova richiesta non sostituisce o una revoca non chiude.
     * Chiamare SOLO con devUnlockLock tenuto.
     */
    private fun devUnlockCleanupLocked(ctx: Context) {
        val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
        if (grantId.isEmpty()) return
        val grantAt = p.getLong(KEY_DEV_GRANT_AT, 0L)
        if (grantAt > 0L &&
            System.currentTimeMillis() - grantAt > DEV_GRANT_TTL_MS &&
            !p.getBoolean(KEY_DEV_GRANT_EXPIRY_NOTED, false)
        ) {
            p.edit().putBoolean(KEY_DEV_GRANT_EXPIRY_NOTED, true).apply()
            logEvent(
                ctx,
                "sblocco sviluppatore: concessione scaduta senza uso (requestId $grantId)"
            )
        }
    }

    /** Azzera richiesta e concessione. Chiamare SOLO con devUnlockLock tenuto. */
    private fun clearDevUnlockLocked(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove(KEY_DEV_REQ_ID).remove(KEY_DEV_REQ_AT)
            .remove(KEY_DEV_GRANT_ID).remove(KEY_DEV_GRANT_AT)
            .remove(KEY_DEV_GRANT_EXPIRY_NOTED)
            .apply()
    }

    /**
     * Registra la richiesta dell'app (lato ponte). Una sola
     * pendente per volta: una nuova SOSTITUISCE la precedente —
     * la vecchia cade insieme alla sua eventuale concessione.
     */
    fun devUnlockRequest(ctx: Context, requestId: String) {
        synchronized(devUnlockLock) {
            devUnlockCleanupLocked(ctx)
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val prev = p.getString(KEY_DEV_REQ_ID, "") ?: ""
            clearDevUnlockLocked(ctx)
            p.edit()
                .putString(KEY_DEV_REQ_ID, requestId)
                .putLong(KEY_DEV_REQ_AT, System.currentTimeMillis())
                .apply()
            if (prev.isNotEmpty()) {
                logEvent(
                    ctx,
                    "sblocco sviluppatore: richiesta sostituita da una nuova (requestId $requestId)"
                )
            } else {
                logEvent(
                    ctx,
                    "sblocco sviluppatore: richiesta ricevuta dall'app (requestId $requestId)"
                )
            }
        }
    }

    /**
     * Stato per l'app (lato ponte), JSON
     * {"state","request_id","expires_in_s"}.
     * Stati: PENDING (richiesta viva, expires_in_s = secondi
     * alla fine della concedibilita', tetto 1800) · GRANTED
     * (concessione viva, expires_in_s = secondi alla scadenza,
     * tetto 600) · EXPIRED (richiesta oltre 30 min senza
     * concessione, o concessione oltre 10 min senza consumo) ·
     * UNKNOWN (mai esistita, altro requestId, revocata, gia'
     * consumata). La lettura che restituisce GRANTED CONSUMA
     * la concessione in modo atomico, sotto lo stesso lock:
     * una seconda lettura da' UNKNOWN.
     */
    fun devUnlockStatusJson(ctx: Context, requestId: String): String {
        synchronized(devUnlockLock) {
            devUnlockCleanupLocked(ctx)
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val o = JSONObject()
            o.put("request_id", requestId)
            val reqId = p.getString(KEY_DEV_REQ_ID, "") ?: ""
            if (reqId.isEmpty() || reqId != requestId) {
                o.put("state", "UNKNOWN")
                o.put("expires_in_s", 0)
                return o.toString()
            }
            val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
            val grantAt = p.getLong(KEY_DEV_GRANT_AT, 0L)
            if (grantId == requestId && grantAt > 0L) {
                val grantAge = now - grantAt
                if (grantAge <= DEV_GRANT_TTL_MS) {
                    // CONSUMO ATOMICO: chiudere tutto lo stato
                    // prima di rispondere GRANTED — la concessione
                    // non e' consegnabile una seconda volta.
                    clearDevUnlockLocked(ctx)
                    logEvent(
                        ctx,
                        "sblocco sviluppatore: concessione consegnata all'app e consumata (requestId $requestId)"
                    )
                    o.put("state", "GRANTED")
                    o.put("expires_in_s", ((DEV_GRANT_TTL_MS - grantAge) / 1000).toInt())
                } else {
                    o.put("state", "EXPIRED")
                    o.put("expires_in_s", 0)
                }
                return o.toString()
            }
            val reqAt = p.getLong(KEY_DEV_REQ_AT, 0L)
            val reqAge = now - reqAt
            if (reqAt > 0L && reqAge <= DEV_REQUEST_TTL_MS) {
                o.put("state", "PENDING")
                o.put("expires_in_s", ((DEV_REQUEST_TTL_MS - reqAge) / 1000).toInt())
            } else {
                o.put("state", "EXPIRED")
                o.put("expires_in_s", 0)
            }
            return o.toString()
        }
    }

    /**
     * Concessione dal canale operatore (PollService): emette la
     * concessione SOLO se esiste una richiesta pendente con
     * quel requestId, fresca (<= 30 min) e non gia' concessa
     * (una richiesta da' al piu' una concessione: a concessione
     * scaduta senza uso il ritentativo passa da una NUOVA
     * richiesta dell'app, che sostituisce). Ritorna (emessa,
     * messaggio dichiarato): i rifiuti sono dichiarati e non
     * lasciano eventi di concessione.
     */
    fun devUnlockGrant(ctx: Context, requestId: String): Pair<Boolean, String> {
        synchronized(devUnlockLock) {
            devUnlockCleanupLocked(ctx)
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val reqId = p.getString(KEY_DEV_REQ_ID, "") ?: ""
            if (reqId.isEmpty() || reqId != requestId) {
                return Pair(
                    false,
                    "dev_unlock_grant rifiutato: nessuna richiesta pendente con requestId $requestId"
                )
            }
            val reqAt = p.getLong(KEY_DEV_REQ_AT, 0L)
            if (reqAt <= 0L || now - reqAt > DEV_REQUEST_TTL_MS) {
                return Pair(
                    false,
                    "dev_unlock_grant rifiutato: richiesta scaduta (oltre 30 min) per requestId $requestId"
                )
            }
            val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
            if (grantId.isNotEmpty()) {
                return Pair(
                    false,
                    "dev_unlock_grant rifiutato: concessione gia' emessa per requestId $requestId"
                )
            }
            p.edit()
                .putString(KEY_DEV_GRANT_ID, requestId)
                .putLong(KEY_DEV_GRANT_AT, now)
                .putBoolean(KEY_DEV_GRANT_EXPIRY_NOTED, false)
                .apply()
            logEvent(
                ctx,
                "sblocco sviluppatore: concessione emessa dal canale operatore (requestId $requestId, scade tra 600 s)"
            )
            return Pair(
                true,
                "sblocco sviluppatore: concessione emessa per requestId $requestId — scade tra 600 s"
            )
        }
    }

    /**
     * Revoca dal canale operatore: chiude richiesta pendente e
     * concessione non consumata con quel requestId. True se
     * esisteva qualcosa da revocare (ed evento registrato);
     * false se non esiste nulla con quel id (nessun evento).
     */
    fun devUnlockRevoke(ctx: Context, requestId: String): Boolean {
        synchronized(devUnlockLock) {
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val reqId = p.getString(KEY_DEV_REQ_ID, "") ?: ""
            val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
            if (requestId.isEmpty() || (reqId != requestId && grantId != requestId)) {
                return false
            }
            clearDevUnlockLocked(ctx)
            logEvent(
                ctx,
                "sblocco sviluppatore: revoca dal canale operatore (requestId $requestId)"
            )
            return true
        }
    }

    /**
     * Richiesta viva in attesa di decisione, per status2:
     * (requestId, eta' in secondi) o null. «In attesa» = fresca
     * (<= 30 min) e senza concessione registrata (ne' viva ne'
     * scaduta: la decisione e' gia' stata presa). Applica la
     * pulizia pigra ma NON consuma mai la concessione.
     */
    fun devUnlockPending(ctx: Context): Pair<String, Long>? {
        synchronized(devUnlockLock) {
            devUnlockCleanupLocked(ctx)
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val reqId = p.getString(KEY_DEV_REQ_ID, "") ?: ""
            if (reqId.isEmpty()) return null
            val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
            if (grantId.isNotEmpty()) return null
            val reqAt = p.getLong(KEY_DEV_REQ_AT, 0L)
            val now = System.currentTimeMillis()
            if (reqAt <= 0L || now - reqAt > DEV_REQUEST_TTL_MS) return null
            return Pair(reqId, (now - reqAt) / 1000)
        }
    }

    /**
     * True se esiste una concessione non consumata e non
     * scaduta, per status2. Applica la pulizia pigra ma NON
     * consuma mai la concessione.
     */
    fun devUnlockGrantedLive(ctx: Context): Boolean {
        synchronized(devUnlockLock) {
            devUnlockCleanupLocked(ctx)
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val grantId = p.getString(KEY_DEV_GRANT_ID, "") ?: ""
            val grantAt = p.getLong(KEY_DEV_GRANT_AT, 0L)
            return grantId.isNotEmpty() && grantAt > 0L &&
                System.currentTimeMillis() - grantAt <= DEV_GRANT_TTL_MS
        }
    }

    fun setLastKeyEvent(ctx: Context, value: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_KEY_EVENT, value).apply()
    }

    fun lastKeyEvent(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_LAST_KEY_EVENT, "") ?: ""

    fun setStatus(ctx: Context, status: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_STATUS, status).apply()
    }

    fun status(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_STATUS, "Mai avviato") ?: "Mai avviato"

    // --- Dedup persistente dei comandi eseguiti (Remote 2.0) ---
    // Il relay riconsegna un comando se l'esito non arriva entro la lease:
    // senza dedup un tap potrebbe partire due volte. Qui restano gli id gia'
    // eseguiti e il loro esito: a una riconsegna l'app conferma l'esito
    // memorizzato SENZA rieseguire il comando.

    private fun executedIds(ctx: Context): MutableList<String> {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_EXECUTED_IDS, "") ?: ""
        return raw.split('\n').filter { it.isNotEmpty() }.toMutableList()
    }

    fun wasExecuted(ctx: Context, id: String): Boolean = executedIds(ctx).contains(id)

    /** Esito memorizzato di un comando gia' eseguito: (ok, message) o null. */
    fun executedResult(ctx: Context, id: String): Pair<Boolean, String>? {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY_EXECUTED_RESULTS, "") ?: ""
        if (raw.isEmpty()) return null
        return try {
            val map = JSONObject(raw)
            if (!map.has(id)) null
            else {
                val arr = map.getJSONArray(id)
                Pair(arr.getBoolean(0), arr.getString(1))
            }
        } catch (t: Throwable) {
            null
        }
    }

    fun markExecuted(ctx: Context, id: String, ok: Boolean, message: String) {
        val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val ids = executedIds(ctx)
        if (!ids.contains(id)) ids.add(id)
        while (ids.size > MAX_EXECUTED) ids.removeAt(0)
        val map = try {
            JSONObject(prefs.getString(KEY_EXECUTED_RESULTS, "") ?: "")
        } catch (t: Throwable) {
            JSONObject()
        }
        map.put(id, org.json.JSONArray().put(ok).put(message))
        // pota anche la mappa agli id conservati
        val pruned = JSONObject()
        for (kept in ids) if (map.has(kept)) pruned.put(kept, map.get(kept))
        prefs.edit()
            .putString(KEY_EXECUTED_IDS, ids.joinToString("\n"))
            .putString(KEY_EXECUTED_RESULTS, pruned.toString())
            .apply()
    }

    // Remote 3.42: capienza dell'anello eventi. Gli eventi
    // «finestra:» (Remote 3.41) sono frequenti e con tetto 50
    // spingevano fuori tutto il resto in pochi minuti: tetto a
    // 200, e i «finestra:» non possono occupare piu' di meta'
    // dell'anello — nella potatura cadono per primi i loro piu'
    // vecchi.
    private const val MAX_EVENTS = 200
    private const val MAX_WINDOW_EVENTS = MAX_EVENTS / 2

    private fun isWindowEvent(entry: String): Boolean =
        entry.substringAfter('|', "").startsWith("finestra:")

    /**
     * Scatola nera degli eventi (Remote 3.13): ultimi eventi con
     * epoch, formato "epoch|testo"; leggibile da status2
     * (recent_events). I guasti del 2026-12-29 sono costati tempo
     * perche' lo stato interno non era leggibile da fuori.
     *
     * Remote 3.42 — scrittura SINCRONA (commit, non apply): con
     * apply() la coda degli eventi restava nel buffer in memoria
     * e la morte del processo alle auto-sostituzioni
     * (MY_PACKAGE_REPLACED) la perdeva — rilievo chat 6 del
     * 2026-12-31: ultimo evento registrato un istante prima
     * della sostituzione. Il commit e' limitato a questa
     * scrittura: le altre chiavi Prefs restano ad apply().
     */
    fun logEvent(ctx: Context, text: String) {
        try {
            val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val arr = try {
                org.json.JSONArray(p.getString(KEY_EVENTS, "[]") ?: "[]")
            } catch (t: Throwable) {
                org.json.JSONArray()
            }
            val entries = mutableListOf<String>()
            for (i in 0 until arr.length()) entries.add(arr.getString(i))
            entries.add("${System.currentTimeMillis()}|$text")
            // Meta' dell'anello al massimo ai «finestra:»: si
            // potano i loro piu' vecchi anche sotto il tetto totale.
            while (entries.count { isWindowEvent(it) } > MAX_WINDOW_EVENTS) {
                entries.removeAt(entries.indexOfFirst { isWindowEvent(it) })
            }
            // Tetto totale: cadono prima i «finestra:» piu'
            // vecchi, poi i piu' vecchi in generale.
            while (entries.size > MAX_EVENTS) {
                val idx = entries.indexOfFirst { isWindowEvent(it) }
                if (idx >= 0) entries.removeAt(idx) else entries.removeAt(0)
            }
            val out = org.json.JSONArray()
            for (e in entries) out.put(e)
            p.edit().putString(KEY_EVENTS, out.toString()).commit()
        } catch (t: Throwable) {
            // best-effort
        }
    }

    fun recentEvents(ctx: Context): org.json.JSONArray {
        val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return try {
            org.json.JSONArray(p.getString(KEY_EVENTS, "[]") ?: "[]")
        } catch (t: Throwable) {
            org.json.JSONArray()
        }
    }
}
