// Yoghi Remote Relay 2.4 — coda comandi per il controllo remoto del telefono
// Novita' 2.3 (app 3.12, guasto 2026-12-29 14:05): vivacita' del telefono
// tracciata e visibile in /status (phone_socket, last_phone_age_s);
// heartbeat applicativo del telefono ({kind:"ping"} -> {kind:"pong"});
// alla (ri)connessione del telefono la coda vecchia si AZZERA con esiti
// di chiusura sintetici (i comandi di una sessione morta non devono
// eseguirsi a sorpresa su un telefono appena ricollegato); se il socket
// del telefono esiste ma il telefono tace da >120 s, all'accodamento il
// socket zombie viene chiuso per forzare la riconnessione del client.
// di Nicola, su Durable Object a consistenza forte (un solo oggetto seriale:
// niente corse sulla coda, niente teste zombie, niente attese da KV eventuale).
// Novita' 2.1 (app 3.8, «canale diretto»): il telefono puo' tenere aperto un
// WebSocket ibernabile (GET /ws): i comandi gli vengono SPINTI sul socket
// appena accodati e gli esiti tornano sul socket, senza nuovi giri HTTP.
// Il contratto HTTP resta invariato e fa da riserva automatica.
//
// Contratto invariato rispetto alla 1.0 (vecchia app compatibile):
//  POST /cmd            {type, params}        -> {id}            (lato Muse)
//  GET  /poll[?wait=N]                        -> {id,type,params} | 204 (lato app)
//       wait (secondi, max 25) = long-poll: il DO trattiene la richiesta e
//       risponde appena arriva un comando, o 204 a scadenza.
//  POST /result         {id, ok, message, screenshot_b64?, ui_tree?} -> {stored:true} (lato app)
//  GET  /result/<id>                          -> esito o {status:"pending"} (lato Muse)
//  GET  /status                               -> {last_poll_at, queue_length, inflight, last_result}
//  GET  /health                               -> aperto, senza segreto
// Tutti gli endpoint tranne /health richiedono l'header x-relay-secret.
//
// Lease: un comando consegnato resta "in volo" per LEASE_MS; se l'esito non
// arriva entro la scadenza, il comando torna in testa alla coda (mai stallo
// permanente). La riconsegna e' sicura: l'app 2.0 deduplica gli id eseguiti.

const LEASE_MS = 60_000; // Relay 2.4: 1 minuto (era 2) — il recupero via ping/drain e' rapido, la lease lunga teneva i comandi persi in volo troppo a lungo
const RESULT_TTL_MS = 86_400_000; // esiti conservati 1 giorno
const MAX_RESULTS = 100; // tetto esiti conservati (si potano i piu' vecchi)
const SHOT_CHUNK = 90_000; // caratteri per chunk dello screenshot in storage
const MAX_WAIT_S = 25;

function timingSafeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let out = 0;
  for (let i = 0; i < a.length; i++) out |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return out === 0;
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

export class RelayQueue {
  constructor(state, env) {
    this.state = state;
    this.env = env;
    // Stato in memoria (fonte di verita' operativa), persistito a ogni mutazione.
    this.queue = []; // id in attesa, FIFO
    this.cmds = new Map(); // id -> comando (in coda o in volo)
    this.inflight = new Map(); // id -> leaseUntil (epoch ms)
    this.resultIndex = []; // [{id, at}] in ordine di arrivo, per potatura
    this.lastPollAt = 0;
    this.lastPhoneAt = 0; // Relay 2.3: ultimo contatto REALE del telefono (poll, esito, heartbeat)
    this.lastResult = null; // {id, ok, message, received_at}
    this.waiters = []; // long-poll in attesa: {resolve, timer}
    // Relay 2.4: ultimo socket telefono che ha dato prova di vita (un
    // frame in arrivo: ping o esito). Le spinte vanno SOLO a lui: il
    // primo socket in lista puo' essere lo zombie di una connessione
    // precedente mentre gli heartbeat arrivano su quello nuovo (guasto
    // 2026-12-29 pomeriggio: comandi «in volo» mai eseguiti, heartbeat
    // vivi). Solo in memoria: un socket non si persiste.
    this.livePhoneSocket = null;
    this.ready = this.state.blockConcurrencyWhile(async () => {
      const saved = await this.state.storage.get("state");
      if (saved) {
        this.queue = saved.queue || [];
        this.cmds = new Map(saved.cmds || []);
        this.inflight = new Map(saved.inflight || []);
        this.resultIndex = saved.resultIndex || [];
        this.lastPollAt = saved.lastPollAt || 0;
        this.lastPhoneAt = saved.lastPhoneAt || 0;
        this.lastResult = saved.lastResult || null;
      }
    });
  }

  async persist() {
    await this.state.storage.put("state", {
      queue: this.queue,
      cmds: [...this.cmds],
      inflight: [...this.inflight],
      resultIndex: this.resultIndex,
      lastPollAt: this.lastPollAt,
      lastPhoneAt: this.lastPhoneAt,
      lastResult: this.lastResult,
    });
  }

  /** Comandi con lease scaduto tornano in testa alla coda (ordine conservato). */
  sweepExpiredLeases() {
    const now = Date.now();
    const expired = [];
    for (const [id, leaseUntil] of this.inflight) {
      if (leaseUntil <= now && this.cmds.has(id)) expired.push(id);
    }
    for (const id of expired) this.inflight.delete(id);
    if (expired.length > 0) this.queue = expired.concat(this.queue);
    return expired.length > 0;
  }

  /** Consegna il prossimo comando disponibile, o null. Muta lo stato in sincrono. */
  deliverNext() {
    this.sweepExpiredLeases();
    while (this.queue.length > 0) {
      const id = this.queue.shift();
      const cmd = this.cmds.get(id);
      if (!cmd) continue; // id senza comando: scartato, mai piu' testa zombie
      cmd.delivered_at = Date.now();
      this.inflight.set(id, Date.now() + LEASE_MS);
      return cmd;
    }
    return null;
  }

  wakeOneWaiter() {
    const waiter = this.waiters.shift();
    if (!waiter) return;
    clearTimeout(waiter.timer);
    const cmd = this.deliverNext();
    waiter.resolve(cmd ? json(cmd) : new Response(null, { status: 204 }));
  }

  /** Socket del telefono VIVO (Relay 2.4): quello che ha mandato un
   *  frame per ultimo; ripiego sul primo in lista solo se mai visto. */
  phoneSocket() {
    const sockets = this.state.getWebSockets("phone") || [];
    if (this.livePhoneSocket && sockets.includes(this.livePhoneSocket)) {
      return this.livePhoneSocket;
    }
    const ws = sockets.length > 0 ? sockets[0] : null;
    this.livePhoneSocket = ws;
    return ws;
  }

  /** Socket degli operatori collegati (Relay 2.2). */
  opSockets() {
    return this.state.getWebSockets("op") || [];
  }

  /** Accoda un comando e prova la consegna immediata. Ritorna l'id. */
  enqueueCommand(type, params) {
    const id = crypto.randomUUID();
    const cmd = { id, type, params: params || {}, queued_at: Date.now() };
    this.cmds.set(id, cmd);
    this.queue.push(id);
    // Relay 2.3: socket presente ma telefono muto da >120 s = socket
    // zombie (caso documentato workerd: getWebSockets puo' restituire
    // socket OPEN col peer sparito, e i send non danno errore). Lo si
    // chiude: il client riceve una chiusura vera e si riconnette pulito.
    const ws = this.phoneSocket();
    if (ws && this.lastPhoneAt > 0 && Date.now() - this.lastPhoneAt > 120_000) {
      try { ws.close(1011, "contatto perso: riconnessione forzata"); } catch (e) { /* ignora */ }
    }
    if (!this.deliverViaSocket()) this.wakeOneWaiter();
    return id;
  }

  /** Spinge un esito ai socket operatore (Relay 2.2). */
  notifyOps(result) {
    const frame = JSON.stringify({
      kind: "result",
      result: {
        id: result.id,
        ok: result.ok,
        message: result.message,
        ui_tree: result.ui_tree,
        received_at: result.received_at,
        shot_chunks: result.shot_chunks,
      },
    });
    for (const ws of this.opSockets()) {
      try { ws.send(frame); } catch (e) { /* socket morto: si ignora */ }
    }
  }

  /**
   * Prova a consegnare il prossimo comando sul WebSocket del telefono.
   * Ritorna true se il comando e' partito sul socket.
   */
  deliverViaSocket() {
    const ws = this.phoneSocket();
    if (!ws) return false;
    const cmd = this.deliverNext();
    if (!cmd) return false;
    try {
      ws.send(JSON.stringify(cmd));
      return true;
    } catch (e) {
      // Socket morto ma non ancora chiuso lato DO: il comando resta in
      // volo e la lease lo riportera' in coda; il telefono lo ritira
      // col long-poll di riserva.
      return false;
    }
  }

  /** Memorizza un esito (da POST /result o dal WebSocket): stessa via. */
  async storeResult(body) {
    const id = body.id;
    const shot = typeof body.screenshot_b64 === "string" ? body.screenshot_b64 : null;
    const result = {
      id,
      ok: !!body.ok,
      message: body.message || "",
      ui_tree: body.ui_tree || null,
      received_at: Date.now(),
      shot_chunks: 0,
    };
    if (shot) {
      const chunks = [];
      for (let i = 0; i < shot.length; i += SHOT_CHUNK) chunks.push(shot.slice(i, i + SHOT_CHUNK));
      result.shot_chunks = chunks.length;
      const puts = {};
      chunks.forEach((c, i) => { puts[`shot:${id}:${i}`] = c; });
      await this.state.storage.put(puts);
    }
    await this.state.storage.put("res:" + id, result);
    this.resultIndex.push({ id, at: result.received_at });
    this.lastResult = { id, ok: result.ok, message: result.message, received_at: result.received_at };
    this.inflight.delete(id);
    this.queue = this.queue.filter((x) => x !== id);
    this.cmds.delete(id);
    await this.pruneResults();
    await this.persist();
    this.notifyOps(result);
  }

  /**
   * Connessioni al canale diretto: il telefono (tag "phone") e, da
   * Relay 2.2, l'operatore (tag "op", ?role=op): manda comandi come
   * frame e riceve gli esiti spinti appena arrivano.
   */
  async handleSocket(request) {
    const url = new URL(request.url);
    const role = url.searchParams.get("role") === "op" ? "op" : "phone";
    const pair = new WebSocketPair();
    const client = pair[0];
    const server = pair[1];
    this.state.acceptWebSocket(server, [role]);
    if (role === "phone") {
      this.lastPhoneAt = Date.now();
      // Relay 2.4: il nuovo socket diventa IL socket del telefono e i
      // precedenti si chiudono: due socket «phone» insieme sono la
      // radice delle spinte finite nel vuoto.
      this.livePhoneSocket = server;
      for (const other of this.state.getWebSockets("phone")) {
        if (other !== server) {
          try { other.close(1000, "sostituito da nuova connessione"); } catch (e) { /* ignora */ }
        }
      }
      // Relay 2.3: il telefono si e' (ri)collegato — i comandi rimasti
      // in coda/in volo appartengono alla sessione precedente (morta):
      // si chiudono con un esito sintetico visibile agli operatori,
      // invece di eseguirsi a sorpresa sul telefono appena tornato.
      const stale = [...new Set([...this.queue, ...this.inflight.keys()])];
      const prevLastResult = this.lastResult;
      for (const staleId of stale) {
        await this.storeResult({
          id: staleId,
          ok: false,
          message: "annullato: il telefono si e' ricollegato, coda azzerata (Relay 2.3)",
        });
      }
      // last_result resta l'ultimo esito VERO del telefono: le chiusure
      // sintetiche della potatura non devono camuffarlo in /status.
      if (stale.length > 0) this.lastResult = prevLastResult;
      this.queue = [];
      await this.persist();
    }
    return new Response(null, { status: 101, webSocket: client });
  }

  /** Messaggi sul canale diretto: esiti dal telefono, comandi dall'operatore. */
  async webSocketMessage(ws, message) {
    await this.ready;
    let body;
    try { body = JSON.parse(message); } catch { return; }
    const tags = this.state.getTags(ws) || [];
    if (tags.includes("op")) {
      if (body && body.kind === "cmd" && typeof body.type === "string") {
        const id = this.enqueueCommand(body.type, body.params);
        await this.persist();
        try { ws.send(JSON.stringify({ kind: "cmd_ack", id })); } catch (e) { /* ignora */ }
      }
      return;
    }
    // Relay 2.3: qualunque frame del telefono e' contatto reale.
    this.lastPhoneAt = Date.now();
    // Relay 2.4: e il SUO socket e' quello vivo per le spinte.
    this.livePhoneSocket = ws;
    if (body && body.kind === "ping") {
      try { ws.send(JSON.stringify({ kind: "pong" })); } catch (e) { /* ignora */ }
      // Relay 2.4: il ping prova quale socket e' vivo ADESSO: se ci
      // sono comandi in coda o lease scadute, la consegna riparte da
      // qui, sul socket appena verificato (prima un comando perso
      // aspettava la lease intera o la riconnessione del telefono).
      this.sweepExpiredLeases();
      if (this.queue.length > 0) this.deliverViaSocket();
      await this.persist();
      return;
    }
    if (body && body.kind === "result" && typeof body.id === "string") {
      await this.storeResult(body);
      // Telefono libero: se c'e' un altro comando in coda, parte subito.
      this.deliverViaSocket();
      await this.persist();
    }
  }

  async webSocketClose(ws, code, reason, wasClean) {
    // Niente da pulire: comandi in volo e coda vivono nello stato
    // persistito; la lease riporta in coda cio' che non ha esito.
  }

  async webSocketError(ws, error) {
    // Come la chiusura: lo stato e' al sicuro nello storage del DO.
  }

  async pruneResults() {
    const cutoff = Date.now() - RESULT_TTL_MS;
    // Prima il TTL, poi il tetto: si tengono i MAX_RESULTS piu' RECENTI
    // (l'indice e' in ordine di arrivo, quindi si prende la coda).
    // Correzione 2026-12-25: la versione precedente teneva i piu' vecchi
    // e cancellava ogni esito nuovo appena l'indice superava il tetto.
    const fresh = this.resultIndex.filter((entry) => entry.at >= cutoff);
    const kept = fresh.slice(-MAX_RESULTS);
    const keptIds = new Set(kept.map((entry) => entry.id));
    const doomed = [];
    for (const entry of this.resultIndex) {
      if (!keptIds.has(entry.id)) doomed.push(entry.id);
    }
    this.resultIndex = kept;
    for (const id of doomed) {
      const meta = await this.state.storage.get("res:" + id);
      const chunks = meta && meta.shot_chunks ? meta.shot_chunks : 0;
      const keys = ["res:" + id];
      for (let i = 0; i < chunks; i++) keys.push(`shot:${id}:${i}`);
      await this.state.storage.delete(keys);
    }
  }

  async fetch(request) {
    await this.ready;
    const url = new URL(request.url);
    const path = url.pathname;

    // GET /ws — canale diretto: telefono (Relay 2.1) e operatore (2.2)
    if (request.method === "GET" && path === "/ws" &&
        (request.headers.get("Upgrade") || "").toLowerCase() === "websocket") {
      return this.handleSocket(request);
    }

    // POST /cmd — accoda un comando; consegna immediata sul canale
    // diretto se il telefono e' connesso, altrimenti sveglia un long-poll
    if (request.method === "POST" && path === "/cmd") {
      let body;
      try { body = await request.json(); } catch { return json({ error: "bad json" }, 400); }
      if (!body || typeof body.type !== "string") return json({ error: "missing type" }, 400);
      const id = this.enqueueCommand(body.type, body.params);
      await this.persist();
      return json({ id });
    }

    // GET /poll — ritira il prossimo comando (long-poll con ?wait=N secondi)
    if (request.method === "GET" && path === "/poll") {
      this.lastPollAt = Date.now();
      this.lastPhoneAt = this.lastPollAt;
      const cmd = this.deliverNext();
      if (cmd) {
        await this.persist();
        return json(cmd);
      }
      await this.persist();
      let waitS = parseInt(url.searchParams.get("wait") || "0", 10);
      if (!Number.isFinite(waitS) || waitS < 0) waitS = 0;
      waitS = Math.min(waitS, MAX_WAIT_S);
      if (waitS === 0) return new Response(null, { status: 204 });
      return await new Promise((resolve) => {
        const waiter = { resolve, timer: null };
        waiter.timer = setTimeout(() => {
          this.waiters = this.waiters.filter((w) => w !== waiter);
          resolve(new Response(null, { status: 204 }));
        }, waitS * 1000);
        this.waiters.push(waiter);
      });
    }

    // POST /result — l'app consegna l'esito (via di riserva del canale diretto)
    if (request.method === "POST" && path === "/result") {
      let body;
      try { body = await request.json(); } catch { return json({ error: "bad json" }, 400); }
      if (!body || typeof body.id !== "string") return json({ error: "missing id" }, 400);
      this.lastPhoneAt = Date.now();
      await this.storeResult(body);
      await this.persist();
      return json({ stored: true });
    }

    // GET /result/<id> — Muse legge l'esito (consistente: storage del DO)
    if (request.method === "GET" && path.startsWith("/result/")) {
      const id = path.slice("/result/".length);
      const meta = await this.state.storage.get("res:" + id);
      if (!meta) return json({ status: "pending" });
      let shot = null;
      if (meta.shot_chunks > 0) {
        const keys = [];
        for (let i = 0; i < meta.shot_chunks; i++) keys.push(`shot:${id}:${i}`);
        const parts = await this.state.storage.get(keys);
        shot = keys.map((k) => parts.get(k) || "").join("");
      }
      return json({
        id: meta.id,
        ok: meta.ok,
        message: meta.message,
        screenshot_b64: shot,
        ui_tree: meta.ui_tree,
        received_at: meta.received_at,
      });
    }

    // GET /status — diagnostica operatore
    if (request.method === "GET" && path === "/status") {
      this.sweepExpiredLeases();
      return json({
        last_poll_at: this.lastPollAt || null,
        last_poll_age_s: this.lastPollAt ? Math.round((Date.now() - this.lastPollAt) / 1000) : null,
        // Relay 2.3: vivacita' vera del telefono — socket registrato e
        // ultimo contatto reale (poll, esito o heartbeat applicativo).
        phone_socket: !!this.phoneSocket(),
        last_phone_at: this.lastPhoneAt || null,
        last_phone_age_s: this.lastPhoneAt ? Math.round((Date.now() - this.lastPhoneAt) / 1000) : null,
        queue_length: this.queue.length,
        inflight: this.inflight.size,
        last_result: this.lastResult,
        now: Date.now(),
      });
    }

    return json({ error: "not found" }, 404);
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;

    if (path === "/health") return json({ ok: true, service: "yoghi-remote-relay", version: 2.4 });

    const secret = request.headers.get("x-relay-secret") || "";
    if (!env.RELAY_SECRET || !timingSafeEqual(secret, env.RELAY_SECRET)) {
      return json({ error: "unauthorized" }, 401);
    }
    const stub = env.RELAY_QUEUE.get(env.RELAY_QUEUE.idFromName("main"));
    return stub.fetch(request);
  },
};
