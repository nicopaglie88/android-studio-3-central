package it.evoluzione.evo4.data.googlehealth

import java.util.concurrent.CancellationException

/**
 * Guardia anti-crash dei giri grezzi + registro dell'ultimo crash
 * (passo 406, guasto PROVATO SUL CAMPO il 2026-12-23 21:14/21:32:
 * toccando «Sincronizza storico dai grezzi» l'app si chiudeva
 * istantaneamente, 2 volte su 2, senza dialoghi ne' messaggi).
 *
 * DIAGNOSI (letta nel codice, non presunta):
 * - il lettore di [GoogleHealthRawWiring.createReader] eseguiva
 *   `client.read(dates)` SUL THREAD DEL CHIAMANTE: il ViewModel lo
 *   invocava dentro `viewModelScope.launch` (dispatcher Main) senza
 *   cambio di dispatcher e senza try/catch;
 * - `client.read` fa rete bloccante via HttpURLConnection: sul thread
 *   principale Android solleva NetworkOnMainThreadException, che e'
 *   una RuntimeException — NON viene catturata dal catch (IOException)
 *   del fetcher — e un'eccezione non catturata in una coroutine di
 *   viewModelScope chiude il processo all'istante, senza dialogo.
 *   Coerente col sintomo: chiusura immediata al tocco, nessun errore
 *   mostrato, sessione valida presente (il lettore c'era e partiva).
 *
 * CORREZIONI:
 * - radice: il lettore gira su Dispatchers.IO (in
 *   [GoogleHealthRawWiring.createReader], unico punto di creazione);
 * - guardia: [guardedFailureResult] riduce QUALSIASI eccezione non di
 *   cancellazione del giro a un esito fallito DICHIARATO in schermata
 *   (stato NETWORK_ERROR col dettaglio dell'eccezione): mai piu'
 *   un'uscita silenziosa dall'app per questa via;
 * - registro: [LastCrashRecord] conserva l'ultima eccezione non
 *   catturata (tipo, messaggio troncato, thread, istante) in forma
 *   serializzabile, cosi' un eventuale nuovo crash lascia il dato del
 *   guasto leggibile in Diagnostica al riavvio (installazione del
 *   gestore in MainActivity; la redazione finale resta a Diagnostica).
 *
 * Nessuna rete, nessun Android API in questo file (solo nomi di
 * eccezioni e testi): logica pura, provata su host.
 */

/** Ultima eccezione non catturata conservata per la Diagnostica. */
data class LastCrashRecord(
    val atEpochMillis: Long,
    val threadName: String,
    val type: String,
    val message: String,
    /**
     * Catena COMPLETA delle cause annidate (lotto 532): «Tipo: messaggio»
     * per ogni causa, dalla piu' esterna alla radice. Il crash provato
     * sul campo il 2026-12-25 (RuntimeException «Unable to start service
     * SessionMonitorService») aveva la causa annidata TRONCATA dal
     * registro a 4 campi: senza la radice la diagnosi restava a meta'.
     */
    val causes: List<String> = emptyList(),
)

object GoogleHealthRawCrashGuard {

    /** Tetto dichiarato del messaggio conservato/mostrato: oltre, troncato dichiarato. */
    const val MAX_MESSAGE_CHARS: Int = 200

    /** La cancellazione di una coroutine NON e' un guasto: va sempre rilanciata. */
    fun isCancellation(e: Throwable): Boolean = e is CancellationException

    /** Nome breve del tipo di eccezione (mai il messaggio intero qui). */
    fun exceptionType(e: Throwable): String = e.javaClass.simpleName.ifBlank { "Eccezione" }

    /** Messaggio dell'eccezione ripulito (una riga) e troncato al tetto dichiarato. */
    fun exceptionMessage(e: Throwable): String {
        val raw = (e.message ?: "").replace('\n', ' ').replace('\r', ' ').trim()
        if (raw.isEmpty()) return "nessun messaggio dall'eccezione"
        return if (raw.length > MAX_MESSAGE_CHARS) raw.take(MAX_MESSAGE_CHARS) + "…" else raw
    }

    /** Dettaglio dichiarato del giro interrotto da un'eccezione catturata. */
    fun guardedDetail(e: Throwable): String =
        "Giro grezzi interrotto da un'eccezione catturata in app " +
            "(${exceptionType(e)}: ${exceptionMessage(e)}): nessuna uscita silenziosa, " +
            "nessun dato scritto da questo giro"

    /**
     * Esito fallito DICHIARATO da mostrare in schermata per un giro
     * interrotto da un'eccezione catturata: build nulla (nessuna
     * persistenza da un giro guasto), stato NETWORK_ERROR (il giro non
     * ha prodotto una lettura valida), dettaglio = [guardedDetail].
     */
    fun guardedFailureResult(e: Throwable): GoogleHealthRawReadResult {
        val detail = guardedDetail(e)
        return GoogleHealthRawReadResult(
            state = GoogleHealthRawReadState.NETWORK_ERROR,
            failure = GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.NETWORK_ERROR, null, detail),
            build = null, pagesUsed = 0, truncated = false,
            summary = detail,
        )
    }

    /** Tetto dichiarato delle cause annidate conservate (oltre, la catena e' dichiarata tronca). */
    const val MAX_CAUSES: Int = 8

    /**
     * Catena delle cause annidate (lotto 532): ogni causa come
     * «Tipo: messaggio» (messaggio ripulito e troncato come il
     * principale), cammino protetto dai cicli per identita', tetto
     * [MAX_CAUSES] con marcatore esplicito se la catena continua.
     */
    fun causeChain(e: Throwable): List<String> {
        val out = mutableListOf<String>()
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
        seen += e
        var cur = e.cause
        while (cur != null && seen.add(cur)) {
            if (out.size >= MAX_CAUSES) { out += "… (catena piu' lunga del tetto di $MAX_CAUSES cause)"; break }
            out += "${exceptionType(cur)}: ${exceptionMessage(cur)}"
            cur = cur.cause
        }
        return out
    }

    /** Record del crash da conservare: tipo, messaggio troncato, thread, istante e catena cause. */
    fun crashRecord(e: Throwable, threadName: String, atEpochMillis: Long): LastCrashRecord =
        LastCrashRecord(
            atEpochMillis = atEpochMillis,
            threadName = threadName.trim().ifBlank { "thread ignoto" },
            type = exceptionType(e),
            message = exceptionMessage(e),
            causes = causeChain(e),
        )

    /**
     * Serializzazione «istante|thread|tipo|messaggio|cause» con
     * escape di %, | e a-capo; le cause sono unite da « <- » dopo
     * l'escape di ciascuna: un solo valore, una sola riga, nessuna
     * chiave o token viaggia qui dentro (solo nomi tecnici).
     */
    fun serializeCrashRecord(record: LastCrashRecord): String =
        listOf(
            record.atEpochMillis.toString(),
            escapeField(record.threadName),
            escapeField(record.type),
            escapeField(record.message),
            record.causes.joinToString(" <- ") { escapeField(it) },
        ).joinToString("|")

    /**
     * Parse tollerante: accetta il formato storico a 4 campi (cause
     * assenti = lista vuota) e quello a 5; formato guasto o istante
     * non valido = nessun record, mai un'eccezione.
     */
    fun parseCrashRecord(raw: String?): LastCrashRecord? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.size != 4 && parts.size != 5) return null
        val at = parts[0].toLongOrNull() ?: return null
        if (at <= 0L) return null
        val thread = unescapeField(parts[1])
        val type = unescapeField(parts[2])
        val message = unescapeField(parts[3])
        if (type.isBlank()) return null
        val causes = if (parts.size == 5 && parts[4].isNotBlank()) {
            parts[4].split(" <- ").map { unescapeField(it) }.filter { it.isNotBlank() }
        } else emptyList()
        return LastCrashRecord(at, thread, type, message, causes)
    }

    /** Testo per la Diagnostica («Ultimo errore»): record assente = null, mai un errore inventato. */
    fun crashRecordText(record: LastCrashRecord?): String? {
        if (record == null) return null
        // Lotto 701 (E42): la data/ora del record va NEL testo — un
        // record vecchio persiste tra gli aggiornamenti e senza
        // l'istante sembra un crash corrente (rilievo Diagnostica
        // 2026-12-27: record FGS senza eta' visibile).
        val whenText = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .format(java.time.Instant.ofEpochMilli(record.atEpochMillis).atZone(java.time.ZoneId.of("Europe/Rome")))
        val base = "Crash registrato il $whenText: ${record.type} su thread «${record.threadName}»: ${record.message}"
        return if (record.causes.isEmpty()) base
        else base + " · cause: " + record.causes.joinToString(" <- ")
    }

    private fun escapeField(value: String): String =
        value.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace("\r", "%0D")

    private fun unescapeField(value: String): String =
        value.replace("%0D", "\r").replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
}
