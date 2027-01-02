package it.yoghi.remote

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Canale diretto col relay (Remote 3.8): WebSocket persistente verso
 * GET /ws del Worker. I comandi arrivano SPINTI dal relay appena sono
 * accodati e finiscono in [inbox]; gli esiti tornano sullo stesso socket
 * con [sendResult]. Se il socket cade, si riconnette da solo con attesa
 * breve; nel frattempo PollService usa il long-poll HTTP di riserva
 * (contratto invariato). Ping periodico per tenere viva la connessione
 * attraverso NAT e proxy.
 */
class WsRelay(baseUrl: String, secret: String) {

    val inbox = LinkedBlockingQueue<RelayClient.Command>()

    @Volatile
    var connected: Boolean = false
        private set

    /**
     * Remote 3.12: ultimo contatto REALE col relay (apertura socket o
     * frame ricevuto, pong applicativo incluso). Il solo flag [connected]
     * non basta: un socket mezzo morto resta «connesso» per ore mentre
     * il relay non riceve nulla (guasto 2026-12-29 14:05). PollService
     * usa questo istante per decidere riconnessione e ripiego HTTP.
     */
    @Volatile
    var lastInboundAt: Long = 0L
        private set

    /**
     * Remote 3.35 (punto A): istante di apertura del socket corrente.
     * Serve a dire da quanto il canale era aperto quando cade: le
     * cadute «a raffica» del 2026-12-30 non lasciavano traccia del
     * perche', e senza durata non si distingue un socket nato morto
     * da uno morto dopo ore.
     */
    @Volatile
    private var openedAt: Long = 0L

    /**
     * Remote 3.35 (punto A): consegna degli eventi di caduta del
     * canale alla scatola nera. WsRelay non ha un Context: lo imposta
     * PollService con Prefs.logEvent. Solo cadute NON deliberate:
     * la chiusura da stop del servizio (flag [closed]) non e' un
     * guasto e non viene registrata qui.
     */
    var onEvent: ((String) -> Unit)? = null

    /**
     * Remote 3.42: contesto osservabile al momento della caduta
     * (rete, batteria, ultimo comando), composto da PollService
     * che ha il Context — WsRelay resta senza. Il testo restituito
     * finisce in coda all'evento di caduta, dopo la durata di
     * apertura. Solo fatti osservati nel momento in cui la caduta
     * viene registrata: nessuna attribuzione di causa.
     */
    var contextProvider: (() -> String)? = null

    /**
     * Remote 3.44 (SPEC-344): callback di CONTATTO — PollService
     * lo imposta per registrare (e persistere in Prefs) l'ultimo
     * contatto riuscito col relay, base della guardia sul
     * telefono. Scatta all'apertura del socket e a OGNI frame
     * ricevuto, pong applicativo incluso: gli stessi istanti in
     * cui si aggiorna [lastInboundAt]. WsRelay resta senza
     * Context: il callback e' l'unico ponte.
     */
    var onContact: (() -> Unit)? = null

    private fun notifyContact() {
        try {
            onContact?.invoke()
        } catch (t: Throwable) {
            // la diagnostica non deve mai far cadere il canale
        }
    }

    @Volatile
    private var closed = false

    private var socket: WebSocket? = null

    private val client = OkHttpClient.Builder()
        // Remote 3.50 (SPEC-350 punto A): DNS di riserva — se il
        // DNS di sistema cade, l'host del relay si risolve via
        // DoH e il canale si riaggancia invece di restare fermo.
        // L'evento va al sink del momento (onEvent e' impostato
        // da PollService dopo la costruzione: la lambda lo legge
        // a ogni uso, non alla costruzione).
        .dns(FallbackDns { msg -> onEvent?.invoke(msg) })
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val request: Request = Request.Builder()
        .url(
            baseUrl.trimEnd('/')
                .replace("https://", "wss://")
                .replace("http://", "ws://") + "/ws"
        )
        .header("x-relay-secret", secret)
        .build()

    fun start() {
        connect()
    }

    private fun connect() {
        if (closed) return
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connected = true
                lastInboundAt = System.currentTimeMillis()
                openedAt = lastInboundAt
                notifyContact()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                lastInboundAt = System.currentTimeMillis()
                // Remote 3.44: il contatto si registra PRIMA del
                // riconoscimento del pong — anche il pong e' un
                // frame ricevuto, quindi un contatto riuscito.
                notifyContact()
                try {
                    val o = JSONObject(text)
                    // Remote 3.12: il pong applicativo del relay aggiorna
                    // solo la vivacita', non e' un comando.
                    if (o.optString("kind") == "pong") return
                    val cmd = RelayClient.Command(
                        o.getString("id"),
                        o.getString("type"),
                        o.optJSONObject("params") ?: JSONObject()
                    )
                    inbox.offer(cmd)
                } catch (t: Throwable) {
                    // messaggio non riconosciuto: ignorato
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                if (!closed) {
                    val motivo = if (reason.isNotEmpty()) "motivo \"$reason\"" else "motivo assente"
                    emitDropEvent("chiusura codice $code, $motivo")
                }
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                if (!closed) {
                    val msg = t.message?.takeIf { it.isNotBlank() }
                    val http = response?.code
                    when {
                        msg != null -> emitDropEvent(
                            "errore ${t.javaClass.simpleName}: $msg" +
                                (if (http != null) " (HTTP $http)" else "")
                        )
                        http != null -> emitDropEvent(
                            "errore ${t.javaClass.simpleName} senza messaggio (HTTP $http)"
                        )
                        else -> emitDropEvent(
                            "causa non determinata (eccezione ${t.javaClass.simpleName}, " +
                                "nessun messaggio, nessuna risposta HTTP)"
                        )
                    }
                }
                scheduleReconnect()
            }
        })
    }

    /**
     * Remote 3.35 (punto A): compone e consegna l'evento di caduta
     * con il contesto minimo osservato (da quanto il canale era
     * aperto). Registra SOLO elementi grezzi davvero osservati nei
     * callback OkHttp: nessuna causa inventata.
     *
     * Remote 3.42: in coda anche il contesto del telefono al
     * momento della caduta (dal [contextProvider] di PollService:
     * rete, batteria, ultimo comando) — le cadute «causa non
     * determinata» del 2026-12-30/31 non lasciavano altro da
     * leggere, e senza contesto non si distingue una caduta da
     * cambio rete da una da relay muto.
     */
    private fun emitDropEvent(dettaglio: String) {
        val up = openedAt
        openedAt = 0L
        var contesto = if (up > 0) {
            "aperto da ${(System.currentTimeMillis() - up) / 1000} s"
        } else {
            "mai aperto (caduto in apertura)"
        }
        val extra = try {
            contextProvider?.invoke()
        } catch (t: Throwable) {
            null
        }
        if (!extra.isNullOrBlank()) contesto += "; $extra"
        try {
            onEvent?.invoke("canale diretto caduto: $dettaglio ($contesto)")
        } catch (t: Throwable) {
            // la diagnostica non deve mai far cadere il canale
        }
    }

    private fun scheduleReconnect() {
        if (closed) return
        Thread {
            try {
                Thread.sleep(3000)
            } catch (e: InterruptedException) {
                return@Thread
            }
            connect()
        }.start()
    }

    /** Invia un esito sul socket. False se non connesso: il chiamante usa HTTP. */
    fun sendResult(
        id: String,
        ok: Boolean,
        message: String,
        screenshotB64: String?,
        uiTree: JSONObject?
    ): Boolean {
        val ws = socket ?: return false
        if (!connected) return false
        val body = JSONObject()
        body.put("kind", "result")
        body.put("id", id)
        body.put("ok", ok)
        body.put("message", message)
        if (screenshotB64 != null) body.put("screenshot_b64", screenshotB64)
        if (uiTree != null) body.put("ui_tree", uiTree)
        return try {
            ws.send(body.toString())
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * Remote 3.12: heartbeat applicativo end-to-end. Il relay (2.3)
     * risponde {kind:"pong"} e registra il contatto: se il pong non
     * torna, il canale e' morto anche se il socket sembra aperto, e
     * PollService forza la riconnessione invece di fidarsi del flag.
     */
    fun sendHeartbeat(): Boolean {
        val ws = socket ?: return false
        if (!connected) return false
        return try {
            ws.send("{\"kind\":\"ping\"}")
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * Remote 3.12: chiude il socket attuale e ne apre uno nuovo, senza
     * fermare il canale. Serve quando il socket e' zombie (aperto in
     * apparenza, muto nei fatti): la chiusura vera fa scattare nel
     * relay la registrazione pulita alla riconnessione.
     */
    fun forceReconnect() {
        if (closed) return
        try {
            socket?.close(1001, "riconnessione forzata")
        } catch (t: Throwable) {
            // chiusura best-effort: si procede comunque
        }
        connected = false
        connect()
    }

    fun close() {
        closed = true
        try {
            socket?.close(1000, "servizio fermato")
        } catch (t: Throwable) {
            // chiusura best-effort
        }
    }
}
